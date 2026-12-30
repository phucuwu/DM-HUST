import { CalendarDays } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import type { OwnApplication, PriorityCategory, PublishedIntake } from '../../api/types'
import { formatDateTime } from '../../shared/format'
import { applications, pages, text } from '../../shared/messages'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Pager, StatusBadge } from '../../shared/ui/fields'
import { Notice } from '../../shared/ui/form'
import { LoadingState } from '../../shared/ui/LoadingState'
import { PageTitle } from '../../shared/ui/PageTitle'
import { paths } from '../auth/permissions'
import { button, primary } from '../housing/helpers'
import { applicationKeys, submitApplication, useMyApplications, usePublishedIntakes } from './api'
import { ApplicationForm } from './forms/ApplicationForm'
import { card, isActive, phaseOf, stayText } from './helpers'

const phaseTone = { upcoming: 'warning', open: 'success', closed: 'muted' } as const
const CATEGORIES: PriorityCategory[] = ['DISABILITY', 'FINANCIAL_HARDSHIP']

function IntakeCard({ intake, applied, onApply }: { intake: PublishedIntake; applied?: OwnApplication; onApply: () => void }) {
  const phase = phaseOf(intake)
  const rules = CATEGORIES.filter((c) => intake.documentRules?.[c]?.length)
  return (
    <li className={card}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="min-w-0 break-words font-medium">{intake.name}</h2>
        <StatusBadge tone={phaseTone[phase]}>{applications.intake[phase]}</StatusBadge>
      </div>
      <dl className="mt-4 grid gap-x-4 gap-y-3 sm:grid-cols-2">
        <Field label={applications.intake.window} value={applications.range(formatDateTime(intake.opensAt), formatDateTime(intake.closesAt))} />
        <Field label={applications.intake.stay} value={stayText(intake)} />
        <Field label={applications.intake.reviewDeadline} value={formatDateTime(intake.reviewDeadline)} />
        <Field label={applications.intake.allocationClosesAt} value={formatDateTime(intake.allocationClosesAt)} />
        <div className="sm:col-span-2">
          <Field label={applications.intake.eligibility} value={intake.eligibilityText} />
        </div>
        {rules.length > 0 && (
          <div className="sm:col-span-2">
            <dt className="text-xs text-muted">{applications.intake.documents}</dt>
            {rules.map((c) => (
              <dd key={c} className="mt-0.5 break-words text-sm">
                {applications.category[c]}: {intake.documentRules![c]!.join('; ')}
              </dd>
            ))}
          </div>
        )}
      </dl>
      {applied ? (
        <p className="mt-4 text-sm">
          {applications.intake.applied}{' '}
          <Link to={paths.myApplication(applied.id)} className="font-medium text-primary hover:underline">
            {applications.intake.viewApplied}
          </Link>
        </p>
      ) : (
        phase === 'open' && (
          <button type="button" className={`${primary} mt-4`} onClick={onApply}>
            {applications.intake.apply}
          </button>
        )
      )}
    </li>
  )
}

// Published intakes and the application form (AC-S2-F18-001-01 to 001-04).
export function IntakesPage() {
  const [params, setParams] = useSearchParams()
  const page = Number(params.get('page') ?? 0)
  const intakes = usePublishedIntakes(page)
  // Only to replace "Apply" by a link (analysis U3); the backend still refuses a second one.
  const mine = useMyApplications(0, 100)
  const [applyTo, setApplyTo] = useState<PublishedIntake | null>(null)
  const queryClient = useQueryClient()
  const navigate = useNavigate()

  if (applyTo) {
    return (
      <section className="max-w-3xl">
        <PageTitle icon={CalendarDays} kind="students" className="break-words">
          {applications.form.title(applyTo.name)}
        </PageTitle>
        <div className="mt-5 grid gap-4">
          <Notice tone="info">{applications.noGuarantee}</Notice>
          <div className={card}>
            <p className="mb-4 text-sm text-muted">
              {applications.intake.stay}: {stayText(applyTo)}
            </p>
            <ApplicationForm
              initial={{ stayStart: applyTo.stayStart, stayEnd: applyTo.stayEnd, preferences: null, claimsDisability: false, claimsHardship: false }}
              bounds={{ min: applyTo.stayStart, max: applyTo.stayEnd }}
              documentRules={applyTo.documentRules}
              submitLabel={applications.form.submit}
              busyLabel={applications.form.submitting}
              askDeclaration
              send={async (input) => {
                const created = await submitApplication({ ...input, intakeId: applyTo.id, declarationAccepted: true })
                await queryClient.invalidateQueries({ queryKey: applicationKeys.mine })
                await navigate(paths.myApplication(created.id), { state: { submitted: true } })
              }}
            />
          </div>
          <button type="button" className={`${button} w-fit`} onClick={() => setApplyTo(null)}>
            {applications.back}
          </button>
        </div>
      </section>
    )
  }

  return (
    <section className="max-w-3xl">
      <PageTitle icon={CalendarDays} kind="students">
        {applications.nav.intakes}
      </PageTitle>
      <div className="mt-5 grid gap-4">
        <Notice tone="info">{applications.noGuarantee}</Notice>
        {intakes.isPending ? (
          <LoadingState />
        ) : intakes.isError ? (
          <ErrorState title={pages.common.loadFailed} detail={text.checkNetwork} onRetry={() => void intakes.refetch()} />
        ) : intakes.data.items.length === 0 ? (
          <EmptyState>{applications.intake.empty}</EmptyState>
        ) : (
          <>
            <ul className="grid gap-4">
              {intakes.data.items.map((i) => (
                <IntakeCard
                  key={i.id}
                  intake={i}
                  applied={mine.data?.items.find((a) => a.intakeId === i.id && isActive(a))}
                  onApply={() => setApplyTo(i)}
                />
              ))}
            </ul>
            <Pager page={page} totalPages={intakes.data.totalPages} onPage={(p) => setParams({ page: String(p) })} />
          </>
        )}
      </div>
    </section>
  )
}
