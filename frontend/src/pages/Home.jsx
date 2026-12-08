import { Link } from 'react-router-dom'
import { useAuth } from '../contexts/AuthContext'

// U1 임시 홈: UNIV3 소개 한 줄 + 게시판 바로가기 + 준비 중 안내. 진짜 홈(오늘 시간표·과팅 현황·인기글)은 U6
export default function Home() {
  const { member, isAdmin } = useAuth()

  return (
    <div className="page">
      {/* 학교 인증 전 안내 띠 (U2) */}
      {member && !isAdmin && member.schoolVerified === false && (
        <div role="status" style={{ background: '#f5c542', padding: '14px 20px' }}>
          <div className="container" style={{ padding: 0, maxWidth: '720px', display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '12px', flexWrap: 'wrap' }}>
            <p style={{ fontSize: '14px', fontWeight: 600, color: '#0a0a0a' }}>학교 메일로 인증하면 글쓰기·우리 학교 게시판·과팅이 열려요.</p>
            <Link to="/mypage" className="btn btn-dark" style={{ fontSize: '12px', padding: '8px 16px' }}>학교 인증하기</Link>
          </div>
        </div>
      )}
      <div className="container" style={{ padding: '72px 20px', maxWidth: '720px' }}>
        <p style={{ fontSize: '12px', fontWeight: 700, letterSpacing: '4px', color: '#a0a0a0', marginBottom: '16px' }}>UNIV3</p>
        <h1 style={{ fontSize: 'clamp(28px, 6vw, 44px)', fontWeight: 800, letterSpacing: '-1px', lineHeight: 1.25, marginBottom: '20px' }}>
          우리 학교 사람들과 시간표·게시판을 쓰고,<br />빈 시간이 맞는 사람들과 과팅·학팅을 해요.
        </h1>

        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '40px' }}>
          <Link to="/boards" className="btn btn-dark" style={{ fontSize: '13px' }}>게시판 바로가기</Link>
          {!member && <Link to="/register" className="btn btn-outline-dark" style={{ fontSize: '13px' }}>회원가입</Link>}
        </div>

        <div style={{ borderTop: '2px solid #0a0a0a', paddingTop: '20px' }}>
          <p style={{ fontSize: '14px', fontWeight: 700, marginBottom: '8px' }}>준비 중</p>
          <ul style={{ fontSize: '14px', color: '#5a5a5a', lineHeight: 1.9, paddingLeft: '18px' }}>
            <li>시간표·학점 계산기 — 직접 입력, 글 붙여넣기, 시간표 사진으로</li>
            <li>과팅·학팅 — 학교 인증 후 참여, 빈 시간으로 만남 시간 추천</li>
          </ul>
        </div>
      </div>
    </div>
  )
}
