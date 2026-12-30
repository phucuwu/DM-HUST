import { applications } from '../../shared/messages'

// What the backend accepts for a document (S2-F12 L-3, S2-F13 http-api.md "Appeal files (S8)").
const MAX_BYTES = 5 * 1024 * 1024
const TYPES = ['application/pdf', 'image/jpeg', 'image/png']
export const accept = TYPES.join(',')

// A type the browser does not know is left to the backend, which reads the content.
export function fileProblem(file: File): string | null {
  if (file.size === 0) return applications.documents.fileEmpty
  if (file.size > MAX_BYTES) return applications.documents.fileTooLarge
  return file.type && !TYPES.includes(file.type) ? applications.documents.fileType : null
}

export const sizeText = (bytes: number) => (bytes < 1024 * 1024 ? `${Math.max(1, Math.round(bytes / 1024))} KB` : `${(bytes / 1024 / 1024).toFixed(1)} MB`)

// Saved, not shown: a document is never opened in the page.
export function saveAs(content: Blob, name: string) {
  const url = URL.createObjectURL(content)
  const link = document.createElement('a')
  link.href = url
  link.download = name
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
