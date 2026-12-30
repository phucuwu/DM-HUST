import { Banknote } from 'lucide-react'
import { payments } from '../../../shared/messages'
import { PageTitle } from '../../../shared/ui/PageTitle'

export function ClaimQueuePage() {
  return (
    <section>
      <PageTitle icon={Banknote} kind="rooms">
        {payments.nav.claims}
      </PageTitle>
    </section>
  )
}
