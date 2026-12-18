import { describe, test, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen, fireEvent, cleanup, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 관리자 지표 탭 (U8): 숫자 카드·막대 차트·표, 볼 학교 공유, 빈 데이터
vi.mock('../../api/axios', () => ({
  adminGetStats: vi.fn(),
  adminGetSchools: vi.fn(() => Promise.resolve({ data: [{ schoolId: 7, schoolName: '신구대학교', active: true }] })),
}))

import { adminGetStats } from '../../api/axios'
import { clearAdminView } from '../../utils/adminView'
import StatsPanel from './StatsPanel'
import { niceMax } from './StatBars'

const day = (base, n) => new Date(Date.UTC(2026, 11, base + n)).toISOString().slice(0, 10)
const mc = (o = {}) => ({ meetings: 0, applied: 0, userCanceled: 0, matched: 0, left: 0, otherCanceled: 0, matchRate: null, leaveRate: null, ...o })
const aiCount = (o = {}) => ({ calls: 0, failed: 0, timeout: 0, format: 0, rejected: 0, failRate: null, ...o })
const stats = (o = {}) => ({
  schoolId: null, schoolName: null, today: '2026-12-17', thisWeek: '2026-12-14', recordedFrom: '2026-12-16',
  members: { total: 1234, verified: 1100, signupToday: 3, signupThisWeek: 12, withdrawThisWeek: 2 },
  weeks: Array.from({ length: 12 }, (_, i) => ({ weekStart: day(14, (i - 11) * 7), signup: i, withdraw: 0, post: i, comment: 2 * i, report: 0,
    warningLinkMissed: 0, warningLateCancel: 0, warningNoShow: i === 11 ? 4 : 0, warningCanceled: 0, noShowReport: 0 })),
  days: Array.from({ length: 30 }, (_, i) => ({ date: day(17, i - 29), signup: 1, post: 0, comment: 0, report: 0 })),
  meetingWeeks: Array.from({ length: 12 }, (_, i) => {
    const dept = i === 10 ? mc({ meetings: 2, applied: 20, matched: 12, left: 1, otherCanceled: 3, matchRate: 66.7, leaveRate: 8.3 }) : mc()
    return { weekStart: day(14, (i - 10) * 7), dept, school: mc(), total: dept }
  }),
  topSchools: [{ schoolId: 7, schoolName: '신구대학교', members: 800 }],
  ai: { failTrackedFrom: '2026-12-17', today: aiCount({ calls: 8, failed: 1, format: 1, failRate: 25 }), last30Days: aiCount({ calls: 108, failed: 1, format: 1, rejected: 5, failRate: 25 }),
    days: Array.from({ length: 30 }, (_, i) => ({ date: day(17, i - 29), count: aiCount({ calls: i }) })),
    features: [{ feature: 'TIMETABLE_TEXT', count: aiCount({ calls: 108, failed: 1, format: 1, rejected: 5, failRate: 25 }) }] },
  timetable: { year: 2026, term: 'FALL', visibleBundles: 4, visibleCourses: 1520, excluded: 7,
    sources: [{ source: 'MANUAL', courses: 600, rate: 60 }, { source: 'AI_TEXT', courses: 250, rate: 25 }, { source: 'AI_IMAGE', courses: 50, rate: 5 }, { source: 'CATALOG', courses: 100, rate: 10 }] },
  ...o,
})
const show = () => render(<MemoryRouter><StatsPanel /></MemoryRouter>)
const tile = (label) => screen.getByText(label).closest('.st-tile').textContent

describe('StatsPanel', () => {
  beforeEach(() => { clearAdminView(); adminGetStats.mockImplementation(() => Promise.resolve({ data: stats() })) })
  afterEach(() => { cleanup(); vi.clearAllMocks() })

  test('숫자 카드와 성사율·매칭 후 취소율, 기록 시작일 안내, AI 종류별 실패', async () => {
    show()
    await screen.findByText('전체 회원')
    expect(adminGetStats).toHaveBeenCalledWith(null)
    expect(tile('전체 회원')).toContain('1,234')
    expect(tile('이번 주 매칭 성사율')).toContain('66.7%')
    expect(tile('이번 주 매칭 후 취소율')).toContain('8.3%')
    expect(tile('이번 주 매칭 후 취소율')).toContain('함께 취소 3')
    expect(tile('오늘 AI 호출 (전체)')).toContain('실패율 25%')
    expect(screen.getByText(/12\/16부터 매일 기록해요/)).toBeTruthy()
    const ai = screen.getByRole('table', { name: 'AI 기능별' })
    expect(within(ai).getAllByRole('columnheader').map(h => h.textContent)).toEqual(['기능', '호출', '실패', '시간 초과', '형식 오류', '실패율', '거절'])
    expect(within(ai).getByRole('row', { name: /시간표 글 정리 108 1 0 1 25% 5/ })).toBeTruthy()
  })

  test('기간을 30일로 바꾸면 가입·글 차트만 날짜별로 바뀐다', async () => {
    show()
    expect(await screen.findByRole('region', { name: '주별 가입' })).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: '최근 30일' }))
    const chart = screen.getByRole('region', { name: '날짜별 가입' })
    expect(chart.querySelectorAll('.st-col')).toHaveLength(30)
    expect(screen.getByRole('region', { name: '과팅 신청·매칭' }).querySelectorAll('.st-col')).toHaveLength(12)
  })

  test('학교를 고르면 그 학교로 다시 부르고, 탈퇴 수는 전체에서만 보인다고 알린다', async () => {
    show()
    await screen.findByRole('option', { name: '신구대학교' })
    expect(screen.getByRole('option', { name: '전체 학교' })).toBeTruthy()
    adminGetStats.mockImplementation(() => Promise.resolve({ data: stats({ schoolId: 7, members: { total: 800, verified: 800, signupToday: 0, signupThisWeek: 1, withdrawThisWeek: null } }) }))
    fireEvent.change(screen.getByLabelText('볼 학교'), { target: { value: '7' } })
    await waitFor(() => expect(adminGetStats).toHaveBeenLastCalledWith(7))
    await waitFor(() => expect(tile('이번 주 탈퇴')).toContain('전체에서만 보여요'))
  })

  test('마우스를 올리면 그 주 값이 말풍선에 보이고, 기록이 없는 차트는 빈 안내', async () => {
    show()
    const dept = await screen.findByRole('region', { name: '과팅 신청·매칭' })
    fireEvent.mouseEnter(dept.querySelectorAll('.st-col')[10])
    expect(dept.querySelector('.st-tip').textContent).toContain('이번 주')
    expect(dept.querySelector('.st-tip').textContent).toContain('66.7% 성사율')
    expect(within(screen.getByRole('region', { name: '학팅 신청·매칭' })).getByText('아직 기록이 없어요')).toBeTruthy()
  })

  test('아래쪽은 왼쪽(경고·AI 호출)·오른쪽(학교·AI 기능별) 두 열로 쌓는다', async () => {
    const { container } = show()
    await screen.findByText('전체 회원')
    const columns = [...container.querySelectorAll('.st-stack')].map(col => [...col.querySelectorAll('h3')].map(h => h.textContent))
    expect(columns).toEqual([['경고·노쇼·신고', '날짜별 AI 호출'], ['회원이 많은 학교', 'AI 기능별']])
  })

  test('우리 과 시간표·과목 목록: 보이는 수, 쓰지 않기, 넣은 방법 비율. 학과별 세부 없음', async () => {
    show()
    await screen.findByText('우리 과 시간표·과목 목록 · 2026 2학기')
    expect(tile('회원 목록에 보이는 시간표')).toContain('4')
    expect(tile('회원 목록에 보이는 과목')).toContain('1,520')
    expect(tile('쓰지 않기를 켠 회원')).toContain('7')
    const t = screen.getByRole('table', { name: '과목을 넣은 방법' })
    expect(within(t).getAllByRole('row').slice(1).map(r => r.textContent)).toEqual(['직접 입력60060%', 'AI 글 정리25025%', 'AI 사진 인식505%', '우리 과 목록에서10010%'])
    expect(screen.queryByText(/학과별/)).toBeNull()
  })

  test('불러오지 못하면 안내한다', async () => {
    adminGetStats.mockImplementation(() => Promise.reject(new Error('x')))
    show()
    expect((await screen.findByRole('alert')).textContent).toBe('지표를 불러오지 못했어요.')
  })

  test('눈금 최댓값은 1·2·5 단위', () => {
    expect([0, 1, 3, 10, 12, 70].map(niceMax)).toEqual([1, 1, 5, 10, 20, 100])
  })
})
