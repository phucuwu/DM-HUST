import { useEffect } from 'react'
import { Route, Routes } from 'react-router'
import { useLanguage } from '../shared/language'
import { text } from '../shared/messages'
import { ChangePasswordPage } from '../features/auth/ChangePasswordPage'
import { GateGuard, PublicOnly, RequireAuth, RequireRole } from '../features/auth/guards'
import { LoginPage } from '../features/auth/LoginPage'
import { ACCOMMODATION_STAFF_ROLES, DASHBOARD_ROLES, DIRECTORY_ROLES, FINANCE_ROLES, HISTORY_ROLES, paths, PROFILE_REVIEWER, RECORD_STAFF_ROLES, ROOM_TYPE_READERS, STAFF_ROLES } from '../features/auth/permissions'
import { AccountsPage } from '../features/finance/payments/AccountsPage'
import { ClaimQueuePage } from '../features/finance/payments/ClaimQueuePage'
import { ExceptionsPage } from '../features/finance/payments/ExceptionsPage'
import { InvoiceListPage } from '../features/invoices/InvoiceListPage'
import { InvoicePage as MyInvoicePage } from '../features/invoices/InvoicePage'
import { DocumentsPage } from '../features/applications/DocumentsPage'
import { IntakesPage } from '../features/applications/IntakesPage'
import { MyApplicationPage } from '../features/applications/MyApplicationPage'
import { MyApplicationsPage } from '../features/applications/MyApplicationsPage'
import { AppealsPage } from '../features/applications/staff/AppealsPage'
import { IntakeAdminDetail } from '../features/applications/staff/IntakeAdminDetail'
import { IntakeAdminPage } from '../features/applications/staff/IntakeAdminPage'
import { ReviewDetailPage } from '../features/applications/staff/ReviewDetailPage'
import { ReviewListPage } from '../features/applications/staff/ReviewListPage'
import { BuildingPage } from '../features/housing/BuildingPage'
import { BuildingsPage } from '../features/housing/BuildingsPage'
import { OccupancyPage } from '../features/housing/OccupancyPage'
import { RoomHistoryPage } from '../features/housing/RoomHistoryPage'
import { RoomPage } from '../features/housing/RoomPage'
import { RoomsPage } from '../features/housing/RoomsPage'
import { RoomTypePage } from '../features/housing/RoomTypePage'
import { RoomTypesPage } from '../features/housing/RoomTypesPage'
import { RegisterPage } from '../features/auth/RegisterPage'
import { useCurrentUser } from '../features/auth/useAuth'
import { MyAssignmentPage } from '../features/residency/MyAssignmentPage'
import { MyRoomPage } from '../features/residency/MyRoomPage'
import { ConfirmReplacementPage } from '../features/recovery/ConfirmReplacementPage'
import { GoogleAccountPage } from '../features/google/GoogleAccountPage'
import { GoogleResultPage } from '../features/google/GoogleResultPage'
import { ForgotPasswordPage } from '../features/recovery/ForgotPasswordPage'
import { ReplacementRequestPage } from '../features/recovery/ReplacementRequestPage'
import { ResetPasswordPage } from '../features/recovery/ResetPasswordPage'
import { AllocationPage } from '../features/residency/staff/AllocationPage'
import { AssignmentPage } from '../features/residency/staff/AssignmentPage'
import { AssignmentsPage } from '../features/residency/staff/AssignmentsPage'
import { CancellationRequestsPage } from '../features/residency/staff/CancellationRequestsPage'
import { ClearancesPage } from '../features/residency/staff/ClearancesPage'
import { WorkListsPage } from '../features/residency/staff/WorkListsPage'
import { FailuresPage } from '../features/notices/FailuresPage'
import { NoticesPage } from '../features/notices/NoticesPage'
import { DebtReportPage } from '../features/reports/DebtReportPage'
import { AuditHistoryPage } from '../features/audit/AuditHistoryPage'
import { FinanceGate } from '../features/finance/FinanceGate'
import { ImportPage } from '../features/finance/ImportPage'
import { InvoicePage } from '../features/finance/InvoicePage'
import { InvoicesPage } from '../features/finance/InvoicesPage'
import { ResultPage } from '../features/finance/ResultPage'
import { MeterPage } from '../features/finance/MeterPage'
import { MetersPage } from '../features/finance/MetersPage'
import { MonthClosePage } from '../features/finance/MonthClosePage'
import { ReadingPage } from '../features/finance/ReadingPage'
import { ReadingsPage } from '../features/finance/ReadingsPage'
import { StaffHomePage } from '../features/home/StaffHomePage'
import { StudentHomePage } from '../features/home/StudentHomePage'
import { CorrectionRequestPage } from '../features/profile/CorrectionRequestPage'
import { HistoryPage } from '../features/profile/HistoryPage'
import { ProfilePage } from '../features/profile/ProfilePage'
import { CorrectionQueuePage } from '../features/review/CorrectionQueuePage'
import { ReviewQueuePage } from '../features/review/ReviewQueuePage'
import { SearchPage } from '../features/students/SearchPage'
import { StudentPage } from '../features/students/StudentPage'
import { BuildingAccessPage } from '../features/buildingAccess/BuildingAccessPage'
import { StaffAccountsPage } from '../features/staffAccounts/StaffAccountsPage'
import { AppShell } from '../shared/ui/AppShell'
import { NotFoundPage } from '../shared/ui/NotFoundPage'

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
              <Route path={paths.profile} element={<ProfilePage />} />
              <Route path={paths.correctionRequest} element={<CorrectionRequestPage />} />
              <Route path={paths.history} element={<HistoryPage />} />
              <Route path={paths.documents} element={<DocumentsPage />} />
              <Route path={paths.intakes} element={<IntakesPage />} />
              <Route path={paths.myApplications} element={<MyApplicationsPage />} />
              <Route path={`${paths.myApplications}/:applicationId`} element={<MyApplicationPage />} />
              <Route path={paths.myInvoices} element={<InvoiceListPage />} />
              <Route path={`${paths.myInvoices}/:invoiceId`} element={<MyInvoicePage />} />
              <Route path={paths.myRoom} element={<MyRoomPage />} />
              <Route path={`${paths.myRoom}/:assignmentId`} element={<MyAssignmentPage />} />
            </Route>
            <Route element={<RequireRole roles={[PROFILE_REVIEWER]} />}>
              <Route path={paths.review} element={<ReviewQueuePage />} />
            </Route>
            <Route element={<RequireRole roles={['SYSTEM_ADMINISTRATOR']} />}>
              <Route path={paths.corrections} element={<CorrectionQueuePage />} />
              <Route path={paths.staffAccounts} element={<StaffAccountsPage />} />
            </Route>
            <Route element={<RequireRole roles={STAFF_ROLES} />}>
              <Route path={paths.students} element={<SearchPage />} />
              <Route path={`${paths.students}/:accountId`} element={<StudentPage />} />
            </Route>
            <Route element={<RequireRole roles={DIRECTORY_ROLES} />}>
              <Route path={paths.buildings} element={<BuildingsPage />} />
              <Route path={`${paths.buildings}/:buildingId`} element={<BuildingPage />} />
              <Route path={paths.rooms} element={<RoomsPage />} />
              <Route path={`${paths.rooms}/:roomId`} element={<RoomPage />} />
            </Route>
            <Route element={<RequireRole roles={ROOM_TYPE_READERS} />}>
              <Route path={paths.roomTypes} element={<RoomTypesPage />} />
              <Route path={`${paths.roomTypes}/:roomTypeId`} element={<RoomTypePage />} />
            </Route>
            <Route element={<RequireRole roles={ACCOMMODATION_STAFF_ROLES} />}>
              <Route path={paths.intakeAdmin} element={<IntakeAdminPage />} />
              <Route path={`${paths.intakeAdmin}/:intakeId`} element={<IntakeAdminDetail />} />
              <Route path={paths.reviewList} element={<ReviewListPage />} />
              <Route path={`${paths.reviewList}/:applicationId`} element={<ReviewDetailPage />} />
              <Route path={paths.appeals} element={<AppealsPage />} />
              <Route path={paths.allocation} element={<AllocationPage />} />
              <Route path={paths.assignments} element={<AssignmentsPage />} />
              <Route path={`${paths.assignments}/:assignmentId`} element={<AssignmentPage />} />
              <Route path={paths.cancellationRequests} element={<CancellationRequestsPage />} />
              <Route path={paths.workLists} element={<WorkListsPage />} />
              <Route path={paths.clearances} element={<ClearancesPage />} />
              <Route path={paths.buildingAccess} element={<BuildingAccessPage />} />
            </Route>
            <Route element={<RequireRole roles={FINANCE_ROLES} />}>
              <Route element={<FinanceGate />}>
                <Route path={paths.monthClose} element={<MonthClosePage />} />
                <Route path={paths.meters} element={<MetersPage />} />
                <Route path={`${paths.meters}/:meterId`} element={<MeterPage />} />
                <Route path={paths.readings} element={<ReadingsPage />} />
                <Route path={`${paths.readings}/nhap/:importId`} element={<ImportPage />} />
                <Route path={`${paths.readings}/:readingId`} element={<ReadingPage />} />
                <Route path={paths.invoices} element={<InvoicesPage />} />
                <Route path={`${paths.invoices}/:invoiceId`} element={<InvoicePage />} />
                <Route path={`${paths.results}/:resultId`} element={<ResultPage />} />
                <Route path={paths.claimQueue} element={<ClaimQueuePage />} />
                <Route path={paths.receiptExceptions} element={<ExceptionsPage />} />
                <Route path={paths.receivingAccounts} element={<AccountsPage />} />
              </Route>
            </Route>
            <Route element={<RequireRole roles={DASHBOARD_ROLES} />}>
              <Route path={paths.occupancy} element={<OccupancyPage />} />
            </Route>
            <Route element={<RequireRole roles={HISTORY_ROLES} />}>
              <Route path={paths.roomHistory} element={<RoomHistoryPage />} />
            </Route>
            {/* S2-F26 */}
            <Route element={<RequireRole roles={['STUDENT']} />}>
              <Route path={paths.notices} element={<NoticesPage />} />
            </Route>
            <Route element={<RequireRole roles={RECORD_STAFF_ROLES} />}>
              <Route path={paths.noticeFailures} element={<FailuresPage />} />
              <Route path={paths.auditHistory} element={<AuditHistoryPage />} />
            </Route>
            <Route element={<RequireRole roles={['FINANCE_STAFF']} />}>
              <Route path={paths.debtReport} element={<DebtReportPage />} />
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Route>
      </Route>
    </Routes>
  )
}
