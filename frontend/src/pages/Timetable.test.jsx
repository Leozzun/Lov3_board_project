import { describe, test, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within, act, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 시간표 탭 (2026-12-15): 시간표·학점 세그먼트, 과목 칸 파스텔(colorIndex) + 테두리, 검은 칸 없음(2026-12-16), 색 고르기 있음
vi.mock('../api/axios', () => ({
  getTimetables: vi.fn(),
  getTimetable: vi.fn(),
  deleteTimetableSemester: vi.fn(),
  addTimetableCourse: vi.fn(),
  updateTimetableCourse: vi.fn(),
  deleteTimetableCourse: vi.fn(),
  getCatalogSetting: vi.fn(),
  seeCatalogNotice: vi.fn(),
  updateCatalogSetting: vi.fn(),
  getCatalogTimetables: vi.fn(),
}))
const auth = vi.hoisted(() => ({ isAdmin: false }))
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => auth }))

import { getTimetables, getTimetable, getCatalogSetting, seeCatalogNotice, updateCatalogSetting, getCatalogTimetables } from '../api/axios'
import Timetable from './Timetable'

const course = (id, name, colorIndex, times, extra = {}) => ({ courseId: id, name, professor: null, room: 'A101', credit: 3, major: false, colorIndex, times, overlapWith: [], ...extra })
const t = (dayOfWeek, startTime, endTime) => ({ dayOfWeek, startTime, endTime })

const show = (year = 2026, term = 'FALL', { noticeSeen = true, excluded = false, empty = false } = {}) => {
  getCatalogSetting.mockResolvedValue({ data: { noticeSeen, excluded } })
  seeCatalogNotice.mockResolvedValue({ data: { noticeSeen: true, excluded: false } })
  updateCatalogSetting.mockImplementation(on => Promise.resolve({ data: { noticeSeen: true, excluded: on } }))
  getTimetables.mockResolvedValue({ data: { currentYear: 2026, currentTerm: 'FALL', semesters: [{ year: 2026, term: 'FALL', courseCount: 3 }] } })
  getTimetable.mockResolvedValue({ data: { year, term, courses: empty ? [] : [
    course(1, '자료구조', 0, [t(2, '10:30:00', '11:45:00')]),
    course(2, '운영체제', 4, [t(2, '13:00:00', '14:15:00')]),
    course(3, '온라인 교양', 1, []),
  ] } })
  const path = year === 2026 ? '/timetable' : `/timetable?year=${year}&term=${term}`
  return render(<MemoryRouter initialEntries={[path]}><Timetable /></MemoryRouter>)
}

describe('시간표 탭 (흑백)', () => {
  beforeEach(() => { vi.useFakeTimers({ toFake: ['Date'] }); vi.setSystemTime(new Date(2026, 11, 15, 10, 1)) })   // 화요일 10:01
  afterEach(() => { cleanup(); vi.clearAllMocks(); vi.useRealTimers() })

  test('세그먼트, 모든 과목 칸은 파스텔(colorIndex), 지금·다음 수업도 검은 칸 아님', async () => {
    show()
    const a = await screen.findByRole('button', { name: /^자료구조 화 10시 30분/ })     // 화요일 10:01 → 다음 수업
    expect(screen.getByRole('tablist', { name: '시간표·학점' }).classList.contains('ui-seg')).toBe(true)
    expect(a.className).toBe('tt-block')
    expect(a.getAttribute('aria-label')).not.toContain('지금·다음 수업')
    const b = screen.getByRole('button', { name: /^운영체제 화 13시/ })
    expect(b.className).toBe('tt-block')
    expect(b.style.background).toBe('rgb(209, 250, 229)')                  // colorIndex 4 = #d1fae5
    expect(b.style.color).toBe('rgb(6, 78, 59)')
    expect(a.style.background).toBe('rgb(255, 227, 227)')                    // colorIndex 0 = #ffe3e3
    expect(document.querySelectorAll('.highlight, [data-highlight]')).toHaveLength(0)
    expect(screen.getByRole('button', { name: /온라인 교양/ }).style.background).toBe('rgb(255, 237, 213)')   // colorIndex 1
  })

  test('과목 창에 색 고르기 10개, 지금 과목 색이 눌린 상태', async () => {
    show()
    fireEvent.click(await screen.findByRole('button', { name: /^운영체제 화 13시/ }))
    const dialog = screen.getByRole('dialog')
    expect(within(dialog).getByText('색상')).toBeTruthy()
    const swatches = within(dialog).getAllByRole('button', { name: /^색상 / })
    expect(swatches).toHaveLength(10)
    expect(within(dialog).getByRole('button', { name: '색상 5' }).getAttribute('aria-pressed')).toBe('true')
  })
})

