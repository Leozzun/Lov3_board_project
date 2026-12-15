import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, fireEvent, cleanup, waitFor } from '@testing-library/react'

// U5-4 화면: 참여 취소 확인(24시간 안이면 체크 후에만), 노쇼 신고 확인 단계·허위 신고 문구, 경고 제한 안내
vi.mock('../../api/axios', () => ({
  leaveMatch: vi.fn(() => Promise.resolve({ data: { warned: true } })),
  reportNoShow: vi.fn(() => Promise.resolve({ data: null })),
}))

import { leaveMatch, reportNoShow } from '../../api/axios'
import LeaveMeeting from './LeaveMeeting'
import NoShowReport from './NoShowReport'
import RestrictionNotice from './RestrictionNotice'

const person = (no, name, me = false) => ({ profile: { memberNo: no, name }, me, leader: false })
const match = (over) => ({
  matchId: 9, canLeave: true, lateCancel: false, reportOpen: false, reportUntil: '2026-12-26T18:00:00', myReports: [],
  teamA: [person(1, '나', true), person(2, '민수')], teamB: [person(3, '지영'), person(4, '수아')], ...over,
})

describe('U5-4 화면', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks() })

  test('24시간 안 취소는 경고 문구를 보여 주고 확인 체크 후에만 취소', async () => {
    const done = vi.fn()
    render(<LeaveMeeting match={match({ lateCancel: true })} onDone={done} onError={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: '참여 취소' }))
    expect(screen.getByText(/24시간 안이라 경고가 1회 쌓여요/)).toBeTruthy()
    const go = screen.getByRole('button', { name: '참여 취소하기' })
    expect(go.disabled).toBe(true)
    fireEvent.click(screen.getByRole('checkbox'))
    fireEvent.click(go)
    await waitFor(() => expect(done).toHaveBeenCalledWith('참여를 취소했어요. 경고 1회가 쌓였어요'))
    expect(leaveMatch).toHaveBeenCalledWith(9)
  })

  test('24시간 전 취소는 체크 없이 바로, 미팅이 지나면 버튼 없음', () => {
    render(<LeaveMeeting match={match()} onDone={vi.fn()} onError={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: '참여 취소' }))
    expect(screen.getByText('모임 24시간 전이라 경고는 없어요.')).toBeTruthy()
    expect(screen.getByRole('button', { name: '참여 취소하기' }).disabled).toBe(false)
    cleanup()
    render(<LeaveMeeting match={match({ canLeave: false })} onDone={vi.fn()} onError={vi.fn()} />)
    expect(screen.queryByRole('button', { name: '참여 취소' })).toBeNull()
  })

  test('노쇼 신고: 나를 뺀 사람만, 허위 신고 문구와 확인 체크, 이미 신고한 사람은 "신고함"', async () => {
    const done = vi.fn()
    render(<NoShowReport match={match({ reportOpen: true, myReports: [3] })} onDone={done} onError={vi.fn()} />)
    expect(screen.queryByText('나')).toBeNull()
    expect(screen.getByText('신고함')).toBeTruthy()
    expect(screen.getAllByRole('button', { name: '노쇼 신고' })).toHaveLength(2)
    fireEvent.click(screen.getAllByRole('button', { name: '노쇼 신고' })[1])        // 수아
    expect(screen.getByText('허위 신고는 신고한 사람에게 불이익이 있을 수 있어요.')).toBeTruthy()
    expect(screen.getByRole('button', { name: '신고하기' }).disabled).toBe(true)
    fireEvent.click(screen.getByRole('checkbox'))
    fireEvent.click(screen.getByRole('button', { name: '신고하기' }))
    await waitFor(() => expect(reportNoShow).toHaveBeenCalledWith(9, 4))
    expect(done).toHaveBeenCalled()
  })

  test('신고 시간이 아니면 노쇼 신고 칸이 없음', () => {
    render(<NoShowReport match={match()} onDone={vi.fn()} onError={vi.fn()} />)
    expect(screen.queryByText('노쇼 신고')).toBeNull()
  })

  test('제한 안내: 날짜와 경고 내역, 경고가 없으면 아무것도 안 보임', () => {
    render(<RestrictionNotice restriction={{ restrictedUntil: '2027-01-14T10:00:00', total: 3, limit: 3,
      warnings: [{ reason: 'LATE_CANCEL', count: 1, regDate: '2026-12-15T10:00:00' }, { reason: 'NO_SHOW', count: 2, regDate: '2026-12-01T10:00:00' }] }} />)
    expect(screen.getByRole('alert').textContent).toContain('까지 미팅을 신청할 수 없어요')
    expect(screen.getByRole('alert').classList.contains('ui-warn')).toBe(true)          // 2026-12-15: 빨간 바탕 대신 왼쪽 선만
    expect(screen.getByText(/24시간 안 취소 · 경고 1회/)).toBeTruthy()
    expect(screen.getByText(/노쇼 확정 · 경고 2회/)).toBeTruthy()
    cleanup()
    const { container } = render(<RestrictionNotice restriction={{ restrictedUntil: null, total: 0, limit: 3, warnings: [] }} />)
    expect(container.textContent).toBe('')
  })
})
