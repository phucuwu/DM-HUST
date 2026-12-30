import { useRef } from 'react'
import type { EvidenceMeta } from '../../api/types'
import { finance as t } from '../../shared/messages'
import { finance } from './api'
import { useRequestId } from './useRequestId'

export type EvidenceKind = EvidenceMeta['kind']

export const MAX_EVIDENCE_BYTES = 5 * 1024 * 1024
const TYPES = { csv: 'text/csv', txt: 'text/plain', json: 'application/json' } as const
export const acceptEvidence = '.csv,.txt,.json'

// The browser's own type of a file varies by system, so it is set from the extension.
function typeOf(name: string): string | null {
  const extension = name.split('.').pop()!.toLowerCase()
  return TYPES[extension as keyof typeof TYPES] ?? null
}

export function evidenceProblem(file: File | null, only?: 'csv'): string | null {
  if (!file) return t.file.required
  if (file.size === 0) return t.file.empty
  if (file.size > MAX_EVIDENCE_BYTES) return t.file.tooLarge
  if (only === 'csv') return typeOf(file.name) === 'text/csv' ? null : t.file.notCsv
  return typeOf(file.name) ? null : t.file.type
}

export const asEvidence = (file: File) => file.slice(0, file.size, typeOf(file.name) ?? 'text/plain')

export const uploadEvidence = (kind: EvidenceKind, requestId: string, content: Blob) =>
  finance<EvidenceMeta>('/evidence', { method: 'POST', query: { kind, requestId }, body: content, timeoutMs: 30_000 })

// Uploads once per source (a chosen file or a built text). A command that is retried after a lost
// answer must name the same evidence, or it would not be the same body.
export function useEvidence() {
  const done = useRef(new Map<unknown, Map<EvidenceKind, EvidenceMeta>>())
  const run = useRequestId()
  return async function upload(kind: EvidenceKind, source: File | string): Promise<EvidenceMeta> {
    const known = done.current.get(source)?.get(kind)
    if (known) return known
    const content = typeof source === 'string' ? new Blob([source], { type: 'application/json' }) : asEvidence(source)
    const key = typeof source === 'string' ? source : [source.name, source.size, source.lastModified]
    const meta = await run([kind, key], ({ requestId }) => uploadEvidence(kind, requestId, content))
    done.current.set(source, (done.current.get(source) ?? new Map()).set(kind, meta))
    return meta
  }
}
