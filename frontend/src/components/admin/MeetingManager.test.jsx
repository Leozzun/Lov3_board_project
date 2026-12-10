import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, fireEvent, cleanup, waitFor } from '@testing-library/react'

// 관리자 미팅 모임 탭이 실제로 목록을 불러와 그리는지 (빌드로는 안 잡히는 런타임 오류 확인용, 2026-12-10 setLoading 세미콜론 사고)
vi.mock('../../api/axios', () => ({
  adminGetMeetings: vi.fn(),
  adminCreateMeeting: vi.fn(), adminUpdateMeeting: vi.fn(), adminOpenMeeting: vi.fn(), adminCancelMeeting: vi.fn(),
  adminDeleteMeeting: vi.fn(), adminHideMeeting: vi.fn(), adminUnhideMeeting: vi.fn(), adminCreateMeetingDrafts: vi.fn(),
  adminGetSchools: vi.fn(() => Promise.resolve({ data: [] })),
}))
vi.mock('../../utils/features', () => ({ loadFeatures: vi.fn(() => Promise.resolve({ devTools: false })) }))

import { adminGetMeetings } from '../../api/axios'
import MeetingManager from './MeetingManager'

const meeting = (over) => ({
  meetingId: 1, kind: 'DEPT', teamSize: 2, meetAt: '2026-12-18T19:00:00', endAt: '2026-12-18T21:00:00',
  applyStart: '2026-12-14T09:00:00', applyEnd: '2026-12-16T19:00:00', weekStart: '2026-12-14', genderCap: 20,
  intro: null, status: 'OPEN', auto: true, schools: [{ schoolId: 7, schoolName: '신구대학교' }], matchCount: 0, hiddenDate: null, ...over,
})

describe('MeetingManager', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks() })   // mockReset은 쓰지 않음 (vitest 2에서 거부된 Promise가 처리 안 된 것으로 잡힘)

  test('목록을 불러와 모임을 보여 준다', async () => {
    adminGetMeetings.mockImplementation(() => Promise.resolve({ data: [meeting()] }))
    render(<MeetingManager showToast={vi.fn()} />)
    expect(await screen.findByText('과팅 2:2')).toBeTruthy()
    expect(screen.getByText('신구대학교')).toBeTruthy()
    expect(adminGetMeetings).toHaveBeenCalledWith('')
  })

  test('"숨긴 모임 보기"로 바꿔도 터지지 않고 숨긴 모임과 다시 보이기 버튼을 보여 준다', async () => {
    adminGetMeetings.mockResolvedValueOnce({ data: [] })
    const toast = vi.fn()
    render(<MeetingManager showToast={toast} />)
    expect(await screen.findByText('모임이 없어요.')).toBeTruthy()

    adminGetMeetings.mockResolvedValueOnce({ data: [meeting({ meetingId: 2, status: 'CANCELED', matchCount: 1, hiddenDate: '2026-12-10T10:00:00' })] })
    fireEvent.click(screen.getByRole('button', { name: '숨긴 모임 보기' }))
    expect(await screen.findByRole('button', { name: '다시 보이기' })).toBeTruthy()
    expect(adminGetMeetings).toHaveBeenLastCalledWith(null, true)
    await waitFor(() => expect(toast).not.toHaveBeenCalledWith('목록을 불러오지 못했습니다'))
  })

  test('목록 호출이 실패하면 안내만 하고 화면은 유지', async () => {
    adminGetMeetings.mockImplementation(() => Promise.reject(new Error('목록 실패')))
    const toasts = []
    render(<MeetingManager showToast={(m) => toasts.push(m)} />)
    await waitFor(() => expect(toasts).toContain('목록을 불러오지 못했습니다'))
    expect(screen.getByRole('button', { name: '숨긴 모임 보기' })).toBeTruthy()
  })
})
