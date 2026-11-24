import { Route, Routes } from 'react-router'
import { GateGuard, PublicOnly, RequireAuth, RequireRole } from '../features/auth/guards'
import { paths } from '../features/auth/permissions'
import { AppShell } from '../shared/ui/AppShell'
import { NotFoundPage } from '../shared/ui/NotFoundPage'
import { Placeholder } from './Placeholder'

// Pages are placeholders until their story is built (tasks.md Phase 3 to 7).
export function AppRoutes() {
  return (
    <Routes>
      <Route element={<PublicOnly />}>
        <Route path={paths.login} element={<Placeholder title="Đăng nhập" />} />
        <Route path={paths.register} element={<Placeholder title="Đăng ký" />} />
      </Route>

      <Route element={<RequireAuth />}>
        <Route element={<GateGuard />}>
          <Route element={<AppShell />}>
            <Route index element={<Placeholder title="Trang chủ" />} />
            <Route path={paths.changePassword} element={<Placeholder title="Đổi mật khẩu" />} />
            <Route element={<RequireRole roles={['STUDENT']} />}>
              <Route path={paths.profile} element={<Placeholder title="Hồ sơ của tôi" />} />
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Route>
      </Route>
    </Routes>
  )
}
