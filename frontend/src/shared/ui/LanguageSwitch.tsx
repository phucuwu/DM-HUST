import { type Language, setLanguage, useLanguage } from '../language'
import { languageLabel, languageName } from '../messages'

const LANGUAGES: Language[] = ['vi', 'en']

// Vietnamese / English switch on the sign-in pages and in the user menu (AC-S1-F11-001-01).
export function LanguageSwitch({ className = '' }: { className?: string }) {
  const lang = useLanguage()
  return (
    <div role="group" aria-label={languageLabel()} className={`inline-flex rounded-lg border border-border-strong p-0.5 ${className}`}>
      {LANGUAGES.map((code) => (
        <button
          key={code}
          type="button"
          lang={code}
          aria-pressed={lang === code}
          onClick={() => setLanguage(code)}
          className={`h-7 rounded-md px-2.5 text-xs font-medium ${
            lang === code ? 'bg-primary text-primary-foreground' : 'text-muted hover:bg-item-hover'
          }`}
        >
          {languageName(code)}
        </button>
      ))}
    </div>
  )
}
