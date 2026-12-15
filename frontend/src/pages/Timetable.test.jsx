import { describe, test, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 시간표 탭 (2026-12-15): 시간표·학점 세그먼트, 과목 칸 파스텔(colorIndex) + 테두리, 이번 학기 오늘 지금·다음 수업 칸만 검정, 색 고르기 있음
vi.mock('../api/axios', () => ({
  getTimetables: vi.fn(),
  getTimetable: vi.fn(),
  deleteTimetableSemester: vi.fn(),
  addTimetableCourse: vi.fn(),
  updateTimetableCourse: vi.fn(),
  deleteTimetableCourse: vi.fn(),
}))

import { getTimetables, getTimetable } from '../api/axios'
import Timetable from './Timetable'

const course = (id, name, colorIndex, times, extra = {}) => ({ courseId: id, name, professor: null, room: 'A101', credit: 3, major: false, colorIndex, times, overlapWith: [], ...extra })
const t = (dayOfWeek, startTime, endTime) => ({ dayOfWeek, startTime, endTime })

const show = (year = 2026, term = 'FALL') => {
  getTimetables.mockResolvedValue({ data: { currentYear: 2026, currentTerm: 'FALL', semesters: [{ year: 2026, term: 'FALL', courseCount: 3 }] } })
  getTimetable.mockResolvedValue({ data: { year, term, courses: [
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

  test('세그먼트, 과목 칸은 파스텔(colorIndex)로, 오늘 다음 수업 하나만 검은 칸', async () => {
    show()
    const a = await screen.findByRole('button', { name: /^자료구조 화 10시 30분/ })
    expect(screen.getByRole('tablist', { name: '시간표·학점' }).classList.contains('ui-seg')).toBe(true)
    expect(a.className).toBe('tt-block highlight')
    expect(a.getAttribute('aria-label')).toContain('지금·다음 수업')
    const b = screen.getByRole('button', { name: /^운영체제 화 13시/ })
    expect(b.className).toBe('tt-block')
    expect(b.style.background).toBe('rgb(209, 250, 229)')                  // colorIndex 4 = #d1fae5
    expect(b.style.color).toBe('rgb(6, 78, 59)')
    expect(a.style.background).toBe('')                                      // 검은 칸은 CSS(highlight)가 칠함
    expect(document.querySelectorAll('[data-highlight="true"]')).toHaveLength(1)
    expect(screen.getByRole('button', { name: /온라인 교양/ }).style.background).toBe('rgb(255, 237, 213)')   // colorIndex 1
  })

  test('지난 학기를 볼 때는 검은 칸 없음', async () => {
    show(2025, 'SPRING')
    await screen.findByRole('button', { name: /^자료구조/ })
    expect(document.querySelectorAll('[data-highlight="true"]')).toHaveLength(0)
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
