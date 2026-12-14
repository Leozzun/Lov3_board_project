import { describe, test, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 시간표 탭 (2026-12-15 B안 흑백): 시간표·학점 세그먼트, 과목 칸 흑백 명암 + 테두리, 이번 학기 오늘 지금·다음 수업 칸만 검정, 색 고르기 없음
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

  test('세그먼트, 과목 칸은 명암(colorIndex)으로, 오늘 다음 수업 하나만 검은 칸', async () => {
    show()
    const a = await screen.findByRole('button', { name: /^자료구조 화 10시 30분/ })
    expect(screen.getByRole('tablist', { name: '시간표·학점' }).classList.contains('ui-seg')).toBe(true)
    expect(a.className).toBe('tt-block highlight')
    expect(a.getAttribute('aria-label')).toContain('지금·다음 수업')
    const b = screen.getByRole('button', { name: /^운영체제 화 13시/ })
    expect(b.className).toBe('tt-block')
    expect(b.style.background).toBe('rgba(0, 0, 0, 0.2)')
    expect(document.querySelectorAll('[data-highlight="true"]')).toHaveLength(1)
    expect(screen.getByRole('button', { name: /온라인 교양/ }).style.background).toBe('rgba(0, 0, 0, 0.095)')
  })

  test('지난 학기를 볼 때는 검은 칸 없음', async () => {
    show(2025, 'SPRING')
    await screen.findByRole('button', { name: /^자료구조/ })
    expect(document.querySelectorAll('[data-highlight="true"]')).toHaveLength(0)
  })

  test('과목 창에 색 고르기 없음 (명암은 자동)', async () => {
    show()
    fireEvent.click(await screen.findByRole('button', { name: /^운영체제 화 13시/ }))
    const dialog = screen.getByRole('dialog')
    expect(within(dialog).queryByText('색상')).toBeNull()
    expect(within(dialog).queryByRole('button', { name: /^색상 / })).toBeNull()
  })
})
