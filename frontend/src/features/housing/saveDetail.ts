import type { QueryClient } from '@tanstack/react-query'
import type { Building, RoomType } from '../../api/types'
import { housingKeys } from './api'

function mergeType(current: RoomType, saved: RoomType): RoomType {
  // Capacity has its own sequence. Rent visibility belongs to the detail read.
  const capacity = saved.capacityVersion > current.capacityVersion ? saved : current
  return {
    ...(saved.version > current.version ? saved : current),
    capacityVersion: capacity.capacityVersion,
    bedCapacity: capacity.bedCapacity,
    monthlyRent: current.monthlyRent,
    rentEffectiveFrom: current.rentEffectiveFrom,
  }
}

export async function saveDetail<T extends Building | RoomType>(
  client: QueryClient,
  record: T,
  write: Promise<T>,
) {
  const directory = 'capacityVersion' in record ? housingKeys.roomTypes : housingKeys.buildings
  const queryKey = [...directory, 'one', record.id]
  const detail = () => client.getQueryCache().find({ queryKey, exact: true })
  const original = detail()
  const saved = await write
  // Logout clears the cache. A later session may already have opened the same id.
  if (!original || original !== detail()) return

  const current = client.getQueryData<Building | RoomType>(queryKey)
  if (current && saved.id === record.id) {
    const next = 'capacityVersion' in current && 'capacityVersion' in saved
      ? mergeType(current, saved)
      : saved.version > current.version ? saved : current
    // Cancel synchronously before publishing so an earlier GET cannot undo the write.
    void client.cancelQueries({ queryKey, exact: true })
    client.setQueryData(queryKey, next)
  }
  void client.invalidateQueries({ queryKey: directory, predicate: (query) => query.queryKey[2] !== 'one' })
}
