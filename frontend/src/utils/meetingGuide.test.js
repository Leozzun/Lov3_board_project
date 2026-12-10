import { test } from 'node:test'
import assert from 'node:assert/strict'
import { remainText, pickMatchGuide, pendingLeaderLink, canDeleteMeeting } from './meeting.js'

test('남은 시간 한 줄', () => {
  const now = new Date('2026-12-16T10:00:00').getTime()
  assert.equal(remainText('2026-12-16T22:00:00', now), '12시간')
  assert.equal(remainText('2026-12-16T10:35:00', now), '35분')
  assert.equal(remainText('2026-12-17T12:20:00', now), '26시간 20분')
  assert.equal(remainText('2026-12-16T09:59:00', now), null)
})

const app = (o) => ({ status: 'MATCHED', matchId: 3, matchStatus: 'PENDING_LINK', leader: false, leaderAcked: false, ...o })

test('대표 안내는 확인 전까지, 대표 아닌 사람은 이 브라우저에서 한 번', () => {
  assert.equal(pickMatchGuide([app({ leader: true })], () => false).kind, 'leader')
  assert.equal(pickMatchGuide([app({ leader: true, leaderAcked: true })], () => false), null)
  assert.equal(pickMatchGuide([app({ leader: true, matchStatus: 'CONFIRMED' })], () => false), null)
  assert.equal(pickMatchGuide([app()], () => false).kind, 'member')
  assert.equal(pickMatchGuide([app()], () => true), null)
  assert.equal(pickMatchGuide([app({ matchStatus: 'CANCELED' })], () => false), null)
  assert.equal(pickMatchGuide([{ status: 'WAITING' }], () => false), null)
})

test('빨간 띠는 링크 올리기 전 대표만', () => {
  assert.ok(pendingLeaderLink([app({ leader: true, leaderAcked: true })]))
  assert.equal(pendingLeaderLink([app({ leader: true, matchStatus: 'CONFIRMED' })]), null)
  assert.equal(pendingLeaderLink([app()]), null)
})

test('삭제 버튼은 매칭 없던 취소 모임에만', () => {
  assert.equal(canDeleteMeeting({ status: 'CANCELED', matchCount: 0 }), true)
  assert.equal(canDeleteMeeting({ status: 'CANCELED', matchCount: 2 }), false)
  for (const status of ['DRAFT', 'OPEN', 'CLOSED', 'DONE']) assert.equal(canDeleteMeeting({ status, matchCount: 0 }), false)
})
