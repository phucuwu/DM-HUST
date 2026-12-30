import { Landmark } from 'lucide-react'
import { payments } from '../../../shared/messages'
import { PageTitle } from '../../../shared/ui/PageTitle'

export function AccountsPage() {
  return (
    <section>
      <PageTitle icon={Landmark} kind="rooms">
        {payments.nav.accounts}
      </PageTitle>
    </section>
  )
}
