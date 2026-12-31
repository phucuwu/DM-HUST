import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import { fieldMessage, pages } from '../../shared/messages'
import { financeKeys } from './api'
import { isRetryable, refusalText } from './errors'

export type FieldErrors = Record<string, string>

// One command at a time. A refusal reloads what is shown; an open outcome may be sent again by
// another click. Nothing is sent by itself.
// `refusals` replaces the text of a code where a command can say it better.
export function useSubmit(refusals: Record<string, string> = {}) {
  const client = useQueryClient()
  const [busy, setBusy] = useState(false)
  const [failure, setFailure] = useState<unknown>(null)
  const [errors, setErrors] = useState<FieldErrors>({})
  const running = useRef(false)

  const submit = async (command: () => Promise<void>) => {
    if (running.current) return
    running.current = true
    setBusy(true)
    setFailure(null)
    setErrors({})
    try {
      await command()
    } catch (cause) {
      setFailure(cause)
      if (isApiError(cause) && cause.code === ErrorCode.VALIDATION_FAILED) {
        setErrors(Object.fromEntries(cause.details.map((d) => [d.field, fieldMessage(d.code)])))
      } else if (!isRetryable(cause)) {
        void client.invalidateQueries({ queryKey: financeKeys.all })
      }
    } finally {
      running.current = false
      setBusy(false)
    }
  }

  const invalid = isApiError(failure) && failure.code === ErrorCode.VALIDATION_FAILED
  return {
    busy,
    errors,
    submit,
    retry: failure !== null && isRetryable(failure),
    message: failure === null ? null : invalid ? pages.common.checkInput : ((isApiError(failure) && refusals[failure.code]) || refusalText(failure)),
    reset: () => {
      setFailure(null)
      setErrors({})
    },
  }
}
