import { describe, test, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within, waitFor, act } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 시간표 공유 화면 (U4-6 4단계): 동의 창 한 번, 스위치, 안 나오는 이유, 목록 → 미리보기 → 가져오기(합치기·덮어쓰기·409), 빈 목록
const auth = vi.hoisted(() => ({ isAdmin: false }))
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => auth }))
vi.mock('../api/axios', () => ({
  getTimetables: vi.fn(), getTimetable: vi.fn(), deleteTimetableSemester: vi.fn(),
  addTimetableCourse: vi.fn(), updateTimetableCourse: vi.fn(), deleteTimetableCourse: vi.fn(),
  getTimetableShare: vi.fn(), updateTimetableShare: vi.fn(), getSharedTimetables: vi.fn(),
  getSharedTimetable: vi.fn(), importSharedTimetable: vi.fn(), reportSharedTimetable: vi.fn(),
}))
import * as api from '../api/axios'
import Timetable from './Timetable'
import { CONSENT, isShareable, shareLine } from '../utils/timetableShare'

const ok = (data) => Promise.resolve({ data })
const fail = (status, message) => Promise.reject({ response: { status, data: { message } } })
const t = (dayOfWeek, startTime, endTime) => ({ dayOfWeek, startTime, endTime })
const mine = [{ courseId: 1, name: '자료구조', professor: null, room: 'A101', credit: 3, major: false, colorIndex: 0, times: [t(2, '10:30:00', '11:45:00')], overlapWith: [] }]
const item = { key: 'k1', users: 4, official: false, titles: [], mine: false, credits: 6, courseNames: ['데이터베이스', '운영체제'] }
const preview = { key: 'k1', users: 4, official: false, titles: [], mine: false, credits: 6, replace: { courses: 6, grades: 2 }, courses: [
  { name: '데이터베이스', professor: '김교수', room: 'B201', credit: 3, major: true, times: [t(1, '09:00:00', '10:15:00')] },
  { name: '운영체제', professor: null, room: null, credit: 3, major: false, times: [] }] }

const show = async ({ shared = false, courses = mine, semester, list = { department: '컴퓨터공학과', timetables: [item] }, path = '/timetable' } = {}) => {
  api.getTimetables.mockImplementation(() => ok({ currentYear: 2026, currentTerm: 'FALL', semesters: [] }))
  api.getTimetable.mockImplementation((year, term) => ok({ year, term, courses }))
  api.getTimetableShare.mockImplementation(() => ok({ shared, department: list.department, semesters: semester ? [{ year: 2026, term: 'FALL', ...semester }] : [] }))
  api.updateTimetableShare.mockImplementation((on) => ok({ shared: on, department: list.department, semesters: [] }))
  api.getSharedTimetables.mockImplementation(() => ok(list))
  api.getSharedTimetable.mockImplementation(() => ok(preview))
  const view = render(<MemoryRouter initialEntries={[path]}><Timetable /></MemoryRouter>)
  await waitFor(() => expect(screen.queryByText('불러오는 중')).toBeNull())
  await act(async () => {})
  return view
}
const click = async (el) => { await act(async () => { fireEvent.click(el) }) }
const openPreview = async () => {
  await click(screen.getByRole('button', { name: /^우리 과 시간표/ }))
  await click(await screen.findByRole('button', { name: /4명이 사용 중/ }))
}

