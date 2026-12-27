import assert from 'node:assert/strict'
import { test } from 'node:test'
import { client } from './api.mjs'
import { distribution, measure } from './metrics.mjs'
import { compare, summary } from './report.mjs'

const metadata = {
  started: '2026-12-01T00:00:00Z', elapsedMs: 1000, commit: 'test',
  host: { cpu: 'test', cores: 2, platform: 'linux', arch: 'x64', node: process.version },
  config: { suite: 'api', users: 1, rounds: 2 },
}

test('nearest-rank percentiles retain fractional milliseconds and reject invalid samples', () => {
  const samples = Array.from({ length: 20 }, (_, i) => 20.25 - i)
  const result = distribution(samples)
  assert.equal(result.p50, 10.25)
  assert.equal(result.p95, 19.25)
  assert.equal(result.p99, 20.25)
  assert.equal(result.mean, 10.75)
  assert.equal(samples[0], 20.25)
  for (const invalid of [[], [-1], [Infinity], [NaN]]) assert.throws(() => distribution(invalid))
})

test('each caller warms up once and failed operations never count as successful throughput', async () => {
  const calls = [[], [], []]
  const events = []
  const result = await measure({ users: 3, rounds: 4 }, async command => {
    events.push(command)
    if (command === 'reset') {
      assert.deepEqual(calls, [[0], [0], [0]])
      return { cpuMs: 10, gcMs: 2 }
    }
    return { jvm: { cpuMs: 50, gcMs: 7, heapBytes: 123 }, db: { statements: 12 } }
  }, async (index, round) => {
    calls[index].push(round)
    if (round === 2) throw new Error('invalid')
    return 5
  })
  assert.deepEqual(events, ['reset', 'stats'])
  for (const rounds of calls) assert.deepEqual(rounds, [0, 1, 2, 3, 4])
  assert.equal(result.attempts, 12)
  assert.equal(result.latencyMs.count, 9)
  assert.equal(result.bytes, 45)
  assert.equal(result.opsPerSecond, 9000 / result.elapsedMs)
  assert.deepEqual(result.errors, { invalid: 3 })
  assert.deepEqual(result.jvm, { cpuMs: 40, gcMs: 5, heapBytes: 123 })
})

test('a failed warmup prevents timing and remains visible in the report', async () => {
  const result = await measure({ users: 2, rounds: 3 }, assert.fail, async () => {
    throw new Error('unavailable')
  })
  assert.deepEqual(result, { errors: { 'warmup unavailable': 2 }, attempts: 0 })
  const md = summary({ ...metadata, api: { read: result }, failures: ['unavailable'] })
  assert.match(md, /Incomplete run/)
  assert.match(md, /read \| 0/)
})

test('a failed measured batch has zero throughput and no latency percentiles', async () => {
  const jvm = { cpuMs: 12, gcMs: 0, heapBytes: 1000 }
  const result = await measure({ users: 1, rounds: 2 },
    async cmd => cmd === 'reset' ? jvm : { jvm, db: { statements: 0, sqlMs: 0 } },
    async (_, round) => {
      if (round) throw new Error('HTTP 503')
      return 100
    })
  assert.equal(result.latencyMs, null)
  assert.equal(result.opsPerSecond, 0)
  assert.equal(result.bytes, 0)
  assert.deepEqual(result.errors, { 'HTTP 503': 2 })
  const md = summary({ ...metadata, api: { readiness: result }, failures: ['HTTP 503'] })
  assert.doesNotMatch(md, /NaN|Infinity|undefined/)
})

test('the client validates envelopes, cookies, CSRF and CSV responses', async t => {
  const requests = []
  const responses = [
    new Response(null, { status: 204, headers: { 'Set-Cookie': 'XSRF-TOKEN=abc; Path=/' } }),
    Response.json({ success: true }, { headers: { 'Set-Cookie': 'refresh_token=xyz; Path=/api/auth/refresh' } }),
    Response.json({ success: false, error: { code: 'INVALID' } }),
    new Response(null, { status: 204 }),
    new Response('header\nrow', { headers: { 'content-type': 'text/csv' } }),
    Response.json({ success: true }),
  ]
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    requests.push(options)
    return responses.shift()
  })
  const user = client({ url: 'http://127.0.0.1' }, 'test')
  await user.init()
  await user.login()
  await assert.rejects(user.call('/api/me'), /INVALID/)
  await user.call('/api/auth/refresh', 'POST', undefined, 204)
  assert.equal(requests[1].headers['X-XSRF-TOKEN'], 'abc')
  assert.doesNotMatch(requests[2].headers.Cookie, /refresh_token/)
  assert.match(requests[3].headers.Cookie, /refresh_token=xyz/)
  assert.equal(await user.call('/api/report.csv'), 10)
  await assert.rejects(user.call('/api/report.csv'), /Unexpected response/)
})

test('readiness and binary downloads require the expected payload even on HTTP 200', async t => {
  const responses = [
    Response.json({ status: 'DOWN' }),
    Response.json({ status: 'UP' }),
    new Response('partial', { headers: { 'content-type': 'application/pdf' } }),
    new Response('complete', { headers: { 'content-type': 'application/pdf' } }),
  ]
  t.mock.method(globalThis, 'fetch', async () => responses.shift())
  const user = client({ url: 'http://127.0.0.1' }, 'test')
  await assert.rejects(user.call('/actuator/health/readiness'), /Unexpected response/)
  await user.call('/actuator/health/readiness')
  const download = () => user.call('/api/file/content', 'GET', undefined, 200,
    bytes => bytes.equals(Buffer.from('complete')))
  await assert.rejects(download(), /Unexpected response/)
  assert.equal(await download(), 8)
})

test('comparisons reject incompatible and incomplete reports and handle a zero baseline', () => {
  const base = { schema: 1, config: { users: 2 }, failures: [], api: { read: { latencyMs: { p95: 10 } } },
    browser: { metrics: { longTaskMs: { p50: 0 } } } }
  const next = structuredClone(base)
  next.api.read.latencyMs.p95 = 15
  assert.deepEqual(compare(base, next).map(row => row.percent), [50, null])
  assert.throws(() => compare(base, { ...next, config: { users: 3 } }), /settings/)
  assert.throws(() => compare(base, { ...next, failures: ['error'] }), /incomplete/)
  assert.throws(() => compare(base, { ...next, api: {} }), /Scenario sets/)
})
