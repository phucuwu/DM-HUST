import { text } from '../messages'
import { Link } from 'react-router'

export function Brand() {
  return (
    <Link to="/" className="flex items-center gap-2 rounded-lg font-semibold">
      <span className="grid size-8 place-items-center rounded-lg bg-primary text-sm text-primary-foreground" aria-hidden>
        K
      </span>
      <span className="text-[15px]">{text.brand}</span>
    </Link>
  )
}
