import { test, expect, vi } from 'vitest'
import { render, screen, fireEvent, within } from '@testing-library/react'
import { MemoryRouter, Routes, Route } from 'react-router-dom'

// U6: 위쪽 바에서 로그아웃을 뺀 뒤 로그아웃은 프로필 화면에서만 → 로그아웃하면 "로그아웃 되었습니다" 토스트 (Navbar가 화면 이동 뒤에도 보여줌)
// 2026-12-16 B안: 검은 헤더·큰 제목 없이 세그먼트부터, 로그아웃은 맨 위 프로필 카드의 "프로필 미리보기" 옆 검정 버튼
vi.mock('../api/axios', () => {
  const pending = () => new Promise(() => {})
  return {
  getMyInfo: vi.fn(() => Promise.resolve({ data: { id: 'junmin', name: '준민', email: 'a@b.c', gender: 'MALE', age: 22, photos: [], tags: [], schoolVerified: true, schoolName: '신구대학교' } })),
  updateMyInfo: vi.fn(), saveMyPhotos: vi.fn(), saveMyTags: vi.fn(),
  getMyVerification: vi.fn(pending), withdrawMyAccount: vi.fn(), getMyBoards: vi.fn(pending),
  getFeatures: vi.fn(pending), getMySchool: vi.fn(pending), getBlocks: vi.fn(() => Promise.resolve({ data: [] })), unblockMember: vi.fn(),
  sendSchoolCode: vi.fn(), verifySchoolCode: vi.fn(), verifyWithSignupEmail: vi.fn(), requestSchool: vi.fn(),
  }
})
const { logout, auth } = vi.hoisted(() => { const logout = () => { logout.calls++ }; logout.calls = 0; return { logout, auth: { member: { memberNo: 1, name: '준민', role: 'ROLE_USER', schoolVerified: true, schoolName: '신구대학교' }, isAdmin: false, logout } } })
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => auth }))

import Navbar from '../components/Navbar'
import MyPage from './MyPage'

const show = () => render(
  <MemoryRouter initialEntries={['/mypage']}>
    <Navbar />
    <Routes>
      <Route path="/mypage" element={<MyPage />} />
      <Route path="/" element={<p>시작 페이지</p>} />
    </Routes>
  </MemoryRouter>)

test('헤더 없이 세그먼트부터, 로그아웃은 맨 위 프로필 카드 안 "프로필 미리보기" 옆, 둘 다 검정 버튼', async () => {
  const { container } = show()
  const page = container.querySelector('.page')
  expect(page.querySelector('h1')).toBeNull()                                         // 큰 제목 없음
  expect(page.querySelector('.container').firstElementChild.getAttribute('role')).toBe('tablist')
  expect(within(page).getAllByRole('tab').map(t => t.textContent)).toEqual(['내 프로필', '내 게시글'])
  const btn = await screen.findByRole('button', { name: '로그아웃' })
  const preview = screen.getByRole('button', { name: '프로필 미리보기' })
  expect(btn.className).toBe('ui-btn primary sm')                                     // 검정 바탕(--c-text) + 흰 글자
  expect(preview.className).toBe('ui-btn primary sm')                                 // 같은 높이(sm)
  expect(preview.nextElementSibling).toBe(btn)                                        // 나란히
  expect(btn.parentElement.className).toBe('mp-head-actions')
  expect(btn.closest('.mp-head')).toBe(page.querySelector('.mp-stack').firstElementChild)   // 맨 위 프로필 카드
  expect(screen.getAllByRole('button', { name: '로그아웃' })).toHaveLength(1)          // 맨 아래에서는 뺌
})

test('프로필 화면 로그아웃: logout 호출 → 홈으로 이동 → "로그아웃 되었습니다" 토스트', async () => {
  logout.calls = 0
  show()
  expect(screen.queryByText('로그아웃 되었습니다')).toBeNull()
  fireEvent.click(await screen.findByRole('button', { name: '로그아웃' }))
  expect(logout.calls).toBe(1)
  expect(await screen.findByText('시작 페이지')).toBeTruthy()
  expect(screen.getByText('로그아웃 되었습니다').className).toBe('toast')
})
