import { text } from '../messages'
import type { LucideIcon } from 'lucide-react'
import { Link } from 'react-router'

export function StatusPage({ icon: Icon, title, detail }: { icon: LucideIcon; title: string; detail: string }) {
  return (
    <section className="mx-auto max-w-md py-16 text-center">
      <span className="mx-auto grid size-12 place-items-center rounded-full bg-surface text-muted ring-1 ring-border-strong">
        <Icon className="size-5" aria-hidden />
      </span>
      <h1 className="mt-4 text-xl font-semibold">{title}</h1>
      <p className="mt-1 text-sm text-muted">{detail}</p>
      <Link
        to="/"
        className="mt-5 inline-flex h-9 max-md:h-11 items-center rounded-lg bg-primary bg-brand px-4 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110"
      >
        {text.backHome}
      </Link>
    </section>
  )
}
