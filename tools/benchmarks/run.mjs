import { execFileSync } from 'node:child_process'
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { arch, availableParallelism, cpus, platform, totalmem } from 'node:os'
import { resolve } from 'node:path'
import { parseArgs } from 'node:util'
import { runApi } from './api.mjs'
import { buildFrontend, runBrowser } from './frontend.mjs'
import { build, compileBackend, launch, output, root } from './server.mjs'
import { compare, summary } from './report.mjs'

const { values } = parseArgs({ options: {
  quick: { type: 'boolean' }, suite: { type: 'string', default: 'all' },
  users: { type: 'string' }, rounds: { type: 'string' }, students: { type: 'string' },
  samples: { type: 'string' }, baseline: { type: 'string' }, help: { type: 'boolean' },
} })
if (values.help) {
  console.log('node tools/benchmarks/run.mjs [--quick] [--suite all|api|browser|build] ' +
    '[--users 20] [--rounds 5] [--students 20000] [--samples 5] [--baseline file.json]')
  process.exit(0)
}
function count(key, normal, quick, min, max) {
  const n = Number(values[key] ?? (values.quick ? quick : normal))
  if (!Number.isInteger(n) || n < min || n > max) throw new Error(`--${key} must be ${min}..${max}`)
  return n
}
const suite = values.suite
if (!['all', 'api', 'browser', 'build'].includes(suite)) throw new Error('Unknown suite')
const config = {
  // One warmup and up to 19 measured versions fit the evidence storage limit.
  suite, users: count('users', 20, 2, 1, 100), rounds: count('rounds', 5, 2, 1, 19),
  students: count('students', 20000, 200, 200, 100000), samples: count('samples', 5, 1, 1, 100),
}
const baseline = values.baseline && JSON.parse(readFileSync(values.baseline, 'utf8'))
const git = (...args) => execFileSync('git', args, { cwd: root, encoding: 'utf8' }).trim()
const report = {
  schema: 1, config, started: new Date().toISOString(), commit: git('rev-parse', 'HEAD'),
  dirty: !!git('status', '--porcelain'), host: {
    platform: platform(), arch: arch(), cpu: cpus()[0]?.model.trim(), cores: availableParallelism(),
    memoryBytes: totalmem(), node: process.version,
  },
  api: {}, failures: [],
}
mkdirSync(output, { recursive: true })
const file = resolve(output, report.started.replaceAll(':', '-'))
const start = performance.now()
console.log(config)
try {
  if (suite === 'all' || suite === 'build') {
    report.traceMs = build(root, 'python3', [
      'tools/traceability/traceability/trace.py', 'validate', '--source-prefix', 'backend/docs/', '--strict',
    ])
  }
  if (suite !== 'api') report.frontend = buildFrontend()
  report.compileMs = compileBackend()
  if (suite !== 'build') {
    const server = await launch(config)
    report.server = server.metrics
    try {
      if (suite !== 'browser') {
        await runApi(server, config, report.api)
        for (const [name, result] of Object.entries(report.api)) {
          if (Object.keys(result.errors).length) report.failures.push(name + ' ' + JSON.stringify(result.errors))
        }
      }
      if (suite !== 'api') report.browser = await runBrowser(server, config.samples)
      if (suite !== 'browser') report.jobs = await server.receive('jobs')
    } finally {
      await server.close()
    }
  }
  if (baseline) {
    report.changes = compare(baseline, report)
    report.baseline = { started: baseline.started, commit: baseline.commit, dirty: baseline.dirty }
  }
} catch (error) {
  report.failures.push(error.message)
  console.error(error)
} finally {
  report.elapsedMs = performance.now() - start
  writeFileSync(file + '.json', JSON.stringify(report, null, 2) + '\n')
  writeFileSync(file + '.md', summary(report))
  console.log('Results', file + '.md', file + '.json')
}
if (report.failures.length) process.exitCode = 1
