import { ArrowLeftRight } from 'lucide-react'
import { payments } from '../../../shared/messages'
import { PageTitle } from '../../../shared/ui/PageTitle'

export function ExceptionsPage() {
  return (
    <section>
      <PageTitle icon={ArrowLeftRight} kind="rooms">
        {payments.nav.exceptions}
      </PageTitle>
    </section>
  )
}