describe('시간표 공유', () => {
  beforeEach(() => { auth.isAdmin = false })
  afterEach(() => { cleanup(); vi.clearAllMocks() })

  test('동의 창: 아직 안 물어봤을 때만, SPEC 문구 그대로, 공유하기 → true 저장', async () => {
    await show({ shared: null })
    const dialog = screen.getByRole('alertdialog', { name: '같은 학교·학과 사람들이 가져갈 수 있게 공유할까요?' })
    expect(dialog.textContent).toContain('이름은 안 보이지만, 인원이 적으면 아는 사람이 짐작할 수 있어요. 알바 같은 개인 일정도 적혀 있으면 같이 보여요.')
    expect(within(dialog).getAllByRole('button').map(b => b.textContent)).toEqual(['안 할래요', '공유하기'])
    await click(within(dialog).getByText('공유하기'))
    expect(api.updateTimetableShare.mock.calls).toEqual([[true]])
    expect(screen.queryByRole('alertdialog')).toBeNull()
    expect(screen.getByRole('switch').getAttribute('aria-checked')).toBe('true')
  })

  test('안 할래요 → false 저장, 다시 안 물어봄. 이미 답한 회원에게는 안 뜸', async () => {
    await show({ shared: null })
    await click(screen.getByText('안 할래요'))
    expect(api.updateTimetableShare.mock.calls).toEqual([[false]])
    expect(screen.queryByRole('alertdialog')).toBeNull()
    cleanup()
    for (const shared of [true, false]) { await show({ shared }); expect(screen.queryByRole('alertdialog')).toBeNull(); cleanup() }
  })

  test('답하지 않고 화면을 나가면 저장하지 않음. 과목이 없으면 안 물어봄', async () => {
    const view = await show({ shared: null })
    expect(screen.getByRole('alertdialog')).toBeTruthy()
    await act(async () => { view.unmount() })
    expect(api.updateTimetableShare).not.toHaveBeenCalled()
    await show({ shared: null, courses: [] })
    expect(screen.queryByRole('alertdialog')).toBeNull()
  })

  test('스위치: 끔 → 켬은 바로 저장(꺼져 있을 때 무엇이 보이는지 적혀 있음), 켬 → 끔', async () => {
    await show({ shared: false })
    expect(document.querySelector('.ts-bar').textContent).toContain(CONSENT.message)
    await click(screen.getByRole('switch', { name: '내 시간표 공유' }))
    await click(screen.getByRole('switch'))
    expect(api.updateTimetableShare.mock.calls).toEqual([[true], [false]])
  })

  test('목록에 안 나오는 이유를 사람 말로 한 줄', async () => {
    const line = (reason, hiddenBy = null) => shareLine(true, { listed: false, reason, hiddenBy })
    expect(shareLine(false, undefined)).toContain('공유를 꺼 두어서')
    expect(line('OFF')).toContain('공유를 꺼 두어서')
    expect(line('NO_SCHOOL')).toContain('학교 인증')
    expect(line('NO_DEPARTMENT')).toContain('학과를 입력하면')
    expect(line('FEW_COURSES')).toContain('3개 이상')
    expect(line('CONTACT')).toContain('연락처')
    expect(line('HIDDEN', 'REPORT')).toBe('신고가 들어와 확인 중이에요')
    expect(line('HIDDEN', 'ADMIN')).toBe('관리자가 숨겼어요')
    expect(shareLine(true, { listed: true })).toContain('나오고 있어요')
    await show({ shared: true, semester: { listed: false, reason: 'HIDDEN', hiddenBy: 'REPORT' } })
    expect(screen.getByText('신고가 들어와 확인 중이에요')).toBeTruthy()
  })

  test('지난 학기와 관리자에게는 공유 칸이 없고 공유 API도 안 부름', async () => {
    expect(isShareable(2026, 'WINTER', 2026, 'FALL')).toBe(true)
    expect(isShareable(2026, 'SUMMER', 2026, 'FALL')).toBe(false)
    expect(isShareable(2027, 'SPRING', 2026, 'FALL')).toBe(true)
    await show({ shared: null, path: '/timetable?year=2026&term=SPRING' })
    expect(screen.queryByRole('switch')).toBeNull()
    cleanup()
    auth.isAdmin = true
    await show({ shared: null })
    expect(screen.queryByRole('switch')).toBeNull()
    expect(screen.queryByRole('alertdialog')).toBeNull()
    expect(api.getTimetableShare).not.toHaveBeenCalled()
    expect(api.getSharedTimetables).not.toHaveBeenCalled()
  })

  test('빈 학기는 맨 위 버튼, 과목이 있으면 한 줄', async () => {
    await show({ courses: [] })
    const buttons = [...document.querySelectorAll('.tt-page .ui-btn.lg')].map(b => b.textContent)
    expect(buttons[0]).toBe('우리 과 시간표 가져오기 (1개)')
    expect(buttons[1]).toBe('직접 추가')
    cleanup()
    await show()
    expect(screen.getByRole('button', { name: '우리 과 시간표 1개' })).toBeTruthy()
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
    expect(screen.queryByRole('dialog')).toBeNull()
    expect(screen.getByText('2과목을 가져왔어요')).toBeTruthy()
  })

  test('가져오는 사이 공유가 꺼지면(404) 목록으로', async () => {
    api.importSharedTimetable.mockImplementation(() => fail(404, '없는 시간표예요.'))
    await show()
    await openPreview()
    await click(screen.getByRole('button', { name: '가져오기' }))
    await click(document.querySelector('.confirm-actions .primary'))
    expect(screen.queryByRole('alertdialog')).toBeNull()
    expect(screen.getByRole('dialog', { name: '우리 과 시간표' })).toBeTruthy()
    expect(screen.getByText('지금은 볼 수 없는 시간표예요')).toBeTruthy()
  })

  test('빈 목록: 학과 없음은 입력 안내, 공유 없음은 먼저 공유해 볼까요(처음이면 동의 창)', async () => {
    await show({ list: { department: null, timetables: [] } })
    await click(screen.getByRole('button', { name: '우리 과 시간표' }))
    expect(screen.getByRole('link', { name: '학과 입력하러 가기' }).getAttribute('href')).toBe('/mypage')
    cleanup()
    await show({ shared: null, courses: [], list: { department: '컴퓨터공학과', timetables: [] } })
    await click(screen.getByRole('button', { name: '우리 과 시간표 가져오기' }))
    expect(screen.getByText(/먼저 공유해 볼까요\?/)).toBeTruthy()
    await click(screen.getByRole('button', { name: '공유하기' }))
    expect(api.updateTimetableShare).not.toHaveBeenCalled()
    await click(within(screen.getByRole('alertdialog')).getByText('공유하기'))
    expect(api.updateTimetableShare).toHaveBeenCalledWith(true)
  })

  test('내 시간표와 같으면 가져오기·신고 없음, 남의 시간표는 확인 뒤 신고', async () => {
    api.reportSharedTimetable.mockImplementation(() => ok(null))
    await show()
    await openPreview()
    await click(screen.getByRole('button', { name: '신고' }))
    await click(within(screen.getByRole('alertdialog')).getByRole('button', { name: '신고' }))
    expect(api.reportSharedTimetable).toHaveBeenCalledWith(2026, 'FALL', 'k1')
    api.getSharedTimetable.mockImplementation(() => ok({ ...preview, mine: true }))
    await click(screen.getByRole('button', { name: /4명이 사용 중/ }))
    expect(screen.getByText('지금 내 시간표와 같아요')).toBeTruthy()
    expect(screen.queryByRole('button', { name: '가져오기' })).toBeNull()
    expect(screen.queryByRole('button', { name: '신고' })).toBeNull()
  })
})
