import { useState } from 'react'
import type { StaffApplication } from '../../../api/types'
import { useApplicationEvidence, type Decision } from '../api'
import { categories, filesChanged, filesOf, pointsOf, type Category, type ChosenPoints } from '../helpers'

// Points and the files behind them, for an approval and an upheld appeal (AC-S2-F18-006-02, 006-04, 006-05).
export function useDecision(application: StaffApplication) {
  const files = useApplicationEvidence(application.id, application.claimsDisability || application.claimsHardship)
  const [chosen, setChosen] = useState<ChosenPoints>({})
  const [ticked, setTicked] = useState<string[]>([])
  const [checked, setChecked] = useState(false)

  const points = pointsOf(application, chosen)
  const listed = files.data ?? []
  // Only files that are still listed count, and only behind a point.
  const refsOf = (c: Category) => (chosen[c.point] === 1 ? filesOf(c, listed).filter((f) => ticked.includes(f.fileId)) : [])
  const complete = points !== null && categories.every((c) => points[c.point] === 0 || refsOf(c).length > 0)

  const untick = (c: Category) => setTicked((now) => now.filter((id) => !filesOf(c, listed).some((f) => f.fileId === id)))
  const onPoint = (c: Category, point: number) => {
    setChosen((now) => ({ ...now, [c.point]: point }))
    if (point === 0) untick(c)
  }

  return {
    fields: {
      application,
      files,
      chosen,
      ticked,
      checked,
      onPoint,
      // Ticking a file is choosing it for a point; without any file left, staff choose the point again.
      onTick: (c: Category, fileId: string) => {
        const next = ticked.includes(fileId) ? ticked.filter((id) => id !== fileId) : [...ticked, fileId]
        const any = filesOf(c, listed).some((f) => next.includes(f.fileId))
        setTicked(next)
        setChosen((now) => ({ ...now, [c.point]: any ? 1 : undefined }))
      },
    },
    ready: () => {
      setChecked(true)
      return complete
    },
    send: async <T>(command: (decision: Decision) => Promise<T>) => {
      const evidenceRefs = categories.flatMap(refsOf).map(({ fileId, version }) => ({ fileId, version }))
      try {
        return await command({ ...points!, evidenceRefs })
      } catch (cause) {
        if (filesChanged(cause)) void files.refetch()
        throw cause
      }
    },
  }
}

export type DecisionFields = ReturnType<typeof useDecision>['fields']
