import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, waitFor, fireEvent, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// U6 홈 (2026-12-15 B안 흑백 시안): 스켈레톤 → 데이터, 어두운 수업 카드 상태, PC 압축 시간표·강조, 섹션별 오류, 빈 상태, N·익명 표시, 작은 미팅 카드, 인기글 공감 수, 모바일·PC 두 벌, 관리자, /home 실패
vi.mock('../api/axios', () => ({
  getHome: vi.fn(),
  getMyMeetings: vi.fn(() => Promise.resolve({ data: [] })),
  ackMatchLeader: vi.fn(),
  adminGetSchools: vi.fn(() => Promise.resolve({ data: [{ schoolId: 1, schoolName: '신구대학교', active: true }, { schoolId: 2, schoolName: '꺼진대학교', active: false }, { schoolId: 3, schoolName: '한빛대학교', active: true }] })),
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

describe('U6 홈 개편 (시안 맞춤)', () => {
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

  test('헤더: 학교 풀네임 제목만(앞 글자 배지·아이콘 없음 — 모바일은 위쪽 바가 검색·프로필) / 바로가기 5개 주소, 과팅·학팅 아이콘이 다름', async () => {
    show(base())
    const header = (await screen.findByRole('heading', { level: 1, name: '신구대학교' })).closest('header')
    expect(header.classList.contains('home-header')).toBe(true)
    expect(header.textContent).toBe('신구대학교')                                   // 배지 '신' 없음 (2026-12-15)
    expect(header.querySelectorAll('a, svg')).toHaveLength(0)
    expect(header.compareDocumentPosition(screen.getByTestId('mini-week-grid')) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()   // 시간표 카드보다 위
    const nav = screen.getByRole('navigation', { name: '바로가기' })
    expect(within(nav).getAllByRole('link').map(a => [a.textContent, a.getAttribute('href')])).toEqual([
      ['시간표', '/timetable'], ['학점 계산', '/timetable?view=grades'], ['게시판', '/boards'], ['과팅', '/meetings'], ['학팅', '/meetings?kind=SCHOOL'],
    ])
    const icons = [...nav.querySelectorAll('[data-icon]')].map(el => el.dataset.icon)
    expect(icons).toEqual(['timetable', 'grades', 'board', 'meeting', 'school'])
    const svg = (name) => nav.querySelector(`[data-icon="${name}"] svg`).innerHTML
    expect(svg('meeting')).not.toBe(svg('school'))
  })

  test('학교 제목은 /home 프로필의 학교 이름, 프로필 섹션이 실패해도 로그인 응답 schoolName으로 (API 추가 호출 없음)', async () => {
    show(base({ profile: ok({ name: '준민', department: null, schoolName: '서울대학교', schoolVerified: true, photoUrl: null }) }))
    expect(await screen.findByRole('heading', { level: 1, name: '서울대학교' })).toBeTruthy()
    cleanup()
    show(base({ profile: FAIL }))
    expect(await screen.findByRole('heading', { level: 1, name: '신구대학교' })).toBeTruthy()
    expect(getHome).toHaveBeenCalledTimes(2)
  })

  test('스와이프 1장(검은 유리 카드): "다음 수업" / 과목명 / "29분 후 시작" / 시각 · 장소, 2장: 오늘의 수업 날짜와 시각별 과목, 3장: 신청 중 N', async () => {
    show(base())
    const card = await screen.findByTestId('class-card')
    expect(card.classList.contains('home-card-dark')).toBe(true)
    expect(within(card).getByText('다음 수업')).toBeTruthy()
    expect(within(card).getByText('자료구조')).toBeTruthy()
    expect(within(card).getByText('29분 후 시작')).toBeTruthy()
    expect(within(card).getByText('10:30 · A101')).toBeTruthy()
    const today = screen.getByTestId('today-card')
    expect(within(today).getByText('12월 16일 (수)')).toBeTruthy()
    expect(within(today).getAllByRole('listitem').map(li => li.textContent)).toEqual(['10:30자료구조', '13:00운영체제'])
    expect(screen.getByRole('link', { name: /신청 중 1/ }).getAttribute('href')).toBe('/meetings')
  })

  test('어두운 카드는 상태가 달라도 같은 카드(같은 클래스 = 높이 고정): 수업 중 / 없음 / 끝 / 시간표 없음', async () => {
    const cases = [
      [base({ now: '2026-12-16T10:45:00' }), '끝까지 1시간'],
      [base({ timetable: today([course(3, '목요일 과목', '09:00:00', '10:00:00', 4)]) }), '오늘 수업 없음'],
      [base({ now: '2026-12-16T15:00:00' }), '2과목 들었어요'],
      [base({ timetable: ok({ date: '2026-12-16', dayOfWeek: 3, year: 2026, term: 'FALL', hasTimetable: false, courses: [], weekCourses: [] }) }), '이번 학기 시간표가 아직 없어요'],
    ]
    for (const [data, text] of cases) {
      show(data)
      const card = await screen.findByTestId('class-card')
      expect(card.className).toBe('home-card-dark')
      expect(within(card).getByText(text)).toBeTruthy()
      cleanup()
    }
  })

  test('PC 압축 시간표: home-pc-only 안, 이번 주 전체, 검은 칸 없이 모두 파스텔, 아래 지금·다음 수업 한 줄', async () => {
    const { container } = show(base())
    const grid = await screen.findByTestId('mini-week-grid')
    expect(pc(container).some(el => el.contains(grid))).toBe(true)
    expect(within(grid).getByRole('img', { name: '목요일 과목 목 9시' })).toBeTruthy()
    expect(grid.querySelectorAll('.highlight, [data-highlight]')).toHaveLength(0)
    const ds = within(grid).getByRole('img', { name: '자료구조 수 10시 30분' })
    expect(ds.style.background).not.toBe('')                                          // 지금·다음 수업도 파스텔 그대로
    expect(screen.getByTestId('next-class-line').textContent).toBe('다음 수업 · 자료구조 · 29분 후 시작 · A101')
    expect(grid.querySelector('.mini-grid-head.today').textContent).toBe('수')
    cleanup()
    show(base({ now: '2026-12-16T10:45:00' }))
    expect((await screen.findByTestId('next-class-line')).textContent).toBe('지금 수업 · 자료구조 · 끝까지 1시간 · A101')
    cleanup()
    show(base({ now: '2026-12-16T15:00:00' }))
    const done = await screen.findByTestId('mini-week-grid')
    expect(screen.getByTestId('next-class-line').textContent).toBe('오늘 수업 끝 · 2과목')
  })

  test('모바일·PC 두 벌: 스와이프·프로필 줄·바로가기는 home-mobile-only, 오른쪽 사이드(프로필 카드·내 미팅·인기글)는 home-pc-only', async () => {
    const { container } = show(base())
    await screen.findByTestId('class-card')
    const swipe = screen.getByRole('list', { name: '오늘 카드' })
    expect(mobile(container).some(el => el.contains(swipe))).toBe(true)
    expect(pc(container).some(el => el.contains(swipe))).toBe(false)
    expect(mobile(container).some(el => el.contains(screen.getByRole('navigation', { name: '바로가기' })))).toBe(true)
    const row = screen.getByRole('link', { name: '내 프로필: 준민' })
    expect(mobile(container).some(el => el.contains(row))).toBe(true)
    expect(row.textContent).toBe('준민님컴퓨터소프트웨어과 · 학교 인증됨')
    expect(row.querySelector('.home-status').textContent).toBe('학교 인증됨')          // 인증 상태는 검정 굵게 (시안)
    const side = screen.getByRole('complementary', { name: '내 정보' })
    expect(side.classList.contains('home-pc-only')).toBe(true)
    expect(side.firstElementChild.classList.contains('home-stack')).toBe(true)        // 카드 간격은 안쪽 stack이 맡음
    const card = within(side).getByRole('region', { name: '내 프로필' })
    expect(within(card).getByRole('link', { name: '프로필' }).getAttribute('href')).toBe('/mypage')
    expect(within(card).getByRole('link', { name: '학점 계산' }).getAttribute('href')).toBe('/timetable?view=grades')
    const my = within(side).getByRole('heading', { name: '내 미팅' }).closest('section')
    expect(my.querySelector('.home-row').textContent).toBe('과팅 2:2 · 12/25짝 찾는 중')
    expect(within(my).getByRole('link', { name: '미팅 탭' }).getAttribute('href')).toBe('/meetings')
    expect(within(side).getByRole('heading', { name: '인기글' })).toBeTruthy()
  })

  test('게시판 미리보기: 종류별 최신 글, 익명은 "익명 · ", N은 24시간 새 글이 있을 때만, 글 없는 종류는 "아직 글이 없어요"', async () => {
    show(base())
    const section = (await screen.findByRole('heading', { name: '우리 학교 게시판' })).closest('section')
    const rows = within(section).getAllByRole('listitem')
    expect(rows.map(r => r.textContent.replace(/N$/, ''))).toEqual(['자유자유 최신', '비밀익명 · 비밀 최신', '정보아직 글이 없어요', '과팅 후기아직 글이 없어요'])
    expect(within(rows[0]).getByLabelText('새 글 2개').className).toBe('home-n')
    expect(within(rows[1]).queryByLabelText(/새 글/)).toBeNull()
    expect(within(rows[0]).getByRole('link').getAttribute('href')).toBe('/boards/21')
    expect(within(rows[2]).getByRole('link').getAttribute('href')).toBe('/boards?scope=SCHOOL&type=INFO')
    expect(within(section).getByRole('link', { name: '더 보기' }).getAttribute('href')).toBe('/boards?scope=SCHOOL')
  })

  test('인기글(시안): 순위 숫자 / 제목 / 공감 수, 제목 옆 "최근 7일" (작성자 줄 없음)', async () => {
    show(base())
    const sections = (await screen.findAllByRole('heading', { name: '인기글' })).map(h => h.closest('section'))
    expect(sections).toHaveLength(2)                                            // 모바일 1 + PC 사이드 1
    for (const sec of sections) {
      const link = within(sec).getByRole('link')
      expect(link.getAttribute('href')).toBe('/boards/10')
      expect([...link.children].map(el => el.textContent)).toEqual(['1', '인기 글', '공감 1'])
      expect(within(sec).getByText('최근 7일')).toBeTruthy()
    }
  })

  test('섹션별 오류: 프로필·시간표·미리보기·인기글이 각각 실패해도 그 자리만', async () => {
    for (const key of ['profile', 'timetable', 'boardPreview', 'popular']) {
      show(base({ [key]: FAIL }))
      await screen.findByRole('heading', { level: 1 })
      expect(screen.getAllByText('불러오지 못했어요').length).toBeGreaterThan(0)
      expect(screen.getByRole('navigation', { name: '바로가기' })).toBeTruthy()
      if (key !== 'boardPreview') expect(screen.getByText('자유 최신')).toBeTruthy()
      if (key !== 'timetable') expect(screen.getByText('29분 후 시작')).toBeTruthy()
      else expect(screen.queryByText('29분 후 시작')).toBeNull()
      cleanup()
    }
    show(base({ boardPreview: FAIL }))
    const section = (await screen.findByRole('heading', { name: '우리 학교 게시판' })).closest('section')
    fireEvent.click(within(section).getByRole('button', { name: '다시 시도' }))
    await waitFor(() => expect(getHome).toHaveBeenCalledTimes(6))
  })

  test('빈 상태: 시간표 없음 → 시간표 넣기 (모바일 카드·PC 카드 모두)', async () => {
    show(base({ timetable: ok({ date: '2026-12-16', dayOfWeek: 3, year: 2026, term: 'FALL', hasTimetable: false, courses: [], weekCourses: [] }) }))
    const links = await screen.findAllByRole('link', { name: '시간표 넣기' })
    expect(links).toHaveLength(2)
    expect(links.every(l => l.getAttribute('href') === '/timetable')).toBe(true)
    expect(screen.queryByTestId('mini-week-grid')).toBeNull()
  })

  test('빈 상태: 모집 0개 → 월요일 안내, 인기글 0개 → 숨김, 글 0개 → 첫 글 + 글쓰기, 사진 없음 → 기본 아이콘, 내 미팅 없음 → 작은 카드·PC 카드 빠짐', async () => {
    show(base({
      profile: ok({ name: '준민', department: null, schoolName: '신구대학교', schoolVerified: true, photoUrl: null }),
      myMeetings: ok([]),
      openMeetings: ok({ dept: [], deptTotal: 0, school: [], schoolTotal: 0, restriction: null }),
      popular: ok([]),
      boardPreview: ok(preview()),
    }))
    expect(await screen.findByText('새 모임은 매주 월요일에 열려요')).toBeTruthy()
    expect(screen.queryByRole('heading', { name: '인기글' })).toBeNull()
    expect(screen.getByText('첫 글을 남겨 보세요')).toBeTruthy()
    expect(screen.getByRole('link', { name: '글쓰기' }).getAttribute('href')).toBe('/boards?scope=SCHOOL')
    expect(screen.getAllByTestId('profile-placeholder')).toHaveLength(2)
    expect(screen.getByRole('link', { name: '내 프로필: 준민' }).textContent).toContain('학과 미입력 · 학교 인증됨')
    expect(screen.queryByRole('link', { name: /신청 중/ })).toBeNull()                    // 모바일 작은 카드는 그대로 빠짐
    const my = screen.getByRole('heading', { name: '내 미팅' }).closest('section')         // PC 내 미팅은 항상 (2026-12-15)
    expect(within(my).getByText('이번 주 신청한 모임이 없어요')).toBeTruthy()
    expect(within(my).getByRole('link', { name: '미팅 둘러보기' }).getAttribute('href')).toBe('/meetings')
    expect(within(my).queryByRole('link', { name: '미팅 탭' })).toBeNull()
    expect(screen.getByRole('list', { name: '오늘 카드' }).children).toHaveLength(2)
  })

  test('모집 중 미팅: 작은 카드(요일 · 시각, 큰 날짜, 종류 비율 + 마감 D-n), 카드 전체가 미팅 탭 링크, 신청한 모임은 "신청함", 더 보기', async () => {
    show(base())
    const list = await screen.findByRole('list', { name: '모집 중인 모임 목록' })
    const links = within(list).getAllByRole('link')
    expect(links.map(a => [a.textContent, a.getAttribute('href')])).toEqual([
      ['금 · 18:0012/25과팅 2:2마감 D-7신청함', '/meetings'],
      ['금 · 18:0012/25과팅 2:2마감 D-7', '/meetings'],
      ['금 · 18:0012/25학팅 2:2마감 D-7', '/meetings?kind=SCHOOL'],
    ])
    expect(links[0].querySelector('.home-deadline').className).toBe('home-deadline')      // D-7은 D-3 넘음 → 보조 회색
    expect(links[0].querySelector('.home-meeting-date').textContent).toBe('12/25')
    expect(links[0].getAttribute('aria-label')).toContain('신청함')
    const section = list.closest('section')
    expect(within(section).getByRole('link', { name: '더 보기' }).getAttribute('href')).toBe('/meetings')
  })

  test('모집 중 미팅 공강 표시(U6-a): false → 공강, true → 수업 있어요, 없으면 표시 없음 (읽기 이름에도)', async () => {
    show(base({ openMeetings: ok({ dept: [{ ...meeting(1), classAtMeeting: false }, { ...meeting(2), classAtMeeting: true }], deptTotal: 2,
      school: [{ ...meeting(3, 'SCHOOL'), classAtMeeting: null }], schoolTotal: 1, restriction: null }) }))
    const list = await screen.findByRole('list', { name: '모집 중인 모임 목록' })
    const links = within(list).getAllByRole('link')
    expect(links.map(a => a.querySelector('.class-badge')?.textContent ?? null)).toEqual(['공강', '수업 있어요', null])
    expect(links[0].getAttribute('aria-label')).toContain('공강')
    expect(links[1].getAttribute('aria-label')).toContain('수업 있어요')
    expect(links[2].getAttribute('aria-label')).not.toMatch(/공강|수업 있어요/)
  })

  test('PC 오늘의 공강: 오늘 수업 사이 1시간 이상 빈 시간, 공강에 맞는 모임 수 → 미팅 탭 (0개면 줄 숨김), 이 카드는 PC에만', async () => {
    const { container } = show(base({ openMeetings: ok({ dept: [{ ...meeting(1), classAtMeeting: false }, { ...meeting(2), classAtMeeting: true }], deptTotal: 2,
      school: [{ ...meeting(3, 'SCHOOL'), classAtMeeting: false }], schoolTotal: 1, restriction: null }) }))
    const card = (await screen.findByRole('heading', { name: '오늘의 공강' })).closest('section')
    expect(pc(container).some(el => el.contains(card))).toBe(true)
    expect(mobile(container).some(el => el.contains(card))).toBe(false)
    const side = screen.getByRole('complementary', { name: '내 정보' })
    expect([...side.querySelectorAll('h2')].map(h => h.textContent)).toEqual(['내 미팅', '오늘의 공강', '인기글'])
    expect(within(card).getAllByRole('listitem').map(li => li.textContent)).toEqual(['11:45–13:00 · 1시간 15분'])
    expect(within(card).getByRole('link', { name: /공강에 맞는 모임 2개/ }).getAttribute('href')).toBe('/meetings')
    cleanup()
    show(base({ now: '2026-12-16T15:00:00' }))
    const done = (await screen.findByRole('heading', { name: '오늘의 공강' })).closest('section')
    expect(within(done).getByText('오늘 수업이 끝났어요')).toBeTruthy()
    expect(within(done).queryByRole('link')).toBeNull()                                   // classAtMeeting 없음 → 0개 → 줄 숨김
    cleanup()
    show(base({ timetable: today([course(3, '목요일 과목', '09:00:00', '10:00:00', 4)]) }))
    expect(within((await screen.findByRole('heading', { name: '오늘의 공강' })).closest('section')).getByText('오늘은 수업이 없어요')).toBeTruthy()
  })

  test('모바일 오늘의 공강 한 줄 (A안): 바로가기와 "모집 중인 모임" 사이, 첫 공강 + 외 N, 맞는 모임 링크, 시간표 없으면 안내만', async () => {
    const { container } = show(base({ openMeetings: ok({ dept: [{ ...meeting(1), classAtMeeting: false }, { ...meeting(2), classAtMeeting: false }], deptTotal: 2,
      school: [], schoolTotal: 0, restriction: null }) }))
    const line = await screen.findByTestId('free-line')
    expect(mobile(container).some(el => el.contains(line))).toBe(true)
    expect(pc(container).some(el => el.contains(line))).toBe(false)
    const order = [...container.querySelectorAll('.home-stack > *')]
    const at = (el) => order.findIndex(x => x.contains(el))
    expect(at(screen.getByRole('navigation', { name: '바로가기' }))).toBe(at(line) - 1)
    expect(at(line)).toBeLessThan(at(screen.getByRole('heading', { name: '모집 중인 모임' })))
    expect(line.textContent).toBe('오늘 공강11:45–13:00맞는 모임 2개')
    expect(within(line).getByRole('link').getAttribute('href')).toBe('/meetings')
    cleanup()
    show(base({ timetable: today([course(1, '자료구조', '10:30:00', '11:45:00'), course(2, '운영체제', '13:00:00', '14:15:00'), course(4, '알고리즘', '15:30:00', '16:30:00')]) }))
    expect((await screen.findByTestId('free-line')).textContent).toBe('오늘 공강11:45–13:00 외 1')
    cleanup()
    show(base({ now: '2026-12-16T15:00:00' }))
    const done = await screen.findByTestId('free-line')
    expect(done.textContent).toBe('오늘 공강오늘 수업이 끝났어요')
    expect(within(done).queryByRole('link')).toBeNull()
    cleanup()
    show(base({ timetable: ok({ ...base().timetable.data, hasTimetable: false, courses: [], weekCourses: [] }) }))
    const none = await screen.findByTestId('free-line')
    expect(none.textContent).toBe('오늘 공강시간표를 넣으면 오늘 공강을 알려 드려요')
    expect(within(none).queryByRole('link')).toBeNull()                                    // 시간표 넣기는 수업 카드에만 (중복 없음)
  })

  test('관리자 볼 학교 (2026-12-16): 고르면 저장하고 그 학교로 다시 불러옴, 보기만(글쓰기·공강에 맞는 모임 없음), 서버가 모르는 학교면 저장값 지움', async () => {
    auth.member.role = 'ROLE_ADMIN'
    localStorage.removeItem('adminViewSchoolId')
    const adminHome = (over = {}) => base({ admin: true, myMeetings: null, ...over })
    getHome.mockImplementation((id) => Promise.resolve({ data: id === 3
      ? adminHome({ viewSchool: { schoolId: 3, schoolName: '한빛대학교' },
          openMeetings: ok({ dept: [{ ...meeting(1), classAtMeeting: false }], deptTotal: 1, school: [], schoolTotal: 0, restriction: null }),
          boardPreview: ok(['FREE', 'SECRET', 'INFO', 'MEETING_REVIEW'].map(t => ({ boardType: t, latest: null, newCount: 0 }))) })
      : adminHome({ openMeetings: null, boardPreview: null, viewSchool: null }) }))
    render(<MemoryRouter><Home /></MemoryRouter>)
    const pick = await screen.findByRole('combobox', { name: '볼 학교' })
    await waitFor(() => expect(pick.options).toHaveLength(3))
    fireEvent.change(pick, { target: { value: '3' } })
    expect(localStorage.getItem('adminViewSchoolId')).toBe('3')
    expect(await screen.findByRole('heading', { level: 1, name: 'UNIV3 관리자 · 한빛대학교' })).toBeTruthy()
    expect(getHome).toHaveBeenLastCalledWith(3)
    expect(screen.getByRole('heading', { name: '한빛대학교 게시판' })).toBeTruthy()
    expect(screen.getByText('아직 글이 없어요', { selector: 'p' })).toBeTruthy()
    expect(screen.queryByRole('link', { name: '글쓰기' })).toBeNull()                       // 보기만
    expect(screen.queryByRole('link', { name: /공강에 맞는 모임|맞는 모임/ })).toBeNull()       // 관리자 시간표와 상관없음
    expect(screen.getAllByRole('heading', { name: '인기글' })).toHaveLength(2)
    expect(screen.getAllByRole('link', { name: '더 보기' }).map(a => a.getAttribute('href'))).toContain('/boards?scope=SCHOOL&schoolId=3')
    cleanup()
    // 저장된 학교가 꺼졌거나 없어지면 서버가 viewSchool null → 저장값 지움
    localStorage.setItem('adminViewSchoolId', '99')
    render(<MemoryRouter><Home /></MemoryRouter>)
    expect(await screen.findByRole('heading', { level: 1, name: 'UNIV3 관리자' })).toBeTruthy()
    expect(getHome).toHaveBeenCalledWith(99)
    await waitFor(() => expect(localStorage.getItem('adminViewSchoolId')).toBeNull())
    cleanup()
    // 주소의 ?schoolId가 저장값보다 먼저
    localStorage.setItem('adminViewSchoolId', '1')
    render(<MemoryRouter initialEntries={['/?schoolId=3']}><Home /></MemoryRouter>)
    expect(await screen.findByRole('heading', { level: 1, name: 'UNIV3 관리자 · 한빛대학교' })).toBeTruthy()
    expect(localStorage.getItem('adminViewSchoolId')).toBe('3')
    localStorage.removeItem('adminViewSchoolId')
  })

  test('제한 중이면 제한 띠, 아니면 없음', async () => {
    show(base({ openMeetings: ok({ dept: [], deptTotal: 0, school: [], schoolTotal: 0,
      restriction: { restrictedUntil: '2027-01-15T09:00:00', total: 3, limit: 3, warnings: [] } }) }))
    const band = await screen.findByRole('alert')
    expect(band.textContent).toContain('1월 15일(금) 09:00까지 미팅 신청 제한')
    expect(band.classList.contains('ui-warn')).toBe(true)                               // 경고 띠: 왼쪽 선만 빨강
    cleanup()
    show(base())
    await screen.findByText('29분 후 시작')
    expect(screen.queryByText(/미팅 신청 제한/)).toBeNull()
  })

  test('관리자: 일반과 같은 홈(본인 프로필·본인 시간표·전체 인기글), 학교 섹션은 숨김, 오류 표시·안내 문구·관리자 탭 버튼 없음', async () => {
    auth.member.role = 'ROLE_ADMIN'
    const { container } = show({
      now: '2026-12-16T10:01:00', admin: true,
      profile: ok({ name: '운영자', department: null, schoolName: null, schoolVerified: false, photoUrl: null }),
      timetable: today([course(1, '자료구조', '10:30:00', '11:45:00')]),
      myMeetings: null, openMeetings: null, boardPreview: null,
      popular: ok([board(20, '전체 인기', { scope: 'ALL' })]),
    })
    expect(await screen.findByRole('heading', { level: 1, name: 'UNIV3 관리자' })).toBeTruthy()
    const pick = screen.getByRole('combobox', { name: '볼 학교' })                         // 제목 자리 = 볼 학교 드롭다운 (2026-12-16)
    await waitFor(() => expect([...pick.options].map(o => o.textContent)).toEqual(['학교 고르기', '신구대학교', '한빛대학교']))
    expect(pick.value).toBe('')
    expect(getHome).toHaveBeenCalledWith(null)
    expect(screen.getByRole('link', { name: '내 프로필: 운영자' }).textContent).toBe('운영자님학과 미입력 · 관리자')
    expect(screen.getByRole('region', { name: '내 프로필' }).querySelector('.home-profile-sub').textContent).toBe('학과 미입력 · 관리자')
    expect(screen.getByTestId('class-card').textContent).toContain('29분 후 시작')
    expect(screen.getByTestId('mini-week-grid')).toBeTruthy()
    expect(screen.getAllByRole('heading', { name: '전체 인기글' })).toHaveLength(2)
    expect(screen.getAllByText('전체 인기')).toHaveLength(2)
    expect(screen.getByRole('navigation', { name: '바로가기' })).toBeTruthy()
    expect(screen.queryByRole('heading', { name: '모집 중인 모임' })).toBeNull()
    expect(screen.queryByRole('heading', { name: '우리 학교 게시판' })).toBeNull()
    expect(screen.queryByRole('heading', { name: '내 미팅' })).toBeNull()
    expect(screen.queryByText('불러오지 못했어요')).toBeNull()
    expect(screen.queryByText(/관리자 계정은 학교가 없어서/)).toBeNull()
    expect(screen.queryByRole('link', { name: '관리자 탭으로' })).toBeNull()
    expect(container.querySelector('.home-layout')).toBeTruthy()                          // 일반 홈과 같은 2단 틀
  })

  test('/home 자체가 실패해도 화면이 깨지지 않고 다시 시도', async () => {
    getHome.mockImplementationOnce(() => Promise.reject(new Error('network')))
    render(<MemoryRouter><Home /></MemoryRouter>)
    expect(await screen.findByText('홈을 불러오지 못했어요')).toBeTruthy()
    getHome.mockImplementation(() => Promise.resolve({ data: fixToday(base()) }))
    fireEvent.click(screen.getByRole('button', { name: '다시 시도' }))
    expect(await screen.findByText('29분 후 시작')).toBeTruthy()
  })
})
