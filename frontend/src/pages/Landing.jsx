import { Link } from 'react-router-dom'

/**
 * UNIV3 시작 페이지 (비로그인으로 / 에 들어왔을 때)
 * 위에서 아래로: 첫 화면(제목·설명·시작 버튼 + 신뢰 포인트 + 시간표 그림) → 이용 방법 4단계 → 기능 3개
 *               → 안전 → 자주 묻는 질문 → 마지막 시작 버튼 → 푸터
 * - 외부 이미지 없음: 시간표 그림은 CSS, 아이콘은 직접 그린 SVG. 사용자 수·후기 같은 숫자는 넣지 않음
 * - 모바일 먼저 (넓은 화면에서 2~4열), 섹션마다 배경 번갈아 (어두움 / 흰색 / 회색)
 */

const TRUST = [
  { icon: 'school', text: '학교 메일 인증한 사람만' },
  { icon: 'eye', text: '시간표 내용은 남에게 안 보여요 (비는 시간만)' },
  { icon: 'lock', text: '연락처는 매칭된 상대에게만' },
]

const STEPS = [
  { title: '학교 메일로 인증', body: '우리 학교 사람만 모여요' },
  { title: '시간표 캡처 올리기', body: '사진이든 복사한 글이든 괜찮아요' },
  { title: '과팅·학팅 참여하기', body: '혼자도, 친구랑 팀으로도' },
  { title: '마감되면 매칭', body: '다 같이 비는 시간까지 추천해 드려요' },
]

const FEATURES = [
  { icon: 'timetable', title: '수강신청 끝나고 시간표 옮겨 적는 거, 제일 귀찮잖아요', body: '포털 시간표를 캡처하거나 복사해서 붙여넣으면 끝. 확인하고 고쳐서 저장해요.' },
  { icon: 'board', title: '우리 학교 얘기는 우리 학교 사람끼리', body: '같은 학교 인증 회원만 보는 게시판. 비밀 게시판은 익명이에요.' },
  { icon: 'meeting', title: '날짜 잡는 데만 일주일 걸리던 과팅', body: '모두의 빈 시간을 맞춰서 만날 시간을 추천해 드려요. 1:1부터 4:4까지.' },
]

const SAFETY = [
  { icon: 'school', title: '학교 메일 인증', body: '학교 메일로 인증한 사람만 우리 학교 게시판과 과팅·학팅에 들어와요.' },
  { icon: 'eye', title: '시간표는 빈 시간만 공유', body: '과목 이름·강의실은 나만 봐요. 매칭에는 비는 시간만 쓰여요.' },
  { icon: 'lock', title: '연락처는 매칭 확정 후에만', body: '매칭이 확정된 상대에게만, 공개 전에 한 번 더 물어보고 보여줘요.' },
  { icon: 'flag', title: '신고·차단', body: '불편한 글과 사람은 신고하고 차단할 수 있어요. 차단하면 같은 과팅에 묶이지 않아요.' },
]

const FAQ = [
  { q: '시간표 사진은 저장되나요?', a: '아니요. 사진은 과목을 읽는 데만 쓰고, 읽고 나면 바로 삭제해요. 서버에 저장하지 않아요.' },
  { q: '졸업생도 가입되나요?', a: '학교 메일이 있으면 가입하고 인증할 수 있어요. 메일 인증으로는 재학 여부까지는 확인하지 않아요.' },
  { q: '몇 살부터 쓸 수 있나요?', a: '가입은 만 14세부터 할 수 있어요. 과팅·학팅은 학교 인증을 한 만 19세 이상만 참여할 수 있어요.' },
  { q: '연락처는 언제 공개되나요?', a: '과팅·학팅 매칭이 확정된 상대에게만, 공개 전에 한 번 더 확인한 뒤 보여줘요. 게시판에는 연락처를 쓸 수 없어요.' },
]

