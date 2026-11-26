import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { IconTile, type Kind } from './IconTile'

// Page heading with the colored tile of its kind of data.
export function PageTitle({ icon, kind, children, className = '' }: { icon: LucideIcon; kind: Kind; children: ReactNode; className?: string }) {
  return (
    <div className="flex min-w-0 items-center gap-3">
      <IconTile icon={icon} kind={kind} />
      <h1 className={`min-w-0 text-xl font-semibold ${className}`}>{children}</h1>
    </div>
  )
}
