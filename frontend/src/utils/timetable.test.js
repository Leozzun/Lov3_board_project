// "교시 → 시각" 도우미 계산 (2026-12-10 쉬는 시간 추가). 실행: npm test (Node 내장 테스트 러너, 추가 패키지 없음)
import test from 'node:test'
import assert from 'node:assert/strict'
import { periodsToTimes, splitTime, joinTime, minuteOptions, HOURS, MINUTES } from './timetable.js'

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

import { deadlineLabel, dateBlock } from './meeting.js'

test('마감 카운트다운: D-n, 시간·분, 1시간 안 강조, 마감됨', () => {
  const now = new Date('2026-12-16T10:00:00').getTime()
  assert.deepEqual(deadlineLabel('2026-12-18T18:00:00', now), { text: '마감 D-2', urgent: false, soon: true, closed: false })
  assert.equal(deadlineLabel('2026-12-19T18:00:00', now).soon, true)          // D-3까지 검정 굵게
  assert.equal(deadlineLabel('2026-12-20T18:00:00', now).soon, false)         // D-4부터 회색
  assert.equal(deadlineLabel('2026-12-17T10:00:01', now).text, '마감 D-1')
  assert.deepEqual(deadlineLabel('2026-12-16T15:20:00', now), { text: '마감까지 5시간 20분', urgent: false, soon: true, closed: false })
  assert.equal(deadlineLabel('2026-12-16T13:00:00', now).text, '마감까지 3시간')
  assert.deepEqual(deadlineLabel('2026-12-16T10:45:00', now), { text: '마감까지 45분', urgent: true, soon: true, closed: false })
  assert.equal(deadlineLabel('2026-12-16T10:00:00', now).closed, true)
})

test('달력 블록 (학교 앞 글자 배지는 2026-12-15 삭제)', () => {
  assert.deepEqual(dateBlock('2026-12-18T18:00:00'), { date: '12/18', day: '금', time: '18:00' })
})

// 24시간 시간 고르기 (2026-12-12)
test('시 00~23, 분 5분 단위 12개', () => {
  assert.equal(HOURS.length, 24)
  assert.equal(HOURS[0], '00')
  assert.equal(HOURS[23], '23')
  assert.deepEqual(MINUTES, ['00', '05', '10', '15', '20', '25', '30', '35', '40', '45', '50', '55'])
})

test('splitTime: "15:30"·"15:30:00"·"9:05" 나누기, 비었거나 틀리면 fallback', () => {
  assert.deepEqual(splitTime('15:30'), { h: '15', m: '30' })
  assert.deepEqual(splitTime('15:30:00'), { h: '15', m: '30' })
  assert.deepEqual(splitTime('9:05'), { h: '09', m: '05' })
  assert.deepEqual(splitTime('', '10:15'), { h: '10', m: '15' })
  assert.deepEqual(splitTime(null), { h: '09', m: '00' })
  assert.deepEqual(splitTime('abc', '09:00'), { h: '09', m: '00' })
})

test('joinTime: 언제나 "HH:MM" 24시간', () => {
  assert.equal(joinTime('15', '45'), '15:45')
  assert.equal(joinTime(7, 5), '07:05')
  assert.equal(joinTime('00', '00'), '00:00')
})

test('minuteOptions: 5분 단위 밖 값(AI가 읽은 52분)도 선택지에 넣음', () => {
  assert.deepEqual(minuteOptions('30'), MINUTES)
  const odd = minuteOptions('52')
  assert.equal(odd.length, 13)
  assert.ok(odd.indexOf('52') === odd.indexOf('50') + 1)
})

// 과목 흑백 명암 (2026-12-15): colorIndex 0~9 → 검정 6%~20% 5단계
import { SHADES, shadeOf, shadeBg } from './timetable.js'
test('과목 명암: 6%~20% 사이 5단계, colorIndex를 돌려 씀', () => {
  assert.equal(SHADES[0], 0.06)
  assert.equal(SHADES[SHADES.length - 1], 0.2)
  assert.ok(SHADES.every((v, i) => i === 0 || v > SHADES[i - 1]))
  assert.equal(shadeOf(0), shadeOf(5))
  assert.notEqual(shadeOf(0), shadeOf(1))
  assert.equal(shadeBg(4), 'rgba(0, 0, 0, 0.2)')
})

import { nowNextSlot } from './timetable.js'
test('시간표 탭 검은 칸: 오늘 지금 수업 → 없으면 오늘 다음 수업, 다른 요일·끝난 뒤는 없음', () => {
  const cs = [
    { courseId: 1, times: [{ dayOfWeek: 2, startTime: '13:00:00', endTime: '14:15:00' }] },
    { courseId: 2, times: [{ dayOfWeek: 2, startTime: '10:30:00', endTime: '11:45:00' }, { dayOfWeek: 4, startTime: '09:00:00', endTime: '10:00:00' }] },
  ]
  assert.deepEqual(nowNextSlot(cs, 2, 601), { courseId: 2, day: 2, startTime: '10:30:00' })   // 10:01 → 다음 10:30
  assert.deepEqual(nowNextSlot(cs, 2, 700), { courseId: 2, day: 2, startTime: '10:30:00' })   // 11:40 수업 중
  assert.deepEqual(nowNextSlot(cs, 2, 720), { courseId: 1, day: 2, startTime: '13:00:00' })
  assert.equal(nowNextSlot(cs, 2, 900), null)
  assert.equal(nowNextSlot(cs, 3, 600), null)
})
