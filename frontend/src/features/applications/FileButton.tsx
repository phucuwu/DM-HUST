import { useRef, type ReactNode } from 'react'
import { button } from '../housing/helpers'
import { accept } from './files'

interface Props {
  children: ReactNode
  label: string
  multiple?: boolean
  disabled?: boolean
  onFiles: (files: File[]) => void
}

// A button that opens the file chooser; the same file may be chosen again after a refusal.
export function FileButton({ children, label, multiple, disabled, onFiles }: Props) {
  const input = useRef<HTMLInputElement>(null)
  return (
    <>
      <button type="button" aria-label={label} disabled={disabled} onClick={() => input.current?.click()} className={`inline-flex items-center gap-2 disabled:opacity-60 ${button}`}>
        {children}
      </button>
      <input
        ref={input}
        type="file"
        aria-label={label}
        accept={accept}
        multiple={multiple}
        tabIndex={-1}
        className="hidden"
        onChange={(e) => {
          const files = [...(e.target.files ?? [])]
          e.target.value = ''
          if (files.length) onFiles(files)
        }}
      />
    </>
  )
}
