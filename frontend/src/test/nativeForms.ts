import { File as NodeFile } from 'node:buffer'
import { vi } from 'vitest'

// jsdom has its own FormData and File, which the fetch of Node cannot send. Tests that upload a
// file use the ones of Node; its FormData is reached through a parsed form.
export async function useNativeForms() {
  vi.stubGlobal('File', NodeFile)
  const form = await new Response('a=b', { headers: { 'Content-Type': 'application/x-www-form-urlencoded' } }).formData()
  vi.stubGlobal('FormData', form.constructor)
}
