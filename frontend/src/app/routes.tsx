import { Route, Routes } from 'react-router'
import { ChangePasswordPage } from '../features/auth/ChangePasswordPage'
import { GateGuard, PublicOnly, RequireAuth, RequireRole } from '../features/auth/guards'
import { LoginPage } from '../features/auth/LoginPage'
import { paths } from '../features/auth/permissions'
import { ProfileStatusPage } from '../features/auth/ProfileStatusPage'
import { RegisterPage } from '../features/auth/RegisterPage'
import { useCurrentUser } from '../features/auth/useAuth'
import { StaffHomePage } from '../features/home/StaffHomePage'
import { StudentHomePage } from '../features/home/StudentHomePage'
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
              <Route path={paths.profile} element={<ProfileStatusPage />} />
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Route>
      </Route>
    </Routes>
  )
}
