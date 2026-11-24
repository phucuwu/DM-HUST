import { enrollmentLabel, genderLabel, text } from '../../shared/messages'

// A field value in words; enum values get their Vietnamese label.
export function valueText(field: string, value: string | null | undefined): string {
  if (value === null || value === undefined || value === '') return text.emptyValue
  if (field === 'enrollmentStatus') return enrollmentLabel[value as keyof typeof enrollmentLabel] ?? value
  if (field === 'gender') return genderLabel[value as keyof typeof genderLabel] ?? value
  return value
}
