import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Download } from 'lucide-react'
import { useId } from 'react'
import { ErrorCode, isApiError } from '../../api/errors'
import type { DebtReport } from '../../api/types'
import { notices } from '../../shared/messages'
import { Notice } from '../../shared/ui/form'
import { saveAs } from '../applications/files'
import { refusalText } from '../notices/helpers'
import { debtReportCsv, reportKeys, type ReportFilters } from './api'

const t = notices.report

// The CSV of the shown report (AC-S2-F26-007). Mounted anew for each shown result.
export function ExportCsv({ filters, report }: { filters: ReportFilters; report: DebtReport | undefined }) {
  const hint = useId()
  const queryClient = useQueryClient()
  const flagged = !!report && report.flags.length > 0
  const save = useMutation({
    mutationFn: async (shown: DebtReport) => {
      const content = await debtReportCsv(filters, shown)
      const time = new Date(shown.reference).toISOString().replace(/[-:]|\.\d+/g, '')
      saveAs(content, `debt-report-${time}.csv`)
    },
  })
  const changed = isApiError(save.error) && save.error.code === ErrorCode.REPORT_CHANGED

  return (
    <div className="grid justify-items-start gap-3">
      <button
        type="button"
        disabled={!report || flagged || save.isPending}
        aria-describedby={flagged ? hint : undefined}
        onClick={() => report && save.mutate(report)}
        className="inline-flex h-11 items-center gap-2 rounded-xl bg-primary bg-brand px-4 text-sm font-medium text-primary-foreground transition-[filter] hover:brightness-110 disabled:opacity-60"
      >
        <Download className="size-4" aria-hidden />
        {save.isPending ? t.exporting : t.export}
      </button>
      {flagged && (
        <p id={hint} className="text-sm text-muted">
          {t.exportDisabled}
        </p>
      )}
      {save.isError && (
        <Notice tone="danger">
          {refusalText(save.error)}
          {changed && (
            <button type="button" onClick={() => void queryClient.resetQueries({ queryKey: reportKeys.all })} className="mt-1 block min-h-9 font-medium underline">
              {t.reload}
            </button>
          )}
        </Notice>
      )}
    </div>
  )
}
