import { Download } from 'lucide-react'
import { useState } from 'react'
import { isApiError } from '../../../api/errors'
import type { Appeal, AppealFile } from '../../../api/types'
import { applications, messageFor, pages, text } from '../../../shared/messages'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { LoadingState } from '../../../shared/ui/LoadingState'
import { button } from '../../housing/helpers'
import { downloadAppealFile, useAppealFiles } from '../api'
import { saveAs, sizeText } from '../files'
import { fileType } from '../helpers'

const t = applications.appeals

// The files sent with an appeal, read when staff ask for them (AC-S2-F18-007-03).
export function AppealFiles({ appeal }: { appeal: Appeal }) {
  const [open, setOpen] = useState(false)
  if (!open) {
    return (
      <button type="button" className={button} onClick={() => setOpen(true)}>
        {t.showFiles}
      </button>
    )
  }
  return <AppealFileList appeal={appeal} />
}

function AppealFileList({ appeal }: { appeal: Appeal }) {
  const files = useAppealFiles(appeal.id)
  const [failed, setFailed] = useState<string | null>(null)
  if (files.isPending) return <LoadingState />
  if (files.isError) return <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void files.refetch()} />
  if (files.data.length === 0) return <p className="text-sm text-muted">{t.noFiles}</p>

  const download = async (file: AppealFile, name: string) => {
    setFailed(null)
    try {
      saveAs(await downloadAppealFile(appeal.id, file.fileId), name)
    } catch (cause) {
      setFailed(isApiError(cause) ? messageFor(cause.code) : pages.common.loadFailed)
    }
  }

  return (
    <div role="group" aria-label={t.files}>
      <p className="text-xs text-muted">{t.files}</p>
      <ul className="mt-2 grid gap-2">
        {files.data.map((f, i) => (
          <li key={f.fileId} className="flex items-center gap-3 rounded-xl border border-border-strong py-1 pl-3 pr-1 text-sm">
            <span className="min-w-0 flex-1">
              {t.file(fileType(f), i + 1)} <span className="text-xs text-muted">· {sizeText(f.sizeBytes)}</span>
            </span>
            <button
              type="button"
              aria-label={t.downloadFile(fileType(f), i + 1)}
              onClick={() => void download(f, `${appeal.reference}-${i + 1}.${fileType(f).toLowerCase()}`)}
              className="grid size-10 shrink-0 place-items-center rounded-lg text-muted hover:bg-item-hover"
            >
              <Download className="size-4" aria-hidden />
            </button>
          </li>
        ))}
      </ul>
      {failed && (
        <p role="alert" className="mt-2 text-xs text-danger">
          {failed}
        </p>
      )}
    </div>
  )
}
