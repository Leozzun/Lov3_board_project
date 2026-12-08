import { Link } from 'react-router-dom'

// 아직 만들지 않은 탭 (U1 임시). 시간표는 U4, 과팅·학팅은 U5
export default function ComingSoon({ title, description }) {
  return (
    <div className="page">
      <div className="container" style={{ padding: '80px 20px', maxWidth: '640px' }}>
        <p style={{ fontSize: '11px', fontWeight: 700, letterSpacing: '3px', color: '#a0a0a0', marginBottom: '12px' }}>준비 중</p>
        <h1 style={{ fontSize: 'clamp(28px, 5vw, 40px)', fontWeight: 800, letterSpacing: '-1px', marginBottom: '16px' }}>{title}</h1>
        <p style={{ fontSize: '15px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '32px' }}>{description}</p>
        <Link to="/boards" className="btn btn-dark" style={{ fontSize: '13px' }}>게시판 보러 가기</Link>
      </div>
    </div>
  )
}
