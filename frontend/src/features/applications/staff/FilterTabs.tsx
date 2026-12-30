// Status filter as a row of buttons; the contract has no counts per status (plan.md, U5).
export function FilterTabs<T extends string>({ label, options, value, onChange }: { label: string; options: Record<T, string>; value: T; onChange: (value: T) => void }) {
  return (
    <div role="group" aria-label={label} className="flex flex-wrap gap-2">
      {(Object.entries(options) as [T, string][]).map(([key, name]) => (
        <button
          key={key}
          type="button"
          aria-pressed={key === value}
          onClick={() => onChange(key)}
          className={`h-9 rounded-lg px-3 text-sm ${key === value ? 'bg-primary-light font-medium text-primary' : 'border border-border-strong bg-surface hover:bg-item-hover'}`}
        >
          {name}
        </button>
      ))}
    </div>
  )
}
