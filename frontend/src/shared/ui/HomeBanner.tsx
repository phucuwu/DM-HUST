import type { ReactNode } from 'react'
import { formatLongDate } from '../format'

// Welcome band on the home pages: the dormitory illustration under a dark red layer.
export function HomeBanner({ greeting, title, children }: { greeting: string; title: string; children?: ReactNode }) {
  return (
    <section
      className="overflow-hidden rounded-2xl bg-primary bg-cover px-5 py-6 text-white sm:px-8 sm:py-8"
      style={{
        backgroundImage:
          'linear-gradient(to right, rgb(69 10 10 / 0.92), rgb(127 29 29 / 0.78) 55%, rgb(127 29 29 / 0.4)), url(/auth-campus.svg)',
        backgroundPosition: 'center, center 70%',
      }}
    >
      <p className="text-sm text-white/80">{greeting}</p>
      <h1 className="mt-1 text-2xl font-semibold">{title}</h1>
      <p className="mt-3 text-xs text-white/75">{formatLongDate(new Date())}</p>
      {children}
    </section>
  )
}
