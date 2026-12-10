import { Link } from 'react-router-dom'

/**
 * UNIV3 시작 페이지 (비로그인으로 / 에 들어왔을 때)
 * - LOV3 시작 페이지(태그 lov3-final-before-univ3)의 구성(어두운 첫 화면 → 소개 → CTA → 푸터)을 따름
 * - 외부 이미지 없음: 시간표 그림은 CSS, 아이콘은 직접 그린 SVG
 * - 모바일 먼저 (넓은 화면에서 2~3열)
 */
const FEATURES = [
  {
    title: '시간표 사진 한 장으로 자동 입력',
    body: '학교 포털 시간표를 캡처해서 올리거나 글을 붙여넣으면 과목·요일·시간을 정리해 줘요. 확인하고 고친 뒤 저장해요.',
    icon: 'timetable',
  },
  {
    title: '우리 학교 게시판',
    body: '같은 학교 인증 회원만 보는 자유·비밀·정보 게시판. 전체 게시판에서는 다른 학교 사람들과도 이야기해요.',
    icon: 'board',
  },
  {
    title: '시간 맞는 과팅·학팅 매칭',
    body: '다른 과, 다른 학교 사람들과 2:2부터 4:4까지 팀으로 만나요. 열린 모임에 신청하면 인원이 맞는 상대 팀과 이어지고, 매칭이 확정되면 대표가 만든 오픈채팅방에서 만나요.',
    icon: 'meeting',
  },
]

function Icon({ name }) {
  const common = { width: 40, height: 40, viewBox: '0 0 40 40', fill: 'none', stroke: 'currentColor', strokeWidth: 2, strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true }
  if (name === 'timetable') return (
    <svg {...common}>
      <rect x="5" y="7" width="30" height="27" rx="3" />
      <path d="M5 14h30M15 14v20M25 14v20M12 4v6M28 4v6" />
      <rect x="17" y="18" width="6" height="7" fill="currentColor" stroke="none" />
    </svg>
  )
  if (name === 'board') return (
    <svg {...common}>
      <path d="M7 8h26a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2H18l-7 6v-6H7a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2z" />
      <path d="M12 15h16M12 20h10" />
    </svg>
  )
  if (name === 'meeting') return (
    <svg {...common}>
      <circle cx="13" cy="13" r="5" /><circle cx="27" cy="13" r="5" />
      <path d="M4 33c0-5 4-9 9-9s9 4 9 9M18 33c0-5 4-9 9-9s9 4 9 9" />
    </svg>
  )
  return (
    <svg {...common}>
      <rect x="5" y="9" width="30" height="22" rx="3" />
      <path d="M6 11l14 10 14-10" />
    </svg>
  )
}

// 첫 화면 그림: CSS로 만든 시간표 (요일 5칸 × 시간 6줄, 몇 칸은 수업, 겹치는 빈 시간 강조)
const LESSONS = [
  { day: 0, from: 0, len: 2, tone: 0.9 }, { day: 1, from: 1, len: 2, tone: 0.55 }, { day: 2, from: 0, len: 1, tone: 0.7 },
  { day: 3, from: 2, len: 2, tone: 0.9 }, { day: 4, from: 0, len: 2, tone: 0.55 }, { day: 0, from: 4, len: 1, tone: 0.7 },
  { day: 2, from: 3, len: 2, tone: 0.55 }, { day: 4, from: 4, len: 2, tone: 0.9 },
]

function TimetableArt() {
  const days = ['월', '화', '수', '목', '금']
  return (
    <div aria-hidden="true" style={{ width: '100%', maxWidth: '360px', margin: '0 auto', background: 'rgba(255,255,255,0.06)', border: '1px solid rgba(255,255,255,0.12)', padding: '14px', borderRadius: '12px' }}>
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(5, 1fr)', gap: '6px', marginBottom: '8px' }}>
        {days.map(d => <span key={d} style={{ fontSize: '11px', color: 'rgba(255,255,255,0.5)', textAlign: 'center' }}>{d}</span>)}
      </div>
      <div style={{ position: 'relative', display: 'grid', gridTemplateColumns: 'repeat(5, 1fr)', gridTemplateRows: 'repeat(6, 28px)', gap: '6px' }}>
        {Array.from({ length: 30 }).map((_, i) => (
          <span key={i} style={{ background: 'rgba(255,255,255,0.04)', borderRadius: '4px' }} />
        ))}
        {LESSONS.map((l, i) => (
          <span key={`l${i}`} style={{ gridColumn: l.day + 1, gridRow: `${l.from + 1} / span ${l.len}`, background: `rgba(255,255,255,${l.tone})`, borderRadius: '4px' }} />
        ))}
        {/* 모두 비는 시간 (예: 4교시) */}
        <span style={{ gridColumn: '1 / span 5', gridRow: 6, border: '2px dashed #f5c542', borderRadius: '6px', display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: '11px', fontWeight: 700, color: '#f5c542' }}>
          다 같이 비는 시간
        </span>
      </div>
    </div>
  )
}

