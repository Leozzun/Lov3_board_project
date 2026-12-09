// "교시 → 시각" 도우미 계산 (2026-12-10 쉬는 시간 추가). 실행: npm test (Node 내장 테스트 러너, 추가 패키지 없음)
import test from 'node:test'
import assert from 'node:assert/strict'
import { periodsToTimes } from './timetable.js'

test('고려대 09:00·75분·15분이면 금 2-4는 10:30~14:45', () => {
  assert.deepEqual(periodsToTimes('금 2-4', '09:00', 75, 15), [{ dayOfWeek: 5, startTime: '10:30', endTime: '14:45' }])
})

test('기본값 09:00·50분·10분이면 1-3은 09:00~11:50', () => {
  assert.deepEqual(periodsToTimes('화 1-3', '09:00', 50, 10), [{ dayOfWeek: 2, startTime: '09:00', endTime: '11:50' }])
})

test('여러 요일·끊긴 교시는 따로, 화(1) 모양도 읽음', () => {
  assert.deepEqual(periodsToTimes('화 1, 목 1', '09:00', 75, 15), [
    { dayOfWeek: 2, startTime: '09:00', endTime: '10:15' },
    { dayOfWeek: 4, startTime: '09:00', endTime: '10:15' },
  ])
  assert.deepEqual(periodsToTimes('월 1,3', '09:00', 50, 10), [
    { dayOfWeek: 1, startTime: '09:00', endTime: '09:50' },
    { dayOfWeek: 1, startTime: '11:00', endTime: '11:50' },
  ])
  assert.deepEqual(periodsToTimes('금(2)', '09:00', 50, 10), [{ dayOfWeek: 5, startTime: '10:00', endTime: '10:50' }])
})

test('쉬는 시간을 안 주면 0분 (예전 계산과 같음)', () => {
  assert.deepEqual(periodsToTimes('수 2-3', '09:00', 60), [{ dayOfWeek: 3, startTime: '10:00', endTime: '12:00' }])
})

test('요일 없는 교시는 계산하지 않음', () => {
  assert.deepEqual(periodsToTimes('7-9', '09:00', 50, 10), [])
})

import { formatMeetingTime } from './meeting.js'

test('미팅 시각 표시: 요일과 시:분', () => {
  assert.equal(formatMeetingTime('2026-12-25T18:00:00'), '12월 25일(금) 18:00')
  assert.equal(formatMeetingTime('2027-01-04T09:05'), '1월 4일(월) 09:05')
  assert.equal(formatMeetingTime(null), '')
})

import { deadlineLabel, dateBlock, schoolColor, schoolInitial } from './meeting.js'

test('마감 카운트다운: D-n, 시간·분, 1시간 안 강조, 마감됨', () => {
  const now = new Date('2026-12-16T10:00:00').getTime()
  assert.deepEqual(deadlineLabel('2026-12-18T18:00:00', now), { text: '마감 D-2', urgent: false, closed: false })
  assert.equal(deadlineLabel('2026-12-17T10:00:01', now).text, '마감 D-1')
  assert.deepEqual(deadlineLabel('2026-12-16T15:20:00', now), { text: '마감까지 5시간 20분', urgent: false, closed: false })
  assert.equal(deadlineLabel('2026-12-16T13:00:00', now).text, '마감까지 3시간')
  assert.deepEqual(deadlineLabel('2026-12-16T10:45:00', now), { text: '마감까지 45분', urgent: true, closed: false })
  assert.equal(deadlineLabel('2026-12-16T10:00:00', now).closed, true)
})

test('달력 블록과 학교 배지', () => {
  assert.deepEqual(dateBlock('2026-12-18T18:00:00'), { date: '12/18', day: '금', time: '18:00' })
  assert.equal(schoolColor(3), schoolColor(11))
  assert.notEqual(schoolColor(3), schoolColor(4))
  assert.equal(schoolInitial(' 서울대학교'), '서')
})
