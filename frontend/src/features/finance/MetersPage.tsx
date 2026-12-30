import { Gauge } from 'lucide-react'
import { finance as t } from '../../shared/messages'
import { PageTitle } from '../../shared/ui/PageTitle'

export function MetersPage() {
  return (
    <section>
      <PageTitle icon={Gauge} kind="rooms">
        {t.nav.meters}
      </PageTitle>
    </section>
  )
}
