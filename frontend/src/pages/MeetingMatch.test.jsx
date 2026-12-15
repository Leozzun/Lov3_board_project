import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, within } from '@testing-library/react'
import { MemoryRouter, Routes, Route } from 'react-router-dom'

// 매칭 결과 (2026-12-16 B안): 부분마다 큰 유리 카드, 오픈채팅 들어가기는 검정 주 버튼, 카페는 사진 위 유리 이름표
vi.mock('../api/axios', () => ({
  getMeetingMatch: vi.fn(),
  blockMember: vi.fn(),
  postOpenChat: vi.fn(),
  chooseMatchCafe: vi.fn(),
  searchMatchCafes: vi.fn(),
  getMatchCafe: vi.fn(() => Promise.resolve({ data: { available: true, name: '카페 하나', address: '성남시 중원구' } })),
  getMatchCafePhoto: vi.fn(() => Promise.resolve({ status: 204, data: null })),
  leaveMatch: vi.fn(),
  reportNoShow: vi.fn(),
}))

import { getMeetingMatch } from '../api/axios'
import MeetingMatch from './MeetingMatch'

const person = (no, name, me = false, leader = false) => ({ profile: { memberNo: no, name }, me, leader })
const match = (over = {}) => ({
  matchId: 9, status: 'CONFIRMED', myTeam: 'A', meeting: { teamSize: 2, kind: 'DEPT', meetAt: '2026-12-20T18:00:00' },
  teamA: [person(1, '나', true, true), person(2, '민수')], teamB: [person(3, '지영'), person(4, '수아')],
  openChatUrl: 'https://open.kakao.com/o/abc', linkDeadline: '2026-12-18T18:00:00', cafePlaceId: 'p1', recommendedCafes: [],
  canLeave: true, lateCancel: false, reportOpen: false, myReports: [], ...over,
})
const show = (m) => {
  getMeetingMatch.mockResolvedValue({ data: m })
  return render(<MemoryRouter initialEntries={['/meetings/matches/9']}><Routes><Route path="/meetings/matches/:matchId" element={<MeetingMatch />} /></Routes></MemoryRouter>)
}

describe('매칭 결과 (B안)', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks() })

  test('오픈채팅·참가자·카페가 각각 유리 카드, 들어가기는 검정 주 버튼', async () => {
    show(match())
    const chat = (await screen.findByRole('heading', { name: '오픈채팅' })).closest('section')
    expect(chat.classList.contains('ui-card')).toBe(true)
    expect(within(chat).getByRole('link', { name: '오픈채팅방 들어가기' }).className).toContain('ui-btn primary')
    expect(screen.getByRole('region', { name: '참가자' }).classList.contains('ui-card')).toBe(true)
    expect(screen.getByRole('heading', { name: '만날 카페' }).closest('section').classList.contains('ui-card')).toBe(true)
    expect((await screen.findByText('카페 하나')).closest('.cafe-glass')).toBeTruthy()
    expect(screen.queryByRole('link', { name: /미팅$/ })).toBeNull()                    // 카드 안 "< 미팅" 링크 없음 (위쪽 바 뒤로 가기가 대신)
    expect(screen.getByText('Google Maps', { exact: false })).toBeTruthy()
  })

  test('대표가 링크를 아직 안 올렸으면 오픈채팅 카드 왼쪽 빨간 선', async () => {
    show(match({ status: 'PENDING_LINK', openChatUrl: null, cafePlaceId: null }))
    const chat = (await screen.findByRole('heading', { name: '오픈채팅' })).closest('section')
    expect(chat.classList.contains('mm-urgent')).toBe(true)
    expect(within(chat).getByRole('button', { name: '링크 올리기' }).className).toContain('primary')
  })
})
