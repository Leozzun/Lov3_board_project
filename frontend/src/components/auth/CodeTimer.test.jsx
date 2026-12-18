import { test, expect, vi, afterEach, beforeEach } from 'vitest'
import { render, screen, fireEvent, cleanup, act } from '@testing-library/react'

// 인증 코드 남은 시간: 서버가 보낸 초를 받은 순간부터 세고, 0이면 만료 안내 + 확인 막기, 다시 받으면 새로
vi.mock('../../api/axios', () => ({ getMySchool: vi.fn(), sendSchoolCode: vi.fn(), verifySchoolCode: vi.fn(), verifyWithSignupEmail: vi.fn(), requestSchool: vi.fn() }))
vi.mock('../../contexts/AuthContext', () => ({ useAuth: () => ({ updateMember: () => {} }) }))
import { sendSchoolCode, verifySchoolCode } from '../../api/axios'
import SchoolVerificationForm from '../school/SchoolVerificationForm'
import { formatLeft } from './CodeTimer'

beforeEach(() => vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout', 'setInterval', 'clearInterval', 'Date', 'performance'] }))
afterEach(() => { cleanup(); vi.useRealTimers(); vi.clearAllMocks() })

const tick = async (ms) => { await act(async () => { vi.advanceTimersByTime(ms) }) }
const sendCode = async (seconds = 600) => {
  sendSchoolCode.mockResolvedValue({ data: { schoolName: '신구대학교', message: '신구대학교 메일로 인증 코드를 보냈어요. 10분 안에 입력해 주세요.', expiresInSeconds: seconds } })
  render(<SchoolVerificationForm school={{ schoolId: null }} />)
  fireEvent.change(screen.getByLabelText('학교 메일'), { target: { value: 'a@g.shingu.ac.kr' } })
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: '인증 코드 받기' })) })
  fireEvent.change(screen.getByPlaceholderText('6자리 숫자'), { target: { value: '123456' } })
}

test('남은 시간 표시: 9:59 → 0:01 → 만료 안내, 인증하기 막힘', async () => {
  await sendCode()
  expect(screen.getByText('코드 입력 남은 시간 10:00')).toBeTruthy()
  await tick(1000)
  expect(screen.getByText('코드 입력 남은 시간 9:59')).toBeTruthy()
  await tick(598_000)
  expect(screen.getByText('코드 입력 남은 시간 0:01')).toBeTruthy()
  expect(screen.getByRole('button', { name: '신구대학교 인증하기' }).disabled).toBe(false)
  await tick(1000)
  expect(screen.getByRole('alert').textContent).toBe('코드가 만료됐어요. 다시 받아 주세요')
  expect(screen.getByRole('button', { name: '신구대학교 인증하기' }).disabled).toBe(true)
  fireEvent.submit(screen.getByRole('button', { name: '신구대학교 인증하기' }).closest('form'))
  expect(verifySchoolCode).not.toHaveBeenCalled()
})

test('폰 시계(Date)가 틀어져도 서버가 보낸 초 기준으로 셈', async () => {
  await sendCode(180)
  vi.setSystemTime(new Date('2030-01-01T00:00:00'))   // 폰 시계만 크게 바뀜
  await tick(1000)
  expect(screen.getByText('코드 입력 남은 시간 2:59')).toBeTruthy()
})

test('메일 다시 입력 → 다시 받으면 타이머 새로', async () => {
  await sendCode()
  await tick(600_000)
  expect(screen.getByRole('alert')).toBeTruthy()
  fireEvent.click(screen.getByRole('button', { name: '메일 다시 입력' }))
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: '인증 코드 받기' })) })
  expect(screen.getByText('코드 입력 남은 시간 10:00')).toBeTruthy()
  expect(screen.queryByRole('alert')).toBeNull()
})

test('남은 초가 안 오면(예전 서버) 타이머 없음', async () => {
  await sendCode(null)
  expect(screen.queryByText(/코드 입력 남은 시간/)).toBeNull()
})

test('형식', () => {
  expect(formatLeft(600)).toBe('10:00'); expect(formatLeft(59)).toBe('0:59'); expect(formatLeft(61)).toBe('1:01')
})
