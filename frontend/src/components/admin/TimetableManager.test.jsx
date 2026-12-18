import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, fireEvent, cleanup, waitFor, within, act } from '@testing-library/react'

// U4-6 5단계: 관리자 시간표 탭. 학교·학기·학과 고르기 → 등록·수정·삭제, 보이는 것 숨기기, 숨긴 것 해제. 인원수·회원 정보 없음
vi.mock('../../api/axios', () => ({
  adminGetSchools: vi.fn(() => Promise.resolve({ data: [{ schoolId: 7, schoolName: '신구대학교', active: true }, { schoolId: 8, schoolName: '닫은대학교', active: false }] })),
  getTimetables: vi.fn(() => Promise.resolve({ data: { currentYear: 2026, currentTerm: 'FALL', semesters: [] } })),
  adminGetTimetables: vi.fn(),
  adminCreateTimetable: vi.fn(() => Promise.resolve({ data: {} })),
  adminUpdateTimetable: vi.fn(() => Promise.resolve({ data: {} })),
  adminDeleteTimetable: vi.fn(() => Promise.resolve({})),
  adminHideCatalog: vi.fn(() => Promise.resolve({ data: {} })),
  adminUnhideCatalog: vi.fn(() => Promise.resolve({})),
  parseTimetableText: vi.fn(),
}))

import { adminGetTimetables, adminCreateTimetable, adminUpdateTimetable, adminDeleteTimetable, adminHideCatalog, adminUnhideCatalog, parseTimetableText } from '../../api/axios'
import TimetableManager, { semesterOptions } from './TimetableManager'

const t = (dayOfWeek, startTime, endTime) => ({ dayOfWeek, startTime, endTime })
const DATA = {
  department: '컴퓨터공학과', departments: ['컴퓨터공학과'],
  entries: [
    { id: 11, title: '1학년 A반', courseList: false, courses: [{ key: 'k'.repeat(64), name: '자료구조', professor: '김교수', room: null, credit: 3, times: [t(1, '09:00:00', '10:15:00')] }] },
    { id: 10, title: '과목 목록', courseList: true, courses: [{ name: '대학영어', professor: null, room: null, credit: 2, times: [] }] },
  ],
  bundles: [{ key: 'b'.repeat(64), official: false, titles: [], mine: false, credits: null, courseNames: ['운영체제', '알고리즘', '데이터베이스'] }],
  courses: [{ key: 'c'.repeat(64), official: false, name: '운영체제', professor: null, room: null, credit: null, times: [t(2, '13:00:00', '14:15:00')] }],
  hidden: [{ id: 5, kind: 'COURSE', summary: '숨긴과목 · 월 09:00~10:00', hiddenDate: '2026-12-18' }],
}

const click = (el) => act(async () => { fireEvent.click(el) })

async function open() {
  adminGetTimetables.mockResolvedValue({ data: DATA })
  const toast = vi.fn()
  render(<TimetableManager showToast={toast} />)
  await screen.findByRole('option', { name: '신구대학교' })
  await screen.findByRole('option', { name: '2026 2학기' })
  fireEvent.change(screen.getByLabelText('학교'), { target: { value: '7' } })
  fireEvent.change(screen.getByLabelText(/^학과/), { target: { value: ' 컴퓨터공학과 ' } })
  await click(screen.getByRole('button', { name: '보기' }))
  await screen.findByText('신구대학교 · 2026 2학기 · 컴퓨터공학과')
  return toast
}

