import { randomBytes, randomUUID } from 'node:crypto'
import { measure } from './metrics.mjs'

// One cookie jar per loopback client. Never follow redirects or include bodies in diagnostics.
export function client({ url, password }, name) {
  const jar = new Map()
  async function request(path, method = 'GET', body, status = 200, check = () => true) {
    const headers = {}
    if (method !== 'GET') headers['X-XSRF-TOKEN'] = jar.get('XSRF-TOKEN')?.value ?? ''
    const multipart = body instanceof FormData
    if (body && !multipart) headers['Content-Type'] = 'application/json'
    headers.Cookie = [...jar].filter(([, cookie]) => path.startsWith(cookie.path))
      .map(([key, cookie]) => key + '=' + cookie.value).join('; ')
    const response = await fetch(url + path, {
      method, headers, body: multipart ? body : JSON.stringify(body),
      redirect: 'error', signal: AbortSignal.timeout(45000),
    })
    for (const cookie of response.headers.getSetCookie()) {
      const [, key, value] = /^([^=]+)=([^;]*)/.exec(cookie)
      if (value) jar.set(key, { value, path: /;\s*Path=([^;]+)/i.exec(cookie)?.[1] ?? '/' })
      else jar.delete(key)
    }
    const bytes = Buffer.from(await response.arrayBuffer())
    const type = response.headers.get('content-type') ?? ''
    const json = bytes.length && type.includes('json') ? JSON.parse(bytes.toString()) : null
    if (response.status !== status) {
      throw new Error(`${method} ${path.split('?')[0]} HTTP ${response.status} ${json?.error?.code ?? 'invalid response'}`)
    }
    let valid
    if (status === 204) valid = !bytes.length
    else if (path.startsWith('/actuator/')) valid = json?.status === 'UP'
    else if (path.endsWith('/content')) valid = type.startsWith('application/pdf') && check(bytes)
    else if (path.split('?')[0].endsWith('.csv')) valid = type.startsWith('text/csv') && check(bytes.toString())
    else valid = json?.success === true && check(json.data)
    if (!valid) throw new Error('Unexpected response data ' + (json?.error?.code ?? ''))
    return { bytes: bytes.length, data: json?.data }
  }
  const call = async (...args) => (await request(...args)).bytes
  const login = () => call('/api/auth/login', 'POST', { email: name + '@example.test', password })
  return { call, request, login, init: () => call('/api/auth/csrf', 'GET', undefined, 204) }
}

const items = data => data.items?.length > 0
const entries = data => data.entries?.length > 0

