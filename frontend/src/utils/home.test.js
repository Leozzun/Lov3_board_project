import { test } from 'node:test'
import assert from 'node:assert/strict'
import { classNowNext, toMinutes, minutesOfDay, activeMeetings } from './home.js'

const c = (name, startTime, endTime) => ({ name, startTime, endTime })
const day = [c('1교시', '09:00:00', '10:15:00'), c('2교시', '10:30:00', '11:45:00'), c('오후', '13:00:00', '14:15:00')]

test('분 계산', () => {
  assert.equal(toMinutes('09:05'), 545)
  assert.equal(toMinutes('13:00:00'), 780)
  assert.equal(minutesOfDay('2026-12-16T00:05:00'), 5)
  assert.equal(minutesOfDay('2026-12-16T10:00'), 600)
})

test('수업 중이면 지금 수업과 다음 수업', () => {
  const r = classNowNext(day, toMinutes('09:30'))
  assert.equal(r.current.name, '1교시')
  assert.equal(r.next.name, '2교시')
  assert.equal(r.done, false)
})

test('수업 사이 쉬는 시간: 지금 수업 없음, 다음 수업만', () => {
  const r = classNowNext(day, toMinutes('12:00'))
  assert.equal(r.current, null)
  assert.equal(r.next.name, '오후')
})

test('끝 시각과 같으면 끝난 수업, 시작 시각과 같으면 지금 수업', () => {
  assert.equal(classNowNext(day, toMinutes('10:15')).current, null)
  assert.equal(classNowNext(day, toMinutes('10:30')).current.name, '2교시')
})

test('첫 수업 전: 지금 없음, 다음 = 첫 수업', () => {
  const r = classNowNext(day, toMinutes('08:00'))
  assert.equal(r.current, null)
  assert.equal(r.next.name, '1교시')
})

test('오늘 수업이 다 끝남', () => {
  const r = classNowNext(day, toMinutes('15:00'))
  assert.deepEqual([r.current, r.next, r.done], [null, null, true])
})

test('오늘 수업 없음은 done이 아님', () => {
  assert.deepEqual(classNowNext([], 600), { current: null, next: null, done: false })
  assert.deepEqual(classNowNext(null, 600), { current: null, next: null, done: false })
})

test('홈에 보일 내 미팅: 짝 찾는 중·매칭됨·오픈채팅만', () => {
  const mine = [{ step: 0 }, { step: 2 }, { step: 3 }, { step: 4 }, { step: 5 }]
  assert.deepEqual(activeMeetings(mine).map(a => a.step), [2, 3, 4])
  assert.deepEqual(activeMeetings(null), [])
})

import { startsInText, endsInText, hasNew, previewEmpty } from './home.js'

test('수업 시작까지 남은 시간 문구', () => {
  const c1 = c('자료구조', '10:30:00', '11:45:00')
  assert.equal(startsInText(c1, toMinutes('10:01')), '29분 후 수업 시작')
  assert.equal(startsInText(c1, toMinutes('10:29')), '1분 후 수업 시작')
  assert.equal(startsInText(c1, toMinutes('09:25')), '1시간 5분 후 수업 시작')
  assert.equal(startsInText(c1, toMinutes('09:30')), '1시간 후 수업 시작')
  assert.equal(startsInText(c1, toMinutes('10:30')), '곧 수업 시작')
})

test('수업 중 끝까지 남은 시간', () => {
  const c1 = c('자료구조', '10:30:00', '11:45:00')
  assert.equal(endsInText(c1, toMinutes('11:20')), '끝까지 25분')
  assert.equal(endsInText(c1, toMinutes('10:45')), '끝까지 1시간')
})

test('미리보기 N 표시와 모두 비었는지', () => {
  assert.equal(hasNew({ newCount: 2 }), true)
  assert.equal(hasNew({ newCount: 0 }), false)
  assert.equal(previewEmpty([{ latest: null }, { latest: null }]), true)
  assert.equal(previewEmpty([{ latest: null }, { latest: { boardId: 1 } }]), false)
  assert.equal(previewEmpty(null), true)
})
