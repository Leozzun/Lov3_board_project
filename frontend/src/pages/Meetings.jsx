import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { getMeetings } from '../api/axios'
import { formatMeetingTime } from '../utils/meeting'

const KINDS = [
  { key: 'DEPT', label: '과팅', description: '우리 학교 다른 학과 사람들과 2:2·3:3·4:4로 만나요. 혼자 신청하면 같은 과 사람들끼리 한 팀이 되고, 다른 과 팀과 바로 이어져요.' },
  { key: 'SCHOOL', label: '학팅', description: '우리 학교와 다른 학교가 팀으로 만나요. 혼자 신청하면 같은 학교 사람들끼리 한 팀이 되고, 상대 학교 팀과 바로 이어져요.' },
]

/**
 * 미팅 탭 (SPEC 9). 안에서 과팅 / 학팅, 고른 종류는 주소(?kind=SCHOOL)에 남김
 * U5-1: 우리 학교 모집 중 모임 목록. 신청·매칭은 U5-2
 */
export default function Meetings() {
  const [params, setParams] = useSearchParams()
  const kind = KINDS.find(k => k.key === params.get('kind')) || KINDS[0]
  const [meetings, setMeetings] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    setMeetings(null)
    setError('')
    getMeetings(kind.key).then(r => setMeetings(r.data))
      .catch(err => { setMeetings([]); setError(err.response?.data?.message || '모임을 불러오지 못했어요.') })
  }, [kind.key])

  return (
    <div className="page">
      <div className="container" style={{ padding: '20px 20px 48px', maxWidth: '640px' }}>
        <div className="board-type-chips" role="tablist" aria-label="미팅 종류" style={{ marginBottom: '20px' }}>
          {KINDS.map(k => (
            <button key={k.key} type="button" role="tab" aria-selected={k.key === kind.key} aria-pressed={k.key === kind.key}
              onClick={() => setParams(k.key === 'DEPT' ? {} : { kind: k.key }, { replace: true })} style={{ minHeight: '44px', padding: '0 20px' }}>
              {k.label}
            </button>
          ))}
        </div>
        <p style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '6px' }}>{kind.description}</p>
        <p style={{ fontSize: '12px', color: '#a0a0a0', lineHeight: 1.7, marginBottom: '24px' }}>만 19세 이상, 한 주에 미팅 하나만 신청할 수 있어요. 매칭되면 대표가 올린 오픈채팅방에서 만나요.</p>

        {meetings === null ? (
          <div className="loading">불러오는 중</div>
        ) : error ? (
          <p role="alert" style={{ fontSize: '14px', color: '#c8102e' }}>{error}</p>
        ) : meetings.length === 0 ? (
          <div style={{ padding: '24px 0' }}>
            <p style={{ fontSize: '15px', fontWeight: 700, marginBottom: '6px' }}>지금 모집 중인 {kind.label}이 없어요</p>
            <p style={{ fontSize: '13px', color: '#5a5a5a', marginBottom: '20px' }}>모임은 매주 열려요. 시간표를 넣어 두면 모임 시각에 수업이 있는지 알려 드려요.</p>
            <Link to="/timetable" className="btn btn-outline-dark" style={{ fontSize: '13px' }}>시간표 넣어 두기</Link>
          </div>
        ) : (
          <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '12px' }}>
            {meetings.map(m => (
              <li key={m.meetingId} style={{ padding: '16px', border: '1px solid #e0e0e0' }}>
                <div style={{ display: 'flex', alignItems: 'baseline', gap: '10px', flexWrap: 'wrap', marginBottom: '6px' }}>
                  <span style={{ fontSize: '20px', fontWeight: 800 }}>{m.teamSize}:{m.teamSize}</span>
                  <span style={{ fontSize: '14px', fontWeight: 700 }}>{formatMeetingTime(m.meetAt)}</span>
                </div>
                {m.kind === 'SCHOOL' && <p style={{ fontSize: '13px', marginBottom: '6px' }}>{m.schoolNames.join(' × ')}</p>}
                {m.intro && <p style={{ fontSize: '13px', color: '#333', lineHeight: 1.6, marginBottom: '8px', whiteSpace: 'pre-wrap' }}>{m.intro}</p>}
                <p style={{ fontSize: '12px', color: '#5a5a5a', marginBottom: '12px' }}>신청 마감 {formatMeetingTime(m.applyEnd)}</p>
                <button type="button" className="btn btn-outline-dark" disabled style={{ fontSize: '12px', padding: '0 14px', height: '40px' }}>신청은 곧 열려요</button>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}
