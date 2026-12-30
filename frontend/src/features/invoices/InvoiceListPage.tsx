import { ReceiptText } from 'lucide-react'
import { invoices } from '../../shared/messages'
import { PageTitle } from '../../shared/ui/PageTitle'

export function InvoiceListPage() {
  return (
    <section>
      <PageTitle icon={ReceiptText} kind="rooms">
        {invoices.nav}
      </PageTitle>
    </section>
  )
}
