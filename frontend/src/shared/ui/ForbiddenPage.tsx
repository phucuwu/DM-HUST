import { text } from '../messages'
import { Lock } from 'lucide-react'
import { StatusPage } from './StatusPage'

export function ForbiddenPage() {
  return (
    <StatusPage
      icon={Lock}
      title={text.forbiddenTitle}
      detail={text.forbiddenDetail}
    />
  )
}
