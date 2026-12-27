import { isDeepStrictEqual } from 'node:util'

const targets = {
  'identity.login': 500, 'identity.me': 200, 'student.submit': 200,
  'student.search': 500, 'student.read': 200, 'student.correct': 200,
}

function measurements(report) {
  const values = {}
  if (report.server) values['Spring startup ms'] = report.server.startupMs
  if (report.traceMs) values['Trace validation ms'] = report.traceMs
  if (report.compileMs) values['Maven compile ms'] = report.compileMs
  for (const [name, job] of Object.entries(report.jobs ?? {})) values[name + ' ms'] = job.elapsedMs
  if (report.frontend) {
    values['Frontend build ms'] = report.frontend.buildMs
    for (const [type, sizes] of Object.entries(report.frontend.assets)) values[type + ' gzip bytes'] = sizes.gzipBytes
  }
  for (const [name, result] of Object.entries(report.api)) values[name + ' p95 ms'] = result.latencyMs.p95
  for (const [name, metric] of Object.entries(report.browser?.metrics ?? {})) values[name + ' p50'] = metric.p50
  return values
}

export function compare(before, after) {
  if (before.schema !== after.schema || !isDeepStrictEqual(before.config, after.config)) {
    throw new Error('Comparison requires identical benchmark settings and schema')
  }
  if (before.failures.length || after.failures.length) throw new Error('Cannot compare incomplete runs')
  const a = measurements(before)
  const b = measurements(after)
  if (!isDeepStrictEqual(Object.keys(a).sort(), Object.keys(b).sort())) throw new Error('Scenario sets differ')
  return Object.entries(b).map(([name, current]) => ({
    name, previous: a[name], current, percent: a[name] ? (current / a[name] - 1) * 100 : null,
  }))
}

const fmt = number => number == null ? '-' : number.toFixed(2)
export function summary(report) {
  const { config, server, frontend, api, browser, failures, host } = report
  const lines = [
    '# DM-HUST benchmark', '',
    `${report.started} at ${report.commit}${report.dirty ? ' with local changes' : ''}`,
    '', `${host.cpu}, ${host.cores} logical CPUs, ${host.platform} ${host.arch}, Node ${host.node}`,
    '', `Suite ${config.suite} completed in ${fmt(report.elapsedMs / 1000)} s. ${failures.length ? 'Incomplete run.' : 'All requested scenarios completed.'}`,
  ]
  if (failures.length) lines.push('', '## Errors', '', ...failures.map(s => '- ' + s))
  if (report.traceMs) lines.push('', `Strict trace validation took ${fmt(report.traceMs)} ms.`)
  if (report.compileMs) lines.push('', `Maven test compilation and classpath took ${fmt(report.compileMs)} ms.`)
  if (frontend) {
    lines.push('', `The frontend build took ${fmt(frontend.buildMs)} ms.`, '',
      '| Assets | Bytes | Gzip bytes | Brotli bytes |', '|---|---:|---:|---:|')
    for (const [name, s] of Object.entries(frontend.assets)) {
      lines.push(`| ${name} | ${s.bytes} | ${s.gzipBytes} | ${s.brotliBytes} |`)
    }
  }
  if (server) lines.push('', `Java ${server.java}, PostgreSQL ${server.postgres}. Spring startup with migrations took ${fmt(server.startupMs)} ms.`,
    '', `Seeded ${config.students} approved students and ${Math.min(config.students, 1000)} invoices. Database size was ${server.databaseBytes} bytes.`)
  if (Object.keys(api).length) {
    lines.push('', '## HTTP workloads', '',
      `${config.users} concurrent callers, one warmup each, then ${config.rounds} measured operations per caller. Latencies cover successful operations. Each paired workflow includes both requests.`, '',
      'The six reference values come from the identity and student planning targets. These loopback measurements use different workloads than the MockMvc tests.', '',
      '| Workload | Successes | p50 ms | p95 ms | p99 ms | Reference p95 ms | Ops/s | SQL calls/op | SQL ms/op | JVM CPU ms | GC ms |',
      '|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|')
    for (const [name, result] of Object.entries(api)) {
      const { latencyMs: t, jvm, db, attempts, opsPerSecond } = result
      const fields = [name, t?.count ?? 0, fmt(t?.p50), fmt(t?.p95), fmt(t?.p99), targets[name] ?? '-',
        fmt(opsPerSecond), attempts ? fmt(db.statements / attempts) : '-', attempts ? fmt(db.sqlMs / attempts) : '-',
        fmt(jvm?.cpuMs), fmt(jvm?.gcMs)]
      lines.push('| ' + fields.join(' | ') + ' |')
    }
  }
  if (report.jobs) {
    lines.push('', '## Batch jobs', '', '| Handler | Rows changed | Elapsed ms |', '|---|---:|---:|')
    for (const [name, job] of Object.entries(report.jobs)) {
      lines.push(`| ${name} | ${job.rows} | ${fmt(job.elapsedMs)} |`)
    }
  }
  if (browser) {
    lines.push('', '## Chromium ' + browser.version, '',
      'Each sample starts with a fresh browser context. Short runs show the maximum at p95.', '',
      '| Measurement | Samples | p50 ms | p95 ms |', '|---|---:|---:|---:|')
    for (const [name, t] of Object.entries(browser.metrics)) {
      lines.push(`| ${name} | ${t.count} | ${fmt(t.p50)} | ${fmt(t.p95)} |`)
    }
  }
  if (report.changes) {
    const previous = report.baseline
    lines.push('', '## Baseline comparison', '',
      `Compared with ${previous.started} at ${previous.commit}${previous.dirty ? ' with local changes' : ''}.`,
      '', '| Metric | Previous | Current | Change % |', '|---|---:|---:|---:|')
    for (const c of report.changes) {
      lines.push(`| ${c.name} | ${fmt(c.previous)} | ${fmt(c.current)} | ${fmt(c.percent)} |`)
    }
  }
  return lines.join('\n') + '\n'
}
