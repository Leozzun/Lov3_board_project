// 공강 표시 (U6-a, 2026-12-15 시안): 모임 시작부터 2시간 동안 내 수업이 있는지 (서버 classAtMeeting, 내 시간표 기준)
// false → 검정 "공강", true → 옅은 유리 "수업 있어요", null(그 학기 시간표 없음·관리자) → 표시 없음
export const CLASS_HINT = '공강: 모임 시작부터 2시간 동안 내 수업이 없는 모임'
export const CLASS_TITLE = { free: '모임 시작부터 2시간 동안 내 수업이 없어요', busy: '모임 시작부터 2시간 안에 내 수업이 있어요' }

export default function ClassBadge({ value, small = false }) {
  if (value !== true && value !== false) return null
  const free = value === false
  return (
    <span className={`class-badge ui-badge ${small ? '' : 'lg '}${free ? 'free' : 'class'}`} title={free ? CLASS_TITLE.free : CLASS_TITLE.busy}>
      {free ? '공강' : '수업 있어요'}
    </span>
  )
}
