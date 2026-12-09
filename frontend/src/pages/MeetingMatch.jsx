import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { getMeetingMatch, blockMember } from '../api/axios'
import { formatMeetingTime } from '../utils/meeting'
import ProfileModal from '../components/profile/ProfileModal'
import ProgressSteps from '../components/meeting/ProgressSteps'

/**
 * 매칭 결과 (U5-2, SPEC 9-5): 같은 매칭의 2×N명만 볼 수 있음
 * - 우리 팀 / 상대 팀 프로필(사진·나이·한 줄 메시지·학과), 대표 표시, 링크 마감
 * - 오픈채팅 링크 올리기·카페 고르기는 U5-3
 */
export default function MeetingMatch() {
  const { matchId } = useParams()
  const [match, setMatch] = useState(null)
  const [error, setError] = useState('')
  const [open, setOpen] = useState(null)
  const [toast, setToast] = useState('')

  useEffect(() => {
    getMeetingMatch(matchId).then(r => setMatch(r.data)).catch(err => setError(err.response?.data?.message || '매칭 결과를 불러오지 못했어요.'))
  }, [matchId])

  const block = async (p) => {
    if (!window.confirm(`${p.profile.name}님을 차단할까요? 앞으로 같은 매칭에 묶이지 않아요. 마이페이지에서 풀 수 있어요.`)) return
    try {
      await blockMember(p.profile.memberNo)
      setOpen(null)
      setToast('차단했어요')
      setTimeout(() => setToast(''), 3000)
    } catch (err) {
      setToast(err.response?.data?.message || '차단하지 못했어요')
      setTimeout(() => setToast(''), 3000)
    }
  }

  if (error) return <div className="page"><div className="container" style={{ padding: '24px 20px' }}><p role="alert" style={{ color: '#c8102e' }}>{error}</p><Link to="/meetings">미팅으로 돌아가기</Link></div></div>
  if (!match) return <div className="page"><div className="loading">불러오는 중</div></div>

  const mineTeam = match.myTeam === 'A' ? match.teamA : match.teamB
  const otherTeam = match.myTeam === 'A' ? match.teamB : match.teamA
  const iAmLeader = mineTeam.some(p => p.leader && p.me)
  const leader = [...match.teamA, ...match.teamB].find(p => p.leader)
  const step = match.status === 'CANCELED' ? 0 : match.status === 'CONFIRMED' ? 4 : 3

  return (
    <div className="page">
      <div className="container" style={{ padding: '20px 20px 48px', maxWidth: '640px' }}>
        <Link to="/meetings" style={{ fontSize: '12px', color: '#5a5a5a' }}>← 미팅</Link>
        <h1 style={{ fontSize: '20px', fontWeight: 800, margin: '10px 0 4px' }}>
          {match.meeting.teamSize}:{match.meeting.teamSize} {match.meeting.kind === 'DEPT' ? '과팅' : '학팅'} 매칭
        </h1>
        <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '14px' }}>{formatMeetingTime(match.meeting.meetAt)}에 만나요</p>
        <ProgressSteps step={step} cancelReason="MEETING_CANCELED" />
        {match.status === 'PENDING_LINK' && (
          <p style={{ fontSize: '13px', background: '#fff1dc', color: '#8a3b0a', padding: '10px 12px', margin: '14px 0', lineHeight: 1.6 }}>
            {iAmLeader ? '내가 대표예요. ' : `대표 ${leader?.profile.name}님이 `}
            {formatMeetingTime(match.linkDeadline)}까지 오픈채팅 링크를 올려요{iAmLeader ? ' (링크 올리기는 곧 열려요)' : ''}.
          </p>
        )}
        <Team title="상대 팀" people={otherTeam} onOpen={setOpen} />
        <Team title="우리 팀" people={mineTeam} onOpen={setOpen} />
        <p style={{ fontSize: '11px', color: '#a0a0a0', lineHeight: 1.6, marginTop: '16px' }}>이 화면은 매칭된 {match.meeting.teamSize * 2}명만 볼 수 있어요. 연락처는 보이지 않아요.</p>
      </div>
      {open && (
        <ProfileModal profile={open.profile} onClose={() => setOpen(null)} title={open.department || undefined}
          actions={!open.me && <button type="button" className="btn btn-outline-dark" style={{ fontSize: '12px', color: '#c8102e', borderColor: '#c8102e' }} onClick={() => block(open)}>차단</button>} />
      )}
      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}

function Team({ title, people, onOpen }) {
  return (
    <section style={{ marginTop: '18px' }}>
      <h2 style={{ fontSize: '14px', fontWeight: 800, marginBottom: '8px' }}>{title}</h2>
      <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(140px, 1fr))', gap: '8px' }}>
        {people.map(p => (
          <li key={p.profile.memberNo}>
            <button type="button" onClick={() => onOpen(p)} style={{ width: '100%', textAlign: 'left', border: '1px solid #e0e0e0', background: '#fff', padding: 0, cursor: 'pointer' }}>
              <div style={{ aspectRatio: '1 / 1', background: '#0a0a0a', display: 'flex', alignItems: 'center', justifyContent: 'center', overflow: 'hidden' }}>
                {p.profile.profileImg ? <img src={p.profile.profileImg} alt="" style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
                  : <span style={{ color: '#fff', fontSize: '32px', fontWeight: 700 }}>{p.profile.name?.[0]}</span>}
              </div>
              <div style={{ padding: '8px' }}>
                <p style={{ fontSize: '13px', fontWeight: 700, margin: 0 }}>{p.profile.name}{p.profile.age != null ? ` · ${p.profile.age}` : ''}{p.leader ? ' · 대표' : ''}{p.me ? ' (나)' : ''}</p>
                {p.department && <p style={{ fontSize: '11px', color: '#5a5a5a', margin: '2px 0 0' }}>{p.department}</p>}
                {p.profile.headline && <p style={{ fontSize: '11px', color: '#a0a0a0', margin: '2px 0 0', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{p.profile.headline}</p>}
              </div>
            </button>
          </li>
        ))}
      </ul>
    </section>
  )
}
