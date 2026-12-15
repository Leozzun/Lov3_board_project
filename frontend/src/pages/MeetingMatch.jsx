import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { getMeetingMatch, blockMember, postOpenChat, chooseMatchCafe, searchMatchCafes } from '../api/axios'
import { formatMeetingTime, remainText } from '../utils/meeting'
import CafeCard from '../components/meeting/CafeCard'
import ProfileModal from '../components/profile/ProfileModal'
import ProgressSteps from '../components/meeting/ProgressSteps'
import LeaveMeeting from '../components/meeting/LeaveMeeting'
import NoShowReport from '../components/meeting/NoShowReport'
import Icon from '../components/Icon'
import Toast from '../components/ui/Toast'

/**
 * 매칭 결과 (U5-2, SPEC 9-5): 같은 매칭의 2×N명만 볼 수 있음
 * - 우리 팀 / 상대 팀 프로필(사진·나이·한 줄 메시지·학과), 대표 표시, 링크 마감
 * - U5-3: 대표는 오픈채팅 링크 올리기(마감 전, open.kakao.com만)·카페 고르기(추천 3곳 또는 검색), 모두에게 링크·고른 카페
 * - U5-4: 미팅 취소(24시간 안이면 경고 확인), 미팅 시각부터 24시간 노쇼 신고
 * - 2026-12-16 B안: 부분마다 큰 유리 카드, 오픈채팅 들어가기는 검정 주 버튼, 카페 카드는 사진 위 유리 이름표
 */
export default function MeetingMatch() {
  const { matchId } = useParams()
  const [match, setMatch] = useState(null)
  const [error, setError] = useState('')
  const [open, setOpen] = useState(null)
  const [toast, setToast] = useState('')
  const navigate = useNavigate()

  const load = () => getMeetingMatch(matchId).then(r => setMatch(r.data)).catch(err => setError(err.response?.data?.message || '매칭 결과를 불러오지 못했어요.'))
  useEffect(() => { load() }, [matchId])   // eslint-disable-line react-hooks/exhaustive-deps
  const notify = (msg) => { setToast(msg); setTimeout(() => setToast(''), 3000) }

  // 안내 창·빨간 띠에서 "#open-chat"으로 오면 링크 칸으로
  useEffect(() => {
    if (match && window.location.hash === '#open-chat') document.getElementById('open-chat')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }, [match])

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

  if (error) return <div className="page"><div className="container mm-page"><div className="ui-card mm-card"><p role="alert" className="ui-error" style={{ margin: '0 0 12px' }}>{error}</p><Link to="/meetings" className="ui-btn soft">미팅으로 돌아가기</Link></div></div></div>
  if (!match) return <div className="page"><div className="loading">불러오는 중</div></div>

  const mineTeam = match.myTeam === 'A' ? match.teamA : match.teamB
  const otherTeam = match.myTeam === 'A' ? match.teamB : match.teamA
  const iAmLeader = [...match.teamA, ...match.teamB].some(p => p.leader && p.me)
  const leader = [...match.teamA, ...match.teamB].find(p => p.leader)
  const step = match.status === 'CANCELED' ? 0 : match.status === 'CONFIRMED' ? 4 : 3

  return (
    <div className="page">
      <div className="container mm-page">
        <div className="ui-card mm-card">
        <Link to="/meetings" className="ui-meta" style={{ display: 'inline-flex', alignItems: 'center', gap: '2px', fontWeight: 'var(--fw-strong)', minHeight: '32px' }}><Icon name="back" size={16} />미팅</Link>
        <h1 className="ui-page-title" style={{ margin: '4px 0 4px' }}>
          {match.meeting.teamSize}:{match.meeting.teamSize} {match.meeting.kind === 'DEPT' ? '과팅' : '학팅'} 매칭
        </h1>
        <p className="ui-meta" style={{ margin: '0 0 14px' }}>{formatMeetingTime(match.meeting.meetAt)}에 만나요</p>
        {match.status === 'CANCELED' ? (
          <p role="status" className="ui-warn" style={{ fontSize: 'var(--fs-14)', lineHeight: 1.6, margin: 0 }}>
            {match.cancelReason === 'LINK_MISSED'
              ? (iAmLeader ? '마감까지 오픈채팅 링크를 올리지 않아 매칭이 취소됐어요. 경고 1회가 쌓였어요.' : '대표가 마감까지 오픈채팅 링크를 올리지 않아 매칭이 취소됐어요. 미팅 탭에서 내 신청 상태를 확인하세요.')
              : match.cancelReason === 'MEMBER_LEFT' ? '참가자 한 명이 취소해서 매칭이 취소됐어요. 미팅 탭에서 내 신청 상태를 확인하세요.'
              : '이 매칭은 취소됐어요.'}
          </p>
        ) : <ProgressSteps step={step} />}
        </div>
        {/* 순서 (U5-3 로컬 확인 요청): ① 오픈채팅 ② 참가자 프로필 ③ 카페. 한 줄 배치라 모바일·넓은 화면 모두 같은 순서 */}
        {match.status !== 'CANCELED' && (
          <OpenChatSection match={match} iAmLeader={iAmLeader} leaderName={leader?.profile.name} onSaved={(msg) => { notify(msg); load() }} />
        )}
        <section aria-label="참가자" className="ui-card mm-card">
          <Team title="상대 팀" people={otherTeam} onOpen={setOpen} />
          <Team title="우리 팀" people={mineTeam} onOpen={setOpen} />
        </section>
        <NoShowReport match={match} onDone={(msg) => { notify(msg); load() }} onError={notify} />
        {match.status !== 'CANCELED' && (
          <CafeSection match={match} iAmLeader={iAmLeader} onSaved={(msg) => { notify(msg); load() }} onError={notify} />
        )}
        <LeaveMeeting match={match} onError={notify} onDone={(msg) => navigate('/meetings', { state: { toast: msg } })} />
        <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', lineHeight: 1.6, margin: '0 4px' }}>이 화면은 매칭된 {match.meeting.teamSize * 2}명만 볼 수 있어요. 연락처는 보이지 않아요.</p>
      </div>
      {open && (
        <ProfileModal profile={open.profile} onClose={() => setOpen(null)} title={open.department || undefined}
          actions={!open.me && <button type="button" className="ui-btn danger" onClick={() => block(open)}>차단</button>} />
      )}
      <Toast message={toast} />
    </div>
  )
}

