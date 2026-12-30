import { ChevronDown, KeyRound, Link2, LogOut } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { Link } from 'react-router'
import type { Me } from '../../api/types'
import { gateFor, paths } from '../../features/auth/permissions'
import { displayName } from '../displayName'
import { accountArea, languageLabel, roleLabel, text } from '../messages'
import { LanguageSwitch } from './LanguageSwitch'

function initials(name: string) {
  if (name.includes('@')) return name.charAt(0).toUpperCase()
  const parts = name.trim().split(/\s+/)
  const last = parts[parts.length - 1] ?? ''
  const beforeLast = parts.length > 1 ? parts[parts.length - 2] : ''
  return (beforeLast.charAt(0) + last.charAt(0)).toUpperCase()
}

interface UserMenuProps {
  user: Me
  onSignOut: () => void
  signingOut?: boolean
}

export function UserMenu({ user, onSignOut, signingOut = false }: UserMenuProps) {
  const [open, setOpen] = useState(false)
  const rootRef = useRef<HTMLDivElement>(null)
  const menuId = useId()
  const name = displayName(user)
  const roles = user.roles.map((role) => roleLabel[role]).join(', ')

  useEffect(() => {
    if (!open) return
    const onPointer = (e: PointerEvent) => {
      if (!rootRef.current?.contains(e.target as Node)) setOpen(false)
    }
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false)
    }
    document.addEventListener('pointerdown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  return (
    <div ref={rootRef} className="relative">
      <button
        type="button"
        aria-haspopup="menu"
        aria-label={`${name}, ${roles}`}
        aria-expanded={open}
        aria-controls={menuId}
        onClick={() => setOpen((v) => !v)}
        className="flex h-10 items-center gap-2 rounded-xl px-2 text-left hover:bg-item-hover"
      >
        <span className="grid size-8 shrink-0 place-items-center rounded-full bg-primary-light text-xs font-semibold text-primary">
          {initials(name)}
        </span>
        <span className="hidden min-w-0 sm:block">
          <span className="block max-w-44 truncate text-sm font-medium leading-5">{name}</span>
          <span className="block max-w-44 truncate text-xs leading-4 text-muted">{roles}</span>
        </span>
        <ChevronDown className="hidden size-4 text-muted sm:block" aria-hidden />
      </button>

      <div
        id={menuId}
        role="menu"
        hidden={!open}
        className="absolute right-0 z-30 mt-1 w-64 rounded-xl border border-border bg-surface p-1 shadow-popover"
      >
        <div className="px-3 py-2">
          <p className="break-words text-sm font-medium">{name}</p>
          <p className="break-all text-xs text-muted">{user.email}</p>
          <p className="mt-1 text-xs text-muted">{roles}</p>
        </div>
        <div className="flex items-center justify-between gap-2 px-3 py-2">
          <span className="text-xs text-muted">{languageLabel()}</span>
          <LanguageSwitch />
        </div>
        <div className="my-1 h-px bg-border-strong" />
        <Link
          to={paths.changePassword}
          role="menuitem"
          onClick={() => setOpen(false)}
          className="flex h-9 w-full items-center gap-2 rounded-lg px-3 text-sm hover:bg-item-hover"
        >
          <KeyRound className="size-4 text-muted" aria-hidden />
          {text.changePassword}
        </Link>
        {!gateFor(user) && (
          <Link
            to={paths.googleAccount}
            role="menuitem"
            onClick={() => setOpen(false)}
            className="flex h-9 w-full items-center gap-2 rounded-lg px-3 text-sm hover:bg-item-hover"
          >
            <Link2 className="size-4 text-muted" aria-hidden />
            {accountArea.nav.googleLink}
          </Link>
        )}
        <button
          type="button"
          role="menuitem"
          disabled={signingOut}
          onClick={onSignOut}
          className="mt-1 flex h-9 w-full items-center gap-2 rounded-lg bg-danger-bg px-3 text-sm font-medium text-danger hover:bg-danger-bg-hover disabled:opacity-60"
        >
          <LogOut className="size-4" aria-hidden />
          {signingOut ? text.signingOut : text.signOut}
        </button>
      </div>
    </div>
  )
}
