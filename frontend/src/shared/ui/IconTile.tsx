import type { LucideIcon } from 'lucide-react'

// Kinds of data and their fixed color (DESIGN.md, Sắc). Keep the same kind on every page.
export type Kind = 'students' | 'occupancy' | 'buildings' | 'rooms'

const toneClass: Record<Kind, string> = {
  students: 'bg-cat-1/10 text-cat-1',
  occupancy: 'bg-cat-2/10 text-cat-2',
  buildings: 'bg-cat-3/10 text-cat-3',
  rooms: 'bg-cat-4/10 text-cat-4',
}

const sizeClass = {
  sm: ['size-7 rounded-lg', 'size-3.5'],
  md: ['size-10 rounded-xl', 'size-5'],
} as const

export function IconTile({ icon: Icon, kind, size = 'md' }: { icon: LucideIcon; kind: Kind; size?: 'sm' | 'md' }) {
  const [box, glyph] = sizeClass[size]
  return (
    <span className={`grid shrink-0 place-items-center ${box} ${toneClass[kind]}`} aria-hidden>
      <Icon className={glyph} />
    </span>
  )
}
