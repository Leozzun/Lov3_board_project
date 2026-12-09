import { Link, useSearchParams } from 'react-router-dom'

const KINDS = [
  { key: 'DEPT', label: '과팅', title: '과팅', description: '같은 학교 안에서 다른 학과 사람들과 2:2·3:3·4:4로 만나요. 매주 열리는 모임에 혼자 또는 친구와 신청하면, 마감 뒤 빈 시간이 맞는 팀끼리 이어 드려요.' },
  { key: 'SCHOOL', label: '학팅', title: '학팅', description: '우리 학교와 다른 학교가 팀으로 만나요. 관리자가 학교 짝을 정해 모임을 열고, 마감 뒤 학교별 팀끼리 이어 드려요.' },
]

/**
 * 미팅 탭 (2026-12-09 화면 개편: "과팅·학팅" → "미팅", 안에서 과팅 / 학팅)
 * 지금은 준비 중 화면. 모임 목록·신청·매칭은 U5 (SPEC 9)
 * 고른 종류는 주소(?kind=SCHOOL)에 남겨서 뒤로 가기에도 그대로
 */
export default function Meetings() {
  const [params, setParams] = useSearchParams()
  const kind = KINDS.find(k => k.key === params.get('kind')) || KINDS[0]

  return (
    <div className="page">
      <div className="container" style={{ padding: '20px 20px 48px', maxWidth: '640px' }}>
        <div className="board-type-chips" role="tablist" aria-label="미팅 종류" style={{ marginBottom: '28px' }}>
          {KINDS.map(k => (
            <button key={k.key} type="button" role="tab" aria-selected={k.key === kind.key} aria-pressed={k.key === kind.key}
              onClick={() => setParams(k.key === 'DEPT' ? {} : { kind: k.key }, { replace: true })} style={{ minHeight: '44px', padding: '0 20px' }}>
              {k.label}
            </button>
          ))}
        </div>
        <p style={{ fontSize: '11px', fontWeight: 700, letterSpacing: '3px', color: '#a0a0a0', marginBottom: '12px' }}>준비 중</p>
        <h2 style={{ fontSize: 'clamp(26px, 6vw, 36px)', fontWeight: 800, letterSpacing: '-1px', marginBottom: '16px' }}>{kind.title}</h2>
        <p style={{ fontSize: '15px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '12px' }}>{kind.description}</p>
        <p style={{ fontSize: '13px', color: '#a0a0a0', lineHeight: 1.7, marginBottom: '32px' }}>만 19세 이상이면 참여할 수 있어요. 연락처는 매칭이 확정된 팀에게만 공개돼요.</p>
        <Link to="/timetable" className="btn btn-dark" style={{ fontSize: '13px' }}>시간표 먼저 넣어 두기</Link>
      </div>
    </div>
  )
}
