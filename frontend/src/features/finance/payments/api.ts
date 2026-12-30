import { useQuery, useQueryClient, type QueryKey } from '@tanstack/react-query'
import { isApiError } from '../../../api/errors'
import type { ClaimDecision, Invoice, Page, PostingCorrection, QrAttachment, QueueClaim, ReceiptException, ReceivingVersion, StudentProfileView } from '../../../api/types'
import { request } from '../../../api/client'
import { finance, financeFile, post } from '../api'

// The Finance routes of S2-F28.

export const paymentKeys = {
  claims: ['payments', 'claims'] as const,
  invoice: ['payments', 'invoice'] as const,
  exceptions: ['payments', 'exceptions'] as const,
  accounts: ['payments', 'accounts'] as const,
}

// Reads that only fill in a page or a choice list: they do not count as the user's activity.
const quiet = { background: true, noGateEvent: true }
const list = <T>(path: string, sort: string, page: number, size: number, background = false) =>
  finance<Page<T>>(path, { query: { page, size, sort }, ...(background && quiet) })

export const useClaims = (page: number) =>
  useQuery({ queryKey: [...paymentKeys.claims, page], queryFn: () => list<QueueClaim>('/payment-claims', 'submittedAt,asc', page, 20) })

export const useExceptions = (page: number) =>
  useQuery({ queryKey: [...paymentKeys.exceptions, page], queryFn: () => list<ReceiptException>('/receipt-exceptions', 'openedAt,desc', page, 20) })

export const useAccounts = (page: number) =>
  useQuery({ queryKey: [...paymentKeys.accounts, page], queryFn: () => list<ReceivingVersion>('/receiving-instructions', 'effectiveFrom,desc', page, 20) })

// Every record, to choose from: money must be able to reach the newest claim too.
async function all<T extends { id: string }>(path: string, sort: string) {
  const found = new Map<string, T>()
  for (let page = 0, pages = 1; page < pages; page++) {
    const next = await list<T>(path, sort, page, 100, true)
    next.items.forEach((item) => found.set(item.id, item))
    pages = next.totalPages
  }
  return { items: [...found.values()] }
}

export const useClaimChoices = () =>
  useQuery({ queryKey: [...paymentKeys.claims, 'choices'], queryFn: () => all<QueueClaim>('/payment-claims', 'submittedAt,asc') })

export const useExceptionChoices = () =>
  useQuery({ queryKey: [...paymentKeys.exceptions, 'choices'], queryFn: () => all<ReceiptException>('/receipt-exceptions', 'openedAt,desc') })

export const useAccountChoices = () =>
  useQuery({ queryKey: [...paymentKeys.accounts, 'choices'], queryFn: () => all<ReceivingVersion>('/receiving-instructions', 'effectiveFrom,desc') })

export const useClaimInvoice = (id: string) =>
  useQuery({ queryKey: [...paymentKeys.invoice, id], queryFn: () => finance<Invoice>(`/invoices/${id}`, quiet), enabled: !!id })

export const useClaimStudent = (id: string) =>
  useQuery({ queryKey: ['payments', 'student', id], queryFn: () => request<StudentProfileView>(`/api/students/${id}`, quiet), enabled: !!id })

// Every 409 reads the lists again.
export function useReload() {
  const client = useQueryClient()
  const reload = (...keys: QueryKey[]) => keys.forEach((queryKey) => void client.invalidateQueries({ queryKey }))
  const onConflict = <T>(call: Promise<T>, ...keys: QueryKey[]) =>
    call.catch((cause: unknown) => {
      if (isApiError(cause) && cause.status === 409) reload(...keys)
      throw cause
    })
  return { reload, onConflict }
}

export const claimEvidence = (id: string) => financeFile(`/payment-claims/${id}/evidence`)
export const bankEvidence = (receiptId: string) => financeFile(`/receipts/${receiptId}/bank-evidence`)

export const rejectClaim = (id: string, requestId: string, reason: string) =>
  post<ClaimDecision>(`/payment-claims/${id}/reject`, { requestId, reason })

export const confirmClaim = (id: string, body: FormData | { requestId: string; exceptionId: string }) =>
  finance<ClaimDecision>(`/payment-claims/${id}/confirm`, { method: 'POST', body, timeoutMs: 30_000 })

export const registerException = (body: FormData) =>
  finance<ReceiptException>('/receipt-exceptions', { method: 'POST', body, timeoutMs: 30_000 })

export const correctPosting = (id: string, body: { requestId: string; reason: string; targetClaimId?: string }) =>
  post<PostingCorrection>(`/postings/${id}/correct`, body)

export const changeAccount = (body: object) => post<ReceivingVersion>('/receiving-instructions', body)

export const attachQr = (versionId: string, body: FormData) =>
  finance<QrAttachment>(`/receiving-instructions/${versionId}/qr`, { method: 'PUT', body, timeoutMs: 30_000 })
