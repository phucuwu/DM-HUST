import { ListChecks } from 'lucide-react'
import { finance as t } from '../../shared/messages'
import { PageTitle } from '../../shared/ui/PageTitle'

export function ReadingsPage() {
  return (
    <section>
      <PageTitle icon={ListChecks} kind="rooms">
        {t.nav.readings}
      </PageTitle>
    </section>
  )
}
