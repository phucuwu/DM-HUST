import { Link } from 'react-router'
import { text } from '../messages'

export function Brand({ full = false, onDark = false }: { full?: boolean; onDark?: boolean }) {
  return (
    <Link to="/" className="flex min-w-0 items-center gap-2.5 rounded-lg">
      <span
        className={`grid size-9 shrink-0 place-items-center rounded-lg text-sm font-semibold ${
          onDark ? 'bg-white text-primary' : 'bg-primary text-primary-foreground'
        }`}
        aria-hidden
      >
        K
      </span>
      {full ? (
        <span className="min-w-0 leading-tight">
          <span className={`block truncate text-[10px] font-medium uppercase tracking-wide ${onDark ? 'text-white/70' : 'text-muted'}`}>
            {text.authPanel.school}
          </span>
          <span className={`block truncate text-[15px] font-semibold ${onDark ? 'text-white' : ''}`}>{text.brand}</span>
        </span>
      ) : (
        <span className="truncate text-[15px] font-semibold">{text.brand}</span>
      )}
    </Link>
  )
}
