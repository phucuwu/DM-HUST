import { act, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { countOptionBuilds } from '../../test/helpers'
import { setLanguage } from '../language'
import { roomStatusLabel } from '../messages'
import { en } from '../messages.en'
import { vi as viTexts } from '../messages.vi'
import { SelectField } from './fields'

afterEach(() => vi.restoreAllMocks())

const texts = () => screen.getAllByRole('option').map((o) => o.textContent)

describe('SelectField options', () => {
  // The label objects of messages are changed in place, so they are the same object in both languages.
  it('AC-S1-F11-001-01 shows a list taken from messages in the new language at once', () => {
    render(<SelectField label="x" allowEmpty={false} options={roomStatusLabel} defaultValue="ACTIVE" />)
    expect(texts()).toEqual(Object.values(viTexts.roomStatusLabel))
    act(() => setLanguage('en'))
    expect(texts()).toEqual(Object.values(en.roomStatusLabel))
  })

  it('builds the options again only for another list', () => {
    const first = { a: 'A', b: 'B' }
    const builds = countOptionBuilds('b')
    const { rerender } = render(<SelectField label="x" options={first} value="b" onChange={() => {}} />)
    const before = builds()
    rerender(<SelectField label="y" options={first} value="a" error="z" onChange={() => {}} />)
    expect(builds()).toBe(before)
    expect(screen.getByLabelText('y')).toHaveValue('a')
    rerender(<SelectField label="y" options={{ b: 'B2', c: 'C' }} value="c" onChange={() => {}} />)
    expect(texts().slice(1)).toEqual(['B2', 'C'])
    expect(screen.getByLabelText('y')).toHaveValue('c')
  })
})