describe('TimetableManager', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks() })

  test('학기 고르기는 이번 학기 앞 1개 ~ 뒤 2개, 해를 넘김', () => {
    expect(semesterOptions(2026, 'FALL')).toEqual([
      { year: 2026, term: 'SUMMER' }, { year: 2026, term: 'FALL' }, { year: 2026, term: 'WINTER' }, { year: 2027, term: 'SPRING' }])
  })

  test('고른 조건으로 불러오고 등록분·보이는 것·숨긴 것을 보여 줌. 닫은 학교 없음, 인원수 없음', async () => {
    await open()
    expect(adminGetTimetables).toHaveBeenCalledWith({ schoolId: 7, year: 2026, term: 'FALL', department: '컴퓨터공학과' })
    expect(screen.queryByRole('option', { name: '닫은대학교' })).toBeNull()
    expect(screen.getByText('과목 목록 (1과목)')).toBeTruthy()
    expect(screen.getByText('1학년 A반 (1과목)')).toBeTruthy()
    expect(screen.getByText('운영체제, 알고리즘, 데이터베이스')).toBeTruthy()
    expect(screen.getByText('숨긴과목 · 월 09:00~10:00')).toBeTruthy()
    expect(document.body.textContent).not.toMatch(/\d+\s*명/)
  })

  test('과목 숨기기는 확인 창 뒤 학교·학기·학과·key로, 해제도 바로', async () => {
    const toast = await open()
    const row = screen.getByText('운영체제', { selector: 'strong' }).closest('li')
    await click(within(row).getByRole('button', { name: '숨기기' }))
    await click(within(screen.getByRole('alertdialog')).getByRole('button', { name: '숨기기' }))
    expect(adminHideCatalog).toHaveBeenCalledWith({ schoolId: 7, year: 2026, term: 'FALL', department: '컴퓨터공학과', kind: 'COURSE', key: 'c'.repeat(64) })
    expect(toast).toHaveBeenCalledWith('숨겼어요')
    expect(adminGetTimetables).toHaveBeenCalledTimes(2)

    const hidden = screen.getByText('숨긴과목 · 월 09:00~10:00').closest('li')
    await click(within(hidden).getByRole('button', { name: '해제' }))
    expect(adminUnhideCatalog).toHaveBeenCalledWith(5)
  })

  test('묶음 숨기기는 BUNDLE', async () => {
    await open()
    const row = screen.getByText('3과목 시간표').closest('li')
    await click(within(row).getByRole('button', { name: '숨기기' }))
    await click(within(screen.getByRole('alertdialog')).getByRole('button', { name: '숨기기' }))
    expect(adminHideCatalog).toHaveBeenCalledWith(expect.objectContaining({ kind: 'BUNDLE', key: 'b'.repeat(64) }))
  })

  test('시간표 등록: 제목 + 직접 입력 → 학교·학기·학과와 같이 MANUAL로 저장', async () => {
    await open()
    await click(screen.getByRole('button', { name: '시간표 등록' }))
    const dialog = screen.getByRole('dialog', { name: '시간표 등록' })
    expect(within(dialog).getByRole('button', { name: '1과목 저장' }).disabled).toBe(true)     // 제목 없으면
    fireEvent.change(within(dialog).getByLabelText('시간표 제목'), { target: { value: '1학년 B반' } })
    fireEvent.change(within(dialog).getByLabelText('과목 이름'), { target: { value: '이산수학' } })
    expect(within(dialog).queryByText('전공')).toBeNull()
    expect(within(dialog).queryByText('색상')).toBeNull()
    await click(within(dialog).getByRole('button', { name: '1과목 저장' }))
    expect(adminCreateTimetable).toHaveBeenCalledWith({ schoolId: 7, year: 2026, term: 'FALL', department: '컴퓨터공학과', title: '1학년 B반', source: 'MANUAL',
      courses: [{ name: '이산수학', professor: '', room: '', credit: null, times: [{ dayOfWeek: 1, startTime: '09:00', endTime: '10:15' }] }] })
    expect(screen.queryByRole('dialog')).toBeNull()
  })

  test('과목 등록: 글 붙여넣기 AI 정리로 채우면 AI_TEXT, 제목 없음. 저장 실패 메시지는 창에', async () => {
    await open()
    parseTimetableText.mockResolvedValue({ data: { courses: [{ name: '선형대수', professor: '박교수', room: null, credit: 3, times: [t(3, '10:30:00', '11:45:00')] }], notices: [] } })
    adminCreateTimetable.mockRejectedValueOnce({ response: { data: { message: '1번째 과목(선형대수): 이름과 시간이 같은 과목이 이미 있어요.' } } })
    await click(screen.getByRole('button', { name: '과목 등록' }))
    const dialog = screen.getByRole('dialog', { name: '과목 등록' })
    expect(within(dialog).queryByLabelText('시간표 제목')).toBeNull()
    await click(within(dialog).getByRole('button', { name: '글 붙여넣기 AI 정리' }))
    fireEvent.change(within(dialog).getByLabelText('글 붙여넣기 AI 정리'), { target: { value: '선형대수 박교수 수 10:30-11:45 3학점' } })
    await click(within(dialog).getByRole('button', { name: 'AI로 정리' }))
    expect(within(dialog).getByLabelText('과목 이름').value).toBe('선형대수')                     // 빈 첫 칸은 빠지고 AI 과목만
    await click(within(dialog).getByRole('button', { name: '1과목 저장' }))
    expect(adminCreateTimetable).toHaveBeenCalledWith(expect.objectContaining({ title: null, source: 'AI_TEXT',
      courses: [{ name: '선형대수', professor: '박교수', room: '', credit: 3, times: [{ dayOfWeek: 3, startTime: '10:30', endTime: '11:45' }] }] }))
    expect(within(dialog).getByRole('alert').textContent).toContain('이미 있어요')
  })

  test('수정은 기존 과목을 채워서 열고 통째로 저장, 삭제는 확인 창 뒤', async () => {
    await open()
    const entry = screen.getByText('1학년 A반 (1과목)').closest('li')
    await click(within(entry).getByRole('button', { name: '수정' }))
    const dialog = screen.getByRole('dialog', { name: '시간표 수정' })
    expect(within(dialog).getByLabelText('시간표 제목').value).toBe('1학년 A반')
    expect(within(dialog).getByLabelText('과목 이름').value).toBe('자료구조')
    await click(within(dialog).getByRole('button', { name: '1과목 저장' }))
    expect(adminUpdateTimetable).toHaveBeenCalledWith(11, { title: '1학년 A반', source: 'MANUAL',
      courses: [{ originKey: 'k'.repeat(64), name: '자료구조', professor: '김교수', room: '', credit: 3, times: [{ dayOfWeek: 1, startTime: '09:00', endTime: '10:15' }] }] })

    await click(within(entry).getByRole('button', { name: '삭제' }))
    await click(within(screen.getByRole('alertdialog')).getByRole('button', { name: '삭제' }))
    expect(adminDeleteTimetable).toHaveBeenCalledWith(11)
  })

  test('학과를 비우면 학교 전체 과목, 등록 버튼 없음', async () => {
    adminGetTimetables.mockResolvedValue({ data: { ...DATA, department: null, entries: [], bundles: [] } })
    render(<TimetableManager showToast={vi.fn()} />)
    await screen.findByRole('option', { name: '신구대학교' })
    await screen.findByRole('option', { name: '2026 2학기' })
    fireEvent.change(screen.getByLabelText('학교'), { target: { value: '7' } })
    await click(screen.getByRole('button', { name: '보기' }))
    await waitFor(() => expect(adminGetTimetables).toHaveBeenCalledWith({ schoolId: 7, year: 2026, term: 'FALL' }))
    expect(await screen.findByText('회원 목록에 보이는 과목 (학교 전체)')).toBeTruthy()
    expect(screen.queryByRole('button', { name: '시간표 등록' })).toBeNull()
    expect(screen.queryByText('회원 목록에 보이는 시간표')).toBeNull()
  })
})
