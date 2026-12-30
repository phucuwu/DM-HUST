import { ListChecks } from 'lucide-react'
import { useState } from 'react'
import { finance as t } from '../../shared/messages'
import { PageTitle } from '../../shared/ui/PageTitle'
import { FilterTabs } from '../applications/staff/FilterTabs'
import { primary } from '../housing/helpers'
import { ImportFile } from './ImportFile'
import { ManualReadings } from './ManualReadings'
import { ReadingList } from './ReadingList'

export function ReadingsPage() {
  const [entering, setEntering] = useState(false)
  const [way, setWay] = useState<'file' | 'manual'>('file')

  return (
    <section>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <PageTitle icon={ListChecks} kind="rooms">
          {t.nav.readings}
        </PageTitle>
        <button type="button" aria-expanded={entering} className={primary} onClick={() => setEntering((v) => !v)}>
          {t.reading.enter}
        </button>
      </div>
      <div className="mt-5 grid gap-4">
        {/* Kept mounted while hidden, so typed rows and uploaded files stay. */}
        <div hidden={!entering} className="grid min-w-0 gap-4 rounded-xl border border-border-strong bg-surface p-4">
          <FilterTabs label={t.reading.way} options={{ file: t.reading.fromFile, manual: t.reading.byHand }} value={way} onChange={setWay} />
          <div hidden={way !== 'file'}>
            <ImportFile />
          </div>
          {way === 'manual' && <ManualReadings />}
        </div>
        <ReadingList />
      </div>
    </section>
  )
}
