import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { ConfirmDialog } from './Dialog'

function open(props: Partial<Parameters<typeof ConfirmDialog>[0]> = {}) {
  const onConfirm = vi.fn()
  render(<ConfirmDialog title="Hủy chỗ" confirmLabel="Gửi" reasonLabel="Lý do" onConfirm={onConfirm} onClose={() => undefined} {...props} />)
  const field = screen.getByLabelText('Lý do')
  const send = (value: string) => {
    fireEvent.change(field, { target: { value } })
    fireEvent.click(screen.getByRole('button', { name: 'Gửi' }))
  }
  return { onConfirm, field, send }
}

describe('ConfirmDialog reason', () => {
  it('keeps the limit of 500 characters unless another one is given', () => {
    const { onConfirm, field, send } = open()
    expect(field).toHaveAttribute('maxlength', '500')
    send('a'.repeat(501))
    expect(field).toHaveAccessibleDescription('Lý do tối đa 500 ký tự.')
    expect(onConfirm).not.toHaveBeenCalled()
  })

  it('counts a longer limit in characters, not in UTF-16 units', () => {
    const { onConfirm, field, send } = open({ reasonMax: 1000 })
    send('😀'.repeat(1001))
    expect(field).toHaveAccessibleDescription('Tối đa 1000 ký tự.')
    expect(onConfirm).not.toHaveBeenCalled()
    send(` ${'😀'.repeat(1000)} `)
    expect(onConfirm).toHaveBeenCalledWith('😀'.repeat(1000))
  })

  it('accepts no reason only when it is optional', () => {
    const optional = open({ reasonOptional: true })
    optional.send('  ')
    expect(optional.onConfirm).toHaveBeenCalledWith('')
  })
})
