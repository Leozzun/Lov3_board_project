import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within, act } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 우리 과 시간표·과목 창 (U4-6). 시간표: 목록 → 미리보기 → 가져오기(합치기·덮어쓰기·409) / 과목: 검색·여러 개 체크·겹침 → 넣기. 빈 목록, 인원수 없음
vi.mock('../../api/axios', () => ({ getCatalogTimetables: vi.fn(), getCatalogTimetable: vi.fn(), importCatalogTimetable: vi.fn(), getCatalogCourses: vi.fn(), addTimetableCourses: vi.fn() }))
import * as api from '../../api/axios'
import CatalogSheet from './CatalogSheet'
import { hasCatalog } from '../../utils/timetableCatalog'

const ok = (data) => Promise.resolve({ data })
const fail = (status, message) => Promise.reject({ response: { status, data: { message } } })
const t = (dayOfWeek, startTime, endTime) => ({ dayOfWeek, startTime, endTime })
const item = { key: 'k1', official: true, titles: ['1학년 A반'], mine: false, credits: 6, courseNames: ['데이터베이스', '운영체제'] }
const preview = { key: 'k1', official: true, titles: ['1학년 A반'], mine: false, credits: null, replace: { courses: 6, grades: 2 }, courses: [
  { name: '데이터베이스', professor: '김교수', room: 'B201', credit: 3, times: [t(1, '09:00:00', '10:15:00')] },
  { name: '운영체제', professor: null, room: null, credit: null, times: [] }] }

