import type { ApplicationInput } from '../../../api/types'
import { applications, localize } from '../../../shared/messages'
import type { ChosenPoints } from '../helpers'

const t = applications.review

type Claims = Pick<ApplicationInput, 'claimsDisability' | 'claimsHardship'>

// 0 or 1 for each claimed category; the reviewer has to choose (AC-S2-F18-006-02).
export function PointFields({ claims, chosen, missing, onChange }: { claims: Claims; chosen: ChosenPoints; missing: boolean; onChange: (points: ChosenPoints) => void }) {
  const fields = [
    { name: 'disabilityPoint', claimed: claims.claimsDisability, label: applications.category.DISABILITY },
    { name: 'hardshipPoint', claimed: claims.claimsHardship, label: applications.category.FINANCIAL_HARDSHIP },
  ] as const
  const claimed = fields.filter((f) => f.claimed)
  if (claimed.length === 0) return <p className="text-sm text-muted">{t.noClaims}</p>
  return (
    <>
      {claimed.map(({ name, label }) => (
        <fieldset key={name}>
          <legend className="text-sm font-medium">{t.pointFor(label)}</legend>
          <div className="mt-2 flex flex-wrap gap-4">
            {[1, 0].map((point) => (
              <label key={point} className="flex items-center gap-2 text-sm">
                <input type="radio" name={name} checked={chosen[name] === point} onChange={() => onChange({ ...chosen, [name]: point })} className="size-4 accent-primary" />
                {point === 1 ? t.onePoint : t.zeroPoint}
              </label>
            ))}
          </div>
          {missing && chosen[name] === undefined && <p className="mt-1.5 text-xs text-danger">{localize(t.choosePoint)}</p>}
        </fieldset>
      ))}
    </>
  )
}
