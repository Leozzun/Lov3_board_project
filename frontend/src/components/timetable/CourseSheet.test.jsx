import { describe, test, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen, cleanup, fireEvent, act, within } from '@testing-library/react'

// 과목 추가 창의 이름 자동완성 (U4-6): 300ms 뒤 2글자부터, 고르면 채움, 적은 시간은 물어봄, 429면 조용히 멈춤, source
vi.mock('../../api/axios', () => ({ searchCatalogCourses: vi.fn(), addTimetableCourse: vi.fn(), updateTimetableCourse: vi.fn(), deleteTimetableCourse: vi.fn() }))
import * as api from '../../api/axios'
import CourseSheet from './CourseSheet'

const t = (dayOfWeek, startTime, endTime) => ({ dayOfWeek, startTime, endTime })
const A = { key: 'a', official: false, name: '자료구조', professor: '김교수', room: 'B201', credit: 2.5, times: [t(2, '13:00:00', '14:15:00')] }
const B = { key: 'b', official: false, name: '자료구조론', professor: null, room: null, credit: null, times: [t(3, '09:00:00', '10:15:00')] }
const found = (courses) => Promise.resolve({ data: { department: null, courses } })

const onSaved = vi.fn()
const show = (props = {}) => render(<CourseSheet year={2026} term="FALL" courses={[]} catalog onClose={() => {}} onSaved={onSaved} {...props} />)
const name = () => screen.getByLabelText('과목 이름')
const type = (value) => fireEvent.change(name(), { target: { value } })
const wait = (ms) => act(async () => { await vi.advanceTimersByTimeAsync(ms) })
const click = (el) => act(async () => { fireEvent.click(el) })
const pick = async (word, label) => { type(word); await wait(300); await click(screen.getByRole('option', { name: label })) }
const options = () => within(screen.getByRole('listbox')).getAllByRole('option')
const save = async () => { await click(screen.getByRole('button', { name: '저장' })); return api.addTimetableCourse.mock.lastCall[2] }

