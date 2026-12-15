// 홈 (U6) 공통 계산

// "HH:mm" / "HH:mm:ss" → 분
export const toMinutes = (time) => {
  const [h, m] = String(time).split(':').map(Number)
  return h * 60 + m
}

// 서버 시각 "YYYY-MM-DDTHH:mm:ss"(서울)의 하루 중 분 (시간대 변환 없이 글자 그대로)
export const minutesOfDay = (serverNow) => toMinutes(String(serverNow).split('T')[1] || '00:00')

/**
 * 오늘 수업(시작 순) 중 지금 수업과 다음 수업 하나
 * - 지금 = 시작 ≤ 지금 < 끝 (끝 시각과 같으면 끝난 것). 겹치는 수업이면 먼저 시작한 것
 * - 다음 = 지금 이후 가장 먼저 시작하는 수업
 * - done = 오늘 수업이 있는데 지금도 다음도 없음 (오늘 수업 끝)
 */
export function classNowNext(courses, nowMinutes) {
  const list = courses || []
  const current = list.find(c => toMinutes(c.startTime) <= nowMinutes && nowMinutes < toMinutes(c.endTime)) || null
  const next = list.find(c => toMinutes(c.startTime) > nowMinutes) || null
  return { current, next, done: list.length > 0 && !current && !next }
}

// 내 미팅 중 홈에 보일 것: 짝 찾는 중·매칭됨·오픈채팅 (취소된 것·모임이 지난 것은 빼고)
export const activeMeetings = (mine) => (mine || []).filter(a => a.step >= 2 && a.step <= 4)

// "13:00:00" → "13:00"
export const hm = (time) => String(time || '').slice(0, 5)

// "29분 후 수업 시작" / "1시간 5분 후 수업 시작" / 시작 시각이 지금이면 "곧 수업 시작"
export function startsInText(course, nowMinutes) {
  const diff = toMinutes(course.startTime) - nowMinutes
  if (diff <= 0) return '곧 수업 시작'
  const h = Math.floor(diff / 60)
  const m = diff % 60
  return `${h > 0 ? `${h}시간 ` : ''}${m > 0 ? `${m}분 ` : ''}후 수업 시작`
}

// "끝까지 25분" (수업 중)
export function endsInText(course, nowMinutes) {
  const diff = toMinutes(course.endTime) - nowMinutes
  const h = Math.floor(diff / 60)
  const m = diff % 60
  return `끝까지 ${h > 0 ? `${h}시간 ` : ''}${m}분`.replace(' 0분', '')
}

// 게시판 미리보기 줄에 N 표시 (24시간 안 새 글)
export const hasNew = (row) => Number(row?.newCount || 0) > 0

// 미리보기 4종류가 모두 비었는지 (→ "첫 글을 남겨 보세요")
export const previewEmpty = (rows) => (rows || []).every(r => !r.latest)

// "29분 후 시작" (PC 시간표 아래 한 줄용 짧은 문구)
export const startsInShort = (course, nowMinutes) => startsInText(course, nowMinutes).replace('수업 시작', '시작')

// PC 시간표 아래 한 줄: 다음/지금 수업 · 과목 · 남은 시간 · 장소, 아니면 오늘 수업 없음/끝
export function nextClassLine(courses, nowMinutes) {
  if (!courses || courses.length === 0) return '오늘 수업 없음'
  const { current, next, done } = classNowNext(courses, nowMinutes)
  if (done) return `오늘 수업 끝 · ${courses.length}과목`
  const c = current || next
  const parts = current
    ? ['지금 수업', c.name, endsInText(c, nowMinutes)]
    : ['다음 수업', c.name, startsInShort(c, nowMinutes)]
  if (c.room) parts.push(c.room)
  return parts.join(' · ')
}

/**
 * PC 압축 시간표 세로 배치 (MiniWeekGrid)
 * - 1시간 HOUR_PX(24px) 고정, 범위 = 이번 주 가장 이른 시작(내림) ~ 가장 늦은 끝(올림), 최소 4시간
 * - 모든 요일에 수업이 없는 시간이 2시간 이상 이어지면 GAP_PX(12px) 띠 하나로 접음
 * - 시간 없는(온라인) 과목은 격자에서 빼고 online 수로만
 * 반환: { segments: [{ type: 'hours'|'gap', from, to, y, h }], height, y(분) → px, slots, online } / 시간 있는 과목이 없으면 slots 빈 배열·height 0
 */
