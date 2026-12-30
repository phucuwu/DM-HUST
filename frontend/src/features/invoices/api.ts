import { useQuery, useQueryClient } from '@tanstack/react-query'
import { request, requestFile } from '../../api/client'
import type { MyInvoice, MyInvoiceSummary, Page, PaymentClaim, TransferInstructions } from '../../api/types'

// The student routes of modules/finance.

export const invoiceKeys = {
  list: ['invoices', 'list'] as const,
  detail: (id: string) => ['invoices', 'detail', id] as const,
}

export function useMyInvoices(page: number) {
  return useQuery({
    queryKey: [...invoiceKeys.list, page],
    queryFn: () => request<Page<MyInvoiceSummary>>('/api/me/invoices', { query: { page, size: 20, sort: 'issuedAt,desc' } }),
  })
}

export function useMyInvoice(id: string) {
  return useQuery({ queryKey: invoiceKeys.detail(id), queryFn: () => request<MyInvoice>(`/api/me/invoices/${id}`) })
}

// Not kept: an account number must not outlive the page that shows it.
export function useInstructions(id: string) {
  return useQuery({
    queryKey: ['invoices', 'instructions', id],
    queryFn: () => request<TransferInstructions>(`/api/me/invoices/${id}/transfer-instructions`),
    gcTime: 0,
  })
}

// After a claim is sent or withdrawn, and after a conflict.
export function useReloadInvoice(id: string) {
  const client = useQueryClient()
  return () => {
    void client.invalidateQueries({ queryKey: invoiceKeys.detail(id) })
    void client.invalidateQueries({ queryKey: invoiceKeys.list })
  }
}

export const submitClaim = (invoiceId: string, body: FormData) =>
  request<PaymentClaim>(`/api/me/invoices/${invoiceId}/payment-claims`, { method: 'POST', body, timeoutMs: 30_000 })

export const withdrawClaim = (claimId: string, requestId: string) =>
  request<PaymentClaim>(`/api/me/payment-claims/${claimId}/withdraw`, { method: 'POST', body: { requestId } })

export const claimEvidence = (claimId: string) => requestFile(`/api/me/payment-claims/${claimId}/evidence`)
