// 미팅 진행 단계 (SPEC 9-5-0): 신청 → 짝 찾는 중 → 매칭됨 → 오픈채팅 → 모임
// step: 1~5 (지금 단계 강조, 지난 단계 체크). 0이면 막대 대신 이유 한 줄
export const STEPS = ['신청', '짝 찾는 중', '매칭됨', '오픈채팅', '모임']

const REASONS = {
  USER: '신청을 취소했어요.',
  NO_MATCH: '마감까지 짝이 생기지 않아 신청이 끝났어요. 다음 주에 다시 신청해 주세요.',
  MEETING_CANCELED: '관리자가 모임을 취소해서 신청이 취소됐어요.',
}

export const cancelReasonText = (reason) => REASONS[reason] || '신청이 취소됐어요.'

// 2026-12-15 시안: 막대 4px(지난·지금 검정, 남은 단계 옅은 회색) + 아래 12px 글자(지금 단계 굵게)
export default function ProgressSteps({ step, cancelReason, compact = false }) {
  if (!step) {
    return <p role="status" className="ui-meta" style={{ margin: 0 }}>{cancelReasonText(cancelReason)}</p>
  }
  return (
    <div>
      <ol aria-label={`진행 단계: ${STEPS[step - 1]}`} className="progress-steps">
        {STEPS.map((label, i) => {
          const n = i + 1
          const state = n < step ? 'done' : n === step ? 'current' : 'todo'
          return (
            <li key={label} aria-current={state === 'current' ? 'step' : undefined} className={state}>
              <span className="progress-bar" />
              {!compact && <span className="progress-label">{state === 'done' && <span className="sr-only">완료: </span>}{label}</span>}
            </li>
          )
        })}
      </ol>
      {compact && <p style={{ fontSize: 'var(--fs-13)', fontWeight: 700, margin: '6px 0 0' }}>{STEPS[step - 1]}</p>}
    </div>
  )
}
