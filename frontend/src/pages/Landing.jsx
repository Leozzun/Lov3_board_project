import { Link } from 'react-router-dom'

/**
 * UNIV3 시작 페이지 (비로그인으로 / 에 들어왔을 때)
 * - LOV3 시작 페이지(태그 lov3-final-before-univ3)의 구성(어두운 첫 화면 → 소개 → CTA → 푸터)을 따름
 * - 외부 이미지 없음: 시간표 그림은 CSS, 아이콘은 직접 그린 SVG
 * - 모바일 먼저 (넓은 화면에서 2~3열)
 * - 2026-12-16 B안: 회색 바탕 위 검은 유리 첫 화면·기능 카드(가운데만 검정)·안내 카드, 그림은 흑백 (노란 점선 → 흰 점선)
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
        {days.map(d => <span key={d} style={{ fontSize: 'var(--fs-12)', color: 'rgba(255,255,255,0.5)', textAlign: 'center' }}>{d}</span>)}
      </div>
      <div style={{ position: 'relative', display: 'grid', gridTemplateColumns: 'repeat(5, 1fr)', gridTemplateRows: 'repeat(6, 28px)', gap: '6px' }}>
        {Array.from({ length: 30 }).map((_, i) => (
          <span key={i} style={{ background: 'rgba(255,255,255,0.04)', borderRadius: '4px' }} />
        ))}
        {LESSONS.map((l, i) => (
          <span key={`l${i}`} style={{ gridColumn: l.day + 1, gridRow: `${l.from + 1} / span ${l.len}`, background: `rgba(255,255,255,${l.tone})`, borderRadius: '4px' }} />
        ))}
        {/* 모두 비는 시간 (예: 4교시) */}
        <span style={{ gridColumn: '1 / span 5', gridRow: 6, border: '2px dashed var(--c-white)', borderRadius: '6px', display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: 'var(--fs-12)', fontWeight: 700, color: 'var(--c-white)' }}>
          다 같이 비는 시간
        </span>
      </div>
    </div>
  )
}

