import { useEffect } from 'react'
import { Route, Routes } from 'react-router'
import { useLanguage } from '../shared/language'
import { text } from '../shared/messages'
import { ChangePasswordPage } from '../features/auth/ChangePasswordPage'
import { GateGuard, PublicOnly, RequireAuth, RequireRole } from '../features/auth/guards'
import { LoginPage } from '../features/auth/LoginPage'
import { ACCOMMODATION_STAFF_ROLES, DASHBOARD_ROLES, DIRECTORY_ROLES, FINANCE_ROLES, HISTORY_ROLES, paths, PROFILE_REVIEWER, RECORD_STAFF_ROLES, ROOM_TYPE_READERS, STAFF_ROLES } from '../features/auth/permissions'
import { RegisterPage } from '../features/auth/RegisterPage'
import { useCurrentUser } from '../features/auth/useAuth'
import { ConfirmReplacementPage } from '../features/recovery/ConfirmReplacementPage'
import { GoogleAccountPage } from '../features/google/GoogleAccountPage'
import { GoogleResultPage } from '../features/google/GoogleResultPage'
import { ForgotPasswordPage } from '../features/recovery/ForgotPasswordPage'
import { ReplacementRequestPage } from '../features/recovery/ReplacementRequestPage'
import { ResetPasswordPage } from '../features/recovery/ResetPasswordPage'
import { FinanceGate } from '../features/finance/FinanceGate'
import { StaffHomePage } from '../features/home/StaffHomePage'
import { StudentHomePage } from '../features/home/StudentHomePage'
import { AppShell } from '../shared/ui/AppShell'
import { NotFoundPage } from '../shared/ui/NotFoundPage'
import { LazyPage } from './lazyPages'
import { financePages, staffPages, studentPages } from './pageGroups'

function HomePage() {
  const user = useCurrentUser()
  return user.classification === 'STUDENT' ? <StudentHomePage /> : <StaffHomePage />
}

