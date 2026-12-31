import { lazy, Suspense, useEffect, type ComponentType } from 'react'
import { Outlet, Route, Routes } from 'react-router'
import { useLanguage } from '../shared/language'
import { text } from '../shared/messages'
import { GateGuard, PublicOnly, RequireAuth, RequireRole } from '../features/auth/guards'
import { LoginPage } from '../features/auth/LoginPage'
import { ACCOMMODATION_STAFF_ROLES, DASHBOARD_ROLES, DIRECTORY_ROLES, FINANCE_ROLES, HISTORY_ROLES, paths, PROFILE_REVIEWER, RECORD_STAFF_ROLES, ROOM_TYPE_READERS, STAFF_ROLES } from '../features/auth/permissions'
import { useCurrentUser } from '../features/auth/useAuth'
import { LoadingState } from '../shared/ui/LoadingState'

function lazyPage<K extends string>(loader: () => Promise<Record<K, ComponentType>>, name: K) {
  return lazy(() => loader().then((module) => ({ default: module[name] })))
}

const AppShell = lazyPage(() => import('../shared/ui/AppShell'), 'AppShell')
const FinanceGate = lazyPage(() => import('../features/finance/FinanceGate'), 'FinanceGate')
const NotFoundPage = lazyPage(() => import('../shared/ui/NotFoundPage'), 'NotFoundPage')
const ChangePasswordPage = lazyPage(() => import('../features/auth/ChangePasswordPage'), 'ChangePasswordPage')
const RegisterPage = lazyPage(() => import('../features/auth/RegisterPage'), 'RegisterPage')

// Account recovery and Google sign-in result
const ForgotPasswordPage = lazyPage(() => import('../features/recovery/ForgotPasswordPage'), 'ForgotPasswordPage')
const ReplacementRequestPage = lazyPage(() => import('../features/recovery/ReplacementRequestPage'), 'ReplacementRequestPage')
const ResetPasswordPage = lazyPage(() => import('../features/recovery/ResetPasswordPage'), 'ResetPasswordPage')
const ConfirmReplacementPage = lazyPage(() => import('../features/recovery/ConfirmReplacementPage'), 'ConfirmReplacementPage')
const GoogleResultPage = lazyPage(() => import('../features/google/GoogleResultPage'), 'GoogleResultPage')
const GoogleAccountPage = lazyPage(() => import('../features/google/GoogleAccountPage'), 'GoogleAccountPage')

// Home
const StaffHomePage = lazyPage(() => import('../features/home/StaffHomePage'), 'StaffHomePage')
const StudentHomePage = lazyPage(() => import('../features/home/StudentHomePage'), 'StudentHomePage')

// Profile, review, and student directory
const ProfilePage = lazyPage(() => import('../features/profile/ProfilePage'), 'ProfilePage')
const CorrectionRequestPage = lazyPage(() => import('../features/profile/CorrectionRequestPage'), 'CorrectionRequestPage')
const HistoryPage = lazyPage(() => import('../features/profile/HistoryPage'), 'HistoryPage')
const ReviewQueuePage = lazyPage(() => import('../features/review/ReviewQueuePage'), 'ReviewQueuePage')
const CorrectionQueuePage = lazyPage(() => import('../features/review/CorrectionQueuePage'), 'CorrectionQueuePage')
const SearchPage = lazyPage(() => import('../features/students/SearchPage'), 'SearchPage')
const StudentPage = lazyPage(() => import('../features/students/StudentPage'), 'StudentPage')

// Housing
const BuildingsPage = lazyPage(() => import('../features/housing/BuildingsPage'), 'BuildingsPage')
const BuildingPage = lazyPage(() => import('../features/housing/BuildingPage'), 'BuildingPage')
const RoomsPage = lazyPage(() => import('../features/housing/RoomsPage'), 'RoomsPage')
const RoomPage = lazyPage(() => import('../features/housing/RoomPage'), 'RoomPage')
const RoomTypesPage = lazyPage(() => import('../features/housing/RoomTypesPage'), 'RoomTypesPage')
const RoomTypePage = lazyPage(() => import('../features/housing/RoomTypePage'), 'RoomTypePage')
const OccupancyPage = lazyPage(() => import('../features/housing/OccupancyPage'), 'OccupancyPage')
const RoomHistoryPage = lazyPage(() => import('../features/housing/RoomHistoryPage'), 'RoomHistoryPage')

// Applications
const DocumentsPage = lazyPage(() => import('../features/applications/DocumentsPage'), 'DocumentsPage')
const IntakesPage = lazyPage(() => import('../features/applications/IntakesPage'), 'IntakesPage')
const MyApplicationsPage = lazyPage(() => import('../features/applications/MyApplicationsPage'), 'MyApplicationsPage')
const MyApplicationPage = lazyPage(() => import('../features/applications/MyApplicationPage'), 'MyApplicationPage')
const IntakeAdminPage = lazyPage(() => import('../features/applications/staff/IntakeAdminPage'), 'IntakeAdminPage')
const IntakeAdminDetail = lazyPage(() => import('../features/applications/staff/IntakeAdminDetail'), 'IntakeAdminDetail')
const ReviewListPage = lazyPage(() => import('../features/applications/staff/ReviewListPage'), 'ReviewListPage')
const ReviewDetailPage = lazyPage(() => import('../features/applications/staff/ReviewDetailPage'), 'ReviewDetailPage')
const AppealsPage = lazyPage(() => import('../features/applications/staff/AppealsPage'), 'AppealsPage')

