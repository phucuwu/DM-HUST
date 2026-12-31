import { useState } from 'react'
import { type Language, saveLanguage, useLanguage } from '../language'
import { chooseLanguage, languageLabel, languageName, text } from '../messages'
import { newBuildServed, reloadPage } from '../newBuild'

const LANGUAGES: Language[] = ['vi', 'en']

// Vietnamese / English switch on the sign-in pages and in the user menu (AC-S1-F11-001-01).
export function LanguageSwitch({ className = '' }: { className?: string }) {
  const lang = useLanguage()
  const [status, setStatus] = useState<'idle' | 'loading' | 'failed' | 'updated'>('idle')
  const choose = (code: Language) => {
    setStatus('loading')
    chooseLanguage(code).then(
      () => setStatus('idle'),
      // The page may hold a half-filled form, so after a deploy the user decides when to reload.
      async () => setStatus((await newBuildServed()) ? 'updated' : 'failed'),
    )
  }
  const reloadInEnglish = () => {
    saveLanguage('en')
    reloadPage()
  }
  return (
    <div className="flex max-w-48 flex-col items-end">
      <div
        role="group"
        aria-label={languageLabel()}
        aria-busy={status === 'loading'}
        className={`inline-flex rounded-lg border border-border-strong p-0.5 ${className}`}
      >
        {LANGUAGES.map((code) => (
          <button
            key={code}
            type="button"
            lang={code}
            aria-pressed={lang === code}
            onClick={() => choose(code)}
            className={`h-7 rounded-md px-2.5 text-xs font-medium ${
              lang === code ? 'bg-primary text-primary-foreground' : 'text-muted hover:bg-item-hover'
            } ${status === 'loading' ? 'cursor-progress' : ''}`}
          >
            {languageName(code)}
          </button>
        ))}
      </div>
      {status === 'failed' && (
        <p role="alert" className="mt-1 text-right text-xs text-danger">
          {text.englishLoadFailed}
        </p>
      )}
      {status === 'updated' && (
        <div role="alert" className="mt-1 text-right text-xs text-danger">
          <p>{text.englishNeedsReload}</p>
          <button type="button" onClick={reloadInEnglish} className="mt-1 h-7 max-md:h-11 font-medium text-primary hover:underline">
            {text.reloadInEnglish}
          </button>
        </div>
      )}
    </div>
  )
}