export async function runApi(server, config, results) {
  const { accounts, intake, receive } = server
  const lanes = accounts.map(({ id, assignment }, i) => ({
    id, assignment, student: client(server, 'student' + (i + 1)), pending: client(server, 'pending' + (i + 1)),
    manager: client(server, 'manager' + (i + 1)), admin: client(server, 'admin' + (i + 1)),
    staff: client(server, 'staff' + (i + 1)), finance: client(server, 'finance' + (i + 1)),
  }))
  async function bench(name, operation) {
    const result = await measure(config, receive, (i, n) => operation(lanes[i], n, i))
    results[name] = result
    console.log(name, Object.keys(result.errors).length ? result.errors :
      `p95 ${result.latencyMs.p95.toFixed(1)} ms, ${result.opsPerSecond.toFixed(1)} ops/s`)
  }
  function get(name, role, path, check) {
    return bench(name, lane => lane[role].call(typeof path === 'function' ? path(lane) : path,
      'GET', undefined, 200, check))
  }
  for (const role of ['manager', 'staff', 'admin', 'finance', 'pending', 'student']) {
    await Promise.all(lanes.map(async lane => {
      await lane[role].init()
      if (role !== 'student') await lane[role].login()
    }))
  }
  await get('platform.readiness', 'student', '/actuator/health/readiness')
  await bench('identity.login', lane => lane.student.login())
  await get('identity.me', 'student', '/api/me')
  await bench('identity.refresh', lane => lane.student.call('/api/auth/refresh', 'POST', undefined, 204))
  await get('identity.staff', 'admin', '/api/staff-accounts', items)
  await bench('student.submit', ({ pending }, n, i) => pending.call('/api/me/student-profile', 'PUT',
    { studentId: 'Pending' + i, fullName: 'Pending Student ' + n }))
  await get('student.queue', 'staff', '/api/student-profiles?status=PENDING', items)
  const search = '/api/students?name=nguyen+van+perf+1&faculty=Faculty+3'
  await get('student.search', 'manager', search, items)
  await get('student.lastPage', 'manager', '/api/students?page=' + (Math.ceil(config.students / 20) - 1), items)
  await get('student.read', 'manager', lane => '/api/students/' + lane.id)
  await get('student.home', 'student', '/api/me/home')
  await get('student.profile', 'student', '/api/me/student-profile')
  await bench('student.correct', ({ admin, id }, n) => admin.call('/api/students/' + id, 'PATCH',
    { version: n, faculty: 'Corrected ' + n }))
  // Incompressible, synthetic 256 KiB payload with the same signature used by ProfileEvidenceIT.
  const file = randomBytes(256 * 1024)
  file.write('%PDF-1.4')
  const payload = new Blob([file], { type: 'application/pdf' })
  const files = '/api/me/profile/evidence-files'
  await bench('student.upload', async lane => {
    const form = new FormData()
    form.set('slot', 'benchmark')
    form.set('file', payload, 'sample.pdf')
    const { bytes, data } = await lane.student.request(files, 'POST', form, 201)
    if (data.sizeBytes !== file.length) throw new Error('Incomplete upload')
    lane.file = data.fileId
    return bytes
  })
  await get('student.download', 'student', lane => files + '/' + lane.file + '/content', data => data.equals(file))
  await get('housing.buildings', 'manager', '/api/buildings', items)
  await get('housing.types', 'manager', '/api/room-types', items)
  await get('housing.rooms', 'manager', '/api/rooms?size=100', items)
  await bench('housing.create', ({ manager }, n, i) => manager.call('/api/buildings', 'POST',
    { code: `PERF${i}X${n}`, address: 'Campus', floorCount: 10 }, 201))
  await get('occupancy.dashboard', 'manager', '/api/occupancy', d => d.rooms.length >= Math.min(1000, config.students))
  await get('occupancy.rent', 'manager', '/api/occupancy/rent-history', entries)
  await get('occupancy.capacity', 'manager', '/api/occupancy/capacity-history', entries)

  await get('application.intakes', 'student', '/api/me/intakes', items)
  await bench('application.submitWithdraw', async ({ student }) => {
    const { bytes, data: application } = await student.request('/api/me/applications', 'POST', {
      intakeId: intake.id, stayStart: intake.stay_start, stayEnd: intake.stay_end,
      preferences: 'Near library', claimsDisability: false, claimsHardship: true, declarationAccepted: true,
    }, 201)
    return bytes + await student.call(`/api/me/applications/${application.id}/withdraw`, 'POST',
      { revision: application.revision, reason: 'Plans changed' })
  })
  await get('application.own', 'student', '/api/me/applications', items)
  await get('application.review', 'staff', '/api/applications', items)
  await get('accommodation.list', 'student', '/api/me/room-assignments', items)
  await get('accommodation.detail', 'student', lane => '/api/me/room-assignments/' + lane.assignment)
  await bench('accommodation.cancelWithdraw', async ({ student, assignment }) => {
    const { bytes, data: request } = await student.request(`/api/me/room-assignments/${assignment}/cancellation-requests`,
      'POST', { reason: 'Plans changed' }, 201)
    return bytes + await student.call(`/api/me/cancellation-requests/${request.id}/withdraw`, 'POST')
  })
  await get('notification.inbox', 'student', '/api/me/notices', items)
  await bench('notification.preference', ({ student }, n) => student.call('/api/me/notification-preference',
    'PUT', { businessEmails: n % 2 === 1 }))
  await get('finance.meters', 'finance', '/api/finance/meters', items)
  await bench('finance.createMeter', ({ finance }, n, i) => finance.call('/api/finance/meters', 'POST',
    { requestId: randomUUID(), utility: 'WATER', unit: 'm3', identifier: `BENCH-${i}-${n}` }, 201))
  await get('finance.invoices', 'finance', '/api/finance/invoices', items)
  const invoices = Math.min(config.students, 1000)
  await bench('notification.debt', async lane => {
    const { bytes, data } = await lane.finance.request('/api/finance/debt-report')
    if (data.totalElements !== invoices || data.flags.length) throw new Error('Incomplete debt report')
    lane.exportQuery = new URLSearchParams({ reference: data.reference, fingerprint: data.resultFingerprint })
    return bytes
  })
  await bench('notification.export', lane => lane.finance.call('/api/finance/debt-report.csv?' + lane.exportQuery,
    'GET', undefined, 200, csv => csv.trimEnd().split('\n').length === invoices + 1))
  await get('notification.audit', 'finance', '/api/audit-history?domain=FINANCE', items)
  const mix = [['student', '/api/me'], ['manager', search], ['student', '/api/me/notices'],
    ['manager', '/api/rooms'], ['finance', '/api/finance/meters']]
  await bench('mixed.reads', (lane, n, i) => {
    const [role, path] = mix[(i + n) % mix.length]
    return lane[role].call(path)
  })
  await bench('identity.logoutLogin', lane => lane.student.call('/api/auth/logout', 'POST', undefined, 204)
    .then(async bytes => bytes + await lane.student.login()))
}
