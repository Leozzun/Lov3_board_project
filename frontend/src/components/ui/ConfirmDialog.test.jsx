// 확인 창 (2026-12-16): window.confirm 대신 쓰는 공용 창. 결과값·포커스·Esc·덮개·danger
import { test, expect, afterEach } from 'vitest'
import { render, screen, fireEvent, cleanup, act } from '@testing-library/react'
import { useState } from 'react'
import { useConfirm } from './ConfirmDialog'

function Demo({ danger }) {
  const [confirmEl, confirm] = useConfirm()
  const [result, setResult] = useState('')
  const ask = async () => setResult(String(await confirm({ title: '글을 지울까요?', message: '되돌릴 수 없어요.\n정말요?', confirmLabel: '삭제', danger })))
  return <><button onClick={ask}>지우기</button><p data-testid="r">{result}</p>{confirmEl}</>
}
afterEach(cleanup)

test('열리면 alertdialog(제목·본문 연결), 취소 버튼에 포커스, 확인 → true, 닫히면 원래 버튼으로 포커스', async () => {
  render(<Demo danger />)
  const opener = screen.getByText('지우기')
  opener.focus()
  fireEvent.click(opener)
  const dialog = screen.getByRole('alertdialog', { name: '글을 지울까요?' })
  expect(dialog.getAttribute('aria-modal')).toBe('true')
  expect(document.getElementById(dialog.getAttribute('aria-describedby')).textContent).toBe('되돌릴 수 없어요.\n정말요?')
  expect(document.activeElement.textContent).toBe('취소')
  expect(screen.getByRole('button', { name: '삭제' }).className).toBe('ui-btn danger')
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: '삭제' })) })
  expect(screen.getByTestId('r').textContent).toBe('true')
  expect(screen.queryByRole('alertdialog')).toBeNull()
  expect(document.activeElement).toBe(opener)
})

test('Esc·덮개·취소는 false, danger 아니면 확인은 검정(primary)', async () => {
  render(<Demo />)
  fireEvent.click(screen.getByText('지우기'))
  expect(screen.getByRole('button', { name: '삭제' }).className).toBe('ui-btn primary')
  await act(async () => { fireEvent.keyDown(screen.getByRole('alertdialog'), { key: 'Escape' }) })
  expect(screen.getByTestId('r').textContent).toBe('false')
  fireEvent.click(screen.getByText('지우기'))
  await act(async () => { fireEvent.click(document.querySelector('.confirm-overlay')) })
  expect(screen.queryByRole('alertdialog')).toBeNull()
  expect(screen.getByTestId('r').textContent).toBe('false')
})

test('Tab은 창 안에서만 돎', () => {
  render(<Demo />)
  fireEvent.click(screen.getByText('지우기'))
  const [cancel, ok] = screen.getByRole('alertdialog').querySelectorAll('button')
  ok.focus()
  fireEvent.keyDown(ok, { key: 'Tab' })
  expect(document.activeElement).toBe(cancel)
  fireEvent.keyDown(cancel, { key: 'Tab', shiftKey: true })
  expect(document.activeElement).toBe(ok)
})
