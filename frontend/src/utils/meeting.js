// 미팅 화면 공통 (U5)
const DAYS = ['일', '월', '화', '수', '목', '금', '토']

// "2026-12-25T18:00:00" → "12월 25일(금) 18:00" (서버 시각은 서울 시간 그대로, 시간대 변환 없음)
export function formatMeetingTime(value) {
  if (!value) return ''
  const [date, time] = value.split('T')
  const [y, m, d] = date.split('-').map(Number)
  const day = DAYS[new Date(y, m - 1, d).getDay()]
  return `${m}월 ${d}일(${day}) ${time.slice(0, 5)}`
}
