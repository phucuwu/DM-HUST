import { screen } from '@testing-library/react'
import { financeData } from '../../mocks/finance'
import { accounts } from '../../mocks/fixtures'
import { open } from './testUtils'

const idOf = (email: string) => accounts.find((a) => a.me.email === email)!.me.accountId
export const AN = idOf('an.nv213001@sis.hust.edu.vn')
export const CHAU = idOf('chau.lm214502@sis.hust.edu.vn')
const NAMES: Record<string, RegExp> = { [AN]: /Nguyễn Văn An/, [CHAU]: /Lê Minh Châu/ }

// The month close page with a month typed in; the mock takes 10/12/2026 as today.
export async function chooseMonth(month: string) {
  financeData.clock = '2026-12-10T02:00:00Z'
  const app = open('/tai-chinh/chot-thang')
  await app.user.type(await screen.findByLabelText('Tháng tính tiền'), month)
  return app
}

export async function prepareBatch(students: string[], month = '2026-11') {
  const app = await chooseMonth(month)
  for (const id of students) await app.user.click(await screen.findByRole('checkbox', { name: NAMES[id] }))
  await app.user.click(screen.getByRole('button', { name: 'Tính thử' }))
  return app
}
