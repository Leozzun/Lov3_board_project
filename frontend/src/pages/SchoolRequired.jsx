import { Link } from 'react-router-dom'
import { useAuth } from '../contexts/AuthContext'
import SchoolVerificationForm from '../components/school/SchoolVerificationForm'
import WithdrawForm from '../components/WithdrawForm'

/**
 * 학교 인증 전 계정 전용 화면 (2026-12-09: 학교 메일로만 가입)
 * - 학교 메일로만 가입하기 전에 만든 계정(관리자 제외)은 로그인하면 이 화면만 보임 (App.jsx의 SchoolGate)
 * - 서버도 학교 인증·내 정보·온보딩 필수 단계·탈퇴 외에는 403
 * - 인증이 끝나면 SchoolVerificationForm이 로그인 정보(schoolVerified)를 바꿔서 원래 화면으로 돌아감
 * - 학교 메일이 없는 사람도 개인정보를 지울 수 있게 아래에 작게 "탈퇴하기"(비밀번호 확인)
 */
export default function SchoolRequired() {
  const { member, logout } = useAuth()

  return (
    <div style={{ minHeight: '100vh' }}>
      <header className="ui-bar" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', padding: 'calc(8px + env(safe-area-inset-top)) 16px 8px', minHeight: '56px', borderBottom: '1px solid var(--c-line)' }}>
        <span className="nav-logo">UNIV3</span>
        <button type="button" onClick={logout} className="ui-btn soft sm">로그아웃</button>
      </header>
      <main className="container" style={{ maxWidth: '480px', padding: '20px 16px 64px' }}>
        <div className="ui-card auth-card" style={{ maxWidth: 'none' }}>
        <p className="ui-meta" style={{ fontSize: 'var(--fs-12)', fontWeight: 'var(--fw-strong)', marginBottom: '8px' }}>학교 메일 인증</p>
        <h1 style={{ fontSize: 'var(--fs-22)', fontWeight: 'var(--fw-title)', letterSpacing: '-0.4px', lineHeight: 1.3, marginBottom: '12px' }}>
          학교 메일로 인증해 주세요
        </h1>
        <p style={{ fontSize: 'var(--fs-15)', color: 'var(--c-sub1)', lineHeight: 1.7, marginBottom: '20px' }}>
          UNIV3는 학교 메일로 인증한 대학생만 쓸 수 있게 바뀌었어요.
          {member?.name ? ` ${member.name}님의 ` : ' 이 '}계정은 학교 인증을 마치면 시간표·게시판·과팅을 그대로 쓸 수 있어요.
        </p>
        <SchoolVerificationForm />
        </div>
        <p className="ui-meta" style={{ lineHeight: 1.7, margin: '20px 4px 0' }}>
          <Link to="/terms" style={{ textDecoration: 'underline' }}>이용약관</Link> · <Link to="/privacy" style={{ textDecoration: 'underline' }}>개인정보처리방침</Link>
        </p>
        <div className="ui-card mp-card" style={{ marginTop: '14px' }}>
          <p className="ui-meta" style={{ lineHeight: 1.7, margin: '0 0 4px' }}>학교 메일이 없어서 계속 쓸 수 없다면 탈퇴해서 개인정보를 지울 수 있어요.</p>
          <WithdrawForm label="탈퇴하기" />
        </div>
      </main>
    </div>
  )
}