export default function Landing() {
  return (
    <div style={{ paddingTop: 'calc(var(--nav-top-h) + env(safe-area-inset-top))' }}>
      {/* ── 첫 화면 ── */}
      <section style={{ background: '#0a0a0a', color: '#fff', padding: '56px 20px 72px' }}>
        <div className="container landing-hero" style={{ padding: 0 }}>
          <div>
            <p style={{ fontSize: '11px', fontWeight: 700, letterSpacing: '4px', color: 'rgba(255,255,255,0.45)', marginBottom: '20px' }}>UNIV3 · 대학생 커뮤니티</p>
            <h1 style={{ fontSize: 'clamp(32px, 8vw, 64px)', fontWeight: 800, lineHeight: 1.12, letterSpacing: '-1.5px', marginBottom: '20px' }}>
              시간표 한 장으로<br /><span style={{ color: 'rgba(255,255,255,0.55)' }}>시작하는 학교 생활</span>
            </h1>
            <p style={{ fontSize: '16px', color: 'rgba(255,255,255,0.65)', lineHeight: 1.8, marginBottom: '32px', maxWidth: '440px' }}>
              캡처 한 장으로 시간표는 간편하게, 시간이 맞는 사람들과 미팅은 자연스럽게.
            </p>
            <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', marginBottom: '40px' }}>
              <Link to="/register" className="btn btn-white" style={{ padding: '16px 32px', fontSize: '14px' }}>가입하기</Link>
            </div>
          </div>
          <TimetableArt />
        </div>
      </section>

      {/* ── 기능 3개 ── */}
      <section style={{ padding: '72px 20px', background: '#fff' }}>
        <div className="container" style={{ padding: 0 }}>
          <p className="section-label">What you can do</p>
          <h2 className="section-title" style={{ marginBottom: '32px' }}>UNIV3에서 할 수 있는 것</h2>
          <div className="landing-features">
            {FEATURES.map((f, i) => (
              <div key={f.title} style={{ background: i === 1 ? '#0a0a0a' : '#f5f5f5', color: i === 1 ? '#fff' : '#0a0a0a', padding: '28px 24px' }}>
                <Icon name={f.icon} />
                <h3 style={{ fontSize: '18px', fontWeight: 800, letterSpacing: '-0.3px', margin: '16px 0 10px' }}>{f.title}</h3>
                <p style={{ fontSize: '14px', lineHeight: 1.75, color: i === 1 ? 'rgba(255,255,255,0.7)' : '#5a5a5a' }}>{f.body}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      <div className="divider" />

      {/* ── 학교 메일 인증 안내 ── */}
      <section style={{ padding: '72px 20px', background: '#fff' }}>
        <div className="container landing-school" style={{ padding: 0 }}>
          <div style={{ color: '#0a0a0a' }}><Icon name="mail" /></div>
          <div>
            <p className="section-label">School Email</p>
            <h2 className="section-title" style={{ marginBottom: '16px' }}>학교 메일로 가입해요</h2>
            <p style={{ fontSize: '15px', color: '#5a5a5a', lineHeight: 1.8, marginBottom: '16px' }}>
              학교 메일(예: <code style={{ background: '#f5f5f5', padding: '1px 6px' }}>학번@학교메일.ac.kr</code>)로 받은 인증 코드를 넣으면 가입과 함께 우리 학교 회원이 돼요.
            </p>
            <ul style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.9, paddingLeft: '18px' }}>
              <li>등록된 학교 메일로만 가입할 수 있어요. 우리 학교가 없으면 가입 화면에서 추가를 요청해 주세요</li>
              <li>가입하면 바로 시간표·우리 학교 게시판·전체 게시판을 쓸 수 있어요</li>
              <li>가입은 만 14세 이상(가입할 때 본인 확인 체크), 과팅·학팅은 참여할 때 생년월일로 만 19세 이상인지 확인해요</li>
              <li>매칭이 확정되면 대표가 만든 오픈채팅방에서 만나요</li>
            </ul>
          </div>
        </div>
      </section>

      {/* ── 맨 아래 가입 ── */}
      <section style={{ background: '#0a0a0a', color: '#fff', padding: '80px 20px', textAlign: 'center' }}>
        <p style={{ fontSize: '11px', fontWeight: 700, letterSpacing: '4px', color: 'rgba(255,255,255,0.4)', marginBottom: '20px' }}>JOIN UNIV3</p>
        <h2 style={{ fontSize: 'clamp(28px, 6vw, 48px)', fontWeight: 800, letterSpacing: '-1px', lineHeight: 1.2, marginBottom: '32px' }}>지금 시작해 보세요</h2>
        <Link to="/register" className="btn btn-white" style={{ padding: '18px 44px', fontSize: '14px' }}>가입하기</Link>
      </section>

      <footer style={{ padding: '28px 20px', background: '#0a0a0a', borderTop: '1px solid #1a1a1a', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' }}>
        <span style={{ fontSize: '14px', fontWeight: 800, letterSpacing: '4px', color: 'rgba(255,255,255,0.3)' }}>UNIV3</span>
        <span style={{ display: 'flex', gap: '16px', fontSize: '12px' }}>
          <Link to="/terms" style={{ color: 'rgba(255,255,255,0.55)' }}>이용약관</Link>
          <Link to="/privacy" style={{ color: 'rgba(255,255,255,0.55)' }}>개인정보처리방침</Link>
        </span>
        <span style={{ fontSize: '12px', color: 'rgba(255,255,255,0.25)' }}>© 2026 UNIV3</span>
      </footer>
    </div>
  )
}
