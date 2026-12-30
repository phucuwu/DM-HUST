import { KeyRound } from 'lucide-react'
import { useState } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import { formatDateTime } from '../../shared/format'
import { accountArea, pages, text } from '../../shared/messages'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { StatusBadge } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { PageTitle } from '../../shared/ui/PageTitle'
import { primary } from '../housing/helpers'
import { refusalText } from '../recovery/api'
import { startGoogleLink, useGoogleIdentity, useGoogleStart } from './api'

// Linking only: there is no way to unlink an identity.
export function GoogleAccountPage() {
  const identity = useGoogleIdentity()
  const [error, setError] = useState<string | null>(null)
  const { busy, go } = useGoogleStart(startGoogleLink, (cause) => {
    setError(refusalText(cause))
    const code = isApiError(cause) ? cause.code : null
    if (code === ErrorCode.GOOGLE_ALREADY_LINKED || code === ErrorCode.GOOGLE_NOT_CONFIGURED) void identity.refetch()
  })
  const t = accountArea.google

  return (
    <section className="max-w-md">
      <PageTitle icon={KeyRound} kind="students">
        {accountArea.nav.googleLink}
      </PageTitle>
      <div className="mt-5">
        {identity.isPending ? (
          <LoadingState />
        ) : identity.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void identity.refetch()} />
        ) : (
          <div className="grid gap-4 rounded-xl border border-border-strong bg-surface p-5 sm:p-6">
            {error && <Notice tone="danger">{error}</Notice>}
            <div>
              <StatusBadge tone={identity.data.linked ? 'success' : 'muted'}>{identity.data.linked ? t.statusLinked : t.statusNotLinked}</StatusBadge>
            </div>
            {identity.data.linked ? (
              identity.data.linkedAt && (
                <dl>
                  <Field label={t.linkedAt} value={formatDateTime(identity.data.linkedAt)} />
                </dl>
              )
            ) : identity.data.available ? (
              <>
                <p className="text-sm text-muted">{t.linkIntro}</p>
                <div>
                  <button
                    type="button"
                    className={primary}
                    disabled={busy}
                    aria-busy={busy}
                    onClick={() => {
                      setError(null)
                      go()
                    }}
                  >
                    {busy ? t.linking : t.link}
                  </button>
                </div>
              </>
            ) : (
              <p className="text-sm text-muted">{t.notAvailable}</p>
            )}
          </div>
        )}
      </div>
    </section>
  )
}
