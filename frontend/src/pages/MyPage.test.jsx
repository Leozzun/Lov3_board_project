import { test, expect, vi, afterEach } from 'vitest'
import { render, screen, fireEvent, within, cleanup, waitFor } from '@testing-library/react'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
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
import { getBlocks, unblockMember } from '../api/axios'

afterEach(() => { cleanup(); getBlocks.mockImplementation(() => Promise.resolve({ data: [] })) })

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

// 2026-12-16: 취향 태그 + 차단한 계정 2열, 이름 "차단한 계정"
const blocks = (n) => Array.from({ length: n }, (_, i) => ({ memberNo: i + 10, name: `회원${i + 1}` }))
const blockCard = async () => (await screen.findByRole('heading', { name: '차단한 계정' })).closest('section')

test('취향 태그와 차단한 계정은 같은 2열 줄(mp-pair), 360px 미만 1열 CSS', async () => {
  const { container } = show()
  const card = await blockCard()
  const pair = card.parentElement
  expect(pair.className).toBe('mp-pair')
  expect(pair.children).toHaveLength(2)
  expect(within(pair.children[0]).getByRole('heading').textContent).toBe('취향 태그')
  expect(within(pair.children[0]).getByRole('button', { name: '취향 태그 수정' })).toBeTruthy()
  expect(container.textContent).not.toContain('차단한 사람')
  const css = readFileSync(resolve(process.cwd(), 'src/index.css'), 'utf8')
  expect(css).toMatch(/\.mp-pair \{ display: grid; grid-template-columns: repeat\(2, minmax\(0, 1fr\)\); gap: 12px; align-items: stretch; \}/)
  expect(css).toMatch(/@media \(max-width: 359\.98px\) \{ \.mp-pair \{ grid-template-columns: minmax\(0, 1fr\); \} \}/)
})

test('차단 0명: "없어요", 짧은 설명 + 긴 설명은 title·화면 읽기 글자', async () => {
  show()
  const card = await blockCard()
  await within(card).findByText('없어요')
  const note = within(card).getByText('매칭에서 제외돼요').parentElement
  expect(note.title).toContain('상대에게 알리지 않아요')
  expect(note.querySelector('.sr-only').textContent).toContain('상대에게 알리지 않아요')
})

test('차단 2명: 둘 다 이름 + 해제, 전체 보기 없음', async () => {
  getBlocks.mockImplementation(() => Promise.resolve({ data: blocks(2) }))
  show()
  const card = await blockCard()
  await within(card).findByText('회원2')
  expect(within(card).getAllByRole('button', { name: /차단 해제$/ })).toHaveLength(2)
  expect(within(card).queryByRole('button', { name: /전체 보기/ })).toBeNull()
})

test('차단 3명: 2명만, "외 1명 · 전체 보기"로 펼침, 해제는 그대로 동작', async () => {
  getBlocks.mockImplementation(() => Promise.resolve({ data: blocks(3) }))
  unblockMember.mockResolvedValue({})
  show()
  const card = await blockCard()
  await within(card).findByText('회원1')
  expect(within(card).queryByText('회원3')).toBeNull()
  fireEvent.click(within(card).getByRole('button', { name: '외 1명 · 전체 보기' }))
  expect(within(card).getByText('회원3')).toBeTruthy()
  expect(within(card).queryByRole('button', { name: /전체 보기/ })).toBeNull()
  getBlocks.mockImplementation(() => Promise.resolve({ data: blocks(3).filter(b => b.memberNo !== 12) }))
  fireEvent.click(within(card).getByRole('button', { name: '회원3 차단 해제' }))
  expect(unblockMember).toHaveBeenCalledWith(12)
  await waitFor(() => expect(within(card).queryByText('회원3')).toBeNull())
  expect(await screen.findByText('차단을 풀었어요')).toBeTruthy()
})

test('회원 탈퇴: 카드 버튼은 danger-soft, 연 뒤 마지막 "탈퇴하기"는 danger(한 단계 강하게), 제목·설명은 흑백', async () => {
  show()
  const open = await screen.findByRole('button', { name: '회원 탈퇴' })
  expect(open.className).toBe('ui-btn danger-soft sm')
  const card = open.closest('section')
  expect(card.querySelector('h3').getAttribute('style') || '').not.toMatch(/danger/)
  expect(card.querySelector('.ui-meta').getAttribute('style') || '').not.toMatch(/danger/)
  fireEvent.click(open)
  expect(screen.getByRole('button', { name: '탈퇴하기' }).className).toBe('ui-btn danger')
})