export function AppRoutes() {
  const lang = useLanguage() // re-render every page when the language changes (AC-S1-F11-001-01)
  useEffect(() => {
    document.title = text.appTitle
  }, [lang])
  return (
    <Routes>
      <Route element={<PublicOnly />}>
        <Route path={paths.login} element={<LoginPage />} />
        <Route path={paths.register} element={<RegisterPage />} />
      </Route>

      {/* Open to everyone, so an email link also works in a signed-in browser. */}
      <Route path={paths.forgotPassword} element={<ForgotPasswordPage />} />
      <Route path={paths.temporaryPasswordRequest} element={<ReplacementRequestPage />} />
      <Route path={paths.resetPassword} element={<ResetPasswordPage />} />
      <Route path={paths.temporaryPasswordConfirm} element={<ConfirmReplacementPage />} />
      <Route path={paths.googleResult} element={<GoogleResultPage />} />

      <Route element={<RequireAuth />}>
        <Route element={<GateGuard />}>
          <Route element={<AppShell />}>
            <Route index element={<HomePage />} />
            <Route path={paths.changePassword} element={<ChangePasswordPage />} />
            <Route path={paths.googleAccount} element={<GoogleAccountPage />} />
            <Route element={<RequireRole roles={['STUDENT']} />}>
              <Route path={paths.profile} element={<LazyPage group={studentPages} name="ProfilePage" />} />
              <Route path={paths.correctionRequest} element={<LazyPage group={studentPages} name="CorrectionRequestPage" />} />
              <Route path={paths.history} element={<LazyPage group={studentPages} name="HistoryPage" />} />
              <Route path={paths.documents} element={<LazyPage group={studentPages} name="DocumentsPage" />} />
              <Route path={paths.intakes} element={<LazyPage group={studentPages} name="IntakesPage" />} />
              <Route path={paths.myApplications} element={<LazyPage group={studentPages} name="MyApplicationsPage" />} />
              <Route path={`${paths.myApplications}/:applicationId`} element={<LazyPage group={studentPages} name="MyApplicationPage" />} />
              <Route path={paths.myInvoices} element={<LazyPage group={studentPages} name="InvoiceListPage" />} />
              <Route path={`${paths.myInvoices}/:invoiceId`} element={<LazyPage group={studentPages} name="MyInvoicePage" />} />
              <Route path={paths.myRoom} element={<LazyPage group={studentPages} name="MyRoomPage" />} />
              <Route path={`${paths.myRoom}/:assignmentId`} element={<LazyPage group={studentPages} name="MyAssignmentPage" />} />
            </Route>
            <Route element={<RequireRole roles={[PROFILE_REVIEWER]} />}>
              <Route path={paths.review} element={<LazyPage group={staffPages} name="ReviewQueuePage" />} />
            </Route>
            <Route element={<RequireRole roles={['SYSTEM_ADMINISTRATOR']} />}>
              <Route path={paths.corrections} element={<LazyPage group={staffPages} name="CorrectionQueuePage" />} />
              <Route path={paths.staffAccounts} element={<LazyPage group={staffPages} name="StaffAccountsPage" />} />
            </Route>
            <Route element={<RequireRole roles={STAFF_ROLES} />}>
              <Route path={paths.students} element={<LazyPage group={staffPages} name="SearchPage" />} />
              <Route path={`${paths.students}/:accountId`} element={<LazyPage group={staffPages} name="StudentPage" />} />
            </Route>
            <Route element={<RequireRole roles={DIRECTORY_ROLES} />}>
              <Route path={paths.buildings} element={<LazyPage group={staffPages} name="BuildingsPage" />} />
              <Route path={`${paths.buildings}/:buildingId`} element={<LazyPage group={staffPages} name="BuildingPage" />} />
              <Route path={paths.rooms} element={<LazyPage group={staffPages} name="RoomsPage" />} />
              <Route path={`${paths.rooms}/:roomId`} element={<LazyPage group={staffPages} name="RoomPage" />} />
            </Route>
            <Route element={<RequireRole roles={ROOM_TYPE_READERS} />}>
              <Route path={paths.roomTypes} element={<LazyPage group={staffPages} name="RoomTypesPage" />} />
              <Route path={`${paths.roomTypes}/:roomTypeId`} element={<LazyPage group={staffPages} name="RoomTypePage" />} />
            </Route>
            <Route element={<RequireRole roles={ACCOMMODATION_STAFF_ROLES} />}>
              <Route path={paths.intakeAdmin} element={<LazyPage group={staffPages} name="IntakeAdminPage" />} />
              <Route path={`${paths.intakeAdmin}/:intakeId`} element={<LazyPage group={staffPages} name="IntakeAdminDetail" />} />
              <Route path={paths.reviewList} element={<LazyPage group={staffPages} name="ReviewListPage" />} />
              <Route path={`${paths.reviewList}/:applicationId`} element={<LazyPage group={staffPages} name="ReviewDetailPage" />} />
              <Route path={paths.appeals} element={<LazyPage group={staffPages} name="AppealsPage" />} />
              <Route path={paths.allocation} element={<LazyPage group={staffPages} name="AllocationPage" />} />
              <Route path={paths.assignments} element={<LazyPage group={staffPages} name="AssignmentsPage" />} />
              <Route path={`${paths.assignments}/:assignmentId`} element={<LazyPage group={staffPages} name="AssignmentPage" />} />
              <Route path={paths.cancellationRequests} element={<LazyPage group={staffPages} name="CancellationRequestsPage" />} />
              <Route path={paths.workLists} element={<LazyPage group={staffPages} name="WorkListsPage" />} />
              <Route path={paths.clearances} element={<LazyPage group={staffPages} name="ClearancesPage" />} />
              <Route path={paths.buildingAccess} element={<LazyPage group={staffPages} name="BuildingAccessPage" />} />
            </Route>
            <Route element={<RequireRole roles={FINANCE_ROLES} />}>
              <Route element={<FinanceGate />}>
                <Route path={paths.monthClose} element={<LazyPage group={financePages} name="MonthClosePage" />} />
                <Route path={paths.meters} element={<LazyPage group={financePages} name="MetersPage" />} />
                <Route path={`${paths.meters}/:meterId`} element={<LazyPage group={financePages} name="MeterPage" />} />
                <Route path={paths.readings} element={<LazyPage group={financePages} name="ReadingsPage" />} />
                <Route path={`${paths.readings}/nhap/:importId`} element={<LazyPage group={financePages} name="ImportPage" />} />
                <Route path={`${paths.readings}/:readingId`} element={<LazyPage group={financePages} name="ReadingPage" />} />
                <Route path={paths.invoices} element={<LazyPage group={financePages} name="InvoicesPage" />} />
                <Route path={`${paths.invoices}/:invoiceId`} element={<LazyPage group={financePages} name="InvoicePage" />} />
                <Route path={`${paths.results}/:resultId`} element={<LazyPage group={financePages} name="ResultPage" />} />
                <Route path={paths.claimQueue} element={<LazyPage group={financePages} name="ClaimQueuePage" />} />
                <Route path={paths.receiptExceptions} element={<LazyPage group={financePages} name="ExceptionsPage" />} />
                <Route path={paths.receivingAccounts} element={<LazyPage group={financePages} name="AccountsPage" />} />
              </Route>
            </Route>
            <Route element={<RequireRole roles={DASHBOARD_ROLES} />}>
              <Route path={paths.occupancy} element={<LazyPage group={staffPages} name="OccupancyPage" />} />
            </Route>
            <Route element={<RequireRole roles={HISTORY_ROLES} />}>
              <Route path={paths.roomHistory} element={<LazyPage group={staffPages} name="RoomHistoryPage" />} />
            </Route>
            {/* S2-F26 */}
            <Route element={<RequireRole roles={['STUDENT']} />}>
              <Route path={paths.notices} element={<LazyPage group={studentPages} name="NoticesPage" />} />
            </Route>
            <Route element={<RequireRole roles={RECORD_STAFF_ROLES} />}>
              <Route path={paths.noticeFailures} element={<LazyPage group={staffPages} name="FailuresPage" />} />
              <Route path={paths.auditHistory} element={<LazyPage group={staffPages} name="AuditHistoryPage" />} />
            </Route>
            <Route element={<RequireRole roles={['FINANCE_STAFF']} />}>
              <Route path={paths.debtReport} element={<LazyPage group={financePages} name="DebtReportPage" />} />
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Route>
      </Route>
    </Routes>
  )
}
