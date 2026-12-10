import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, waitFor, fireEvent, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// U6 홈 개편 화면: 스켈레톤 → 데이터, 섹션별 오류, 빈 상태, N 표시, 헤더·바로가기 링크, 모바일·PC 두 벌, 관리자, /home 실패, /meetings/my 안 부름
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
const course = (id, name, startTime, endTime, day = 3) => ({ courseId: id, name, room: 'A101', startTime, endTime, colorIndex: 0, day })
const today = (courses, over = {}) => ok({
  date: '2026-12-16', dayOfWeek: 3, year: 2026, term: 'FALL', hasTimetable: true,
  courses: courses.map(({ day, ...c }) => c),
  weekCourses: courses.map(c => ({ courseId: c.courseId, name: c.name, room: c.room, colorIndex: 0, times: [{ dayOfWeek: c.day, startTime: c.startTime, endTime: c.endTime }] })),
  ...over,
})
const board = (id, title, extra = {}) => ({ boardId: id, title, scope: 'SCHOOL', boardType: 'FREE', anonymous: false, member: { name: '민수' }, likeCount: 1, commentCount: 0, ...extra })
const meeting = (id, kind = 'DEPT') => ({ meetingId: id, kind, teamSize: 2, meetAt: '2026-12-25T18:00:00', applyEnd: '2026-12-23T18:00:00', schools: [{ schoolId: 1, schoolName: '신구대학교' }] })
const preview = (over = {}) => ['FREE', 'SECRET', 'INFO', 'MEETING_REVIEW'].map(t => ({ boardType: t, latest: null, newCount: 0, ...(over[t] || {}) }))

const base = (over = {}) => ({
  now: '2026-12-16T10:01:00',
  admin: false,
  profile: ok({ name: '준민', department: '컴퓨터소프트웨어과', schoolName: '신구대학교', schoolVerified: true, photoUrl: 'https://example.test/p.jpg' }),
  timetable: today([course(1, '자료구조', '10:30:00', '11:45:00'), course(2, '운영체제', '13:00:00', '14:15:00'), course(3, '목요일 과목', '09:00:00', '10:00:00', 4)].filter(c => c.day === 3 || true)),
  myMeetings: ok([{ applicationId: 5, step: 2, status: 'WAITING', meeting: meeting(1), matchId: null }]),
  openMeetings: ok({ dept: [meeting(1), meeting(2)], deptTotal: 3, school: [meeting(3, 'SCHOOL')], schoolTotal: 1, restriction: null }),
  popular: ok([board(10, '인기 글')]),
  boardPreview: ok(preview({
    FREE: { latest: { boardId: 21, title: '자유 최신', regDate: '2026-12-16T09:00:00', anonymous: false, writer: '민수' }, newCount: 2 },
    SECRET: { latest: { boardId: 22, title: '비밀 최신', regDate: '2026-12-14T09:00:00', anonymous: true, writer: null }, newCount: 0 },
  })),
  ...over,
})

// 오늘(수) 수업만 courses에: 위 base의 목요일 과목은 주간표에만
const fixToday = (data) => {
  if (data.timetable?.data) data.timetable.data.courses = data.timetable.data.courses.filter(c => c.name !== '목요일 과목')
  return data
}

const show = (data) => {
  getHome.mockImplementation(() => Promise.resolve({ data: fixToday(data) }))
  return render(<MemoryRouter><Home /></MemoryRouter>)
}
const mobile = (container) => [...container.querySelectorAll('.home-mobile-only')]
const pc = (container) => [...container.querySelectorAll('.home-pc-only')]

