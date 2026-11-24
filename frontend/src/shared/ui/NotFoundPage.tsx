import { text } from '../messages'
import { MapPinOff } from 'lucide-react'
import { StatusPage } from './StatusPage'

export function NotFoundPage() {
  return (
    <StatusPage icon={MapPinOff} title={text.notFoundTitle} detail={text.notFoundDetail} />
  )
}
