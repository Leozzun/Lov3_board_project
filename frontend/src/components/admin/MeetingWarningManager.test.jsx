import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, fireEvent, cleanup, waitFor, within } from '@testing-library/react'

// 관리자 미팅 경고 탭: 경고 목록·취소, 노쇼 신고 매칭은 숫자만 → 열어 볼 때 확인 창
vi.mock('../../api/axios', () => ({
  adminGetMeetingWarnings: vi.fn(),
  adminCancelMeetingWarning: vi.fn(),
  adminGetNoShowMatches: vi.fn(),
  adminOpenNoShowMatch: vi.fn(),
  adminGetMatchAccessLogs: vi.fn(() => Promise.resolve({ data: [] })),
}))

import { adminGetMeetingWarnings, adminCancelMeetingWarning, adminGetNoShowMatches, adminOpenNoShowMatch } from '../../api/axios'
import MeetingWarningManager from './MeetingWarningManager'

const warning = { warningId: 5, memberNo: 11, memberId: 'kim', memberName: '김', reason: 'LATE_CANCEL', count: 1, matchId: 3,
  regDate: '2026-12-15T10:00:00', canceledDate: null, memberTotal: 3, restrictedUntil: '2027-01-14T10:00:00' }

describe('MeetingWarningManager', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks(); vi.restoreAllMocks() })

  test('경고 목록과 신고 매칭(숫자만)을 보여 주고, 경고를 취소하면 다시 불러온다', async () => {
    adminGetMeetingWarnings.mockImplementation(() => Promise.resolve({ data: [warning] }))
    adminGetNoShowMatches.mockImplementation(() => Promise.resolve({ data: [{ matchId: 3, meetingId: 1, kind: 'DEPT', teamSize: 2,
      meetAt: '2026-12-25T18:00:00', reports: 2, reporters: 2, targets: 1, confirmed: true, lastReportDate: '2026-12-25T20:00:00' }] }))
    adminCancelMeetingWarning.mockImplementation(() => Promise.resolve({ data: { ...warning, canceledDate: '2026-12-16T10:00:00', restrictedUntil: null } }))
    const toast = vi.fn()
    render(<MeetingWarningManager showToast={toast} />)
    expect(await screen.findByText('24시간 안 취소')).toBeTruthy()
    expect(screen.getByText(/신고자 2명/)).toBeTruthy()
    expect(screen.getByText('노쇼 확정')).toBeTruthy()

    fireEvent.click(screen.getByRole('button', { name: '경고 취소' }))
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: '경고 취소' }))   // 공용 확인 창 (2026-12-16)
    await waitFor(() => expect(adminCancelMeetingWarning).toHaveBeenCalledWith(5))
    await waitFor(() => expect(toast).toHaveBeenCalledWith('취소했어요. 지금은 신청 제한이 없어요'))
    expect(adminGetMeetingWarnings).toHaveBeenCalledTimes(2)
  })

  test('신고 매칭은 확인 창에서 취소하면 열지 않는다', async () => {
    adminGetMeetingWarnings.mockImplementation(() => Promise.resolve({ data: [] }))
    adminGetNoShowMatches.mockImplementation(() => Promise.resolve({ data: [{ matchId: 3, meetingId: 1, kind: 'DEPT', teamSize: 2,
      meetAt: '2026-12-25T18:00:00', reports: 1, reporters: 1, targets: 1, confirmed: false, lastReportDate: '2026-12-25T20:00:00' }] }))
    render(<MeetingWarningManager showToast={vi.fn()} />)
    fireEvent.click(await screen.findByRole('button', { name: '열어 보기' }))
    const dialog = screen.getByRole('alertdialog')
    expect(dialog.textContent).toContain('열람 기록')
    fireEvent.click(within(dialog).getByRole('button', { name: '취소' }))
    expect(adminOpenNoShowMatch).not.toHaveBeenCalled()
  })
})
