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

import { startsInShort, nextClassLine, compressHours, HOUR_PX, GAP_PX } from './home.js'

const wc = (id, day, s, e) => ({ courseId: id, name: `과목${id}`, room: null, colorIndex: 0, times: [{ dayOfWeek: day, startTime: s, endTime: e }] })

test('PC 시간표 아래 한 줄: 다음 · 지금 · 끝 · 없음', () => {
  const list = [{ ...c('알고리즘', '09:00:00', '10:15:00'), room: null }, { ...c('현장소프트웨어개발', '19:30:00', '21:00:00'), room: '본관 301' }]
  assert.equal(nextClassLine(list, toMinutes('19:01')), '다음 수업 · 현장소프트웨어개발 · 29분 후 시작 · 본관 301')
  assert.equal(nextClassLine(list, toMinutes('09:50')), '지금 수업 · 알고리즘 · 끝까지 25분')
  assert.equal(nextClassLine(list, toMinutes('21:30')), '오늘 수업 끝 · 2과목')
  assert.equal(nextClassLine([], 600), '오늘 수업 없음')
  assert.equal(startsInShort(list[1], toMinutes('19:30')), '곧 시작')
})

test('압축 시간표: 9~12, 15~18 수업이면 12~15 빈 3시간을 띠 하나로 접음', () => {
  const g = compressHours([wc(1, 1, '09:00:00', '12:00:00'), wc(2, 2, '15:00:00', '18:00:00')])
  assert.deepEqual(g.segments.map(s => [s.type, s.from, s.to]), [['hours', 9, 12], ['gap', 12, 15], ['hours', 15, 18]])
  assert.equal(g.height, 6 * HOUR_PX + GAP_PX)
  assert.equal(g.y(9 * 60), 0)
  assert.equal(g.y(12 * 60), 3 * HOUR_PX)
  assert.equal(g.y(15 * 60), 3 * HOUR_PX + GAP_PX)
  assert.equal(g.y(16 * 60 + 30), 4.5 * HOUR_PX + GAP_PX)
})

test('압축 시간표: 16시 뒤 수업이 있으면 표가 마지막 수업 끝(21시)까지 늘어남', () => {
  const g = compressHours([wc(1, 1, '09:00:00', '10:15:00'), wc(2, 2, '14:00:00', '16:00:00'), wc(3, 4, '19:30:00', '21:00:00')])
  assert.equal(g.segments.at(-1).to, 21)
  assert.equal(g.y(21 * 60), g.height)
  assert.ok(g.y(19 * 60 + 30) < g.height)
})

test('압축 시간표: 빈 1시간은 접지 않음, 최소 4시간, 08~22시도 336px, 온라인은 격자에서 빼고 수만', () => {
  const one = compressHours([wc(1, 1, '09:00:00', '10:00:00'), wc(2, 1, '11:00:00', '12:00:00')])
  assert.deepEqual(one.segments.map(s => s.type), ['hours'])
  assert.equal(one.height, 4 * HOUR_PX)                     // 9~12(3시간) → 최소 4시간(9~13)
  const short = compressHours([wc(1, 3, '23:00:00', '23:50:00')])
  assert.deepEqual(short.segments.map(s => [s.type, s.from, s.to]), [['hours', 20, 24]])
  const full = compressHours(Array.from({ length: 14 }, (_, i) => wc(i, (i % 5) + 1, `${String(8 + i).padStart(2, '0')}:00:00`, `${String(9 + i).padStart(2, '0')}:00:00`)))
  assert.equal(full.height, 14 * HOUR_PX)
  const withOnline = compressHours([wc(1, 1, '09:00:00', '10:00:00'), { courseId: 9, name: '온라인', times: [] }])
  assert.equal(withOnline.slots.length, 1)
  assert.equal(withOnline.online, 1)
  const none = compressHours([{ courseId: 9, name: '온라인', times: [] }])
  assert.equal(none.height, 0)
  assert.equal(none.online, 1)
})

import { freeGaps, durationText, freeMeetingCount } from './home.js'
test('오늘의 공강: 수업 사이 1시간 이상만, 앞뒤 빼고, 겹친 수업은 묶음, 지난 공강은 뺌', () => {
  const c = (s, e) => ({ startTime: `${s}:00`, endTime: `${e}:00` })
  const day = [c('13:00', '14:15'), c('09:00', '10:15'), c('10:30', '11:45'), c('16:00', '17:15'), c('16:30', '18:00'), c('19:00', '20:00')]
  // 10:15~10:30(15분) 빼고, 11:45~13:00(75분), 14:15~16:00(105분), 18:00~19:00(60분)
  assert.deepEqual(freeGaps(day, 8 * 60), { state: 'ok', gaps: [
    { start: '11:45', end: '13:00', minutes: 75 }, { start: '14:15', end: '16:00', minutes: 105 }, { start: '18:00', end: '19:00', minutes: 60 }] })
  assert.deepEqual(freeGaps(day, 15 * 60).gaps.map(g => g.start), ['14:15', '18:00'])     // 지금 공강 중인 것은 남김
  assert.deepEqual(freeGaps(day, 19 * 60 + 30), { state: 'ok', gaps: [] })                // 수업은 남았지만 남은 공강 없음
  assert.deepEqual(freeGaps(day, 20 * 60), { state: 'done', gaps: [] })
  assert.deepEqual(freeGaps([], 600), { state: 'none', gaps: [] })
  assert.deepEqual(freeGaps([c('09:00', '10:00'), c('10:59', '12:00')], 0).gaps, [])     // 59분은 뺌
})

test('공강 길이 글자, 공강에 맞는 모집 미팅 수(classAtMeeting === false만)', () => {
  assert.equal(durationText(120), '2시간')
  assert.equal(durationText(90), '1시간 30분')
  assert.equal(durationText(60), '1시간')
  assert.equal(freeMeetingCount({ dept: [{ classAtMeeting: false }, { classAtMeeting: true }], school: [{ classAtMeeting: false }, { classAtMeeting: null }] }), 2)
  assert.equal(freeMeetingCount(null), 0)
})