// Residency
const MyRoomPage = lazyPage(() => import('../features/residency/MyRoomPage'), 'MyRoomPage')
const MyAssignmentPage = lazyPage(() => import('../features/residency/MyAssignmentPage'), 'MyAssignmentPage')
const AllocationPage = lazyPage(() => import('../features/residency/staff/AllocationPage'), 'AllocationPage')
const AssignmentsPage = lazyPage(() => import('../features/residency/staff/AssignmentsPage'), 'AssignmentsPage')
const AssignmentPage = lazyPage(() => import('../features/residency/staff/AssignmentPage'), 'AssignmentPage')
const CancellationRequestsPage = lazyPage(() => import('../features/residency/staff/CancellationRequestsPage'), 'CancellationRequestsPage')
const WorkListsPage = lazyPage(() => import('../features/residency/staff/WorkListsPage'), 'WorkListsPage')
const ClearancesPage = lazyPage(() => import('../features/residency/staff/ClearancesPage'), 'ClearancesPage')

// Staff accounts and building access
const StaffAccountsPage = lazyPage(() => import('../features/staffAccounts/StaffAccountsPage'), 'StaffAccountsPage')
const BuildingAccessPage = lazyPage(() => import('../features/buildingAccess/BuildingAccessPage'), 'BuildingAccessPage')

// Notices, reports, and audit
const NoticesPage = lazyPage(() => import('../features/notices/NoticesPage'), 'NoticesPage')
const FailuresPage = lazyPage(() => import('../features/notices/FailuresPage'), 'FailuresPage')
const DebtReportPage = lazyPage(() => import('../features/reports/DebtReportPage'), 'DebtReportPage')
const AuditHistoryPage = lazyPage(() => import('../features/audit/AuditHistoryPage'), 'AuditHistoryPage')

// Finance, billing, and payments
const MonthClosePage = lazyPage(() => import('../features/finance/MonthClosePage'), 'MonthClosePage')
const MetersPage = lazyPage(() => import('../features/finance/MetersPage'), 'MetersPage')
const MeterPage = lazyPage(() => import('../features/finance/MeterPage'), 'MeterPage')
const ReadingsPage = lazyPage(() => import('../features/finance/ReadingsPage'), 'ReadingsPage')
const ImportPage = lazyPage(() => import('../features/finance/ImportPage'), 'ImportPage')
const ReadingPage = lazyPage(() => import('../features/finance/ReadingPage'), 'ReadingPage')
const InvoicesPage = lazyPage(() => import('../features/finance/InvoicesPage'), 'InvoicesPage')
const InvoicePage = lazyPage(() => import('../features/finance/InvoicePage'), 'InvoicePage')
const ResultPage = lazyPage(() => import('../features/finance/ResultPage'), 'ResultPage')
const ClaimQueuePage = lazyPage(() => import('../features/finance/payments/ClaimQueuePage'), 'ClaimQueuePage')
const ExceptionsPage = lazyPage(() => import('../features/finance/payments/ExceptionsPage'), 'ExceptionsPage')
const AccountsPage = lazyPage(() => import('../features/finance/payments/AccountsPage'), 'AccountsPage')

// Student invoices
const InvoiceListPage = lazyPage(() => import('../features/invoices/InvoiceListPage'), 'InvoiceListPage')
const MyInvoicePage = lazyPage(() => import('../features/invoices/InvoicePage'), 'InvoicePage')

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
        <Route
          path={paths.register}
          element={
            <Suspense fallback={<LoadingState fullPage />}>
              <RegisterPage />
            </Suspense>
          }
        />
      </Route>

      {/* Open to everyone, so an email link also works in a signed-in browser. */}
      <Route element={<Suspense fallback={<LoadingState fullPage />}><Outlet /></Suspense>}>
        <Route path={paths.forgotPassword} element={<ForgotPasswordPage />} />
        <Route path={paths.temporaryPasswordRequest} element={<ReplacementRequestPage />} />
        <Route path={paths.resetPassword} element={<ResetPasswordPage />} />
        <Route path={paths.temporaryPasswordConfirm} element={<ConfirmReplacementPage />} />
        <Route path={paths.googleResult} element={<GoogleResultPage />} />
      </Route>

      <Route element={<RequireAuth />}>
        <Route element={<GateGuard />}>
          <Route
            element={
              <Suspense fallback={<LoadingState fullPage />}>
                <AppShell />
              </Suspense>
            }
          >
            <Route element={<Suspense fallback={<LoadingState />}><Outlet /></Suspense>}>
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
      </Route>
    </Routes>
  )
}