export default function Landing() {
  return (
    <div className="landing" style={{ paddingTop: 'calc(var(--nav-top-h) + env(safe-area-inset-top))' }}>
      {/* ── 첫 화면 ── */}
      <section className="ui-card-dark landing-block" style={{ padding: '48px 20px 56px' }}>
        <div className="container landing-hero" style={{ padding: 0 }}>
          <div>
            <p style={{ fontSize: 'var(--fs-12)', fontWeight: 700, letterSpacing: '3px', color: 'rgba(255,255,255,0.6)', marginBottom: '20px' }}>UNIV3 · 대학생 커뮤니티</p>
            <h1 style={{ fontSize: 'clamp(32px, 8vw, 56px)', fontWeight: 'var(--fw-title)', lineHeight: 1.12, letterSpacing: '-1.5px', marginBottom: '20px' }}>
              시간표 한 장으로<br /><span style={{ color: 'rgba(255,255,255,0.55)' }}>시작하는 학교 생활</span>
            </h1>
            <p style={{ fontSize: 'var(--fs-16)', color: 'rgba(255,255,255,0.75)', lineHeight: 1.8, marginBottom: '32px', maxWidth: '440px' }}>
              캡처 한 장으로 시간표는 간편하게, 시간이 맞는 사람들과 미팅은 자연스럽게.
            </p>
            <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', marginBottom: '40px' }}>
              <Link to="/register" className="ui-btn lg" style={{ background: 'var(--c-white)', color: 'var(--c-text)', padding: '0 28px' }}>가입하기</Link>
            </div>
          </div>
          <TimetableArt />
        </div>
      </section>

      {/* ── 기능 3개 ── */}
      <section className="landing-plain">
        <div className="container" style={{ padding: 0 }}>
          <p className="section-label">할 수 있는 것</p>
          <h2 className="section-title" style={{ marginBottom: '32px' }}>UNIV3에서 할 수 있는 것</h2>
          <div className="landing-features">
            {FEATURES.map((f, i) => (
              <div key={f.title} className={i === 1 ? 'ui-card-dark' : 'ui-card'} style={{ padding: '24px 22px' }}>
                <Icon name={f.icon} />
                <h3 style={{ fontSize: 'var(--fs-18)', fontWeight: 'var(--fw-title)', letterSpacing: '-0.3px', margin: '16px 0 10px' }}>{f.title}</h3>
                <p style={{ fontSize: 'var(--fs-14)', lineHeight: 1.75, color: i === 1 ? 'rgba(255,255,255,0.75)' : 'var(--c-sub2)' }}>{f.body}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── 학교 메일 인증 안내 ── */}
      <section className="landing-plain">
        <div className="container landing-school ui-card" style={{ padding: '28px 22px' }}>
          <div style={{ color: 'var(--c-text)' }}><Icon name="mail" /></div>
          <div>
            <p className="section-label">학교 메일</p>
            <h2 className="section-title" style={{ marginBottom: '16px' }}>학교 메일로 가입해요</h2>
            <p style={{ fontSize: 'var(--fs-15)', color: 'var(--c-sub2)', lineHeight: 1.8, marginBottom: '16px' }}>
              학교 메일(예: <code style={{ background: 'var(--c-shade)', padding: '1px 6px', borderRadius: '6px' }}>학번@학교메일.ac.kr</code>)로 받은 인증 코드를 넣으면 가입과 함께 우리 학교 회원이 돼요.
            </p>
            <ul style={{ fontSize: 'var(--fs-14)', color: 'var(--c-sub2)', lineHeight: 1.9, paddingLeft: '18px' }}>
              <li>등록된 학교 메일로만 가입할 수 있어요. 우리 학교가 없으면 가입 화면에서 추가를 요청해 주세요</li>
              <li>가입하면 바로 시간표·우리 학교 게시판·전체 게시판을 쓸 수 있어요</li>
              <li>가입은 만 14세 이상(가입할 때 본인 확인 체크), 과팅·학팅은 참여할 때 생년월일로 만 19세 이상인지 확인해요</li>
              <li>매칭이 확정되면 대표가 만든 오픈채팅방에서 만나요</li>
            </ul>
          </div>
        </div>
      </section>

      {/* ── 맨 아래 가입 ── */}
      <section className="ui-card-dark landing-block" style={{ padding: '56px 20px', textAlign: 'center' }}>
        <p style={{ fontSize: 'var(--fs-12)', fontWeight: 700, letterSpacing: '3px', color: 'rgba(255,255,255,0.6)', marginBottom: '16px' }}>UNIV3</p>
        <h2 style={{ fontSize: 'clamp(28px, 6vw, 44px)', fontWeight: 'var(--fw-title)', letterSpacing: '-1px', lineHeight: 1.2, marginBottom: '32px' }}>지금 시작해 보세요</h2>
        <Link to="/register" className="ui-btn lg" style={{ background: 'var(--c-white)', color: 'var(--c-text)', padding: '0 40px' }}>가입하기</Link>
      </section>

      <footer style={{ padding: '24px 20px 32px', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' }}>
        <span style={{ fontSize: 'var(--fs-14)', fontWeight: 'var(--fw-title)', letterSpacing: '3px', color: 'var(--c-sub2)' }}>UNIV3</span>
        <span style={{ display: 'flex', gap: '16px', fontSize: '12px' }}>
          <Link to="/terms" style={{ color: 'var(--c-sub1)', fontWeight: 'var(--fw-strong)' }}>이용약관</Link>
          <Link to="/privacy" style={{ color: 'var(--c-sub1)', fontWeight: 'var(--fw-strong)' }}>개인정보처리방침</Link>
        </span>
        <span className="ui-meta" style={{ fontSize: 'var(--fs-12)' }}>© 2026 UNIV3</span>
      </footer>
    </div>
  )
}