function Icon({ name, size = 28 }) {
  const p = { width: size, height: size, viewBox: '0 0 32 32', fill: 'none', stroke: 'currentColor', strokeWidth: 2, strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true }
  switch (name) {
    case 'school': return <svg {...p}><path d="M3 12l13-6 13 6-13 6z" /><path d="M8 14.5V21c0 2 3.6 4 8 4s8-2 8-4v-6.5M29 12v7" /></svg>
    case 'eye': return <svg {...p}><path d="M2 16s5-9 14-9 14 9 14 9-5 9-14 9S2 16 2 16z" /><circle cx="16" cy="16" r="4" /></svg>
    case 'lock': return <svg {...p}><rect x="6" y="14" width="20" height="14" rx="2" /><path d="M10 14V10a6 6 0 0 1 12 0v4" /></svg>
    case 'flag': return <svg {...p}><path d="M7 29V4M7 5h16l-3 5 3 5H7" /></svg>
    case 'timetable': return <svg {...p}><rect x="4" y="6" width="24" height="22" rx="2" /><path d="M4 12h24M12 12v16M20 12v16M10 3v5M22 3v5" /><rect x="13.5" y="15" width="5" height="5" fill="currentColor" stroke="none" /></svg>
    case 'board': return <svg {...p}><path d="M6 6h20a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H14l-6 5v-5H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z" /><path d="M10 12h12M10 16h8" /></svg>
    case 'meeting': return <svg {...p}><circle cx="11" cy="11" r="4" /><circle cx="21" cy="11" r="4" /><path d="M3 27c0-4 3.6-7 8-7s8 3 8 7M13 27c0-4 3.6-7 8-7s8 3 8 7" /></svg>
    default: return null
  }
}

// 시간표 그림: 요일 5칸 × 6줄, 몇 칸은 수업, 마지막 줄 "다 같이 비는 시간"이 은은하게 깜빡임 (움직임 줄이기면 멈춤, CSS .lp-free)
const LESSONS = [
  { day: 0, from: 0, len: 2, tone: 0.85 }, { day: 1, from: 1, len: 2, tone: 0.5 }, { day: 2, from: 0, len: 1, tone: 0.65 },
  { day: 3, from: 2, len: 2, tone: 0.85 }, { day: 4, from: 0, len: 2, tone: 0.5 }, { day: 0, from: 3, len: 2, tone: 0.65 },
  { day: 2, from: 2, len: 3, tone: 0.5 }, { day: 4, from: 3, len: 2, tone: 0.85 }, { day: 1, from: 4, len: 1, tone: 0.65 },
]

function TimetableArt() {
  return (
    <div className="lp-art" aria-hidden="true">
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(5, 1fr)', gap: '6px', marginBottom: '8px' }}>
        {['월', '화', '수', '목', '금'].map(d => <span key={d} style={{ fontSize: '11px', color: 'rgba(255,255,255,0.55)', textAlign: 'center' }}>{d}</span>)}
      </div>
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(5, 1fr)', gridTemplateRows: 'repeat(6, 24px)', gap: '6px' }}>
        {Array.from({ length: 30 }).map((_, i) => <span key={i} style={{ background: 'rgba(255,255,255,0.05)', borderRadius: '4px' }} />)}
        {LESSONS.map((l, i) => (
          <span key={`l${i}`} style={{ gridColumn: l.day + 1, gridRow: `${l.from + 1} / span ${l.len}`, background: `rgba(255,255,255,${l.tone})`, borderRadius: '4px' }} />
        ))}
        <span className="lp-free" style={{ gridColumn: '1 / span 5', gridRow: 6 }}>다 같이 비는 시간</span>
      </div>
    </div>
  )
}

