import { useLayoutEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { formatMeetingTime, deadlineLabel, dateBlock, schoolColor, schoolInitial } from '../../utils/meeting'
import Icon from '../Icon'
import ProgressSteps from './ProgressSteps'

// 모임 카드: 왼쪽 달력 블록 + 형태(사람 아이콘) + 마감 카운트다운 + 학팅 학교 배지 + 소개글 두 줄
export default function MeetingCard({ meeting: m, nowMs, mine, weekTaken, canApply, onApply, linkTo }) {
  const block = dateBlock(m.meetAt)
  const deadline = deadlineLabel(m.applyEnd, nowMs)
  return (
    <li style={{ display: 'flex', gap: '14px', padding: '14px', border: '1px solid #e0e0e0', background: '#fff' }}>
      <div aria-hidden="true" style={{ flex: '0 0 64px', alignSelf: 'flex-start', textAlign: 'center', border: '1px solid #0a0a0a' }}>
        <div style={{ background: '#0a0a0a', color: '#fff', fontSize: '12px', fontWeight: 700, padding: '3px 0' }}>{block.day}</div>
        <div style={{ fontSize: '20px', fontWeight: 800, letterSpacing: '-0.5px', padding: '6px 0 0' }}>{block.date}</div>
        <div style={{ fontSize: '12px', fontWeight: 700, color: '#5a5a5a', padding: '0 0 6px' }}>{block.time}</div>
      </div>
      <div style={{ flex: 1, minWidth: 0 }}>
        <p className="sr-only">{formatMeetingTime(m.meetAt)}에 만나요.</p>
        <div style={{ display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap', marginBottom: '8px' }}>
          <TeamIcons size={m.teamSize} />
          <span style={{ marginLeft: 'auto', fontSize: '12px', fontWeight: 700, whiteSpace: 'nowrap', padding: '3px 8px',
            color: deadline.urgent ? '#fff' : deadline.closed ? '#a0a0a0' : '#8a3b0a',
            background: deadline.urgent ? '#c8102e' : deadline.closed ? '#f0f0f0' : '#fff1dc' }}>{deadline.text}</span>
        </div>
        {m.kind === 'SCHOOL' && (
          <div style={{ display: 'flex', alignItems: 'center', gap: '6px', flexWrap: 'wrap', marginBottom: '8px' }}>
            {m.schools.map((s, i) => (
              <span key={s.schoolId} style={{ display: 'inline-flex', alignItems: 'center', gap: '5px', fontSize: '12px', fontWeight: 700 }}>
                {i > 0 && <span aria-hidden="true" style={{ color: '#a0a0a0', fontWeight: 400 }}>×</span>}
                <span aria-hidden="true" style={{ width: '24px', height: '24px', borderRadius: '50%', background: schoolColor(s.schoolId), color: '#fff',
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center', fontSize: '12px' }}>{schoolInitial(s.schoolName)}</span>
                {s.schoolName}
              </span>
            ))}
          </div>
        )}
        {m.intro && <Intro text={m.intro} />}
        <p style={{ fontSize: '12px', color: '#5a5a5a', margin: '8px 0 10px' }}>신청 마감 {formatMeetingTime(m.applyEnd)}</p>
        {linkTo ? (
          // 홈(U6): 신청 버튼 대신 미팅 탭으로 (신청 창·조건 확인은 미팅 탭에서)
          <Link to={linkTo} className="btn btn-outline-dark" style={{ fontSize: '12px', padding: '0 14px', height: '40px', display: 'inline-flex', alignItems: 'center' }}>
            {mine && mine.step > 0 ? '내 신청 보기' : '미팅 탭에서 신청'} →
          </Link>
        ) : mine && mine.step > 0 ? (
          <div>
            <ProgressSteps step={mine.step} />
            {mine.matchId && <Link to={`/meetings/matches/${mine.matchId}`} className="btn btn-dark" style={{ fontSize: '12px', padding: '0 14px', height: '40px', marginTop: '10px', display: 'inline-flex', alignItems: 'center' }}>매칭 결과 보기</Link>}
          </div>
        ) : !canApply ? (
          <Link to="/mypage" className="btn btn-outline-dark" style={{ fontSize: '12px', padding: '0 14px', height: '40px', display: 'inline-flex', alignItems: 'center' }}>학교 인증하고 신청하기</Link>
        ) : (
          <button type="button" className="btn btn-dark" disabled={deadline.closed || weekTaken} onClick={onApply} style={{ fontSize: '12px', padding: '0 14px', height: '40px' }}>
            {deadline.closed ? '신청 마감' : weekTaken ? '이번 주는 이미 신청했어요' : mine ? '다시 신청하기' : '신청하기'}
          </button>
        )}
      </div>
    </li>
  )
}

// 형태: 사람 아이콘 N개 vs N개 (화면 읽기 프로그램에는 "3:3")
function TeamIcons({ size }) {
  const px = size >= 4 ? 14 : 16          // 4:4도 320px 화면 카드 한 줄에 들어가게
  const team = (side) => (
    <span style={{ display: 'inline-flex', color: side === 'a' ? '#0a0a0a' : '#5a5a5a' }}>
      {Array.from({ length: size }, (_, i) => <Icon key={i} name="person" size={px} />)}
    </span>
  )
  return (
    <span style={{ display: 'inline-flex', alignItems: 'center', gap: '4px' }}>
      <span className="sr-only">{size}:{size}</span>
      <span aria-hidden="true" style={{ display: 'inline-flex', alignItems: 'center', gap: '4px' }}>
        {team('a')}<span style={{ fontSize: '11px', fontWeight: 800, color: '#a0a0a0' }}>VS</span>{team('b')}
      </span>
      <span aria-hidden="true" style={{ fontSize: '13px', fontWeight: 800, marginLeft: '2px' }}>{size}:{size}</span>
    </span>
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
      <p ref={ref} style={{ fontSize: '13px', color: '#333', lineHeight: 1.6, whiteSpace: 'pre-wrap', margin: 0,
        ...(open ? {} : { display: '-webkit-box', WebkitLineClamp: 2, WebkitBoxOrient: 'vertical', overflow: 'hidden' }) }}>{text}</p>
      {(overflow || open) && (
        <button type="button" onClick={() => setOpen(o => !o)} aria-expanded={open}
          style={{ border: 'none', background: 'none', padding: '4px 0', minHeight: '32px', fontSize: '12px', color: '#5a5a5a', textDecoration: 'underline', cursor: 'pointer' }}>
          {open ? '접기' : '더 보기'}
        </button>
      )}
    </div>
  )
}

