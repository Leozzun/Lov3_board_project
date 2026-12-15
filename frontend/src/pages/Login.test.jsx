import { test, expect, vi } from 'vitest'
import { render, screen, fireEvent } from '@testing-library/react'
import { MemoryRouter, Routes, Route } from 'react-router-dom'

// 로그인 (2026-12-16 B안): 폼은 유리 카드, 라벨이 칸과 이어짐, 로그인은 검정 큰 버튼, 오류는 빨간 글자
const { login } = vi.hoisted(() => ({ login: vi.fn() }))
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => ({ login }) }))

import Login from './Login'

test('유리 카드 폼, 라벨로 칸 찾기, 실패하면 빨간 오류 문구, 성공하면 원래 주소로', async () => {
  login.mockRejectedValueOnce({ response: { data: { message: '아이디 또는 비밀번호가 올바르지 않습니다.' } } }).mockResolvedValueOnce()
  render(<MemoryRouter initialEntries={[{ pathname: '/login', state: { from: '/timetable' } }]}>
    <Routes><Route path="/login" element={<Login />} /><Route path="/timetable" element={<p>시간표 화면</p>} /></Routes>
  </MemoryRouter>)
  const id = screen.getByLabelText('아이디')
  expect(id.closest('.ui-card')).toBeTruthy()
  fireEvent.change(id, { target: { value: 'junmin' } })
  fireEvent.change(screen.getByLabelText('비밀번호'), { target: { value: 'pw12345678' } })
  const submit = screen.getByRole('button', { name: '로그인' })
  expect(submit.className).toContain('ui-btn primary')
  fireEvent.click(submit)
  expect((await screen.findByRole('alert')).className).toBe('ui-error')
  fireEvent.click(submit)
  expect(await screen.findByText('시간표 화면')).toBeTruthy()
  expect(login).toHaveBeenLastCalledWith('junmin', 'pw12345678')
})
