import { useId } from 'react'
import type { StaffRole } from '../../api/types'
import { accountArea, localize, roleLabel } from '../../shared/messages'
import { STAFF_ROLE_CODES } from './api'

export function RoleChoice({ value, error, onChange }: { value: StaffRole[]; error?: string | null; onChange: (roles: StaffRole[]) => void }) {
  const errorId = useId()
  return (
    <fieldset aria-describedby={error ? errorId : undefined}>
      <legend className="text-sm font-medium text-foreground">{accountArea.staff.roles}</legend>
      <div className="mt-1.5 grid gap-1">
        {STAFF_ROLE_CODES.map((role) => (
          <label key={role} className="flex min-h-9 max-md:min-h-11 items-center gap-2 text-sm text-foreground">
            <input
              type="checkbox"
              className="size-4 accent-primary"
              checked={value.includes(role)}
              onChange={(e) => onChange(e.target.checked ? [...value, role] : value.filter((r) => r !== role))}
            />
            {roleLabel[role]}
          </label>
        ))}
      </div>
      {error && (
        <p id={errorId} className="mt-1 text-xs text-danger">
          {localize(error)}
        </p>
      )}
    </fieldset>
  )
}