describe('우리 과 시간표·과목 (U4-6)', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks(); auth.isAdmin = false })
  const entry = () => screen.queryByRole('button', { name: '우리 과 시간표·과목에서 넣기' })
  const click = (el) => act(async () => { fireEvent.click(el) })
  // 학기 표와 과목 목록 설정을 다 받은 뒤
  const ready = async () => { await waitFor(() => expect(getTimetable).toHaveBeenCalled()); await waitFor(() => expect(getCatalogSetting).toHaveBeenCalled()); await act(async () => {}) }

  test('진입점: 과목이 있으면 한 줄, 빈 학기는 맨 위 버튼, 지난 학기는 없음', async () => {
    show()
    await ready()
    expect(entry().className).toContain('ts-open')
    getCatalogTimetables.mockResolvedValue({ data: { department: null, timetables: [] } })
    await click(entry())
    expect(screen.getByRole('dialog', { name: '우리 과 시간표·과목' })).toBeTruthy()
    cleanup()
    show(2026, 'FALL', { empty: true })
    await ready()
    expect(entry().parentElement.firstElementChild).toBe(entry())
    cleanup()
    show(2025, 'FALL', { empty: true })
    await ready()
    expect(entry()).toBeNull()
    expect(screen.getByRole('button', { name: '직접 추가' }).className).toContain('primary')
  })

  test('안내 띠: 나오기만 하면 기록 안 함(다음에 다시 나옴), 확인을 누를 때 기록. 인원수 표현 없음', async () => {
    show(2026, 'FALL', { noticeSeen: false })
    let band = await screen.findByRole('region', { name: /과목 목록에 쓰여요/ })
    await act(async () => {})
    expect(seeCatalogNotice).not.toHaveBeenCalled()
    expect(updateCatalogSetting).not.toHaveBeenCalled()
    expect(document.body.textContent).not.toMatch(/\d+\s*명/)
    expect(band.textContent).toContain('프로필')
    cleanup()
    show(2026, 'FALL', { noticeSeen: false })                 // 누르지 않고 다시 들어옴 → 또 나옴
    band = await screen.findByRole('region', { name: /과목 목록에 쓰여요/ })
    await click(within(band).getByRole('button', { name: '확인' }))
    expect(seeCatalogNotice).toHaveBeenCalledTimes(1)
    expect(updateCatalogSetting).not.toHaveBeenCalled()
    expect(screen.queryByRole('region')).toBeNull()
    expect(screen.queryByRole('switch')).toBeNull()             // 스위치는 프로필로 옮김
  })

  test('안내 띠 닫기(×)도 확인과 같이 기록', async () => {
    show(2026, 'FALL', { noticeSeen: false })
    await click(await screen.findByRole('button', { name: '안내 닫기' }))
    expect(seeCatalogNotice).toHaveBeenCalledTimes(1)
    expect(screen.queryByRole('region')).toBeNull()
  })

  test('안내 띠에서 쓰지 않기 → 쓰지 않기로 기록하고 닫힘', async () => {
    show(2026, 'FALL', { noticeSeen: false })
    await click(await screen.findByRole('button', { name: '쓰지 않기' }))
    expect(updateCatalogSetting).toHaveBeenLastCalledWith(true)
    expect(seeCatalogNotice).not.toHaveBeenCalled()
    expect(screen.queryByRole('region')).toBeNull()
  })

  test('기록이 실패하면 띠가 남음', async () => {
    show(2026, 'FALL', { noticeSeen: false })
    seeCatalogNotice.mockRejectedValueOnce({ response: { data: { message: '잠시 뒤에' } } })
    await click(await screen.findByRole('button', { name: '확인' }))
    expect(screen.getByRole('region', { name: /과목 목록에 쓰여요/ })).toBeTruthy()
  })

  test('이미 본 회원은 띠 없음, 관리자는 진입점·띠·스위치 없음', async () => {
    show()
    await ready()
    expect(screen.queryByRole('region')).toBeNull()
    expect(seeCatalogNotice).not.toHaveBeenCalled()
    cleanup()
    vi.clearAllMocks()
    auth.isAdmin = true
    show()
    await screen.findByRole('button', { name: /^자료구조/ })
    expect(getCatalogSetting).not.toHaveBeenCalled()
    expect(entry()).toBeNull()
    expect(screen.queryByRole('switch')).toBeNull()
  })
})
