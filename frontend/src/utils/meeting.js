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

// 서버가 준 "YYYY-MM-DDTHH:mm:ss"(서울 시간)를 브라우저 시각으로 읽음. 두 값을 같은 방식으로 읽으므로 차이 계산은 시간대와 상관없이 맞음
export const parseServerTime = (value) => new Date(value.length === 16 ? `${value}:00` : value)

const pad = (n) => String(n).padStart(2, '0')

// 마감 카운트다운: 하루 넘게 → "마감 D-2"(날짜 차이), 하루 안 → "마감까지 5시간 20분", 1시간 안 → 강조, 지나면 "마감됨"
export function deadlineLabel(applyEnd, nowMs) {
  const end = parseServerTime(applyEnd)
  const diff = end.getTime() - nowMs
  if (diff <= 0) return { text: '마감됨', urgent: false, closed: true }
  const minutes = Math.ceil(diff / 60000)
  if (diff > 24 * 3600000) {
    const now = new Date(nowMs)
    const days = Math.round((new Date(end.getFullYear(), end.getMonth(), end.getDate()) - new Date(now.getFullYear(), now.getMonth(), now.getDate())) / 86400000)
    return { text: `마감 D-${days}`, urgent: false, closed: false }
  }
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return { text: `마감까지 ${h > 0 ? `${h}시간 ` : ''}${m}분`.replace(' 0분', ''), urgent: diff <= 3600000, closed: false }
}

// 달력 블록: "12/18", "금", "18:00"
export function dateBlock(value) {
  const d = parseServerTime(value)
  return { date: `${d.getMonth() + 1}/${d.getDate()}`, day: DAYS[d.getDay()], time: `${pad(d.getHours())}:${pad(d.getMinutes())}` }
}

// 학팅 학교 이니셜 배지 색: school_id로 정해진 팔레트에서 (흰 글자와 대비 4.5:1 이상인 진한 색만). 학교 로고는 쓰지 않음(상표)
const SCHOOL_COLORS = ['#1f4e8c', '#8c1f3d', '#1a6b3c', '#6b3fa0', '#9a4a00', '#0f6b73', '#7a2e8e', '#3d4f5c']
export const schoolColor = (schoolId) => SCHOOL_COLORS[Math.abs(Number(schoolId) || 0) % SCHOOL_COLORS.length]
export const schoolInitial = (name) => (name || '?').trim().charAt(0)

// 남은 시간 한 줄: "14시간 20분", "35분", 지났으면 null (U5-3 링크 마감)
export function remainText(deadline, nowMs) {
  const diff = parseServerTime(deadline).getTime() - nowMs
  if (diff <= 0) return null
  const minutes = Math.ceil(diff / 60000)
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  if (h === 0) return `${m}분`
  return m === 0 ? `${h}시간` : `${h}시간 ${m}분`
}

// 매칭 안내 창을 띄울 대상 (U5-3): 내 신청 중 링크를 기다리는 매칭
// - 대표이고 아직 확인 안 함 → { kind: 'leader' }
// - 대표가 아니고 이 브라우저에서 안내를 안 봄 → { kind: 'member' }
export function pickMatchGuide(mine, seen) {
  for (const a of mine || []) {
    if (a.status !== 'MATCHED' || !a.matchId || a.matchStatus === 'CANCELED') continue
    if (a.leader && a.matchStatus === 'PENDING_LINK' && !a.leaderAcked) return { kind: 'leader', application: a }
    if (!a.leader && !seen(a.matchId)) return { kind: 'member', application: a }
  }
  return null
}

// 빨간 띠: 대표인데 아직 링크를 안 올린 매칭
// 관리자 미팅 모임 삭제 버튼: 취소된 모임 중 매칭이 한 번도 없었던 것만 (매칭이 있었으면 경고 기록 근거라 숨기기)
export const canDeleteMeeting = (m) => !!m && m.status === 'CANCELED' && Number(m.matchCount || 0) === 0

// 목록에서 숨기기 버튼: 매칭이 있었던 취소 모임 (경고 기록 근거라 지우지 않음, V40)
export const canHideMeeting = (m) => !!m && m.status === 'CANCELED' && Number(m.matchCount || 0) > 0 && !m.hiddenDate

// 미팅 경고 이유 (U5-4, SPEC 9-10)
export const WARNING_REASON = { LINK_MISSED: '링크 미등록', LATE_CANCEL: '24시간 안 취소', NO_SHOW: '노쇼 확정' }
export const warningLabel = (reason) => WARNING_REASON[reason] || reason

export const pendingLeaderLink = (mine) => (mine || []).find(a => a.status === 'MATCHED' && a.leader && a.matchStatus === 'PENDING_LINK') || null
