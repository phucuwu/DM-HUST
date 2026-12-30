import type { ChargeLine } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { finance as t } from '../../shared/messages'
import { Field } from '../../shared/ui/Field'
import { RoomName } from './names'

// The calculation exactly as the server sent it; nothing is computed here (FR-001).
export function CalculationDetails({ line }: { line: ChargeLine }) {
  const c = line.calculation
  const unit = (t.calc.units as Record<string, string>)[c.unit] ?? c.unit
  return (
    <dl className="mt-2 grid grid-cols-2 gap-3 rounded-lg bg-background p-3">
      <Field label={t.assignment.room} value={<RoomName id={line.roomId} />} />
      <Field label={t.calc.period} value={`${formatDateTime(c.periodStart)} – ${formatDateTime(c.periodEnd)}`} />
      <Field label={t.calc.quantity} value={`${c.quantity} ${unit}`} />
      <Field label={t.calc.unitPrice} value={c.unitRateVnd} />
      <Field label={t.calc.nights} value={String(c.residentBillableNights)} />
      <Field label={t.calc.monthDays} value={String(c.actualMonthDays)} />
      {c.roomBillableNights !== null && <Field label={t.calc.roomNights} value={String(c.roomBillableNights)} />}
      {c.roomConsumption !== null && <Field label={t.calc.roomUse} value={`${c.roomConsumption} ${unit}`} />}
      {c.roundedRoomChargeVnd !== null && <Field label={t.calc.roomCharge} value={c.roundedRoomChargeVnd} />}
      <Field label={t.calc.exact} value={`${c.exactAmountVnd.numerator} / ${c.exactAmountVnd.denominator}`} />
      <Field label={t.calc.rounding} value={c.roundingAdjustmentVnd} />
      <Field label={t.calc.rule} value={c.roundingRuleVersion} className="col-span-2 break-all" />
    </dl>
  )
}
