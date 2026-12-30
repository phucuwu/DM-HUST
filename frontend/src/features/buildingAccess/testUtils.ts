import { screen } from '@testing-library/react'
import { openStaff } from '../staffAccounts/testUtils'

export const STAFF = 'huy.dq@ktx.hust.edu.vn'
export const HUY = 'b2e1d3c5-0002-4000-8000-000000000102'
export const BINH = 'b2e1d3c5-0006-4000-8000-000000000106'

export const openAccess = (path = '/phan-cong-toa-nha', email = STAFF) => openStaff(path, email)

export const rowOf = (name: string) => screen.getByRole('cell', { name }).closest('tr')!
