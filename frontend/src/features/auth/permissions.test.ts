import { describe, expect, it } from 'vitest'
import type { Me } from '../../api/types'
import { canAccess, gateFor, homeFor, navFor } from './permissions'
import { loginPath, pathAfterSignIn, safeReturnTo } from './returnTo'

const base: Me = {
  accountId: 'a',
  email: 'a@x.vn',
  classification: 'STUDENT',
  fullName: 'Nguyễn Văn An',
  roles: ['STUDENT'],
  mustChangePassword: false,
  profileStatus: 'APPROVED',
}
const staff: Me = { ...base, classification: 'STAFF', roles: ['HOUSING_MANAGER'], profileStatus: null }

describe('gates', () => {
  it('a temporary password closes everything but change password', () => {
    const me = { ...staff, mustChangePassword: true }
    expect(gateFor(me)).toBe('password')
    expect(homeFor(me)).toBe('/doi-mat-khau')
    expect(navFor(me)).toEqual([])
  })

  it('a student without an approved profile only gets the profile page', () => {
    for (const status of ['NOT_SUBMITTED', 'PENDING', 'REJECTED'] as const) {
      const me = { ...base, profileStatus: status }
      expect(gateFor(me)).toBe('profile')
      expect(homeFor(me)).toBe('/ho-so')
      expect(navFor(me).map((i) => i.to)).toEqual(['/ho-so'])
    }
  })

  it('staff are never subject to profile approval', () => {
    expect(gateFor(staff)).toBeNull()
  })
})

describe('roles', () => {
  it('only students open the profile page', () => {
    expect(canAccess(base.roles, '/ho-so')).toBe(true)
    expect(canAccess(staff.roles, '/ho-so')).toBe(false)
    expect(navFor(staff).map((i) => i.to)).toEqual(['/', '/sinh-vien', '/tinh-hinh-cho-o', '/toa-nha', '/loai-phong', '/phong', '/lich-su-phong'])
  })

  it('AC-S1-F07-005-01 only Accommodation Staff review profiles', () => {
    expect(canAccess(['ACCOMMODATION_STAFF'], '/duyet-ho-so')).toBe(true)
    expect(canAccess(staff.roles, '/duyet-ho-so')).toBe(false)
    expect(navFor({ ...staff, roles: ['ACCOMMODATION_STAFF'] }).map((i) => i.to)).toContain('/duyet-ho-so')
  })
})

describe('returnTo', () => {
  it('AC-S1-F06-002-06 accepts only a path starting with a single slash', () => {
    expect(safeReturnTo('/ho-so')).toBe('/ho-so')
    expect(safeReturnTo('//evil.com')).toBeNull()
    expect(safeReturnTo('https://evil.com')).toBeNull()
    expect(safeReturnTo('/\\evil.com')).toBeNull()
    expect(safeReturnTo('ho-so')).toBeNull()
    expect(safeReturnTo('/dang-nhap')).toBeNull()
  })

  it('AC-S1-F06-002-02 goes to the gate first, then an allowed returnTo, then home', () => {
    expect(pathAfterSignIn({ ...staff, mustChangePassword: true }, '/')).toBe('/doi-mat-khau')
    expect(pathAfterSignIn({ ...base, profileStatus: 'PENDING' }, '/')).toBe('/ho-so')
    expect(pathAfterSignIn(base, '/ho-so')).toBe('/ho-so')
    expect(pathAfterSignIn(staff, '/ho-so')).toBe('/')
    expect(pathAfterSignIn(staff, '//evil.com')).toBe('/')
  })

  it('builds the sign-in path with the reason and returnTo', () => {
    expect(loginPath('/ho-so', 'expired')).toBe('/dang-nhap?reason=expired&returnTo=%2Fho-so')
    expect(loginPath('/')).toBe('/dang-nhap')
  })
})
