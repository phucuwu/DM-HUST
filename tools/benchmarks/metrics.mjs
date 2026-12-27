export function distribution(values) {
  if (!values.length || !values.every(v => Number.isFinite(v) && v >= 0)) {
    throw new Error('Expected at least one finite nonnegative measurement')
  }
  const sorted = values.toSorted((a, b) => a - b)
  const percentile = p => sorted[Math.ceil(p * sorted.length) - 1]
  return {
    count: sorted.length, min: sorted[0], p50: percentile(.5), p95: percentile(.95),
    p99: percentile(.99), max: sorted.at(-1), mean: sorted.reduce((a, b) => a + b) / sorted.length,
  }
}

// One closed loop per caller. Finish every outstanding operation before sampling server counters.
export async function measure({ users, rounds }, receive, operation) {
  const lanes = Array.from({ length: users }, (_, index) => index)
  const errors = {}
  const latencies = []
  let bytes = 0
  async function attempt(index, round, warmup) {
    const start = performance.now()
    try {
      const size = await operation(index, round)
      if (!warmup) {
        latencies.push(performance.now() - start)
        bytes += size
      }
    } catch (error) {
      const key = (warmup ? 'warmup ' : '') + error.message
      errors[key] = (errors[key] ?? 0) + 1
    }
  }
  await Promise.all(lanes.map(i => attempt(i, 0, true)))
  if (Object.keys(errors).length) return { errors, attempts: 0 }
  const before = await receive('reset')
  const start = performance.now()
  await Promise.all(lanes.map(async i => {
    for (let n = 1; n <= rounds; n++) await attempt(i, n, false)
  }))
  const elapsedMs = performance.now() - start
  const { jvm, db } = await receive('stats')
  const attempts = users * rounds
  return {
    attempts, errors, elapsedMs, bytes, opsPerSecond: latencies.length * 1000 / elapsedMs,
    latencyMs: latencies.length ? distribution(latencies) : null,
    jvm: { cpuMs: jvm.cpuMs - before.cpuMs, gcMs: jvm.gcMs - before.gcMs, heapBytes: jvm.heapBytes },
    db,
  }
}
