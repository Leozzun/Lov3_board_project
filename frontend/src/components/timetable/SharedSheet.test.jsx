import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within, act } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 우리 과 시간표 창 (U4-6): 목록 → 미리보기 → 가져오기(합치기·덮어쓰기·409), 빈 목록, 인원수·신고 없음
vi.mock('../../api/axios', () => ({ getSharedTimetables: vi.fn(), getSharedTimetable: vi.fn(), importSharedTimetable: vi.fn() }))
import * as api from '../../api/axios'
import SharedSheet from './SharedSheet'
import { hasCatalog } from '../../utils/timetableCatalog'

const ok = (data) => Promise.resolve({ data })
const fail = (status, message) => Promise.reject({ response: { status, data: { message } } })
const t = (dayOfWeek, startTime, endTime) => ({ dayOfWeek, startTime, endTime })
const item = { key: 'k1', official: true, titles: ['1학년 A반'], mine: false, credits: 6, courseNames: ['데이터베이스', '운영체제'] }
const preview = { key: 'k1', official: true, titles: ['1학년 A반'], mine: false, credits: 6, replace: { courses: 6, grades: 2 }, courses: [
  { name: '데이터베이스', professor: '김교수', room: 'B201', credit: 3, major: true, times: [t(1, '09:00:00', '10:15:00')] },
  { name: '운영체제', professor: null, room: null, credit: 3, major: false, times: [] }] }

const props = { onClose: vi.fn(), onImported: vi.fn(), showToast: vi.fn() }
const show = async (list = { department: '컴퓨터공학과', timetables: [item] }) => {
  api.getSharedTimetables.mockImplementation(() => ok(list))
  api.getSharedTimetable.mockImplementation(() => ok(preview))
  render(<MemoryRouter><SharedSheet year={2026} term="FALL" {...props} /></MemoryRouter>)
  await act(async () => {})
}
const click = async (el) => { await act(async () => { fireEvent.click(el) }) }
const openPreview = () => click(screen.getByRole('button', { name: /1학년 A반/ }))

describe('우리 과 시간표 창', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks() })

  test('이번 학기부터만', () => {
    expect(hasCatalog(2026, 'WINTER', 2026, 'FALL')).toBe(true)
    expect(hasCatalog(2026, 'SUMMER', 2026, 'FALL')).toBe(false)
    expect(hasCatalog(2027, 'SPRING', 2026, 'FALL')).toBe(true)
  })

  test('미리보기: 확인 안내·주간 표(누를 수 없는 칸)·과목 목록, 합치기가 기본, 결과에 건너뜀·겹침', async () => {
    api.importSharedTimetable.mockImplementation(() => ok({ added: 1, skipped: ['운영체제'], removedCourses: 0, removedGrades: 0, overlaps: [{ course: '데이터베이스', existing: '자료구조' }] }))
    await show()
    await openPreview()
    expect(screen.getByText('학교 포털과 비교해 확인하세요')).toBeTruthy()
    expect(document.querySelectorAll('.ts-sheet div.tt-block')).toHaveLength(1)
    expect(document.querySelectorAll('.ts-sheet button.tt-block')).toHaveLength(0)
    await click(screen.getByRole('button', { name: '가져오기' }))
    const dialog = screen.getByRole('alertdialog')
    expect(within(dialog).getByRole('button', { name: /^합치기/ }).getAttribute('aria-pressed')).toBe('true')
    expect(dialog.textContent).toContain('지금 6과목과 성적 2개가 지워져요')
    await click(within(dialog).getByRole('button', { name: '가져오기' }))
    expect(api.importSharedTimetable).toHaveBeenCalledWith(2026, 'FALL', 'k1', { mode: 'MERGE' })
    const result = screen.getByText('1과목을 넣었어요').closest('.ts-result')
    expect(result.textContent).toContain('이름이 같아서 건너뛴 과목 1개')
    expect(result.textContent).toContain('데이터베이스 ↔ 자료구조')
  })

  test('덮어쓰기: 본 숫자를 보내고, 409면 새 숫자로 다시 확인받은 뒤에만 다시 보냄', async () => {
    api.importSharedTimetable.mockImplementationOnce(() => fail(409, '그 사이')).mockImplementation(() => ok({ added: 2, skipped: [], removedCourses: 7, removedGrades: 3, overlaps: [] }))
    await show()
    await openPreview()
    await click(screen.getByRole('button', { name: '가져오기' }))
    await click(screen.getByRole('button', { name: /^덮어쓰기/ }))
    const confirmBtn = () => document.querySelector('.confirm-actions .danger')
    api.getSharedTimetable.mockImplementation(() => ok({ ...preview, replace: { courses: 7, grades: 3 } }))
    await click(confirmBtn())
    expect(api.importSharedTimetable.mock.calls).toEqual([[2026, 'FALL', 'k1', { mode: 'REPLACE', expectedCourses: 6, expectedGrades: 2 }]])
    const dialog = screen.getByRole('alertdialog')
    expect(dialog.textContent).toContain('다시 확인해 주세요')
    expect(dialog.textContent).toContain('지금 7과목과 성적 3개가 지워져요')
    await click(confirmBtn())
    expect(api.importSharedTimetable.mock.calls[1][3]).toEqual({ mode: 'REPLACE', expectedCourses: 7, expectedGrades: 3 })
    expect(props.onClose).toHaveBeenCalled()
    expect(props.showToast).toHaveBeenCalledWith('2과목을 가져왔어요')
  })

  test('가져오는 사이 목록에서 빠지면(404) 목록으로', async () => {
    api.importSharedTimetable.mockImplementation(() => fail(404, '없는 시간표예요.'))
    await show()
    await openPreview()
    await click(screen.getByRole('button', { name: '가져오기' }))
    await click(document.querySelector('.confirm-actions .primary'))
    expect(screen.queryByRole('alertdialog')).toBeNull()
    expect(screen.getByRole('dialog', { name: '우리 과 시간표' })).toBeTruthy()
    expect(props.showToast).toHaveBeenCalledWith('지금은 볼 수 없는 시간표예요')
  })

  test('목록·미리보기에 인원수와 신고 버튼이 없음, 내 시간표와 같으면 가져오기 없음', async () => {
    await show()
    expect(screen.getByRole('dialog').textContent).not.toMatch(/\d+명|신고|공유/)
    api.getSharedTimetable.mockImplementation(() => ok({ ...preview, mine: true }))
    await openPreview()
    expect(screen.getByRole('dialog').textContent).not.toMatch(/\d+명|신고|공유/)
    expect(screen.getByText('지금 내 시간표와 같아요')).toBeTruthy()
    expect(screen.queryByRole('button', { name: '가져오기' })).toBeNull()
  })

  test('빈 목록: 학과가 없으면 입력 안내, 있으면 언제 나오는지', async () => {
    await show({ department: null, timetables: [] })
    expect(screen.getByRole('link', { name: '학과 입력하러 가기' }).getAttribute('href')).toBe('/mypage')
    cleanup()
    await show({ department: '컴퓨터공학과', timetables: [] })
    expect(screen.getByText(/여러 명이 넣으면 여기에 나와요/)).toBeTruthy()
  })
})
