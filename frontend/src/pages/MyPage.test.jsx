import { test, expect, vi } from 'vitest'
import { render, screen, fireEvent } from '@testing-library/react'
import { MemoryRouter, Routes, Route } from 'react-router-dom'

// U6: 위쪽 바에서 로그아웃을 뺀 뒤 로그아웃은 프로필 화면에서만 → 로그아웃하면 "로그아웃 되었습니다" 토스트 (Navbar가 화면 이동 뒤에도 보여줌)
vi.mock('../api/axios', () => {
  const pending = () => new Promise(() => {})
  return {
  getMyInfo: vi.fn(pending), updateMyInfo: vi.fn(), saveMyPhotos: vi.fn(), saveMyTags: vi.fn(),
  getMyVerification: vi.fn(pending), withdrawMyAccount: vi.fn(), getMyBoards: vi.fn(pending),
  getFeatures: vi.fn(pending),
  }
})
const { logout, auth } = vi.hoisted(() => { const logout = () => { logout.calls++ }; logout.calls = 0; return { logout, auth: { member: { memberNo: 1, name: '준민', role: 'ROLE_USER', schoolVerified: true, schoolName: '신구대학교' }, isAdmin: false, logout } } })
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => auth }))

import Navbar from '../components/Navbar'
import MyPage from './MyPage'

test('프로필 화면 로그아웃: logout 호출 → 홈으로 이동 → "로그아웃 되었습니다" 토스트', async () => {
  render(
    <MemoryRouter initialEntries={['/mypage']}>
      <Navbar />
      <Routes>
        <Route path="/mypage" element={<MyPage />} />
        <Route path="/" element={<p>시작 페이지</p>} />
      </Routes>
    </MemoryRouter>)
  expect(screen.queryByText('로그아웃 되었습니다')).toBeNull()
  fireEvent.click(screen.getByRole('button', { name: '로그아웃' }))
  expect(logout.calls).toBe(1)
  expect(await screen.findByText('시작 페이지')).toBeTruthy()
  expect(screen.getByText('로그아웃 되었습니다').className).toBe('toast')
})
