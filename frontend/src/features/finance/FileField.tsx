import { useId, useRef } from 'react'
import { finance as t, localize } from '../../shared/messages'
import { button } from '../housing/helpers'
import { acceptEvidence } from './evidence'

interface Props {
  label: string
  file: File | null
  onFile: (file: File) => void
  accept?: string
  error?: string | null
}

export function FileField({ label, file, onFile, accept = acceptEvidence, error }: Props) {
  const input = useRef<HTMLInputElement>(null)
  const id = useId()
  return (
    <div className="min-w-0">
      <label htmlFor={id} className="text-sm font-medium">
        {label}
      </label>
      <div className="mt-1.5 flex flex-wrap items-center gap-3">
        <button type="button" aria-label={`${t.file.choose}: ${label}`} onClick={() => input.current?.click()} className={button}>
          {t.file.choose}
        </button>
        <span className="min-w-0 break-all text-sm text-muted">{file?.name ?? t.file.none}</span>
      </div>
      <input
        id={id}
        ref={input}
        type="file"
        accept={accept}
        tabIndex={-1}
        className="hidden"
        onChange={(e) => {
          const chosen = e.target.files?.[0]
          e.target.value = ''
          if (chosen) onFile(chosen)
        }}
      />
      {error && <p className="mt-1.5 text-xs text-danger">{localize(error)}</p>}
    </div>
  )
}
