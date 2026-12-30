import { Link } from 'react-router'
import { accountArea } from '../../shared/messages'
import { paths } from '../auth/permissions'

export const linkClass = 'text-sm font-medium text-primary hover:underline'

export function LoginLink() {
  return (
    <Link to={paths.login} className={linkClass}>
      {accountArea.recovery.toLogin}
    </Link>
  )
}
