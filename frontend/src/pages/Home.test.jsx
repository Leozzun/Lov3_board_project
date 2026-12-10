import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, waitFor, fireEvent, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// U6 홈 화면: 섹션 순서, 빈 상태 문구, 제한 띠, 관리자, 섹션 하나 실패, /home 실패, /meetings/my를 부르지 않음
vi.mock('../api/axios', () => ({
  getHome: vi.fn(),
  getMyMeetings: vi.fn(() => Promise.resolve({ data: [] })),
  ackMatchLeader: vi.fn(),
}))
const auth = { member: { memberNo: 1, role: 'ROLE_USER', schoolVerified: true, schoolName: '신구대학교' } }
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => auth }))

import { getHome, getMyMeetings } from '../api/axios'
import Home from './Home'

const ok = (data) => ({ data, error: null })
const FAIL = { data: null, error: 'UNAVAILABLE' }
const course = (name, startTime, endTime) => ({ courseId: name.length, name, room: 'A101', startTime, endTime, colorIndex: 0 })
const board = (id, title, extra = {}) => ({ boardId: id, title, scope: 'SCHOOL', boardType: 'FREE', anonymous: false, member: { name: '민수' }, likeCount: 1, commentCount: 0, ...extra })
const meeting = (id, kind = 'DEPT') => ({ meetingId: id, kind, teamSize: 2, meetAt: '2026-12-25T18:00:00', applyEnd: '2026-12-23T18:00:00', schools: [{ schoolId: 1, schoolName: '신구대학교' }] })

const base = (over = {}) => ({
  now: '2026-12-16T09:30:00',
  admin: false,
  timetable: ok({ date: '2026-12-16', dayOfWeek: 3, year: 2026, term: 'FALL', hasTimetable: true,
    courses: [course('자료구조', '09:00:00', '10:15:00'), course('운영체제', '13:00:00', '14:15:00')] }),
  myMeetings: ok([{ applicationId: 5, step: 2, status: 'WAITING', meeting: meeting(1), matchId: null }]),
  openMeetings: ok({ dept: [meeting(1), meeting(2)], deptTotal: 3, school: [meeting(3, 'SCHOOL')], schoolTotal: 1, restriction: null }),
  popular: ok([board(10, '인기 글')]),
  latest: ok([board(11, '최신 글'), board(12, '비밀 글', { boardType: 'SECRET', anonymous: true, member: null })]),
  ...over,
})

const show = (data) => {
  getHome.mockImplementation(() => Promise.resolve({ data }))
  return render(<MemoryRouter><Home /></MemoryRouter>)
}
const headings = () => screen.getAllByRole('heading', { level: 2 }).map(h => h.textContent)

describe('U6 홈', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks(); auth.member.role = 'ROLE_USER' })

  test('섹션 순서대로, 지금·다음 수업, /meetings/my는 부르지 않음', async () => {
    show(base())
    await screen.findByText('자료구조')
    expect(headings()).toEqual(['오늘 시간표', '내 미팅', '모집 중 과팅·학팅', '우리 학교 인기글', '우리 학교 최신글'])
    expect(screen.getByText('지금')).toBeTruthy()
    expect(screen.getByText('운영체제')).toBeTruthy()
    expect(screen.getByText('과팅 더 보기 →')).toBeTruthy()
    expect(screen.getByText(/비밀 · 익명/)).toBeTruthy()
    expect(getHome).toHaveBeenCalledTimes(1)
    expect(getMyMeetings).not.toHaveBeenCalled()
  })

  test('시간표 없음이면 "시간표 넣기" 버튼', async () => {
    show(base({ timetable: ok({ date: '2026-12-16', dayOfWeek: 3, year: 2026, term: 'FALL', hasTimetable: false, courses: [] }) }))
    const link = await screen.findByRole('link', { name: '시간표 넣기' })
    expect(link.getAttribute('href')).toBe('/timetable')
  })

  test('오늘 수업이 없으면 "오늘 수업 없음"', async () => {
    show(base({ timetable: ok({ date: '2026-12-16', dayOfWeek: 3, year: 2026, term: 'FALL', hasTimetable: true, courses: [] }) }))
    expect(await screen.findByText('오늘 수업 없음')).toBeTruthy()
  })

  test('제한 중이면 제한 띠, 아니면 없음', async () => {
    show(base({ openMeetings: ok({ dept: [], deptTotal: 0, school: [], schoolTotal: 0,
      restriction: { restrictedUntil: '2027-01-15T09:00:00', total: 3, limit: 3, warnings: [] } }) }))
    expect((await screen.findByRole('alert')).textContent).toContain('1월 15일(금) 09:00까지 미팅 신청 제한')
    cleanup()
    show(base())
    await screen.findByText('자료구조')
    expect(screen.queryByText(/미팅 신청 제한/)).toBeNull()
  })

  test('빈 상태: 모집 중 0개 → 월요일 안내, 인기글 0개 → 섹션 숨김, 최신글 0개 → 첫 글 + 글쓰기', async () => {
    show(base({ myMeetings: ok([]), openMeetings: ok({ dept: [], deptTotal: 0, school: [], schoolTotal: 0, restriction: null }), popular: ok([]), latest: ok([]) }))
    expect(await screen.findByText('새 미팅은 매주 월요일에 열려요')).toBeTruthy()
    expect(headings()).toEqual(['오늘 시간표', '모집 중 과팅·학팅', '우리 학교 최신글'])
    expect(screen.getByText('첫 글을 남겨 보세요')).toBeTruthy()
    expect(screen.getByRole('link', { name: '글쓰기' }).getAttribute('href')).toBe('/boards?scope=SCHOOL')
  })

  test('관리자: 전체 인기글 + 관리자 탭 바로가기, 시간표·미팅 섹션 없음', async () => {
    auth.member.role = 'ROLE_ADMIN'
    show({ now: '2026-12-16T09:30:00', admin: true, timetable: null, myMeetings: null, openMeetings: null, popular: ok([board(20, '전체 인기', { scope: 'ALL' })]), latest: null })
    expect(await screen.findByText('전체 인기')).toBeTruthy()
    expect(headings()).toEqual(['전체 인기글'])
    expect(screen.getByRole('link', { name: '관리자 탭으로' }).getAttribute('href')).toBe('/admin')
  })

  test('한 섹션이 실패하면 그 자리만 오류, 나머지는 보임 + 다시 시도', async () => {
    show(base({ popular: FAIL }))
    await screen.findByText('자료구조')
    const popular = screen.getByRole('heading', { name: '우리 학교 인기글' }).closest('section')
    expect(within(popular).getByText('불러오지 못했어요')).toBeTruthy()
    expect(screen.getAllByText('불러오지 못했어요')).toHaveLength(1)
    expect(screen.getByText('최신 글')).toBeTruthy()
    fireEvent.click(within(popular).getByRole('button', { name: '다시 시도' }))
    await waitFor(() => expect(getHome).toHaveBeenCalledTimes(2))
  })

  test('/home 자체가 실패해도 화면이 깨지지 않고 다시 시도', async () => {
    getHome.mockImplementationOnce(() => Promise.reject(new Error('network')))
    render(<MemoryRouter><Home /></MemoryRouter>)
    expect(await screen.findByText('홈을 불러오지 못했어요')).toBeTruthy()
    getHome.mockImplementation(() => Promise.resolve({ data: base() }))
    fireEvent.click(screen.getByRole('button', { name: '다시 시도' }))
    expect(await screen.findByText('자료구조')).toBeTruthy()
  })
})
