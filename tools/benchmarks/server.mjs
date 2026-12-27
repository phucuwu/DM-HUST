import { spawn, spawnSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { readFileSync, writeFileSync } from 'node:fs'
import { delimiter, resolve } from 'node:path'
import { createInterface } from 'node:readline'

export const root = resolve(import.meta.dirname, '../..')
export const output = resolve(root, 'target/benchmarks')
const backend = resolve(root, 'backend')
const windows = process.platform === 'win32'

export function build(cwd, command, args, env = process.env) {
  const start = performance.now()
  const batch = windows && (command.endsWith('.cmd') || command === 'npm')
  const run = spawnSync(batch ? 'cmd.exe' : command, batch ? ['/d', '/c', command, ...args] : args,
    { cwd, env, stdio: 'inherit', windowsHide: true })
  if (run.error) throw run.error
  if (run.status !== 0) throw new Error(`${command} failed (${run.status})`)
  return performance.now() - start
}

export function compileBackend() {
  return build(backend, windows ? '.\\mvnw.cmd' : './mvnw', [
    '-q', 'test-compile', 'dependency:build-classpath', '-Dmdep.outputFile=target/benchmark-classpath.txt',
  ])
}

export async function launch({ users, students }) {
  // The dependency list can exceed Windows' command line limit.
  const deps = readFileSync(resolve(backend, 'target/benchmark-classpath.txt'), 'utf8').trim()
  const cp = ['target/test-classes', 'target/classes', deps].join(delimiter).replaceAll('\\', '/')
  writeFileSync(resolve(backend, 'target/benchmark.args'), `-classpath "${cp}"\n`)
  const password = randomBytes(18).toString('hex')
  const env = Object.fromEntries(Object.entries(process.env).filter(
    ([key]) => !/^(DMS_|SPRING_|DB_|DATABASE_URL|MANAGEMENT_|SERVER_|JAVA_TOOL_OPTIONS|JDK_JAVA_OPTIONS|_JAVA_OPTIONS)/i.test(key),
  ))
  const child = spawn('java', [
    '@target/benchmark.args', '../tools/benchmarks/BenchmarkServer.java', String(users), String(students),
  ], { cwd: backend, env: { ...env, BENCH_PASSWORD: password }, stdio: ['pipe', 'pipe', 'inherit'], windowsHide: true })
  const exit = new Promise(resolve => child.once('close', resolve))
  const lines = createInterface({ input: child.stdout })[Symbol.asyncIterator]()
  child.on('error', error => console.error(error.message))
  child.stdin.on('error', () => {}) // EOF on stdout reports a failed JVM.
  async function receive(command) {
    if (command) child.stdin.write(command + '\n')
    while (true) {
      const { value, done } = await lines.next()
      if (done) throw new Error('Benchmark server exited before replying')
      if (value.startsWith('BENCH ')) return JSON.parse(value.slice(6))
      console.log(value)
    }
  }
  async function close() {
    child.stdin.end()
    const timer = setTimeout(() => child.kill(), 45000)
    const code = await exit
    clearTimeout(timer)
    if (code !== 0) throw new Error(`Benchmark server exited with ${code}`)
  }
  try {
    const { port, accounts, intake, ...metrics } = await receive()
    if (accounts.length !== users || !/^\d+$/.test(port)) throw new Error('Invalid benchmark fixture')
    return { url: `http://127.0.0.1:${port}`, accounts, intake, password, receive, close,
      metrics }
  } catch (error) {
    child.stdin.end()
    throw error
  }
}