// 오픈채팅: 대표는 올리기(마감 전)·고치기, 모두에게 확정된 링크
function OpenChatSection({ match, iAmLeader, leaderName, onSaved }) {
  const [url, setUrl] = useState(match.openChatUrl || '')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [editing, setEditing] = useState(false)
  const remain = remainText(match.linkDeadline, Date.now())
  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      await postOpenChat(match.matchId, url.trim())
      setEditing(false)
      onSaved(match.status === 'PENDING_LINK' ? '링크를 올렸어요. 다른 사람들에게 메일로 알렸어요' : '링크를 고쳤어요')
    } catch (err) {
      setError(err.response?.data?.message || '올리지 못했어요.')
    } finally {
      setBusy(false)
    }
  }
  const showForm = iAmLeader && (match.status === 'PENDING_LINK' || editing)
  return (
    <section id="open-chat" aria-labelledby="open-chat-title" className={`ui-card mm-card${match.status === 'PENDING_LINK' && iAmLeader ? ' mm-urgent' : ''}`}>
      <h2 id="open-chat-title" className="mm-h2">오픈채팅</h2>
      {match.openChatUrl && !editing && (
        <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
          <a href={match.openChatUrl} target="_blank" rel="noopener noreferrer" className="ui-btn primary lg" style={{ flex: '1 1 220px' }}>오픈채팅방 들어가기</a>
          {iAmLeader && <button type="button" className="ui-btn soft lg" onClick={() => setEditing(true)}>링크 고치기</button>}
        </div>
      )}
      {!match.openChatUrl && !iAmLeader && (
        <p className="mm-soft-box">
          대표 {leaderName}님이 올리면 여기 보여요{match.linkDeadline ? ` (${formatMeetingTime(match.linkDeadline)}까지)` : ''}. 올라오면 메일로도 알려 드릴게요.
        </p>
      )}
      {showForm && (
        <form onSubmit={submit}>
          {match.status === 'PENDING_LINK' && (
            <p className="ui-warn" style={{ fontSize: 'var(--fs-14)', fontWeight: 'var(--fw-strong)', margin: '0 0 10px' }}>
              {formatMeetingTime(match.linkDeadline)}까지{remain ? ` (남은 시간 ${remain})` : ''} · 안 올리면 매칭 취소 + 경고 1회
            </p>
          )}
          <ol className="ui-meta" style={{ paddingLeft: '18px', margin: '0 0 10px', lineHeight: 1.7 }}>
            <li>카카오톡 → 오픈채팅 → 그룹 채팅방 만들기</li>
            <li>채팅방 공유 → 링크 복사 → 아래에 붙여넣기</li>
          </ol>
          <label className="sr-only" htmlFor="open-chat-url">오픈채팅 링크</label>
          <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
            <input id="open-chat-url" type="url" inputMode="url" required value={url} onChange={e => setUrl(e.target.value)}
              placeholder="https://open.kakao.com/o/..." className="mm-input" style={{ flex: '1 1 220px' }} />
            <button type="submit" className="ui-btn primary" disabled={busy}>{busy ? '올리는 중' : match.status === 'PENDING_LINK' ? '링크 올리기' : '저장'}</button>
            {editing && <button type="button" className="ui-btn soft" onClick={() => { setEditing(false); setUrl(match.openChatUrl || '') }}>닫기</button>}
          </div>
          {error && <p role="alert" className="ui-error" style={{ margin: '6px 0 0' }}>{error}</p>}
        </form>
      )}
    </section>
  )
}

