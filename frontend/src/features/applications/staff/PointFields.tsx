import { Download } from 'lucide-react'
import { useState } from 'react'
import { isApiError } from '../../../api/errors'
import type { EvidenceFile, StaffApplication } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { applications, localize, messageFor, pages, text } from '../../../shared/messages'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { LoadingState } from '../../../shared/ui/LoadingState'
import { downloadEvidence } from '../api'
import { categories, filesOf, fileType } from '../helpers'
import type { DecisionFields } from './useDecision'

const t = applications.review

// Saved, not shown: the backend sends the file as an attachment.
async function save(application: StaffApplication, file: EvidenceFile) {
  const url = URL.createObjectURL(await downloadEvidence(application.id, file.fileId))
  const link = document.createElement('a')
  link.href = url
  link.download = `${application.reference}-${file.slot}-v${file.version}.${fileType(file).toLowerCase()}`
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

function Problem({ children }: { children: string }) {
  return <p className="mt-1.5 text-xs text-danger">{localize(children)}</p>
}

// For each claimed category its files, then 0 or 1; 1 needs a ticked file (AC-S2-F18-006-02, 006-04, 006-05).
export function PointFields({ application, files, chosen, ticked, checked, onPoint, onTick }: DecisionFields) {
  const [failed, setFailed] = useState<{ fileId: string; message: string } | null>(null)
  const claimed = categories.filter((c) => application[c.claim])
  if (claimed.length === 0) return <p className="text-sm text-muted">{t.noClaims}</p>
  if (files.isPending) return <LoadingState />
  if (files.isError) return <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void files.refetch()} />

  const download = (file: EvidenceFile) => {
    setFailed(null)
    save(application, file).catch((cause: unknown) =>
      setFailed({ fileId: file.fileId, message: isApiError(cause) ? messageFor(cause.code) : pages.common.loadFailed }),
    )
  }

  return (
    <>
      {claimed.map((c) => {
        const own = filesOf(c, files.data)
        const label = applications.category[c.name]
        const point = chosen[c.point]
        return (
          <fieldset key={c.name} className="min-w-0">
            <legend className="text-sm font-medium">{t.pointFor(label)}</legend>
            {own.length === 0 ? (
              <p className="mt-2 text-sm text-muted">{t.noFiles}</p>
            ) : (
              <>
                <p className="mt-1 text-xs text-muted">{t.chooseFileHint}</p>
                <ul className="mt-2 grid gap-2">
                  {own.map((f) => (
                    <li key={f.fileId} className="rounded-xl border border-border-strong px-3 py-2">
                      <div className="flex items-center gap-3">
                        <label className="flex min-w-0 flex-1 items-center gap-3 text-sm">
                          <input type="checkbox" checked={ticked.includes(f.fileId)} onChange={() => onTick(c, f.fileId)} className="size-4 shrink-0 accent-primary" />
                          <span className="min-w-0">
                            {t.file(fileType(f), f.version)}
                            <span className="block text-xs text-muted">{t.uploaded(formatDateTime(f.uploadedAt))}</span>
                          </span>
                        </label>
                        <button type="button" onClick={() => download(f)} aria-label={t.downloadFile(fileType(f), f.version)} className="grid size-10 shrink-0 place-items-center rounded-lg text-muted hover:bg-item-hover">
                          <Download className="size-4" aria-hidden />
                        </button>
                      </div>
                      {failed?.fileId === f.fileId && <Problem>{failed.message}</Problem>}
                    </li>
                  ))}
                </ul>
              </>
            )}
            <div className="mt-3 flex flex-wrap gap-4">
              {[1, 0].map((value) => (
                <label key={value} className="flex items-center gap-2 text-sm">
                  <input
                    type="radio"
                    name={c.point}
                    checked={point === value}
                    disabled={value === 1 && own.length === 0}
                    onChange={() => onPoint(c, value)}
                    className="size-4 accent-primary"
                  />
                  {value === 1 ? t.onePoint : t.zeroPoint}
                </label>
              ))}
            </div>
            {checked && point === undefined && <Problem>{t.choosePoint}</Problem>}
            {checked && point === 1 && !own.some((f) => ticked.includes(f.fileId)) && <Problem>{t.chooseFile}</Problem>}
          </fieldset>
        )
      })}
    </>
  )
}
