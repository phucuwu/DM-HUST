import { Paperclip, X } from 'lucide-react'
import { useState } from 'react'
import type { OwnApplication } from '../../../api/types'
import { applications } from '../../../shared/messages'
import { fileAppeal } from '../api'
import { FileButton } from '../FileButton'
import { fileProblem, sizeText } from '../files'
import { CommandDialog } from './CommandDialog'

const MAX_FILES = 5
const t = applications.appealForm

interface Props {
  application: OwnApplication
  onDone: () => void
  onRefused: (message: string) => void
  onClose: () => void
}

// A reason and up to 5 optional files, sent together (AC-S2-F18-004-01, 004-03).
export function AppealDialog({ application, ...events }: Props) {
  const [files, setFiles] = useState<File[]>([])
  const [problem, setProblem] = useState<string | null>(null)

  const add = (chosen: File[]) => {
    const bad = chosen.map(fileProblem).find(Boolean)
    const next = [...files, ...chosen]
    if (bad) return setProblem(bad)
    if (next.length > MAX_FILES) return setProblem(t.tooManyFiles)
    setProblem(null)
    setFiles(next)
  }

  return (
    <CommandDialog
      title={t.title}
      detail={t.detail}
      text={{ label: t.reason, max: 2000, required: true }}
      confirmLabel={t.confirm}
      send={(reason) => fileAppeal(application.id, reason!, files)}
      {...events}
    >
      <div role="group" aria-label={t.files} className="min-w-0">
        <p className="text-sm font-medium">{t.files}</p>
        <p className="mt-1 text-xs text-muted">{t.filesHint}</p>
        {files.length > 0 && (
          <ul className="mt-2 grid gap-2">
            {files.map((f, i) => (
              <li key={i} className="flex min-w-0 items-center gap-2 rounded-xl border border-border-strong py-1 pl-3 pr-1 text-sm">
                <span className="min-w-0 flex-1 truncate">{f.name}</span>
                <span className="shrink-0 text-xs text-muted">{sizeText(f.size)}</span>
                <button
                  type="button"
                  aria-label={t.removeFile(f.name)}
                  onClick={() => {
                    setProblem(null)
                    setFiles(files.filter((_, n) => n !== i))
                  }}
                  className="grid size-9 shrink-0 place-items-center rounded-lg text-muted hover:bg-item-hover"
                >
                  <X className="size-4" aria-hidden />
                </button>
              </li>
            ))}
          </ul>
        )}
        {problem && (
          <p role="alert" className="mt-2 text-xs text-danger">
            {problem}
          </p>
        )}
        <div className="mt-2">
          <FileButton label={t.addFile} multiple disabled={files.length >= MAX_FILES} onFiles={add}>
            <Paperclip className="size-4" aria-hidden />
            {t.addFile}
          </FileButton>
        </div>
      </div>
    </CommandDialog>
  )
}
