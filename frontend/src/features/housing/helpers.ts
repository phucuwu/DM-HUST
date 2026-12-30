import { ErrorCode, isApiError } from '../../api/errors'
import type { Building, FieldError } from '../../api/types'
import { fieldMessage, housing, messageFor } from '../../shared/messages'
import { formatMoney } from '../../shared/format'

// Which form field a housing error belongs to (housing-api.md error table).
const FIELD_OF: Record<string, string> = {
  BUILDING_CODE_TAKEN: 'code',
  ROOM_TYPE_NAME_TAKEN: 'name',
  ROOM_NUMBER_TAKEN: 'roomNumber',
  BUILDING_INACTIVE: 'buildingId',
  ROOM_TYPE_INACTIVE: 'roomTypeId',
  FLOOR_COUNT_BELOW_USED_FLOOR: 'floorCount',
}

// The protected months of GENERATED_OBLIGATIONS_EXIST (BILLED_MONTH details, "YYYY-MM"), sorted.
function billedMonths(details: FieldError[]): string[] {
  const months = details
    .filter((d) => d.code === 'BILLED_MONTH' && d.field === 'billingMonth' && /^\d{4}-(0[1-9]|1[0-2])$/.test(d.message))
    .map((d) => d.message)
  return [...new Set(months)].sort()
}

export interface ActionError {
  fields: Record<string, string>
  notice: string | null
  conflict: boolean
}

// Turns a failed mutation into field errors or a page notice, never the server text.
export function actionError(cause: unknown): ActionError {
  if (!isApiError(cause)) return { fields: {}, notice: messageFor(ErrorCode.UNKNOWN), conflict: false }
  if (cause.code === ErrorCode.VALIDATION_FAILED && cause.details.length) {
    const fields: Record<string, string> = {}
    for (const d of cause.details) fields[d.field] = fieldMessage(d.code)
    return { fields, notice: null, conflict: false }
  }
  if (cause.code === ErrorCode.GENERATED_OBLIGATIONS_EXIST) {
    const months = billedMonths(cause.details)
    return { fields: {}, notice: months.length ? housing.generatedObligations(months) : messageFor(cause.code), conflict: false }
  }
  const field = FIELD_OF[cause.code]
  if (field) return { fields: { [field]: messageFor(cause.code) }, notice: null, conflict: false }
  // A record that no longer exists is reloaded like a version conflict (S3-F20 DEF-12).
  const reload = cause.code === ErrorCode.VERSION_CONFLICT || cause.code === ErrorCode.NOT_FOUND
  return { fields: {}, notice: messageFor(cause.code), conflict: reload }
}

export function rent(value: number | undefined): string | null {
  if (value === undefined) return null
  return formatMoney(value)
}

export const cell = 'px-4 py-3'
export const rowClass = 'border-b border-border-strong last:border-0 hover:bg-item-hover'
export const button = 'h-10 max-md:h-11 rounded-xl border border-border-strong bg-surface px-4 text-sm font-medium hover:bg-item-hover'
export const primary = 'h-10 max-md:h-11 rounded-xl bg-primary bg-brand px-4 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110 disabled:opacity-60'

export const isWhole = (value: string) => /^[1-9]\d*$/.test(value.trim())

// "1".."floorCount": floors are never typed (AC-S1-F09-001-03, 004-01).
export function floorOptions(building?: Building): Record<string, string> {
  if (!building) return {}
  return Object.fromEntries(Array.from({ length: building.floorCount }, (_, i) => [String(i + 1), String(i + 1)]))
}

export const roomTone = { AVAILABLE: 'success', UNDER_MAINTENANCE: 'warning', INACTIVE: 'muted' } as const

