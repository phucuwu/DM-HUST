import { CircleAlert, CircleCheck, Clock, Eye, EyeOff, Info } from 'lucide-react'
import { Children, useId, useState, type InputHTMLAttributes, type ReactNode, type TextareaHTMLAttributes } from 'react'
import { localize, text } from '../messages'
import { Brand } from './Brand'
import { LanguageSwitch } from './LanguageSwitch'

interface TextInputProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'id'> {
  label: string
  error?: string | null
  hint?: string
}

export function TextInput({ label, error, hint, className = '', ...props }: TextInputProps) {
  const id = useId()
  const describedBy = error ? `${id}-error` : hint ? `${id}-hint` : undefined
  return (
    <div className={className}>
      <label htmlFor={id} className="text-sm font-medium">
        {label}
      </label>
      <input
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={`mt-1.5 h-11 w-full rounded-xl border bg-surface px-3 text-sm outline-none transition-colors placeholder:text-muted focus:border-border-focus focus:ring-3 focus:ring-ring-focus ${
          error ? 'border-danger' : 'border-border-strong'
        }`}
        {...props}
      />
      {error ? (
        <p id={`${id}-error`} className="mt-1.5 text-xs text-danger">
          {localize(error)}
        </p>
      ) : (
        hint && (
          <p id={`${id}-hint`} className="mt-1.5 text-xs text-muted">
            {hint}
          </p>
        )
      )}
    </div>
  )
}

interface TextAreaProps extends Omit<TextareaHTMLAttributes<HTMLTextAreaElement>, 'id'> {
  label: string
  error?: string | null
  hint?: string
}

export function TextArea({ label, error, hint, className = '', ...props }: TextAreaProps) {
  const id = useId()
  const describedBy = error ? `${id}-error` : hint ? `${id}-hint` : undefined
  return (
    <div className={className}>
      <label htmlFor={id} className="text-sm font-medium">
        {label}
      </label>
      <textarea
        id={id}
        rows={3}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={`mt-1.5 w-full rounded-xl border bg-surface px-3 py-2 text-sm outline-none focus:border-border-focus focus:ring-3 focus:ring-ring-focus ${
          error ? 'border-danger' : 'border-border-strong'
        }`}
        {...props}
      />
      {(error || hint) && (
        <p id={describedBy} className={`mt-1.5 text-xs ${error ? 'text-danger' : 'text-muted'}`}>
          {error ? localize(error) : hint}
        </p>
      )}
    </div>
  )
}

export function PasswordInput(props: Omit<TextInputProps, 'type'>) {
  const [visible, setVisible] = useState(false)
  return (
    <div className="relative">
      <TextInput {...props} type={visible ? 'text' : 'password'} />
      <button
        type="button"
        onClick={() => setVisible((v) => !v)}
        aria-label={visible ? text.form.hidePassword : text.form.showPassword}
        className="absolute right-1.5 top-[30px] grid size-9 place-items-center rounded-lg text-muted hover:bg-item-hover"
      >
        {visible ? <EyeOff className="size-4" aria-hidden /> : <Eye className="size-4" aria-hidden />}
      </button>
    </div>
  )
}

type Tone = 'danger' | 'warning' | 'success' | 'info'

const toneClass: Record<Tone, string> = {
  danger: 'bg-danger-bg text-danger',
  warning: 'bg-warning-bg text-warning',
  success: 'bg-success-bg text-success',
  info: 'bg-background text-foreground',
}

const toneIcon = { danger: CircleAlert, warning: Clock, success: CircleCheck, info: Info }

export function Notice({ tone, children }: { tone: Tone; children: ReactNode }) {
  const Icon = toneIcon[tone]
  return (
    <div role={tone === 'danger' || tone === 'warning' ? 'alert' : 'status'} className={`flex items-start gap-3 rounded-xl p-3.5 text-sm ${toneClass[tone]}`}>
      <Icon className="mt-0.5 size-4 shrink-0" aria-hidden />
      <div className="min-w-0">{Children.map(children, localize)}</div>
    </div>
  )
}

export function SubmitButton({ busy, children, busyLabel }: { busy: boolean; children: ReactNode; busyLabel: string }) {
  return (
    <button
      type="submit"
      disabled={busy}
      aria-busy={busy}
      className="flex h-11 w-full items-center justify-center gap-2 rounded-xl bg-primary bg-brand px-4 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110 disabled:opacity-70"
    >
      {busy && (
        <span className="size-4 animate-spin rounded-full border-2 border-white/40 border-t-white motion-reduce:animate-none" aria-hidden />
      )}
      {busy ? busyLabel : children}
    </button>
  )
}

// Sign-in and registration: HUST red panel on wide screens, the form on the right (FE UI option B).
export function AuthCard({ title, subtitle, children }: { title: string; subtitle: string; children: ReactNode }) {
  return (
    <div className="grid min-h-dvh grid-cols-1 lg:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]">
      {/* Campus photo under a dark red layer so the white text stays readable; red alone if the photo is missing.
          The panel takes 5/12 of the width and stays one screen tall, so the photo is cropped, not the text. */}
      <section
        className="hidden flex-col justify-between gap-8 bg-primary bg-cover p-8 text-primary-foreground lg:sticky lg:top-0 lg:flex lg:h-dvh xl:p-10"
        style={{
          backgroundImage:
            'linear-gradient(to bottom, rgb(40 6 10 / 0.35), rgb(40 6 10 / 0.1) 30%, rgb(40 6 10 / 0.55) 55%, rgb(20 3 6 / 0.85)), url(/auth-campus.svg)',
          backgroundPosition: 'center, 50% 80%',
        }}
      >
        <span className="flex items-center gap-2 font-semibold">
          <span className="grid size-10 place-items-center rounded-xl bg-white/15" aria-hidden>
            K
          </span>
          {text.brand}
        </span>
        <div>
          <p className="max-w-md text-balance text-2xl font-semibold leading-tight xl:text-3xl">{text.authPanel.tagline}</p>
          <p className="mt-3 max-w-md text-sm text-white/80">{text.authPanel.detail}</p>
        </div>
        <p className="text-xs text-white/70">{text.authPanel.school}</p>
      </section>
      <section className="flex min-w-0 flex-col bg-surface px-4 py-8 sm:px-10">
        <div className="flex items-center justify-between gap-3">
          <span className="lg:invisible">
            <Brand />
          </span>
          <LanguageSwitch />
        </div>
        <div className="mx-auto my-auto w-full max-w-sm py-10">
          <h1 className="text-2xl font-semibold">{title}</h1>
          <p className="mt-1 text-sm text-muted">{subtitle}</p>
          <div className="mt-8">{children}</div>
        </div>
      </section>
    </div>
  )
}
