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
