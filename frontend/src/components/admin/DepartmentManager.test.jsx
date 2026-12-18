import { test, expect, vi, beforeEach, afterEach } from 'vitest'
import { render, screen, fireEvent, waitFor, within, cleanup } from '@testing-library/react'

// U4-7 관리자 합치기 화면: 직접 입력 학과는 서버 순서(회원 수 많은 순) 그대로, 후보 버튼·다른 학과 고르기, 확인 뒤 합치기, 결과 안내
const api = vi.hoisted(() => ({
  adminGetDepartments: vi.fn(), adminAddDepartment: vi.fn(), adminUpdateDepartment: vi.fn(),
  adminGetFreeTextDepartments: vi.fn(), adminMergeDepartment: vi.fn(),
}))
vi.mock('../../api/axios', () => api)

import DepartmentManager from './DepartmentManager'

const departments = [
  { departmentId: 1, departmentName: '간호학과', source: 'PUBLIC', hidden: false },
  { departmentId: 2, departmentName: '컴퓨터공학과', source: 'ADMIN', hidden: false },
  { departmentId: 3, departmentName: '옛학과', source: 'PUBLIC', hidden: true },
]
const freeText = [
  { name: '간호과', memberCount: 5, otherNames: ['간호 과'], candidates: [{ departmentId: 1, departmentName: '간호학과' }] },
  { name: '천문우주과', memberCount: 1, otherNames: [], candidates: [] },
]

afterEach(cleanup)

beforeEach(() => {
  vi.clearAllMocks()
  api.adminGetDepartments.mockResolvedValue({ data: departments })
  api.adminGetFreeTextDepartments.mockResolvedValue({ data: freeText })
  api.adminMergeDepartment.mockResolvedValue({ data: { department: departments[0], meetingApplications: 2, matches: 1 } })
})

test('직접 입력 학과는 회원 수 순서 그대로, 숨긴 학과는 고르기에 없음', async () => {
  render(<DepartmentManager school={{ schoolId: 7, schoolName: '신구대학교' }} showToast={() => {}} />)
  const names = await screen.findAllByText(/^(간호과|천문우주과)$/)
  expect(names.map(n => n.textContent)).toEqual(['간호과', '천문우주과'])
  expect(screen.getByText('5명')).toBeTruthy()
  expect(screen.getByText('같이 묶인 이름: 간호 과')).toBeTruthy()
  expect(screen.getByText('비슷한 학과 없음')).toBeTruthy()
  expect(screen.getByText('직접 입력 학과 합치기').textContent).toContain('2개 · 6명')
  const select = screen.getByLabelText('천문우주과 합칠 학과 고르기')
  expect([...select.options].map(o => o.textContent)).toEqual(['다른 학과 고르기', '간호학과', '컴퓨터공학과'])
  expect(screen.queryByText('옛학과')).toBeNull()                                     // 숨긴 학과는 "숨긴 학과도"를 켜야
  fireEvent.click(screen.getByLabelText('숨긴 학과도'))
  expect(screen.getByText('옛학과')).toBeTruthy()
})

test('후보를 누르면 확인 뒤 합치고 결과(다시 묶은 신청·매칭)를 알림', async () => {
  const toast = vi.fn()
  render(<DepartmentManager school={{ schoolId: 7, schoolName: '신구대학교' }} showToast={toast} />)
  fireEvent.click(await screen.findByText('간호학과(으)로 합치기'))
  expect(await screen.findByText("'간호과'을(를) '간호학과'(으)로 합칠까요?")).toBeTruthy()
  fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: '합치기' }))
  await waitFor(() => expect(api.adminMergeDepartment).toHaveBeenCalledWith(7, 1, { mergeName: '간호과' }))
  await waitFor(() => expect(toast).toHaveBeenCalledWith('합쳤어요. 짝 찾는 중 신청 2건을 다시 묶었어요. 매칭 1건이 생겼어요.'))
  expect(api.adminGetFreeTextDepartments).toHaveBeenCalledTimes(2)                       // 합친 뒤 다시 불러옴
})

test('다른 학과를 고르기 전에는 합치기 버튼이 꺼져 있고, 취소하면 안 합침', async () => {
  render(<DepartmentManager school={{ schoolId: 7, schoolName: '신구대학교' }} showToast={() => {}} />)
  const select = await screen.findByLabelText('천문우주과 합칠 학과 고르기')
  const button = select.nextElementSibling
  expect(button.disabled).toBe(true)
  fireEvent.change(select, { target: { value: '2' } })
  expect(button.disabled).toBe(false)
  fireEvent.click(button)
  fireEvent.click(await screen.findByRole('button', { name: '취소' }))
  await waitFor(() => expect(screen.queryByText(/합칠까요/)).toBeNull())
  expect(api.adminMergeDepartment).not.toHaveBeenCalled()
})
