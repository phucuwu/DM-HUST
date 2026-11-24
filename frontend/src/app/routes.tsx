import { Route, Routes } from 'react-router'
import { ChangePasswordPage } from '../features/auth/ChangePasswordPage'
import { GateGuard, PublicOnly, RequireAuth, RequireRole } from '../features/auth/guards'
import { LoginPage } from '../features/auth/LoginPage'
import { PROFILE_REVIEWER, paths, STAFF_ROLES } from '../features/auth/permissions'
import { RegisterPage } from '../features/auth/RegisterPage'
import { useCurrentUser } from '../features/auth/useAuth'
import { StaffHomePage } from '../features/home/StaffHomePage'
import { StudentHomePage } from '../features/home/StudentHomePage'
import { CorrectionRequestPage } from '../features/profile/CorrectionRequestPage'
import { HistoryPage } from '../features/profile/HistoryPage'
import { ProfilePage } from '../features/profile/ProfilePage'
import { CorrectionQueuePage } from '../features/review/CorrectionQueuePage'
import { ReviewQueuePage } from '../features/review/ReviewQueuePage'
import { SearchPage } from '../features/students/SearchPage'
import { StudentPage } from '../features/students/StudentPage'
import { AppShell } from '../shared/ui/AppShell'
import { NotFoundPage } from '../shared/ui/NotFoundPage'

function HomePage() {
  const user = useCurrentUser()
  return user.classification === 'STUDENT' ? <StudentHomePage /> : <StaffHomePage />
}

export function AppRoutes() {
  return (
    <Routes>
      <Route element={<PublicOnly />}>
        <Route path={paths.login} element={<LoginPage />} />
        <Route path={paths.register} element={<RegisterPage />} />
      </Route>

      <Route element={<RequireAuth />}>
        <Route element={<GateGuard />}>
          <Route element={<AppShell />}>
            <Route index element={<HomePage />} />
            <Route path={paths.changePassword} element={<ChangePasswordPage />} />
            <Route element={<RequireRole roles={['STUDENT']} />}>
              <Route path={paths.profile} element={<ProfilePage />} />
              <Route path={paths.correctionRequest} element={<CorrectionRequestPage />} />
              <Route path={paths.history} element={<HistoryPage />} />
            </Route>
            <Route element={<RequireRole roles={[PROFILE_REVIEWER]} />}>
              <Route path={paths.review} element={<ReviewQueuePage />} />
            </Route>
            <Route element={<RequireRole roles={['SYSTEM_ADMINISTRATOR']} />}>
              <Route path={paths.corrections} element={<CorrectionQueuePage />} />
            </Route>
            <Route element={<RequireRole roles={STAFF_ROLES} />}>
              <Route path={paths.students} element={<SearchPage />} />
              <Route path={`${paths.students}/:accountId`} element={<StudentPage />} />
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Route>
      </Route>
    </Routes>
  )
}
