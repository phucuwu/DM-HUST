import { notices, text } from '../messages'
import { ArrowLeftRight, BadgeCheck, Banknote, BedDouble, BedSingle, Bell, Building2, Calculator, CalendarCog, CalendarDays, CalendarX, ChartColumnBig, ClipboardCheck, ClipboardList, DoorOpen, FilePen, FileText, Gauge, History, House, KeyRound, Landmark, ListChecks, LogIn, MailWarning, MapPinned, MessageSquareWarning, ReceiptText, ScrollText, TriangleAlert, type LucideIcon, UserRound, Users, UsersRound } from 'lucide-react'
import { NavLink } from 'react-router'
import { paths, type NavItem } from '../../features/auth/permissions'

const icons: Record<string, LucideIcon> = {
  [paths.home]: House,
  [paths.staffAccounts]: UsersRound,
  [paths.buildingAccess]: MapPinned,
  [paths.profile]: UserRound,
  [paths.students]: Users,
  [paths.review]: ClipboardCheck,
  [paths.corrections]: FilePen,
  [paths.buildings]: Building2,
  [paths.roomTypes]: BedDouble,
  [paths.rooms]: DoorOpen,
  [paths.occupancy]: ChartColumnBig,
  [paths.roomHistory]: History,
  [paths.intakes]: CalendarDays,
  [paths.intakeAdmin]: CalendarCog,
  [paths.reviewList]: ClipboardList,
  [paths.appeals]: MessageSquareWarning,
  [paths.myApplications]: FileText,
  [paths.myRoom]: BedSingle,
  [paths.allocation]: KeyRound,
  [paths.assignments]: LogIn,
  [paths.cancellationRequests]: CalendarX,
  [paths.workLists]: TriangleAlert,
  [paths.clearances]: BadgeCheck,
  [paths.notices]: Bell,
  [paths.noticeFailures]: MailWarning,
  [paths.debtReport]: ReceiptText,
  [paths.auditHistory]: ScrollText,
  [paths.monthClose]: Calculator,
  [paths.meters]: Gauge,
  [paths.readings]: ListChecks,
  [paths.invoices]: ReceiptText,
  [paths.myInvoices]: ReceiptText,
  [paths.claimQueue]: Banknote,
  [paths.receiptExceptions]: ArrowLeftRight,
  [paths.receivingAccounts]: Landmark,
}

// `unread`: the number of unread notices, shown at "Thông báo".
export function NavList({ items, onNavigate, onDark = false, unread = 0 }: { items: NavItem[]; onNavigate?: () => void; onDark?: boolean; unread?: number }) {
  return (
    <nav aria-label={text.mainNav} className="flex flex-col gap-1">
      {items.map((item) => {
        const Icon = icons[item.to] ?? House
        return (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.to === paths.home}
            onClick={onNavigate}
            className={({ isActive }) =>
              `flex h-10 max-md:h-11 items-center gap-3 rounded-xl px-3 text-sm transition-colors ${
                isActive
                  ? onDark
                    ? 'bg-white font-medium text-primary'
                    : 'bg-primary-light font-medium text-primary'
                  : onDark
                    ? 'text-white/80 hover:bg-white/10 hover:text-white'
                    : 'text-foreground/70 hover:bg-item-hover hover:text-foreground'
              }`
            }
          >
            <Icon className="size-4 shrink-0" aria-hidden />
            <span className="truncate">{item.label}</span>
            {item.to === paths.notices && unread > 0 && (
              <span className="ml-auto shrink-0 rounded-full bg-danger-bg px-2 text-xs font-semibold tabular-nums text-danger">
                <span aria-hidden>{unread > 99 ? '99+' : unread}</span>
                <span className="sr-only">{notices.unread(unread)}</span>
              </span>
            )}
          </NavLink>
        )
      })}
    </nav>
  )
}
