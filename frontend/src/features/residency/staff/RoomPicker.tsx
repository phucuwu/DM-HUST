import { pages, residency } from '../../../shared/messages'
import { SelectField } from '../../../shared/ui/fields'
import { useBuildings } from '../../housing/api'
import { useBuildingRooms } from '../api'

const t = residency.allocation

interface Props {
  buildingId: string
  roomId: string
  onChange: (buildingId: string, roomId: string) => void
  // The room the student already has.
  without?: string
  error?: string | null
}

// A building, then its Available rooms by floor and number (plan.md, decision 7).
export function RoomPicker({ buildingId, roomId, onChange, without, error }: Props) {
  const buildings = useBuildings({ page: 0, size: 100, status: 'ACTIVE' })
  const rooms = useBuildingRooms(buildingId, 'AVAILABLE')
  const choices = (rooms.data ?? []).filter((r) => r.id !== without)
  return (
    <div>
      <div className="grid gap-4 sm:grid-cols-2">
        <SelectField
          label={residency.field.building}
          options={Object.fromEntries((buildings.data?.items ?? []).map((b) => [b.id, b.code]))}
          value={buildingId}
          onChange={(e) => onChange(e.target.value, '')}
        />
        <SelectField
          label={residency.field.room}
          disabled={!buildingId || rooms.isPending}
          options={Object.fromEntries(choices.map((r) => [r.id, t.roomOption(r.floor, r.roomNumber, r.roomTypeName)]))}
          value={roomId}
          error={error}
          onChange={(e) => onChange(buildingId, e.target.value)}
        />
      </div>
      {(buildings.isError || rooms.isError) && (
        <p role="alert" className="mt-2 text-sm text-danger">
          {pages.common.loadFailed}
        </p>
      )}
      {rooms.data && choices.length === 0 && <p className="mt-2 text-sm text-muted">{t.noRooms}</p>}
    </div>
  )
}