// 카페: 모두에게 고른 카페, 대표에게 추천 3곳 + 검색
function CafeSection({ match, iAmLeader, onSaved, onError }) {
  const [q, setQ] = useState('')
  const [hits, setHits] = useState(null)
  const [busy, setBusy] = useState(false)
  const pick = async (placeId) => {
    setBusy(true)
    try {
      await chooseMatchCafe(match.matchId, placeId)
      setHits(null)
      onSaved('카페를 골랐어요')
    } catch (err) {
      onError(err.response?.data?.message || '고르지 못했어요')
    } finally {
      setBusy(false)
    }
  }
  const search = async (e) => {
    e.preventDefault()
    if (!q.trim()) return
    setBusy(true)
    try {
      setHits((await searchMatchCafes(match.matchId, q.trim())).data)
    } catch (err) {
      setHits([])
      onError(err.response?.data?.message || '검색하지 못했어요')
    } finally {
      setBusy(false)
    }
  }
  const recs = match.recommendedCafes || []
  if (!iAmLeader && !match.cafePlaceId) return null
  return (
    <section aria-labelledby="cafe-title" className="ui-card mm-card">
      <h2 id="cafe-title" className="mm-h2">만날 카페</h2>
      {match.cafePlaceId ? (
        <div style={{ maxWidth: '280px', marginBottom: '12px' }}><CafeCard matchId={match.matchId} placeId={match.cafePlaceId} /></div>
      ) : (
        <p className="ui-meta" style={{ margin: '0 0 10px' }}>아직 카페를 고르지 않았어요.{iAmLeader ? ' 추천 카페에서 고르거나 찾아 보세요.' : ''}</p>
      )}
      {iAmLeader && (
        <>
          {recs.length > 0 && (
            <>
              <p style={{ fontSize: 'var(--fs-13)', fontWeight: 'var(--fw-strong)', margin: '6px 0 8px' }}>학교 근처 추천 카페</p>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(170px, 1fr))', gap: '8px', marginBottom: '12px' }}>
                {recs.map(id => (
                  <CafeCard key={id} matchId={match.matchId} placeId={id}
                    action={<button type="button" className={`ui-btn sm ${id === match.cafePlaceId ? 'primary' : 'soft'}`} disabled={busy || id === match.cafePlaceId} onClick={() => pick(id)} style={{ marginTop: '6px', width: '100%' }}>
                      {id === match.cafePlaceId ? '고른 카페' : '이 카페로'}</button>} />
                ))}
              </div>
            </>
          )}
          <form onSubmit={search} style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
            <label className="sr-only" htmlFor="cafe-q">카페 찾기</label>
            <input id="cafe-q" value={q} maxLength={50} onChange={e => setQ(e.target.value)} placeholder="다른 카페 찾기 (예: 스타벅스)" className="mm-input" style={{ flex: '1 1 200px' }} />
            <button type="submit" className="ui-btn soft" disabled={busy}>찾기</button>
          </form>
          <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', margin: '6px 0 0' }}>학교 근처 카페가 먼저 나와요. 하루 10번까지 찾을 수 있어요.</p>
          {hits && (
            hits.length === 0 ? <p className="ui-meta" style={{ margin: '8px 0 0' }}>찾은 카페가 없어요.</p> : (
              <ul style={{ listStyle: 'none', padding: 0, margin: '6px 0 0' }}>
                {hits.map(h => (
                  <li key={h.placeId} style={{ display: 'flex', alignItems: 'center', gap: '8px', padding: '8px 0', borderBottom: '1px solid var(--glass-inner-line)' }}>
                    <span style={{ flex: 1, fontSize: 'var(--fs-14)' }}><b>{h.name}</b><br /><span className="ui-meta" style={{ fontSize: 'var(--fs-12)' }}>{h.address}</span></span>
                    <button type="button" className="ui-btn soft sm" disabled={busy} onClick={() => pick(h.placeId)}>고르기</button>
                  </li>
                ))}
                <li className="ui-meta" style={{ fontSize: 'var(--fs-12)', paddingTop: '6px' }} translate="no">Google Maps</li>
              </ul>
            )
          )}
        </>
      )}
    </section>
  )
}

function Team({ title, people, onOpen }) {
  return (
    <section className="mm-team">
      <h2 className="mm-h2">{title}</h2>
      <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(140px, 1fr))', gap: '8px' }}>
        {people.map(p => (
          <li key={p.profile.memberNo}>
            <button type="button" onClick={() => onOpen(p)} className="mm-person">
              <div className="mm-person-photo">
                {p.profile.profileImg ? <img src={p.profile.profileImg} alt="" style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
                  : <Icon name="person" size={36} />}
              </div>
              <div style={{ padding: '8px' }}>
                <p style={{ fontSize: 'var(--fs-14)', fontWeight: 'var(--fw-strong)', margin: 0 }}>{p.profile.name}{p.profile.age != null ? ` · ${p.profile.age}` : ''}{p.leader ? ' · 대표' : ''}{p.me ? ' (나)' : ''}</p>
                {p.department && <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', margin: '2px 0 0' }}>{p.department}</p>}
                {p.profile.headline && <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', margin: '2px 0 0', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{p.profile.headline}</p>}
              </div>
            </button>
          </li>
        ))}
      </ul>
    </section>
  )
}
