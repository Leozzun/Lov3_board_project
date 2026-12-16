import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 미팅 탭 카드 (MeetingCard를 components/meeting으로 옮기기 전후 같은 동작인지 고정, U6)
vi.mock('../api/axios', () => ({
  getMeetings: vi.fn(),
  getMyMeetings: vi.fn(),
  cancelMeetingApplication: vi.fn(),
  getMeetingStats: vi.fn(() => new Promise(() => {})),
  getMyInfo: vi.fn(() => new Promise(() => {})),
  enterBirthDate: vi.fn(),
  updateMyInfo: vi.fn(),
  applyMeeting: vi.fn(),
  adminGetSchools: vi.fn(() => Promise.resolve({ data: [{ schoolId: 1, schoolName: '신구대학교', active: true }, { schoolId: 3, schoolName: '한빛대학교', active: true }] })),
}))
const auth = { member: { memberNo: 1, role: 'ROLE_USER', schoolVerified: true } }
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => auth }))

import { getMeetings, getMyMeetings, cancelMeetingApplication } from '../api/axios'
import Meetings from './Meetings'

const NOW = '2026-12-16T10:00:00'
const meeting = (id, over = {}) => ({
  meetingId: id, kind: 'DEPT', teamSize: 3, meetAt: '2026-12-25T18:00:00', applyEnd: '2026-12-23T18:00:00',
  schools: [{ schoolId: 1, schoolName: '신구대학교' }], intro: '금요일 저녁에 만나요', ...over,
})

const show = (meetings, mine = []) => {
  getMeetings.mockImplementation(() => Promise.resolve({ data: { now: NOW, meetings, restriction: null } }))
  getMyMeetings.mockImplementation(() => Promise.resolve({ data: mine }))
  return render(<MemoryRouter><Meetings /></MemoryRouter>)
}

