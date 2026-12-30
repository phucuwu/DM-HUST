import { useId } from 'react'
import { residency } from '../../../shared/messages'
import { TextInput } from '../../../shared/ui/form'
import type { EffectiveTime } from '../helpers'

const t = residency.time

// "Now", or another time entered in Vietnam time.
export function EffectiveTimeField({ time }: { time: EffectiveTime }) {
  const name = useId()
  return (
    <fieldset>
      <legend className="text-sm font-medium">{t.label}</legend>
      <div className="mt-1.5 flex flex-wrap gap-x-5 gap-y-2 text-sm">
        {[false, true].map((other) => (
          <label key={String(other)} className="flex min-h-9 items-center gap-2">
            <input type="radio" name={name} checked={time.other === other} onChange={() => time.set(other)} className="size-4 accent-primary" />
            {other ? t.other : t.now}
          </label>
        ))}
      </div>
      {time.other && <TextInput className="mt-2" type="datetime-local" label={t.input} value={time.local} error={time.error} onChange={(e) => time.set(true, e.target.value)} />}
    </fieldset>
  )
}
