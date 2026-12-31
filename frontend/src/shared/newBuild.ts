import { boundedFetch } from '../api/boundedFetch'

// A deploy removes the files of the build before it, so a tab opened earlier can ask for a page
// group that no longer exists. Reloading the page then gets the new build.

const RELOADED_AT = 'dms.reloadedAt'
const RELOAD_GAP_MS = 5 * 60_000

const entryOf = (doc: Document) => doc.querySelector('script[type="module"][src]')?.getAttribute('src') ?? null

// The entry script the server's index.html names now; null when the server cannot be reached.
async function servedEntry(): Promise<string | null> {
  try {
    const response = await boundedFetch('/', { cache: 'no-cache' }, { timeoutMs: 10_000 })
    return response.ok ? entryOf(new DOMParser().parseFromString(await response.text(), 'text/html')) : null
  } catch {
    return null
  }
}

// At most one automatic reload in five minutes, so two builds served side by side cannot make a
// loop. Without storage there is no way to count, so no automatic reload.
function mayReloadUnasked(): boolean {
  try {
    if (Date.now() - Number(sessionStorage.getItem(RELOADED_AT)) < RELOAD_GAP_MS) return false
    sessionStorage.setItem(RELOADED_AT, String(Date.now()))
    return true
  } catch {
    return false
  }
}

// Whether the server runs another build than this tab.
export async function newBuildServed(): Promise<boolean> {
  const served = await servedEntry()
  return served !== null && served !== entryOf(document)
}

// Whether a page load is the way out of a failed download. Never while the server is unreachable:
// that would replace the app with the browser's own offline page.
export async function shouldReload(askedByUser: boolean): Promise<boolean> {
  const served = await servedEntry()
  if (!served) return false
  return askedByUser || (served !== entryOf(document) && mayReloadUnasked())
}

export const reloadPage = () => location.reload()

// The page stays usable until the server answers a reload, so a user can move on and start typing.
export function cancelReload() {
  window.stop()
  try {
    sessionStorage.removeItem(RELOADED_AT)
  } catch {
    // storage blocked: nothing was counted
  }
}