export default function Landing() {
  return (
    <div className="lp">
      {/* ── 첫 화면 ── */}
      <section className="lp-section lp-dark lp-hero-section">
        <div className="container lp-hero">
          <div>
            <p className="lp-label lp-label-dark">UNIV3 · 대학생 커뮤니티</p>
            <h1 className="lp-h1">시간표 한 장으로<br /><span style={{ color: 'rgba(255,255,255,0.6)' }}>시작하는 학교 생활</span></h1>
            <p className="lp-lead">캡처 한 장으로 시간표는 간편하게, 공강이 겹치는 사람들과 과팅·학팅은 자연스럽게.</p>
            <div style={{ display: 'flex', gap: '16px', alignItems: 'center', flexWrap: 'wrap' }}>
              <Link to="/register" className="btn btn-white lp-cta">지금 시작하기</Link>
              <Link to="/login" style={{ fontSize: '14px', color: 'rgba(255,255,255,0.8)', textDecoration: 'underline', textUnderlineOffset: '4px' }}>이미 계정이 있어요</Link>
            </div>
            <ul className="lp-trust">
              {TRUST.map(t => (
                <li key={t.text}><Icon name={t.icon} size={20} /><span>{t.text}</span></li>
              ))}
            </ul>
          </div>
          <TimetableArt />
        </div>
      </section>

      {/* ── 이용 방법 ── */}
      <section className="lp-section lp-white">
        <div className="container">
          <p className="lp-label">How it works</p>
          <h2 className="lp-h2">이렇게 시작해요</h2>
          <ol className="lp-steps">
            {STEPS.map((s, i) => (
              <li key={s.title}>
                <span className="lp-step-num">{i + 1}</span>
                <h3 className="lp-h3">{s.title}</h3>
                <p className="lp-body">{s.body}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      {/* ── 기능 ── */}
      <section className="lp-section lp-gray">
        <div className="container">
          <p className="lp-label">Features</p>
          <h2 className="lp-h2">이런 게 필요했잖아요</h2>
          <div className="lp-grid-3">
            {FEATURES.map(f => (
              <div key={f.title} className="lp-card">
                <Icon name={f.icon} />
                <h3 className="lp-h3" style={{ marginTop: '16px' }}>{f.title}</h3>
                <p className="lp-body">{f.body}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── 안전 ── */}
      <section className="lp-section lp-white">
        <div className="container">
          <p className="lp-label">Safety</p>
          <h2 className="lp-h2">아무한테나 내 프로필 보이는 건 싫으니까</h2>
          <div className="lp-grid-4">
            {SAFETY.map(s => (
              <div key={s.title} style={{ borderTop: '2px solid #0a0a0a', paddingTop: '16px' }}>
                <Icon name={s.icon} />
                <h3 className="lp-h3" style={{ marginTop: '12px' }}>{s.title}</h3>
                <p className="lp-body">{s.body}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── 자주 묻는 질문 ── */}
      <section className="lp-section lp-gray">
        <div className="container" style={{ maxWidth: '760px' }}>
          <p className="lp-label">FAQ</p>
          <h2 className="lp-h2">자주 묻는 질문</h2>
          <div style={{ borderTop: '2px solid #0a0a0a' }}>
            {FAQ.map(f => (
              <details key={f.q} className="lp-faq">
                <summary>{f.q}</summary>
                <p className="lp-body">{f.a}</p>
              </details>
            ))}
          </div>
        </div>
      </section>

      {/* ── 마지막 시작 버튼 ── */}
      <section className="lp-section lp-dark" style={{ textAlign: 'center' }}>
        <div className="container">
          <h2 className="lp-h2" style={{ color: '#fff' }}>학교 메일만 있으면<br />바로 시작할 수 있어요</h2>
          <p className="lp-lead" style={{ margin: '0 auto 28px' }}>예: 학번@학교메일.ac.kr</p>
          <Link to="/register" className="btn btn-white lp-cta">지금 시작하기</Link>
        </div>
      </section>

      <footer className="lp-footer">
        <span style={{ fontSize: '14px', fontWeight: 800, letterSpacing: '4px', color: 'rgba(255,255,255,0.5)' }}>UNIV3</span>
        <span style={{ display: 'flex', gap: '16px', fontSize: '13px' }}>
          <Link to="/terms" style={{ color: 'rgba(255,255,255,0.75)' }}>이용약관</Link>
          <Link to="/privacy" style={{ color: 'rgba(255,255,255,0.75)' }}>개인정보처리방침</Link>
        </span>
        <span style={{ fontSize: '12px', color: 'rgba(255,255,255,0.5)' }}>© 2026 UNIV3</span>
      </footer>
    </div>
  )
}
