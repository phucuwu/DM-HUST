import { useQueryClient } from '@tanstack/react-query'
import { Download, FileText, Upload } from 'lucide-react'
import { useCallback, useState } from 'react'
import { isApiError } from '../../api/errors'
import type { EvidenceFile } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { applications, messageFor, pages, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Notice } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { PageTitle } from '../../shared/ui/PageTitle'
import { applicationKeys, downloadDocument, removeDocument, uploadDocument, useDocuments } from './api'
import { FileButton } from './FileButton'
import { fileProblem, saveAs, sizeText } from './files'
import { CommandDialog } from './forms/CommandDialog'
import { card, categories, commandError, filesOf, fileType, nextSlot } from './helpers'

const t = applications.documents
const row = applications.review

// The student's own files behind each priority category (AC-S2-F18-008-01, 008-02).
export function DocumentsPage() {
  const list = useDocuments()
  const queryClient = useQueryClient()
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)
  const [busy, setBusy] = useState(false)
  const [removing, setRemoving] = useState<EvidenceFile | null>(null)
  const close = useCallback(() => setRemoving(null), [])

  // A change may send an approved application back to review, so the applications reload too.
  const finish = (tone: 'success' | 'danger', message: string) => {
    setNotice({ tone, text: message })
    setRemoving(null)
    void queryClient.invalidateQueries({ queryKey: applicationKeys.documents })
    void queryClient.invalidateQueries({ queryKey: applicationKeys.mine })
  }

  const upload = async (slot: string, file: File) => {
    const problem = fileProblem(file)
    if (problem) return setNotice({ tone: 'danger', text: problem })
    setNotice(null)
    setBusy(true)
    try {
      await uploadDocument(slot, file)
      finish('success', t.saved)
    } catch (cause) {
      setNotice({ tone: 'danger', text: commandError(cause).notice ?? t.fileType })
    } finally {
      setBusy(false)
    }
  }

  const download = async (file: EvidenceFile) => {
    setNotice(null)
    try {
      saveAs(await downloadDocument(file.fileId), `${file.slot}-v${file.version}.${fileType(file).toLowerCase()}`)
    } catch (cause) {
      setNotice({ tone: 'danger', text: isApiError(cause) ? messageFor(cause.code) : pages.common.loadFailed })
    }
  }

  return (
    <section className="max-w-3xl">
      <PageTitle icon={FileText} kind="students">
        {t.title}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <div className="grid gap-1 text-sm text-muted">
          <p>{t.intro}</p>
          <p>{t.returnsToReview}</p>
        </div>
        {notice && <Notice tone={notice.tone}>{notice.text}</Notice>}
        {list.isPending ? (
          <LoadingState />
        ) : list.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void list.refetch()} />
        ) : (
          categories.map((c) => {
            const files = filesOf(c, list.data)
            const name = applications.category[c.name]
            return (
              <section key={c.name} aria-label={name} className={card}>
                <h2 className="font-medium">{name}</h2>
                {files.length === 0 ? (
                  <p className="mt-2 text-sm text-muted">{t.empty}</p>
                ) : (
                  <ul className="mt-2 divide-y divide-border-strong">
                    {files.map((f) => (
                      <li key={f.fileId} className="flex flex-wrap items-center gap-2 py-3">
                        <div className="min-w-0 flex-1 basis-48 text-sm">
                          {row.file(fileType(f), f.version)}
                          <span className="block text-xs text-muted">
                            {row.uploaded(formatDateTime(f.uploadedAt))} · {sizeText(f.sizeBytes)}
                          </span>
                        </div>
                        <div className="flex items-center gap-2">
                          <button type="button" onClick={() => void download(f)} aria-label={row.downloadFile(fileType(f), f.version)} className="grid size-10 place-items-center rounded-lg text-muted hover:bg-item-hover">
                            <Download className="size-4" aria-hidden />
                          </button>
                          <FileButton label={t.replaceFile(fileType(f), f.version)} disabled={busy} onFiles={([file]) => void upload(f.slot, file)}>
                            {t.replace}
                          </FileButton>
                          <button
                            type="button"
                            aria-label={t.removeFile(fileType(f), f.version)}
                            onClick={() => {
                              setNotice(null)
                              setRemoving(f)
                            }}
                            className="h-10 rounded-xl px-3 text-sm font-medium text-danger hover:bg-danger-bg"
                          >
                            {t.remove}
                          </button>
                        </div>
                      </li>
                    ))}
                  </ul>
                )}
                <div className="mt-3">
                  <FileButton label={t.addTo(name)} disabled={busy} onFiles={([file]) => void upload(nextSlot(c, list.data), file)}>
                    <Upload className="size-4" aria-hidden />
                    {t.add}
                  </FileButton>
                </div>
              </section>
            )
          })
        )}
      </div>
      {removing && (
        <CommandDialog
          title={t.removeTitle}
          detail={t.removeDetail}
          confirmLabel={t.remove}
          danger
          send={() => removeDocument(removing.slot)}
          onDone={() => finish('success', t.removed)}
          onRefused={(m) => finish('danger', m)}
          onClose={close}
        />
      )}
    </section>
  )
}