const props = { onClose: vi.fn(), onImported: vi.fn(), showToast: vi.fn() }
const mine = [{ courseId: 1, name: '영어', times: [t(1, '09:30:00', '10:30:00')] }]
const show = async (list = { department: '컴퓨터공학과', timetables: [item] }) => {
  api.getCatalogTimetables.mockImplementation(() => ok(list))
  api.getCatalogTimetable.mockImplementation(() => ok(preview))
  render(<MemoryRouter><CatalogSheet year={2026} term="FALL" existingCourses={mine} {...props} /></MemoryRouter>)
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
    api.importCatalogTimetable.mockImplementation(() => ok({ added: 1, skipped: ['운영체제'], removedCourses: 0, removedGrades: 0, overlaps: [{ course: '데이터베이스', existing: '자료구조' }], creditUnknown: ['데이터베이스'] }))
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
    expect(api.importCatalogTimetable).toHaveBeenCalledWith(2026, 'FALL', 'k1', { mode: 'MERGE' })
    const result = screen.getByText('1과목을 넣었어요').closest('.ts-result')
    expect(result.textContent).toContain('이름이 같아서 건너뛴 과목 1개')
    expect(result.textContent).toContain('데이터베이스 ↔ 자료구조')
    expect(screen.getByText('학점을 몰라 3학점으로 넣었어요, 확인해 주세요').closest('.tt-panel').querySelector('li').textContent).toBe('데이터베이스')
  })

  test('덮어쓰기: 본 숫자를 보내고, 409면 새 숫자로 다시 확인받은 뒤에만 다시 보냄', async () => {
    api.importCatalogTimetable.mockImplementationOnce(() => fail(409, '그 사이')).mockImplementation(() => ok({ added: 2, skipped: [], removedCourses: 7, removedGrades: 3, overlaps: [], creditUnknown: [] }))
    await show()
    await openPreview()
    await click(screen.getByRole('button', { name: '가져오기' }))
    await click(screen.getByRole('button', { name: /^덮어쓰기/ }))
    const confirmBtn = () => document.querySelector('.confirm-actions .danger')
    api.getCatalogTimetable.mockImplementation(() => ok({ ...preview, replace: { courses: 7, grades: 3 } }))
    await click(confirmBtn())
    expect(api.importCatalogTimetable.mock.calls).toEqual([[2026, 'FALL', 'k1', { mode: 'REPLACE', expectedCourses: 6, expectedGrades: 2 }]])
    const dialog = screen.getByRole('alertdialog')
    expect(dialog.textContent).toContain('다시 확인해 주세요')
    expect(dialog.textContent).toContain('지금 7과목과 성적 3개가 지워져요')
    await click(confirmBtn())
    expect(api.importCatalogTimetable.mock.calls[1][3]).toEqual({ mode: 'REPLACE', expectedCourses: 7, expectedGrades: 3 })
    expect(props.onClose).toHaveBeenCalled()
    expect(props.showToast).toHaveBeenCalledWith('2과목을 넣었어요')
  })

  test('가져오는 사이 목록에서 빠지면(404) 목록으로', async () => {
    api.importCatalogTimetable.mockImplementation(() => fail(404, '없는 시간표예요.'))
    await show()
    await openPreview()
    await click(screen.getByRole('button', { name: '가져오기' }))
    await click(document.querySelector('.confirm-actions .primary'))
    expect(screen.queryByRole('alertdialog')).toBeNull()
    expect(screen.getByRole('dialog', { name: '우리 과 시간표·과목' })).toBeTruthy()
    expect(props.showToast).toHaveBeenCalledWith('지금은 볼 수 없는 시간표예요')
  })

  test('목록·미리보기에 인원수와 신고 버튼이 없음, 내 시간표와 같으면 가져오기 없음', async () => {
    await show()
    expect(screen.getByRole('dialog').textContent).not.toMatch(/\d+\s*명|여러 명|신고|공유/)
    api.getCatalogTimetable.mockImplementation(() => ok({ ...preview, mine: true }))
    await openPreview()
    expect(screen.getByRole('dialog').textContent).not.toMatch(/\d+\s*명|여러 명|신고|공유/)
    expect(screen.getByText('지금 내 시간표와 같아요')).toBeTruthy()
    expect(screen.queryByRole('button', { name: '가져오기' })).toBeNull()
  })

  test('빈 목록: 학과가 없으면 입력 안내, 있으면 더 생기면 보인다고만 (기준 숫자 없음)', async () => {
    await show({ department: null, timetables: [] })
    expect(screen.getByRole('link', { name: '학과 입력하러 가기' }).getAttribute('href')).toBe('/mypage')
    cleanup()
    await show({ department: '컴퓨터공학과', timetables: [] })
    expect(screen.getByText(/같은 과목을 넣은 사람이 더 생기면 보여요/)).toBeTruthy()
    expect(screen.getByRole('dialog').textContent).not.toMatch(/\d+\s*명/)
    api.getCatalogCourses.mockImplementation(() => ok({ department: '컴퓨터공학과', courses: [] }))
    await click(screen.getByRole('tab', { name: '과목' }))
    expect(screen.getAllByText(/같은 과목을 넣은 사람이 더 생기면 보여요/)).toHaveLength(2)
  })

  const course = (key, name, times, extra = {}) => ({ key, official: false, name, professor: null, room: null, credit: 3, times, ...extra })
  const openCourses = async (courses) => {
    api.getCatalogCourses.mockImplementation(() => ok({ department: '컴퓨터공학과', courses }))
    await show()
    expect(api.getCatalogCourses).not.toHaveBeenCalled()                      // 과목 칸을 열 때만
    await click(screen.getByRole('tab', { name: '과목' }))
  }
  const list = [course('a', '자료 구조', [t(1, '09:00:00', '10:15:00')], { professor: '김교수', room: 'B201', credit: 2.5 }),
    course('b', '운영체제', [t(2, '09:00:00', '10:15:00')], { credit: null }), course('c', '알고리즘', [t(2, '10:00:00', '11:00:00')]), course('d', '영어', [])]

  test('과목: 검색은 공백·대소문자 무시, 거른 뒤에도 고른 것 유지, 겹침은 경고만, CATALOG로 한 번에', async () => {
    await openCourses(list)
    expect(screen.getByRole('button', { name: '과목 넣기' }).disabled).toBe(true)
    expect(screen.getByText('영어').closest('label').textContent).toContain('이미 있어요')
    await click(screen.getByRole('checkbox', { name: /자료 구조/ }))
    expect(screen.getByText('⚠ 시간이 겹쳐요')).toBeTruthy()                   // 내 시간표의 영어와
    await click(screen.getByRole('checkbox', { name: /자료 구조/ }))
    await click(screen.getByRole('checkbox', { name: /운영체제/ }))
    expect(screen.queryByText(/시간이 겹/)).toBeNull()
    await click(screen.getByRole('checkbox', { name: /알고리즘/ }))
    expect(screen.getAllByText('⚠ 시간이 겹쳐요')).toHaveLength(2)             // 고른 과목끼리
    fireEvent.change(screen.getByLabelText('과목 이름으로 찾기'), { target: { value: '자료구' } })
    expect(screen.getAllByRole('checkbox')).toHaveLength(1)
    api.addTimetableCourses.mockImplementation(() => ok({}))
    await click(screen.getByRole('button', { name: '2과목 넣기' }))
    expect(api.addTimetableCourses).toHaveBeenCalledWith(2026, 'FALL', { source: 'CATALOG', courses: [
      { name: '운영체제', professor: null, room: null, credit: null, major: false, times: [t(2, '09:00', '10:15')] },
      { name: '알고리즘', professor: null, room: null, credit: 3, major: false, times: [t(2, '10:00', '11:00')] }] })
    expect(props.onImported).toHaveBeenCalled()
    expect(props.onClose).not.toHaveBeenCalled()                               // 학점을 모르는 과목을 알려 줘야 해서
    expect(document.querySelector('.ts-result').textContent).toContain('학점을 몰라 3학점으로 넣었어요, 확인해 주세요운영체제')
  })

  test('과목: 시간표 칸에 갔다 와도 고른 것 유지, 실패하면 이유를 보여 주고 그대로, 다 알면 바로 닫힘', async () => {
    await openCourses(list)
    await click(screen.getByRole('checkbox', { name: /알고리즘/ }))
    await click(screen.getByRole('tab', { name: '시간표' }))
    await click(screen.getByRole('tab', { name: '과목' }))
    api.addTimetableCourses.mockImplementationOnce(() => fail(400, '한 학기에 과목은 30개까지')).mockImplementation(() => ok({}))
    await click(screen.getByRole('button', { name: '1과목 넣기' }))
    expect(screen.getByRole('alert').textContent).toContain('30개까지')
    await click(screen.getByRole('button', { name: '1과목 넣기' }))
    expect(props.showToast).toHaveBeenCalledWith('1과목을 넣었어요')
    expect(props.onClose).toHaveBeenCalled()
    expect(api.getCatalogCourses).toHaveBeenCalledTimes(1)
  })

  test('과목: 불러오지 못하면(429 등) 이유와 다시 불러오기', async () => {
    api.getCatalogCourses.mockImplementationOnce(() => fail(429, '잠시 후 다시 시도해 주세요.')).mockImplementation(() => ok({ department: '컴퓨터공학과', courses: list }))
    await show()
    await click(screen.getByRole('tab', { name: '과목' }))
    expect(screen.getByRole('alert').textContent).toBe('잠시 후 다시 시도해 주세요.')
    await click(screen.getByRole('button', { name: '다시 불러오기' }))
    expect(screen.getAllByRole('checkbox')).toHaveLength(4)
  })
})
