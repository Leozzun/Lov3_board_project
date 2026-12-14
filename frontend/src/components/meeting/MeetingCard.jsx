import { useLayoutEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { formatMeetingTime, deadlineLabel, dateBlock } from '../../utils/meeting'
import ProgressSteps from './ProgressSteps'
import ClassBadge from './ClassBadge'

// 모임 카드 (2026-12-15 B안 흑백 시안): 왼쪽 날짜 칸(요일·날짜) / 형태 + 공강 배지(U6-a) / 시각(학팅은 학교 이름) / 마감 / 오른쪽 "신청" 버튼
// - 학교 앞 글자 배지 없음(2026-12-15 삭제). 소개글 두 줄, 신청한 모임은 단계 막대
// - 긴 안내(이번 주 이미 신청·학교 인증)는 버튼 자리에 안 들어가서 카드 아래 한 줄
export default function MeetingCard({ meeting: m, nowMs, mine, weekTaken, canApply, onApply }) {
  const block = dateBlock(m.meetAt)
  const deadline = deadlineLabel(m.applyEnd, nowMs)
  const applied = mine && mine.step > 0
  const short = !applied && canApply && !weekTaken
  return (
    <li className="ui-card meeting-card">
      <div className="meeting-card-row">
        <div className="meeting-tile" aria-hidden="true">
          <span>{block.day}</span>
          <strong>{block.date}</strong>
        </div>
        <div className="meeting-card-body">
          <p className="sr-only">{formatMeetingTime(m.meetAt)}에 만나요.</p>
          <div className="meeting-card-kind">
            <span>{m.kind === 'DEPT' ? '과팅' : '학팅'} {m.teamSize}:{m.teamSize}</span>
            <ClassBadge value={m.classAtMeeting} />
          </div>
          <p className="meeting-card-sub">
            <span aria-hidden="true">{block.time}</span>
            {m.kind === 'SCHOOL' && m.schools.map((s, i) => (
              <span key={s.schoolId}>{i === 0 ? ' · ' : ' × '}<span>{s.schoolName}</span></span>
            ))}
          </p>
          <p className={deadline.urgent ? 'meeting-card-deadline urgent' : 'meeting-card-deadline'} title={`신청 마감 ${formatMeetingTime(m.applyEnd)}`}>
            {deadline.text}<span className="sr-only"> (신청 마감 {formatMeetingTime(m.applyEnd)})</span>
          </p>
        </div>
        {short && (
          <button type="button" className="ui-btn soft meeting-apply" disabled={deadline.closed} onClick={onApply}>
            {deadline.closed ? '마감' : mine ? '다시 신청' : '신청'}
          </button>
        )}
      </div>
      {m.intro && <Intro text={m.intro} />}
      {applied ? (
        <div>
          <ProgressSteps step={mine.step} />
          {mine.matchId && <Link to={`/meetings/matches/${mine.matchId}`} className="ui-btn primary" style={{ marginTop: '12px', width: '100%' }}>매칭 결과 보기</Link>}
        </div>
      ) : !canApply ? (
        <Link to="/mypage" className="ui-btn soft">학교 인증하고 신청하기</Link>
      ) : weekTaken ? (
        <button type="button" className="ui-btn soft" disabled>이번 주는 이미 신청했어요</button>
      ) : null}
    </li>
  )
}

// 소개글: 두 줄까지, 넘치면 "더 보기"
function Intro({ text }) {
  const ref = useRef(null)
  const [open, setOpen] = useState(false)
  const [overflow, setOverflow] = useState(false)
  useLayoutEffect(() => {
    const el = ref.current
    if (el && !open) setOverflow(el.scrollHeight > el.clientHeight + 1)
  }, [text, open])
  return (
    <div>
      <p ref={ref} style={{ fontSize: 'var(--fs-14)', color: 'var(--c-sub1)', lineHeight: 1.6, whiteSpace: 'pre-wrap', margin: 0,
        ...(open ? {} : { display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }) }}>{text}</p>
      {(overflow || open) && (
        <button type="button" onClick={() => setOpen(o => !o)} aria-expanded={open}
          style={{ border: 'none', background: 'none', padding: '4px 0', minHeight: '32px', fontSize: 'var(--fs-13)', color: 'var(--c-sub2)', textDecoration: 'underline', cursor: 'pointer' }}>
          {open ? '접기' : '더 보기'}
        </button>
      )}
    </div>
  )
}

