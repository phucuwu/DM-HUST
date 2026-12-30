import { Menu } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Outlet } from 'react-router'
import { navFor } from '../../features/auth/permissions'
import { useAuth, useCurrentUser } from '../../features/auth/useAuth'
import { useUnreadCount } from '../../features/notices/useUnreadCount'
import { text } from '../messages'
import { Brand } from './Brand'
import { MobileNav } from './MobileNav'
import { NavList } from './NavList'
import { UserMenu } from './UserMenu'

export function AppShell() {
  const user = useCurrentUser()
  const { signOut } = useAuth()
  const [menuOpen, setMenuOpen] = useState(false)
  const [signingOut, setSigningOut] = useState(false)
  const [signOutFailed, setSignOutFailed] = useState(false)
  const items = navFor(user)
  const unread = useUnreadCount()
  const closeMenu = useCallback(() => setMenuOpen(false), [])

  // A failed logout is never reported as done; the user stays and can retry (AC-S1-F06-005-02).
  const handleSignOut = async () => {
    if (signingOut) return
    setSigningOut(true)
    setSignOutFailed(false)
    try {
      await signOut()
    } catch {
      setSignOutFailed(true)
    } finally {
      setSigningOut(false)
    }
  }

  return (
    <div className="flex min-h-dvh">
      <aside className="sticky top-0 hidden h-dvh w-60 shrink-0 flex-col bg-sidebar p-3 md:flex">
        <div className="flex h-11 items-center px-2">
          <Brand full onDark />
        </div>
        <div className="mt-4">
          <NavList items={items} unread={unread} onDark />
        </div>
      </aside>

      <MobileNav open={menuOpen} onClose={closeMenu}>
        <div className="flex h-11 items-center px-2">
          <Brand full onDark />
        </div>
        <div className="mt-4">
          <NavList items={items} unread={unread} onNavigate={closeMenu} onDark />
        </div>
      </MobileNav>

      <div className="min-w-0 flex-1">
        <header className="sticky top-0 z-20 flex h-14 items-center gap-2 border-b border-border-strong bg-surface px-4 sm:px-6">
          <button
            type="button"
            aria-label={text.openMenu}
            aria-expanded={menuOpen}
            onClick={() => setMenuOpen(true)}
            className="grid size-11 place-items-center rounded-lg hover:bg-item-hover md:hidden"
          >
            <Menu className="size-5" aria-hidden />
          </button>
          <span className="md:hidden">
            <Brand />
          </span>
          <div className="ml-auto">
            <UserMenu user={user} onSignOut={() => void handleSignOut()} signingOut={signingOut} />
          </div>
        </header>
        <main className="mx-auto w-full max-w-5xl px-4 py-6 sm:px-6">
          {signOutFailed && (
            <p role="alert" className="mb-4 rounded-xl bg-danger-bg px-4 py-3 text-sm text-danger">
              {text.signOutFailed}
            </p>
          )}
          <Outlet />
        </main>
      </div>
    </div>
  )
}