describe('U6 홈 개편', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks(); auth.member.role = 'ROLE_USER' })

  test('스켈레톤 → 데이터로 바뀜, /home 한 번, /meetings/my는 부르지 않음', async () => {
    let resolve
    getHome.mockImplementation(() => new Promise(r => { resolve = r }))
    render(<MemoryRouter><Home /></MemoryRouter>)
    expect(screen.getByTestId('home-skeleton').getAttribute('aria-busy')).toBe('true')
    resolve({ data: fixToday(base()) })
    expect(await screen.findByRole('heading', { level: 1, name: '신구대학교' })).toBeTruthy()
    expect(screen.queryByTestId('home-skeleton')).toBeNull()
    expect(getHome).toHaveBeenCalledTimes(1)
    expect(getMyMeetings).not.toHaveBeenCalled()
  })

  test('헤더: 학교 이니셜·이름, 검색은 우리 학교 게시판, 프로필은 마이페이지 / 바로가기 5개 주소', async () => {
    show(base())
    await screen.findByRole('heading', { level: 1, name: '신구대학교' })
    expect(screen.getByRole('link', { name: '게시판 검색' }).getAttribute('href')).toBe('/boards?scope=SCHOOL')
    expect(screen.getByRole('link', { name: '프로필' }).getAttribute('href')).toBe('/mypage')
    const nav = screen.getByRole('navigation', { name: '바로가기' })
    expect(within(nav).getAllByRole('link').map(a => [a.textContent, a.getAttribute('href')])).toEqual([
      ['시간표', '/timetable'], ['학점 계산기', '/timetable?view=grades'], ['게시판', '/boards'], ['과팅', '/meetings'], ['학팅', '/meetings?kind=SCHOOL'],
    ])
  })

  test('지금·다음 수업 카드: "29분 후 수업 시작" + 강의실, 오늘의 수업은 날짜·요일과 시각순', async () => {
    show(base())
    expect(await screen.findByText('29분 후 수업 시작')).toBeTruthy()
    expect(screen.getAllByText('10:30~11:45 · A101').length).toBeGreaterThan(0)
    expect(screen.getByText('오늘의 수업 · 12월 16일 (수)')).toBeTruthy()
  })

  test('모바일·PC 두 벌: 스와이프는 home-mobile-only, 주간표·사이드는 home-pc-only 안에만', async () => {
    const { container } = show(base())
    await screen.findByText('29분 후 수업 시작')
    const swipe = screen.getByRole('list', { name: '오늘 카드' })
    expect(mobile(container).some(el => el.contains(swipe))).toBe(true)
    expect(pc(container).some(el => el.contains(swipe))).toBe(false)
    const grid = screen.getByRole('table', { name: '주간 시간표' })
    expect(pc(container).some(el => el.contains(grid))).toBe(true)
    expect(within(grid).getByText('목요일 과목')).toBeTruthy()                         // 주간표는 이번 주 전체
    const side = screen.getByRole('complementary', { name: '내 정보' })
    expect(side.classList.contains('home-pc-only')).toBe(true)
    // 프로필·인기글은 두 벌 (각각 한쪽 클래스 안)
    const profiles = screen.getAllByRole('link', { name: /내 프로필/ })
    expect(profiles).toHaveLength(2)
    expect(mobile(container).some(el => el.contains(profiles[0]))).toBe(true)
    expect(side.contains(profiles[1])).toBe(true)
  })

  test('게시판 미리보기: 종류별 최신 글, N 표시는 24시간 새 글이 있을 때만, 글 없는 종류는 "아직 글이 없어요"', async () => {
    show(base())
    const section = (await screen.findByRole('heading', { name: '우리 학교 게시판' })).closest('section')
    const rows = within(section).getAllByRole('listitem')
    expect(rows.map(r => r.textContent.replace('N', ''))).toEqual(['자유자유 최신', '비밀비밀 최신', '정보아직 글이 없어요', '과팅 후기아직 글이 없어요'])
    expect(within(rows[0]).getByLabelText('새 글 2개')).toBeTruthy()
    expect(within(rows[1]).queryByLabelText(/새 글/)).toBeNull()
    expect(within(rows[0]).getByRole('link').getAttribute('href')).toBe('/boards/21')
    expect(within(rows[2]).getByRole('link').getAttribute('href')).toBe('/boards?scope=SCHOOL&type=INFO')
  })

  test('섹션별 오류: 프로필·시간표·미리보기·인기글이 각각 실패해도 그 자리만', async () => {
    for (const key of ['profile', 'timetable', 'boardPreview', 'popular']) {
      show(base({ [key]: FAIL }))
      await screen.findByRole('heading', { level: 1 })
      expect(screen.getAllByText('불러오지 못했어요').length).toBeGreaterThan(0)
      expect(screen.getByRole('navigation', { name: '바로가기' })).toBeTruthy()
      if (key !== 'boardPreview') expect(screen.getByText('자유 최신')).toBeTruthy()
      if (key !== 'timetable') expect(screen.getByText('29분 후 수업 시작')).toBeTruthy()
      cleanup()
    }
    show(base({ boardPreview: FAIL }))
    const section = (await screen.findByRole('heading', { name: '우리 학교 게시판' })).closest('section')
    fireEvent.click(within(section).getByRole('button', { name: '다시 시도' }))
    await waitFor(() => expect(getHome).toHaveBeenCalledTimes(6))
  })

  test('빈 상태: 시간표 없음 → 시간표 넣기', async () => {
    show(base({ timetable: ok({ date: '2026-12-16', dayOfWeek: 3, year: 2026, term: 'FALL', hasTimetable: false, courses: [], weekCourses: [] }) }))
    const links = await screen.findAllByRole('link', { name: '시간표 넣기' })
    expect(links.every(l => l.getAttribute('href') === '/timetable')).toBe(true)
  })

  test('빈 상태: 오늘 수업 없음 / 오늘 수업 끝', async () => {
    show(base({ timetable: today([course(3, '목요일 과목', '09:00:00', '10:00:00', 4)]) }))
    expect((await screen.findAllByText('오늘 수업 없음')).length).toBeGreaterThan(0)
    cleanup()
    show(base({ now: '2026-12-16T15:00:00' }))
    expect(await screen.findByText('오늘 수업 끝 · 2과목')).toBeTruthy()
  })

  test('빈 상태: 모집 0개 → 월요일 안내, 인기글 0개 → 숨김, 글 0개 → 첫 글 + 글쓰기, 사진 없음 → 기본 아이콘, 내 미팅 없음 → 카드 빠짐', async () => {
    show(base({
      profile: ok({ name: '준민', department: null, schoolName: '신구대학교', schoolVerified: true, photoUrl: null }),
      myMeetings: ok([]),
      openMeetings: ok({ dept: [], deptTotal: 0, school: [], schoolTotal: 0, restriction: null }),
      popular: ok([]),
      boardPreview: ok(preview()),
    }))
    expect(await screen.findByText('새 미팅은 매주 월요일에 열려요')).toBeTruthy()
    expect(screen.queryByRole('heading', { name: '우리 학교 인기글' })).toBeNull()
    expect(screen.getByText('첫 글을 남겨 보세요')).toBeTruthy()
    expect(screen.getByRole('link', { name: '글쓰기' }).getAttribute('href')).toBe('/boards?scope=SCHOOL')
    expect(screen.getAllByTestId('profile-placeholder')).toHaveLength(2)
    expect(screen.queryByText('내 미팅')).toBeNull()
    expect(within(screen.getByRole('list', { name: '오늘 카드' })).getAllByRole('listitem', { name: undefined }).filter(li => li.classList.contains('home-card'))).toHaveLength(2)
  })

  test('모집 중 미팅은 기존 카드 + 미팅 탭 링크, 종류별 더 보기', async () => {
    show(base())
    const list = await screen.findByRole('list', { name: '모집 중인 미팅 목록' })
    expect(within(list).getAllByText('12/25')).toHaveLength(3)
    expect(within(list).getAllByRole('link', { name: /미팅 탭에서 신청|내 신청 보기/ })).toHaveLength(3)
    expect(screen.getByRole('link', { name: '과팅 3개 더 보기 →' }).getAttribute('href')).toBe('/meetings')
    expect(screen.getByRole('link', { name: '학팅 1개 더 보기 →' }).getAttribute('href')).toBe('/meetings?kind=SCHOOL')
  })

  test('제한 중이면 제한 띠, 아니면 없음', async () => {
    show(base({ openMeetings: ok({ dept: [], deptTotal: 0, school: [], schoolTotal: 0,
      restriction: { restrictedUntil: '2027-01-15T09:00:00', total: 3, limit: 3, warnings: [] } }) }))
    expect((await screen.findByRole('alert')).textContent).toContain('1월 15일(금) 09:00까지 미팅 신청 제한')
    cleanup()
    show(base())
    await screen.findByText('29분 후 수업 시작')
    expect(screen.queryByText(/미팅 신청 제한/)).toBeNull()
  })

  test('관리자: 전체 인기글 + 관리자 탭 바로가기 (지금 구성 그대로)', async () => {
    auth.member.role = 'ROLE_ADMIN'
    show({ now: '2026-12-16T09:30:00', admin: true, profile: null, timetable: null, myMeetings: null, openMeetings: null, popular: ok([board(20, '전체 인기', { scope: 'ALL' })]), boardPreview: null })
    expect(await screen.findByText('전체 인기')).toBeTruthy()
    expect(screen.getAllByRole('heading', { level: 2 }).map(h => h.textContent)).toEqual(['전체 인기글'])
    expect(screen.getByRole('link', { name: '관리자 탭으로' }).getAttribute('href')).toBe('/admin')
  })

  test('/home 자체가 실패해도 화면이 깨지지 않고 다시 시도', async () => {
    getHome.mockImplementationOnce(() => Promise.reject(new Error('network')))
    render(<MemoryRouter><Home /></MemoryRouter>)
    expect(await screen.findByText('홈을 불러오지 못했어요')).toBeTruthy()
    getHome.mockImplementation(() => Promise.resolve({ data: fixToday(base()) }))
    fireEvent.click(screen.getByRole('button', { name: '다시 시도' }))
    expect(await screen.findByText('29분 후 수업 시작')).toBeTruthy()
  })
})