describe('미팅 탭 카드', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks(); auth.member.schoolVerified = true })

  test('날짜 칸·형태·시각·마감·소개글과 신청 버튼 (시안)', async () => {
    const { container } = show([meeting(1)])
    expect(await screen.findByRole('button', { name: '신청' })).toBeTruthy()
    expect(container.querySelector('.meeting-tile').textContent).toBe('금12/25')
    expect(screen.getByText('과팅 3:3')).toBeTruthy()
    expect(container.querySelector('.meeting-card-sub').textContent).toBe('18:00')
    expect(container.querySelector('.meeting-card-deadline').textContent).toBe('마감 D-7 (신청 마감 12월 23일(수) 18:00)')
    expect(screen.getByText('금요일 저녁에 만나요')).toBeTruthy()
  })

  test('마감이 지나면 "신청 마감"으로 막힘', async () => {
    show([meeting(1, { applyEnd: '2026-12-16T09:00:00' })])
    const button = await screen.findByRole('button', { name: '마감' })
    expect(button.disabled).toBe(true)
  })

  test('같은 주 다른 모임에 신청했으면 "이번 주는 이미 신청했어요"', async () => {
    show([meeting(1), meeting(2, { meetAt: '2026-12-26T18:00:00' })],
      [{ applicationId: 7, status: 'WAITING', step: 2, meeting: meeting(1), matchId: null }])
    const button = await screen.findByRole('button', { name: '이번 주는 이미 신청했어요' })
    expect(button.disabled).toBe(true)
  })

  test('신청한 모임 카드는 "신청함" 배지 + 매칭 결과 링크만, 진행 막대는 위 "내 신청" 카드에만 하나', async () => {
    const { container } = show([meeting(1)], [{ applicationId: 7, status: 'MATCHED', step: 3, meeting: meeting(1), matchId: 42, matchStatus: 'PENDING_LINK', leader: false }])
    const links = await screen.findAllByRole('link', { name: '매칭 결과 보기' })     // 내 신청 카드 + 모임 카드
    expect(links.map(l => l.getAttribute('href'))).toEqual(['/meetings/matches/42', '/meetings/matches/42'])
    expect(screen.getAllByLabelText('진행 단계: 매칭됨')).toHaveLength(1)
    const card = container.querySelector('li.meeting-card')
    expect(card.querySelector('.progress-steps')).toBeNull()
    expect(card.querySelector('.meeting-applied').textContent).toBe('신청함')
    expect(card.querySelector('button')).toBeNull()
  })

  test('마감 글자: D-3 이하 검정 굵게(soon), 더 남으면 회색', async () => {
    const { container } = show([meeting(1, { applyEnd: '2026-12-19T18:00:00' }), meeting(2, { applyEnd: '2026-12-20T18:00:00', meetAt: '2026-12-26T18:00:00' })])
    await screen.findAllByRole('button', { name: '신청' })
    expect([...container.querySelectorAll('.meeting-card-deadline')].map(p => p.className)).toEqual(['meeting-card-deadline soon', 'meeting-card-deadline'])
  })

  test('학교 인증 전이면 학교 인증 링크', async () => {
    auth.member.schoolVerified = false
    show([meeting(1)])
    expect((await screen.findByRole('link', { name: '학교 인증하고 신청하기' })).getAttribute('href')).toBe('/mypage')
  })

  test('학팅 카드는 학교 이름(시각 옆, ×로 이음), 학교 앞 글자 배지 없음', async () => {
    const { container } = show([meeting(1, { kind: 'SCHOOL', schools: [{ schoolId: 1, schoolName: '신구대학교' }, { schoolId: 2, schoolName: '한양대학교' }] })])
    await screen.findByRole('button', { name: '신청' })
    expect(screen.getByText('한양대학교')).toBeTruthy()
    expect(container.querySelector('.meeting-card-sub').textContent).toBe('18:00 · 신구대학교 × 한양대학교')
    expect(screen.queryByText('한')).toBeNull()
    expect(screen.queryByText('신')).toBeNull()
  })

  test('내 신청 카드(시안): "내 신청" + 지금 단계, 형태 · 시각, 단계 막대, 기다리는 중이면 신청 취소', async () => {
    const { container } = show([meeting(1)], [{ applicationId: 7, status: 'WAITING', step: 2, meeting: meeting(1), matchId: null }])
    const card = await screen.findByText('과팅 3:3 · 12월 25일(금) 18:00')
    const li = card.closest('li')
    expect(li.classList.contains('ui-card')).toBe(true)
    expect(li.querySelector('.my-app-head').textContent).toBe('내 신청짝 찾는 중')
    expect(li.querySelector('[aria-label="진행 단계: 짝 찾는 중"]')).toBeTruthy()
    expect(li.querySelector('button').textContent).toBe('신청 취소')
    expect(container.querySelector('.ui-section-head h2').textContent).toBe('모집 중인 모임')
    expect(screen.getByRole('tablist', { name: '모임 종류' }).classList.contains('ui-seg')).toBe(true)
  })

  test('신청하기를 누르면 신청 창', async () => {
    show([meeting(1)])
    fireEvent.click(await screen.findByRole('button', { name: '신청' }))
    expect(await screen.findByRole('dialog')).toBeTruthy()
  })

  test('공강 표시(U6-a): false → "공강", true → "수업 있어요", null → 표시 없음, 순서는 서버(날짜)순 그대로, 위쪽 안내 한 줄', async () => {
    const { container } = show([
      meeting(1, { classAtMeeting: true }),
      meeting(2, { meetAt: '2026-12-26T18:00:00', classAtMeeting: false }),
      meeting(3, { meetAt: '2026-12-27T18:00:00', classAtMeeting: null }),
    ])
    await screen.findAllByRole('button', { name: '신청' })
    const cards = [...container.querySelectorAll('li.meeting-card')]
    expect(cards.map(li => li.querySelector('.class-badge')?.textContent ?? null)).toEqual(['수업 있어요', '공강', null])
    expect(cards.map(li => li.textContent.match(/12\/2\d/)[0])).toEqual(['12/25', '12/26', '12/27'])
    expect(screen.getByText('공강', { selector: '.class-badge' }).getAttribute('title')).toBe('모임 시작부터 2시간 동안 내 수업이 없어요')
    expect(container.querySelector('.class-hint').textContent).toContain('모임 시작부터 2시간 동안 내 수업이 없는')
  })

  test('시간표가 없으면(전부 null) 배지·안내 없음', async () => {
    const { container } = show([meeting(1, { classAtMeeting: null }), meeting(2)])
    await screen.findAllByRole('button', { name: '신청' })
    expect(container.querySelector('.class-badge')).toBeNull()
    expect(container.querySelector('.class-hint')).toBeNull()
  })

  test('신청 취소: 공용 확인 창(그대로 두기 = 취소 안 함), 실패하면 alert 대신 버튼 아래 오류 글자 (2026-12-16)', async () => {
    cancelMeetingApplication.mockRejectedValue({ response: { data: { message: '이미 매칭됐어요' } } })
    show([meeting(1)], [{ applicationId: 7, status: 'WAITING', step: 2, meeting: meeting(1), matchId: null }])
    fireEvent.click(await screen.findByRole('button', { name: '신청 취소' }))
    expect(screen.getByRole('alertdialog', { name: '신청을 취소할까요?' })).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: '그대로 두기' }))
    expect(cancelMeetingApplication).not.toHaveBeenCalled()
    fireEvent.click(screen.getByRole('button', { name: '신청 취소' }))
    fireEvent.click(within(screen.getByRole('alertdialog')).getByRole('button', { name: '신청 취소' }))
    expect((await screen.findByRole('alert')).textContent).toBe('이미 매칭됐어요')
    expect(cancelMeetingApplication).toHaveBeenCalledWith(7)
  })

  test('관리자 볼 학교 (2026-12-16): 고르기 전엔 안내만, 고르면 그 학교 모임을 보기만(신청 버튼·인증 안내 없음), 내 신청은 안 부름', async () => {
    const saved = auth.member
    auth.member = { memberNo: 9, role: 'ROLE_ADMIN', schoolVerified: false }
    auth.isAdmin = true
    try {
      localStorage.removeItem('adminViewSchoolId')
      getMeetings.mockImplementation(() => Promise.resolve({ data: { now: NOW, meetings: [meeting(1)], restriction: null } }))
      render(<MemoryRouter><Meetings /></MemoryRouter>)
      expect(await screen.findByText('볼 학교를 골라 주세요.')).toBeTruthy()
      expect(getMeetings).not.toHaveBeenCalled()
      const pick = screen.getByRole('combobox', { name: '볼 학교' })
      await vi.waitFor(() => expect(pick.options).toHaveLength(3))
      fireEvent.change(pick, { target: { value: '3' } })
      const card = await screen.findByText('금요일 저녁에 만나요')
      expect(getMeetings).toHaveBeenLastCalledWith('DEPT', 3)
      const li = card.closest('li.meeting-card')
      expect(li.querySelector('button')).toBeNull()
      expect(within(li).queryByRole('link')).toBeNull()
      expect(screen.queryByText('학교 인증하고 신청하기')).toBeNull()
      expect(getMyMeetings).not.toHaveBeenCalled()
      expect(localStorage.getItem('adminViewSchoolId')).toBe('3')
    } finally {
      localStorage.removeItem('adminViewSchoolId')
      auth.member = saved
      auth.isAdmin = false
    }
  })
})