describe('과목 추가 창 자동완성', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    api.searchCatalogCourses.mockImplementation(() => found([A, B]))
    api.addTimetableCourse.mockResolvedValue({ data: {} })
  })
  afterEach(() => { cleanup(); vi.clearAllMocks(); vi.useRealTimers() })

  test('입력이 멈춘 뒤 300ms에 한 번, 공백을 뺀 2글자부터, 같은 말은 다시 안 부름', async () => {
    show()
    type('자'); await wait(400)
    type('자 '); await wait(400)
    expect(api.searchCatalogCourses).not.toHaveBeenCalled()
    type('자료'); await wait(200)
    type('자료구'); await wait(299)
    expect(api.searchCatalogCourses).not.toHaveBeenCalled()
    await wait(1)
    expect(api.searchCatalogCourses.mock.calls).toEqual([[2026, 'FALL', '자료구']])
    expect(options()).toHaveLength(2)
    expect(name().getAttribute('aria-expanded')).toBe('true')
    expect(screen.getByRole('listbox').textContent).not.toMatch(/\d+\s*명/)
    type('자료 구'); await wait(300)
    expect(api.searchCatalogCourses).toHaveBeenCalledTimes(1)
    type('자'); await wait(300)
    expect(screen.queryByRole('listbox')).toBeNull()
  })

  test('늦게 온 옛 응답은 버림', async () => {
    let late
    api.searchCatalogCourses.mockImplementationOnce(() => new Promise(r => { late = r })).mockImplementation(() => found([B]))
    show()
    type('자료'); await wait(300)
    type('자료구조론'); await wait(300)
    await act(async () => { late({ data: { courses: [A] } }) })
    expect(options().map(o => o.querySelector('strong').textContent)).toEqual(['자료구조론'])
  })

  test('고르면 채우고(기본 시간은 묻지 않고 바꿈) CATALOG로 저장, 이름을 바꾸면 직접', async () => {
    show()
    await pick('자료', /김교수/)
    expect(screen.queryByRole('alertdialog')).toBeNull()
    expect(screen.queryByRole('listbox')).toBeNull()
    expect(await save()).toEqual({ name: '자료구조', professor: '김교수', room: 'B201', credit: 2.5, major: false, times: [t(2, '13:00', '14:15')], source: 'CATALOG' })
    fireEvent.change(screen.getByLabelText('교수 (선택)'), { target: { value: '박교수' } })
    expect((await save()).source).toBe('CATALOG')
    type('자료구조 실습')
    expect((await save()).source).toBeUndefined()
  })

  test('다른 과목을 다시 고르면 앞 과목의 교수·강의실·학점이 남지 않고, 학점을 모르면 확인 안내', async () => {
    show()
    await pick('자료', /김교수/)
    await pick('자료구', /자료구조론/)
    expect(screen.queryByRole('alertdialog')).toBeNull()
    expect(screen.getByText('학점을 몰라 3학점으로 넣었어요, 확인해 주세요')).toBeTruthy()
    expect(await save()).toMatchObject({ name: '자료구조론', professor: '', room: '', credit: 3, times: [t(3, '09:00', '10:15')] })
  })

  test('직접 적은 시간이 있으면 바꿀지 물어봄: 그대로 두기 / 바꾸기', async () => {
    show()
    fireEvent.change(screen.getByLabelText('교수 (선택)'), { target: { value: '내가 적은 교수' } })
    fireEvent.change(screen.getByLabelText('요일'), { target: { value: '5' } })
    await pick('자료', /자료구조론/)
    expect(screen.getByRole('alertdialog').textContent).toContain('금 09:00~10:15\n→ 수 09:00~10:15')
    await click(screen.getByRole('button', { name: '그대로 두기' }))
    expect(await save()).toMatchObject({ name: '자료구조론', professor: '내가 적은 교수', times: [t(5, '09:00', '10:15')], source: 'CATALOG' })
    await pick('자료', /김교수/)
    await click(screen.getByRole('button', { name: '바꾸기' }))
    expect(await save()).toMatchObject({ professor: '김교수', times: [t(2, '13:00', '14:15')] })
  })

  test('429면 알리지 않고 1분 동안 멈춤, 직접 입력은 그대로 저장', async () => {
    api.searchCatalogCourses.mockImplementationOnce(() => Promise.reject({ response: { status: 429, data: { message: '잠시 후' } } }))
    show()
    type('자료'); await wait(300)
    type('자료구'); await wait(300)
    expect(api.searchCatalogCourses).toHaveBeenCalledTimes(1)
    expect(screen.queryByRole('alert')).toBeNull()
    expect(await save()).toMatchObject({ name: '자료구' })
    await wait(60_000)
    type('자료구조'); await wait(300)
    expect(api.searchCatalogCourses).toHaveBeenCalledTimes(2)
  })

  test('키보드: 아래·Enter로 고르고 저장은 안 됨, Esc는 목록만 닫음', async () => {
    show()
    type('자료'); await wait(300)
    fireEvent.keyDown(name(), { key: 'ArrowDown' })
    expect(name().getAttribute('aria-activedescendant')).toBe(options()[0].id)
    const enter = fireEvent.keyDown(name(), { key: 'Enter' })
    expect(enter).toBe(false)                                                   // 기본 동작(폼 저장) 막음
    expect(name().value).toBe('자료구조')
    type('자료'); await wait(300)
    fireEvent.keyDown(name(), { key: 'Escape' })
    expect(screen.queryByRole('listbox')).toBeNull()
    expect(screen.getByRole('dialog')).toBeTruthy()
  })

  test('수정 창과 catalog가 아닌 창(학점 화면)은 찾지 않음', async () => {
    show({ catalog: false })
    type('자료구조'); await wait(400)
    cleanup()
    show({ course: { ...A, courseId: 1, colorIndex: 0, major: false } })
    type('운영체제'); await wait(400)
    expect(api.searchCatalogCourses).not.toHaveBeenCalled()
  })
})
