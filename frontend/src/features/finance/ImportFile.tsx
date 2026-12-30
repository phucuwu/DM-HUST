import { useState } from 'react'
import { useNavigate } from 'react-router'
import { ErrorCode, isApiError } from '../../api/errors'
import type { MeterImport } from '../../api/types'
import { finance as t } from '../../shared/messages'
import { Notice } from '../../shared/ui/form'
import { saveAs } from '../applications/files'
import { paths } from '../auth/permissions'
import { button, primary } from '../housing/helpers'
import { financeFile, post } from './api'
import { evidenceProblem, useEvidence } from './evidence'
import { FileField } from './FileField'
import { useRequestId } from './useRequestId'
import { useSubmit } from './useSubmit'

export function ImportFile() {
  const navigate = useNavigate()
  const upload = useEvidence()
  const run = useRequestId()
  const source = useSubmit()
  const [file, setFile] = useState<File | null>(null)
  const [problem, setProblem] = useState<string | null>(null)

  const choose = (chosen: File) => {
    setFile(chosen)
    setProblem(evidenceProblem(chosen, 'csv'))
    source.reset()
  }

  const send = () => {
    const found = evidenceProblem(file, 'csv')
    setProblem(found)
    if (found) return
    void source.submit(async () => {
      const evidence = await upload('READING_SOURCE', file!)
      const body = { sourceReference: evidence.id }
      const report = await run(body, ({ requestId }) => post<MeterImport>('/meter-imports', { requestId, ...body }))
      void navigate(paths.meterImport(report.id))
    })
  }

  return (
    <div className="grid min-w-0 gap-4">
      {source.message && <Notice tone="danger">{source.message}</Notice>}
      <p className="break-words text-sm text-muted">{t.reading.csvHint}</p>
      <FileField label={t.reading.csv} file={file} onFile={choose} accept=".csv" error={problem} />
      <button type="button" className={`justify-self-start ${primary}`} disabled={source.busy} onClick={send}>
        {source.retry ? t.retry : t.reading.send}
      </button>
      <SupportingFiles />
    </div>
  )
}

interface Uploaded {
  id: string
  name: string
}

// Files a CSV row names in its evidenceReference column; only those of this visit are listed.
function SupportingFiles() {
  const upload = useEvidence()
  const sending = useSubmit()
  const [file, setFile] = useState<File | null>(null)
  const [problem, setProblem] = useState<string | null>(null)
  const [uploaded, setUploaded] = useState<Uploaded[]>([])
  const [download, setDownload] = useState<string | null>(null)

  const send = () => {
    const found = evidenceProblem(file)
    setProblem(found)
    if (found) return
    void sending.submit(async () => {
      const { id } = await upload('READING_SOURCE', file!)
      setUploaded((list) => (list.some((u) => u.id === id) ? list : [...list, { id, name: file!.name }]))
    })
  }

  const save = async ({ id, name }: Uploaded) => {
    setDownload(null)
    try {
      saveAs(await financeFile(`/evidence/${id}/content`), name)
    } catch (cause) {
      setDownload(isApiError(cause) && cause.code === ErrorCode.NOT_FOUND ? t.reading.fileGone : t.reading.downloadFailed)
    }
  }

  return (
    <div className="grid min-w-0 gap-3 border-t border-border-strong pt-4">
      {sending.message && <Notice tone="danger">{sending.message}</Notice>}
      {download && <Notice tone="danger">{download}</Notice>}
      <FileField
        label={t.evidence}
        file={file}
        error={problem}
        onFile={(chosen) => {
          setFile(chosen)
          setProblem(evidenceProblem(chosen))
          sending.reset()
        }}
      />
      <button type="button" className={`justify-self-start ${button}`} disabled={sending.busy} onClick={send}>
        {sending.retry ? t.retry : t.reading.uploadSupport}
      </button>
      <ul className="grid gap-2">
        {uploaded.map((u) => (
          <li key={u.id} className="flex flex-wrap items-center gap-2 text-sm">
            <span className="min-w-0 break-all">
              {u.name}: <code>{u.id}</code>
            </span>
            <button type="button" className={button} aria-label={`${t.reading.copy} ${u.name}`} onClick={() => void navigator.clipboard.writeText(u.id)}>
              {t.reading.copy}
            </button>
            <button type="button" className={button} aria-label={`${t.reading.download} ${u.name}`} onClick={() => void save(u)}>
              {t.reading.download}
            </button>
          </li>
        ))}
      </ul>
    </div>
  )
}
