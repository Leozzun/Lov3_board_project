import { test, expect, vi } from 'vitest'
import { render, screen } from '@testing-library/react'

// 관리자 회원 관리 (2026-12-16): 통계는 유리 작은 카드, 표 머리는 자간 0·대문자 변환 없음, 정지 상태는 검정 굵게, 빨강은 강제탈퇴 버튼만
vi.mock('../../api/axios', () => ({
  adminGetMembers: vi.fn(() => Promise.resolve({ data: [
    { memberNo: 2, name: '민수', id: 'minsu', email: 'm@example.com', gender: 'MALE', birthDate: '2004-01-01', role: 'ROLE_USER', status: 'ACTIVE', regDate: '2026-11-01T10:00:00' },
    { memberNo: 3, name: '수아', id: 'sua', email: 's@example.com', gender: 'FEMALE', birthDate: '2004-01-01', role: 'ROLE_USER', status: 'SUSPENDED', statusReason: 'ADMIN', regDate: '2026-11-02T10:00:00' },
  ] })),
  adminDeleteMember: vi.fn(), adminUpdateMember: vi.fn(),
}))
vi.mock('../../contexts/AuthContext', () => ({ useAuth: () => ({ member: { memberNo: 1 } }) }))

import MemberManager from './MemberManager'

test('통계 유리 카드, 정지 글자 검정 굵게, 빨강은 강제탈퇴만', async () => {
  const { container } = render(<MemberManager showToast={() => {}} />)
  const suspended = await screen.findByText('정지 (관리자)')
  expect(suspended.style.color).toBe('var(--c-text)')
  expect(suspended.style.fontWeight).toBe('var(--fw-strong)')
  expect(container.querySelectorAll('.adm-stats > .ui-card.sm')).toHaveLength(3)
  expect(screen.getByText('번호').parentElement.style.textTransform).toBe('')
  expect(screen.getByText('번호').parentElement.style.letterSpacing).toBe('0')
  expect(screen.getAllByText('회원')).toHaveLength(2)                                   // 권한 USER → "회원" (표시만)
  expect(screen.queryByText('USER')).toBeNull()
  const red = [...container.querySelectorAll('[style*="--c-danger"], .danger-soft, .danger')]   // 2026-12-16 빨강 버튼은 클래스(danger-soft)로
  expect(red.length).toBe(2)
  expect(red.every(el => el.tagName === 'BUTTON' && el.textContent === '강제탈퇴')).toBe(true)
})
