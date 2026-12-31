import { payments } from '../../../shared/messages'
import { todayVietnam } from '../helpers'

// The bank extract limit of the receipt routes, and the image limit of the QR route.
const MAX_PDF = 5_000_000
const MAX_IMAGE = 5_242_880

export const AMOUNT = /^[1-9]\d{0,27}$/
export const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

const extension = (file: File) => file.name.split('.').pop()!.toLowerCase()
const TYPES: Record<string, string> = { pdf: 'application/pdf', png: 'image/png', jpg: 'image/jpeg', jpeg: 'image/jpeg' }

// The browser may give no type; then it is taken from the name.
export const typeOf = (file: File) => file.type || TYPES[extension(file)] || ''
export const typed = (file: File) => (file.type ? file : file.slice(0, file.size, typeOf(file)))
export const fileKey = (file: File) => [file.name, file.size, file.lastModified]

function fileProblem(file: File | null, limit: number, types: string[], wrong: string) {
  const t = payments.problem
  if (!file) return t.fileRequired
  if (file.size === 0) return t.fileEmpty
  if (file.size > limit) return t.fileTooLarge
  return types.includes(typeOf(file)) ? null : wrong
}

export const pdfProblem = (file: File | null) => fileProblem(file, MAX_PDF, ['application/pdf'], payments.problem.notPdf)
export const imageProblem = (file: File | null) => fileProblem(file, MAX_IMAGE, ['image/png', 'image/jpeg'], payments.problem.notImage)

// A date and a time of day in Vietnam, as an instant.
export const vietnamInstant = (date: string, time: string) => new Date(`${date}T${time}+07:00`).toISOString()

// The received date and optional time, as the receipt routes take them.
export function receivedProblems(date: string, time: string) {
  const t = payments.problem
  const found: Record<string, string> = {}
  if (date && date > todayVietnam()) found.receivedDate = t.futureDate
  else if (time && !date) found.receivedDate = t.needDate
  else if (time && Date.parse(vietnamInstant(date, time)) > Date.now()) found.receivedAt = t.futureTime
  return found
}