export const HOUR_PX = 24
export const GAP_PX = 12
export function compressHours(weekCourses) {
  const slots = (weekCourses || []).flatMap(c => (c.times || []).map((t, i) => ({
    course: c, key: `${c.courseId}-${i}`, day: t.dayOfWeek, start: toMinutes(t.startTime), end: toMinutes(t.endTime), startTime: t.startTime,
  })))
  const online = (weekCourses || []).filter(c => !c.times || c.times.length === 0).length
  if (slots.length === 0) return { segments: [], height: 0, y: () => 0, slots, online }
  let start = Math.floor(Math.min(...slots.map(s => s.start)) / 60)
  let end = Math.ceil(Math.max(...slots.map(s => s.end)) / 60)
  const realStart = start, realEnd = end
  if (end - start < 4) { end = Math.min(24, start + 4); start = Math.max(0, end - 4) }
  const busy = (h) => slots.some(s => s.start < (h + 1) * 60 && s.end > h * 60)
  // 빈 시간 묶음 찾기 → 2시간 이상이면 gap
  const segments = []
  let h = start
  let y = 0
  while (h < end) {
    let k = h
    if (!busy(h)) { while (k < end && !busy(k)) k++ }
    if (k - h >= 2 && h > realStart && k < realEnd) {            // 사이 빈 시간만 접음 (최소 4시간 맞추느라 늘린 앞뒤는 그대로)
      segments.push({ type: 'gap', from: h, to: k, y, h: GAP_PX }); y += GAP_PX; h = k
    } else {
      const last = segments[segments.length - 1]
      if (last && last.type === 'hours') { last.to = h + 1; last.h += HOUR_PX } else segments.push({ type: 'hours', from: h, to: h + 1, y, h: HOUR_PX })
      y += HOUR_PX; h++
    }
  }
  const yOf = (min) => {
    const seg = segments.find(s => s.type === 'hours' && min >= s.from * 60 && min <= s.to * 60)
      || segments.find(s => min >= s.from * 60 && min <= s.to * 60)
    if (!seg) return min < start * 60 ? 0 : y
    return seg.type === 'gap' ? seg.y : seg.y + ((min - seg.from * 60) / 60) * HOUR_PX
  }
  return { segments, height: y, y: yOf, slots, online }
}

// 오늘의 공강 (PC 홈 오른쪽, 2026-12-15): 오늘 수업 사이 빈 시간. 첫 수업 전·마지막 수업 뒤는 빼고, 1시간 미만은 뺌
// - 겹치거나 붙은 수업은 하나로 묶은 뒤 그 사이를 셈. 이미 끝난 공강(끝 ≤ 지금)은 뺌
// - 결과 { state, gaps }: state = 'none'(오늘 수업 없음) | 'done'(오늘 수업 끝) | 'ok', gaps = [{ start: '13:00', end: '15:00', minutes: 120 }]
const fromMinutes = (m) => `${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`
export function freeGaps(courses, nowMinutes) {
  const list = (courses || []).map(c => [toMinutes(c.startTime), toMinutes(c.endTime)]).sort((a, b) => a[0] - b[0])
  if (list.length === 0) return { state: 'none', gaps: [] }
  if (nowMinutes >= Math.max(...list.map(x => x[1]))) return { state: 'done', gaps: [] }
  const merged = []
  for (const [s, e] of list) {
    const last = merged[merged.length - 1]
    if (last && s <= last[1]) last[1] = Math.max(last[1], e)
    else merged.push([s, e])
  }
  const gaps = []
  for (let i = 1; i < merged.length; i++) {
    const start = merged[i - 1][1], end = merged[i][0]
    if (end - start >= 60 && end > nowMinutes) gaps.push({ start: fromMinutes(start), end: fromMinutes(end), minutes: end - start })
  }
  return { state: 'ok', gaps }
}

// 120 → "2시간", 90 → "1시간 30분"
export const durationText = (minutes) => {
  const h = Math.floor(minutes / 60), m = minutes % 60
  return h === 0 ? `${m}분` : m === 0 ? `${h}시간` : `${h}시간 ${m}분`
}

// 공강에 맞는 모집 미팅 수: /home으로 이미 받은 모집 미팅(과팅·학팅) 중 classAtMeeting === false
export const freeMeetingCount = (openMeetings) => [...(openMeetings?.dept || []), ...(openMeetings?.school || [])].filter(m => m.classAtMeeting === false).length
