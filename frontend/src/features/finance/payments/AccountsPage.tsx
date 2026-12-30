import { Landmark } from 'lucide-react'
import { useCallback, useState } from 'react'
import type { ReceivingVersion } from '../../../api/types'
import { formatDateTime } from '../../../shared/format'
import { pages, payments } from '../../../shared/messages'
import { Notice, TextArea, TextInput } from '../../../shared/ui/form'
import { PageTitle } from '../../../shared/ui/PageTitle'
import { button, cell, primary, rowClass } from '../../housing/helpers'
import { Table } from '../../housing/shared'
import { usePageParam } from '../../residency/helpers'
import { PagedList } from '../../residency/PagedList'
import { FileField } from '../FileField'
import { FinanceDialog } from '../FinanceDialog'
import { useRequestId } from '../useRequestId'
import { attachQr, changeAccount, paymentKeys, useAccountChoices, useAccounts, useReload } from './api'
import { fileKey, imageProblem, typed, vietnamInstant } from './helpers'

type Run = ReturnType<typeof useRequestId>

export function AccountsPage() {
  const t = payments.accounts
  const [page, setPage] = usePageParam()
  const accounts = useAccounts(page)
  const [changing, setChanging] = useState(false)
  const [qrFor, setQrFor] = useState<string | null>(null)
  const [message, setMessage] = useState<string | null>(null)
  const changeRun = useRequestId()
  const qrRun = useRequestId()
  const close = useCallback(() => {
    setChanging(false)
    setQrFor(null)
  }, [])
  const saved = (text: string) => {
    close()
    setMessage(text)
  }
  const now = Date.now()

  return (
    <section>
      <PageTitle icon={Landmark} kind="rooms">
        {payments.nav.accounts}
      </PageTitle>
      <div className="mt-5 grid grid-cols-1 gap-4">
        <div>
          <button
            type="button"
            className={primary}
            onClick={() => {
              setMessage(null)
              setChanging(true)
            }}
          >
            {t.change}
          </button>
        </div>
        {message && <Notice tone="success">{message}</Notice>}
        <div className="min-w-0">
          <PagedList query={accounts} page={page} onPage={setPage} empty={t.empty}>
            {(items) => (
              <Table head={[t.bank, t.beneficiary, t.number, t.from, t.until, t.reason, t.actions]}>
                {items.map((version) => (
                  <tr key={version.id} className={rowClass}>
                    <td className={cell}>{version.bank}</td>
                    <td className={cell}>{version.beneficiary}</td>
                    <td className={`${cell} tabular-nums`}>{version.accountNumber}</td>
                    <td className={cell}>{formatDateTime(version.effectiveFrom)}</td>
                    <td className={cell}>{version.effectiveUntil ? formatDateTime(version.effectiveUntil) : '—'}</td>
                    <td className={`${cell} break-words`}>{version.reason}</td>
                    <td className={cell}>
                      {(!version.effectiveUntil || Date.parse(version.effectiveUntil) > now) && (
                        <button
                          type="button"
                          className={`${button} whitespace-nowrap`}
                          aria-label={t.qrLabel(version.accountNumber)}
                          onClick={() => {
                            setMessage(null)
                            setQrFor(version.id)
                          }}
                        >
                          {t.qr}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </Table>
            )}
          </PagedList>
        </div>
      </div>
      {changing && <AccountForm run={changeRun} onSaved={() => saved(t.saved)} onClose={close} />}
      {qrFor && <QrForm versionId={qrFor} run={qrRun} onSaved={() => saved(t.qrSaved)} onClose={close} />}
    </section>
  )
}

interface FormProps {
  run: Run
  onSaved: () => void
  onClose: () => void
}

// A few minutes ahead, in Vietnam time, as a datetime-local value.
const soon = () => new Date(Date.now() + 7 * 3_600_000 + 5 * 60_000).toISOString().slice(0, 16)

function AccountForm({ run, onSaved, onClose }: FormProps) {
  const t = payments.accounts
  // Newest first: its first item is the version this one replaces.
  const versions = useAccountChoices()
  const { reload, onConflict } = useReload()
  const [values, setValues] = useState(() => ({ bank: '', beneficiary: '', accountNumber: '', effectiveFrom: soon(), reason: '' }))
  const [local, setLocal] = useState<Record<string, string>>({})
  const set = (name: keyof typeof values) => (e: { target: { value: string } }) => setValues((v) => ({ ...v, [name]: e.target.value }))

  const check = () => {
    const found = Object.fromEntries(
      Object.entries(values)
        .filter(([, value]) => !value.trim())
        .map(([name]) => [name, pages.common.required]),
    )
    setLocal(found)
    return Object.keys(found).length === 0 && !!versions.data
  }

  const send = () => {
    const body = {
      bank: values.bank.trim(),
      beneficiary: values.beneficiary.trim(),
      accountNumber: values.accountNumber.trim(),
      effectiveFrom: vietnamInstant(values.effectiveFrom.slice(0, 10), values.effectiveFrom.slice(11)),
      reason: values.reason.trim(),
      expectedCurrentVersionId: versions.data!.items[0]?.id ?? null,
    }
    return run(body, ({ requestId }) => onConflict(changeAccount({ requestId, ...body }), paymentKeys.accounts))
  }

  return (
    <FinanceDialog
      title={t.change}
      confirmLabel={t.save}
      check={check}
      send={send}
      onDone={() => {
        reload(paymentKeys.accounts)
        onSaved()
      }}
      onClose={onClose}
    >
      {(refused) => {
        const errors = { ...refused, ...local }
        return (
          <>
            <TextInput label={t.bank} value={values.bank} error={errors.bank} onChange={set('bank')} />
            <TextInput label={t.beneficiary} value={values.beneficiary} error={errors.beneficiary} onChange={set('beneficiary')} />
            <TextInput inputMode="numeric" label={t.number} value={values.accountNumber} error={errors.accountNumber} onChange={set('accountNumber')} />
            <TextInput type="datetime-local" label={t.effectiveFrom} value={values.effectiveFrom} error={errors.effectiveFrom} onChange={set('effectiveFrom')} />
            <TextArea label={t.reason} value={values.reason} error={errors.reason} onChange={set('reason')} />
          </>
        )
      }}
    </FinanceDialog>
  )
}

function QrForm({ versionId, run, onSaved, onClose }: FormProps & { versionId: string }) {
  const t = payments.accounts
  const { onConflict } = useReload()
  const [file, setFile] = useState<File | null>(null)
  const [problem, setProblem] = useState<string | null>(null)

  const check = () => {
    const found = imageProblem(file)
    setProblem(found)
    return !found
  }

  const send = () =>
    run([versionId, fileKey(file!)], ({ requestId }) => {
      const body = new FormData()
      body.append('requestId', requestId)
      body.append('qr', typed(file!), file!.name)
      return onConflict(attachQr(versionId, body), paymentKeys.accounts)
    })

  return (
    <FinanceDialog title={t.qr} confirmLabel={t.qr} check={check} send={send} onDone={onSaved} onClose={onClose}>
      <FileField label={t.qrFile} accept="image/png,image/jpeg" file={file} onFile={setFile} error={problem} />
    </FinanceDialog>
  )
}
