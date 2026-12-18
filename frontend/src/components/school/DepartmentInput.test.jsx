import { test, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen, fireEvent, cleanup, act } from '@testing-library/react'
import { useState } from 'react'

// U4-7: 학과 입력칸 — 내 학교 목록에서 2글자부터 찾고, 고르면 공식 이름 + 번호, 고치면 직접 입력, 출처 표시
vi.mock('../../api/axios', () => ({ getMyDepartments: vi.fn() }))
import { getMyDepartments } from '../../api/axios'
import DepartmentInput, { clearDepartmentCache, deptSearchKey } from './DepartmentInput'

const LIST = [
  { departmentId: 1, departmentName: '컴퓨터공학과' }, { departmentId: 2, departmentName: '간호학과' },
  { departmentId: 3, departmentName: '간호과(3년제)' }, { departmentId: 4, departmentName: '소프트웨어학부' },
]
beforeEach(() => { clearDepartmentCache(); getMyDepartments.mockResolvedValue({ data: { departments: LIST, source: '대학알리미' } }) })
afterEach(() => { cleanup(); vi.clearAllMocks() })

let last
function Box({ initial = { name: '', departmentId: null } }) {
  const [v, setV] = useState(initial)
  last = v
  return <DepartmentInput id="d" value={v} onChange={setV} />
}
const show = async (initial) => { render(<Box initial={initial} />); await act(async () => {}) }
const type = (text) => fireEvent.change(screen.getByRole('combobox'), { target: { value: text } })
const options = () => screen.queryAllByRole('option').map(o => o.textContent)

test('2글자부터 찾고 마지막 줄은 직접 입력, 출처 표시', async () => {
  await show()
  expect(screen.getByText('학과 목록 출처: 대학알리미')).toBeTruthy()
  type('간')
  expect(options()).toEqual([])
  type('간호')
  expect(options()).toEqual(['간호학과', '간호과(3년제)', '‘간호’ 직접 입력'])
  type('컴퓨터 공학과')   // 공백·끝의 "과" 무시
  expect(options()).toEqual(['컴퓨터공학과', '‘컴퓨터 공학과’ 직접 입력'])
})

test('고르면 공식 이름과 번호, 글자를 고치면 번호가 빠짐', async () => {
  await show()
  type('소프트')
  fireEvent.click(screen.getByText('소프트웨어학부'))
  expect(last).toEqual({ name: '소프트웨어학부', departmentId: 4 })
  expect(screen.getByText('✓ 학과 목록에서 골랐어요')).toBeTruthy()
  expect(options()).toEqual([])
  type('소프트웨어학부 ')
  expect(last.departmentId).toBeNull()
  expect(screen.getByText(/직접 입력한 학과예요/)).toBeTruthy()
})

test('직접 입력 줄을 누르면 목록만 닫히고 적은 글자 그대로', async () => {
  await show()
  type('간호 학부')
  fireEvent.click(screen.getByText('‘간호 학부’ 직접 입력'))
  expect(options()).toEqual([])
  expect(last).toEqual({ name: '간호 학부', departmentId: null })
})

test('키보드: 아래로 고르고 Enter, Esc는 닫기, 한글 조합 중 Enter 무시', async () => {
  await show()
  const input = screen.getByRole('combobox')
  type('간호')
  fireEvent.keyDown(input, { key: 'ArrowDown' })
  fireEvent.keyDown(input, { key: 'Enter', isComposing: true })
  expect(last.departmentId).toBeNull()
  fireEvent.keyDown(input, { key: 'Enter' })
  expect(last).toEqual({ name: '간호학과', departmentId: 2 })
  type('간호')
  fireEvent.keyDown(input, { key: 'Escape' })
  expect(options()).toEqual([])
})

test('목록을 못 받으면 그냥 입력칸 (안내·출처 없음)', async () => {
  getMyDepartments.mockRejectedValue(new Error('x'))
  render(<Box />); await act(async () => {})
  const input = screen.getByRole('textbox')
  fireEvent.change(input, { target: { value: '간호학과' } })
  expect(last).toEqual({ name: '간호학과', departmentId: null })
  expect(screen.queryByText(/학과 목록 출처/)).toBeNull()
  expect(screen.queryByText(/직접 입력한 학과/)).toBeNull()
})

test('공공데이터가 없으면 출처 줄 없음', async () => {
  getMyDepartments.mockResolvedValue({ data: { departments: LIST, source: null } })
  await show({ name: '간호학과', departmentId: 2 })
  expect(screen.queryByText(/학과 목록 출처/)).toBeNull()
  expect(screen.getByText('✓ 학과 목록에서 골랐어요')).toBeTruthy()
})

test('비교 키', () => {
  expect(deptSearchKey('컴퓨터 공학과')).toBe(deptSearchKey('컴퓨터공학과'))
  expect(deptSearchKey('ＩＴ·융합학부')).toBe('it융합')
})
