import { text } from '../messages'
import { useEffect, useRef, type ReactNode } from 'react'
import { useFocusTrap } from './useFocusTrap'

// The `md` breakpoint of Tailwind, where the sidebar replaces this drawer.
const DESKTOP = '(min-width: 768px)'

// Slide-in panel from the left for phones. Closes on overlay click, Escape or a link click.
// No visible close button, like most app nav drawers; there is one for screen readers.
export function MobileNav({ open, onClose, children }: { open: boolean; onClose: () => void; children: ReactNode }) {
  const panelRef = useRef<HTMLDivElement>(null)
  useFocusTrap(panelRef, open)

  // The drawer exists only below md (768px). When the window grows past it while open, the
  // drawer is hidden by CSS, so it is closed too; otherwise its focus trap would keep Tab inside
  // a hidden panel (S3-F20, PR #298 review).
  useEffect(() => {
    if (!open || typeof window.matchMedia !== 'function') return
    const desktop = window.matchMedia(DESKTOP)
    if (desktop.matches) {
      onClose()
      return
    }
    const onChange = (e: MediaQueryListEvent) => {
      if (e.matches) onClose()
    }
    desktop.addEventListener('change', onChange)
    return () => desktop.removeEventListener('change', onChange)
  }, [open, onClose])

  useEffect(() => {
    if (!open) return
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose()
    }
    document.addEventListener('keydown', onKey)
    panelRef.current?.focus()
    return () => document.removeEventListener('keydown', onKey)
  }, [open, onClose])

  return (
    <div className="md:hidden" inert={!open}>
      <div
        aria-hidden
        onClick={onClose}
        className={`fixed inset-0 z-40 bg-black/15 transition-opacity ease-[cubic-bezier(0.32,0.72,0,1)] motion-reduce:transition-none ${
          open ? 'opacity-100 duration-500' : 'pointer-events-none opacity-0 duration-[350ms]'
        }`}
      />
      <div
        ref={panelRef}
        role="dialog"
        aria-modal="true"
        aria-label={text.menu}
        tabIndex={-1}
        className={`fixed inset-y-0 left-0 z-50 flex w-72 max-w-[calc(100vw-56px)] flex-col bg-sidebar p-3 shadow-modal outline-none transition-transform ease-[cubic-bezier(0.32,0.72,0,1)] motion-reduce:transition-none ${
          open ? 'translate-x-0 duration-500' : '-translate-x-full duration-[350ms]'
        }`}
      >
        <button type="button" onClick={onClose} className="sr-only">
          {text.closeMenu}
        </button>
        {children}
      </div>
    </div>
  )
}
