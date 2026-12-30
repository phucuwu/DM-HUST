import { ReceiptText } from 'lucide-react'
import { finance as t } from '../../shared/messages'
import { PageTitle } from '../../shared/ui/PageTitle'

export function InvoicesPage() {
  return (
    <section>
      <PageTitle icon={ReceiptText} kind="rooms">
        {t.nav.invoices}
      </PageTitle>
    </section>
  )
}
