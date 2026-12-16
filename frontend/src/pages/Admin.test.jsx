import { test, expect, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 관리자 (2026-12-16 B안): 검은 헤더 대신 작은 제목 + 칩 탭, 내용은 유리 카드, 대기 건수는 검정 알약
vi.mock('../api/axios', () => ({
  adminGetVerifications: vi.fn(() => Promise.resolve({ data: [] })),
  adminGetPhotoReviews: vi.fn(() => Promise.resolve({ data: [] })),
  adminGetReports: vi.fn(() => Promise.resolve({ data: [{}, {}] })),
}))
vi.mock('../utils/features', () => ({ loadFeatures: () => Promise.resolve({ identityVerification: false }) }))
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => ({ isAdmin: true }) }))
const { stub } = vi.hoisted(() => ({ stub: (name) => ({ default: () => name + ' 내용' }) }))
vi.mock('../components/admin/MemberManager', () => stub('회원'))
vi.mock('../components/admin/SchoolManager', () => stub('학교'))
vi.mock('../components/admin/ReportManager', () => stub('신고'))
vi.mock('../components/admin/MeetingManager', () => stub('모임'))
vi.mock('../components/admin/MeetingWarningManager', () => stub('경고'))
vi.mock('../components/admin/PlaceExtractor', () => stub('추출'))
vi.mock('../components/admin/PlaceManager', () => stub('장소'))
vi.mock('../components/admin/VerificationReview', () => stub('본인확인'))
vi.mock('../components/admin/PhotoChangeReview', () => stub('사진'))
vi.mock('../components/admin/StatsPanel', () => stub('지표'))
vi.mock('../components/admin/TagManager', () => stub('태그'))

import Admin from './Admin'

test('작은 제목 + 칩 탭(선택 = 눌림), 내용은 유리 카드, 신고 대기 건수 알약', async () => {
  render(<MemoryRouter initialEntries={['/admin?tab=reports']}><Admin /></MemoryRouter>)
  expect(screen.getByRole('heading', { level: 1, name: '게시판 신고' })).toBeTruthy()
  const tabs = screen.getByRole('tablist', { name: '관리자 메뉴' })
  expect(tabs.classList.contains('ui-chips')).toBe(true)
  const current = within(tabs).getByRole('tab', { selected: true })
  expect(current.classList.contains('ui-chip')).toBe(true)
  expect(current.getAttribute('aria-pressed')).toBe('true')
  expect((await within(tabs).findByLabelText('대기 2건')).className).toBe('adm-count')
  expect(screen.getByText('신고 내용').closest('.ui-card')).toBeTruthy()
  expect(within(tabs).queryByRole('tab', { name: '본인확인 검수' })).toBeNull()
})

// 2026-12-17: 지표가 첫 탭이자 기본 탭 (?tab이 없거나 모르는 값)
test.each(['/admin', '/admin?tab=unknown'])('%s는 첫 탭인 지표를 연다', (url) => {
  const { container } = render(<MemoryRouter initialEntries={[url]}><Admin /></MemoryRouter>)
  expect(within(container).getByRole('heading', { level: 1, name: '지표' })).toBeTruthy()
  expect(within(container).getAllByRole('tab')[0].textContent).toBe('지표')
  expect(within(container).getByText('지표 내용')).toBeTruthy()
})
