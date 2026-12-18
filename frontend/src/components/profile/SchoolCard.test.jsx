import { test, expect, vi, afterEach } from 'vitest'
import { render, screen, fireEvent, cleanup, act } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// U4-6: "내 과목을 과목 목록에 쓰지 않기" 스위치는 프로필 학교 인증 칸에 (시간표 화면 맨 아래에서 옮김)
vi.mock('../../api/axios', () => ({
  getMySchool: vi.fn(), updateMyInfo: vi.fn(), getCatalogSetting: vi.fn(), updateCatalogSetting: vi.fn(),
  sendSchoolCode: vi.fn(), verifySchoolCode: vi.fn(), verifyWithSignupEmail: vi.fn(), requestSchool: vi.fn(),
}))
vi.mock('../../contexts/AuthContext', () => ({ useAuth: () => ({ updateMember: () => {} }) }))
import { getMySchool, getCatalogSetting, updateCatalogSetting } from '../../api/axios'
import SchoolCard from './SchoolCard'

afterEach(() => { cleanup(); vi.clearAllMocks() })

const show = ({ schoolId = 7, excluded = false, settingFails = false } = {}) => {
  getMySchool.mockResolvedValue({ data: { schoolId, schoolName: '신구대학교', verifiedDate: '2026-12-01T10:00:00' } })
  if (settingFails) getCatalogSetting.mockRejectedValue(new Error('x'))
  else getCatalogSetting.mockResolvedValue({ data: { noticeSeen: true, excluded } })
  updateCatalogSetting.mockImplementation(on => Promise.resolve({ data: { noticeSeen: true, excluded: on } }))
  const showToast = vi.fn()
  render(<MemoryRouter><SchoolCard info={{ department: '컴퓨터공학과' }} onInfoChange={() => {}} showToast={showToast} /></MemoryRouter>)
  return showToast
}

test('인증한 회원: 학과 아래 쓰지 않기 스위치, 켜고 끌 수 있음', async () => {
  const toast = show()
  const sw = await screen.findByRole('switch', { name: '내 과목을 과목 목록에 쓰지 않기' })
  expect(sw.getAttribute('aria-checked')).toBe('false')
  await act(async () => { fireEvent.click(sw) })
  expect(updateCatalogSetting).toHaveBeenLastCalledWith(true)
  expect(sw.getAttribute('aria-checked')).toBe('true')
  expect(toast).toHaveBeenLastCalledWith('내 과목을 과목 목록에 쓰지 않아요')
  await act(async () => { fireEvent.click(sw) })
  expect(updateCatalogSetting).toHaveBeenLastCalledWith(false)
  expect(sw.getAttribute('aria-checked')).toBe('false')
  expect(document.body.textContent).not.toMatch(/\d+\s*명/)
})

test('학교 인증 전이면 설정을 부르지 않고 스위치 없음, 설정을 못 불러와도 스위치 없음', async () => {
  show({ schoolId: null })
  await screen.findByRole('heading', { name: '학교 인증' })
  await act(async () => {})
  expect(getCatalogSetting).not.toHaveBeenCalled()
  expect(screen.queryByRole('switch')).toBeNull()
  cleanup()
  show({ settingFails: true })
  await screen.findByText('컴퓨터공학과')
  await act(async () => {})
  expect(screen.queryByRole('switch')).toBeNull()
})
