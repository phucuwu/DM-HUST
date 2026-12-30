import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useId } from 'react'
import { notices as t, text } from '../../shared/messages'
import { Notice } from '../../shared/ui/form'
import { noticeKeys, savePreference, usePreference } from './api'
import { refusalText } from './helpers'

export function EmailPreference() {
  const id = useId()
  const queryClient = useQueryClient()
  const preference = usePreference()
  const save = useMutation({
    mutationFn: savePreference,
    onSuccess: (stored) => queryClient.setQueryData(noticeKeys.preference, stored),
  })

  return (
    <div className="grid gap-3 rounded-xl border border-border-strong bg-surface p-4">
      <label htmlFor={id} className="flex min-h-11 items-center justify-between gap-4 text-sm font-medium">
        {t.preference.label}
        <input
          id={id}
          type="checkbox"
          role="switch"
          aria-describedby={`${id}-detail`}
          className="size-5 shrink-0 accent-primary"
          checked={preference.data?.businessEmails ?? false}
          disabled={!preference.data || save.isPending}
          onChange={(e) => save.mutate(e.target.checked)}
        />
      </label>
      <p id={`${id}-detail`} className="text-sm text-muted">
        {t.preference.detail}
      </p>
      {preference.isError && (
        <Notice tone="danger">
          {t.preference.loadFailed}
          <button type="button" onClick={() => void preference.refetch()} className="mt-1 block min-h-9 font-medium underline">
            {text.retry}
          </button>
        </Notice>
      )}
      {save.isError && <Notice tone="danger">{refusalText(save.error)}</Notice>}
      {save.isSuccess && <Notice tone="success">{t.preference.saved}</Notice>}
    </div>
  )
}
