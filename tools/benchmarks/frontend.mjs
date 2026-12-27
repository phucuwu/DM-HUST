import { existsSync, readFileSync, readdirSync } from 'node:fs'
import { resolve } from 'node:path'
import { gzipSync, brotliCompressSync } from 'node:zlib'
import { build, root } from './server.mjs'
import { distribution } from './metrics.mjs'

const frontend = resolve(root, 'frontend')

export function buildFrontend() {
  const buildMs = build(frontend, 'npm', ['run', 'build'], { ...process.env, VITE_USE_MOCKS: 'false' })
  const dir = resolve(frontend, 'dist')
  const assets = {}
  for (const file of readdirSync(dir, { recursive: true })) {
    const type = /\.(js|css|html|svg|png|jpg|webp|woff2)$/.exec(file)?.[1]
    if (!type || file === 'mockServiceWorker.js') continue
    const data = readFileSync(resolve(dir, file))
    const group = assets[type] ??= { bytes: 0, gzipBytes: 0, brotliBytes: 0 }
    group.bytes += data.length
    group.gzipBytes += gzipSync(data).length
    group.brotliBytes += brotliCompressSync(data).length
  }
  if (!assets.js || !assets.css || !assets.html) throw new Error('Missing production assets')
  return { buildMs, assets }
}

async function journey(browser, origin, password, user, record) {
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 } })
  page.setDefaultTimeout(15000)
  const failures = []
  page.on('pageerror', error => failures.push(error.name))
  page.on('response', response => {
    const { pathname } = new URL(response.url())
    if (response.status() < 400) return
    if (response.status() === 401 && ['/api/me', '/api/auth/refresh'].includes(pathname)) return
    failures.push(pathname + ' ' + response.status())
  })
  await page.addInitScript(() => {
    window.longTaskMs = 0
    new PerformanceObserver(list => {
      for (const task of list.getEntries()) window.longTaskMs += task.duration
    }).observe({ type: 'longtask', buffered: true })
    new PerformanceObserver(list => {
      window.lcp = list.getEntries().at(-1).startTime
    }).observe({ type: 'largest-contentful-paint', buffered: true })
    window.lastClick = 0
    document.addEventListener('click', () => { window.lastClick = performance.now() }, true)
  })
  // Detect content on the first animation frame where the expected view exists.
  async function ready(name, selector) {
    const duration = await page.waitForFunction(css => {
      if (document.querySelector(css)) return performance.now() - window.lastClick
    }, selector)
    record(name + 'Ms', await duration.jsonValue())
    await duration.dispose()
  }
  async function click(name, control, selector) {
    await page.locator(control).first().click()
    await ready(name, selector)
  }
  try {
    await page.goto(origin + '/dang-nhap')
    await ready('loginForm', 'input[name=email]')
    await page.locator('input[name=email]').fill(user + '@example.test')
    await page.locator('input[name=password]').fill(password)
    await page.waitForFunction(() => window.lcp && performance.getEntriesByName('first-contentful-paint').length)
    const paints = await page.evaluate(() => ({
      firstByteMs: performance.getEntriesByType('navigation')[0].responseStart,
      firstContentfulPaintMs: performance.getEntriesByName('first-contentful-paint')[0].startTime,
      loginLargestPaintMs: window.lcp,
    }))
    for (const [name, value] of Object.entries(paints)) record(name, value)
    const submit = 'form button[type=submit]'
    if (user === 'manager') {
      await click('staffHome', submit, 'main a[href="/duyet-ho-so"] p.tabular-nums')
      await click('directory', 'aside a[href="/sinh-vien"]', 'tbody a[href^="/sinh-vien/"]')
      await page.locator('main form select').first().selectOption('email')
      await page.locator('main form input').first().fill('student123@example.test')
      await click('studentSearch', 'main ' + submit, 'tbody tr:only-child a')
      await click('studentDetail', 'tbody a', 'main dl')
      await click('buildings', 'aside a[href="/toa-nha"]', 'tbody a[href^="/toa-nha/"]')
      await click('roomTypes', 'aside a[href="/loai-phong"]', 'tbody a[href^="/loai-phong/"]')
      await click('rooms', 'aside a[href="/phong"]', 'tbody a[href^="/phong/"]')
      await click('roomDetail', 'tbody a', 'main dl')
      await click('occupancy', 'aside a[href="/tinh-hinh-cho-o"]', 'main tbody tr td:nth-child(9)')
      await click('history', 'aside a[href="/lich-su-phong"]', 'main:has([role=tablist]) tbody tr')
    } else {
      await click('studentHome', submit, 'main section[aria-labelledby=profile-title]')
      await click('profile', 'aside a[href="/ho-so"]', 'main input[name=phone]')
    }
    record((user === 'manager' ? 'staff' : 'student') + 'LongTaskMs', await page.evaluate(() => window.longTaskMs))
    if (failures.length) throw new Error('Browser errors: ' + failures.join(', '))
  } finally {
    await page.close()
  }
}

export async function runBrowser(server, samples) {
  const { chromium } = await import('playwright-core')
  const { preview } = await import('../../frontend/node_modules/vite/dist/node/index.js')
  const web = await preview({
    root: frontend, configFile: false,
    preview: { host: '127.0.0.1', port: 0, open: false, proxy: { '/api': server.url } },
  })
  let browser
  try {
    const channel = process.env.BENCH_BROWSER || (existsSync(chromium.executablePath()) ? 'chromium' : 'chrome')
    browser = await chromium.launch({ channel })
    const origin = 'http://127.0.0.1:' + web.httpServer.address().port
    const values = {}
    for (let i = 0; i < samples; i++) {
      for (const user of ['manager', 'student1']) {
        await journey(browser, origin, server.password, user, (name, value) => (values[name] ??= []).push(value))
      }
      console.log(`Browser sample ${i + 1}/${samples}`)
    }
    return { version: browser.version(),
      metrics: Object.fromEntries(Object.entries(values).map(([name, v]) => [name, distribution(v)])) }
  } finally {
    await browser?.close()
    await web.close()
  }
}
