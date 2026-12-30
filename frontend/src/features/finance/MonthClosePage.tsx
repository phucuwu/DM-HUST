import { Calculator } from 'lucide-react'
import { finance as t } from '../../shared/messages'
import { PageTitle } from '../../shared/ui/PageTitle'

export function MonthClosePage() {
  return (
    <section>
      <PageTitle icon={Calculator} kind="rooms">
        {t.nav.monthClose}
      </PageTitle>
    </section>
  )
}
