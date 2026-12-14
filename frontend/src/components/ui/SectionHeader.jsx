import { Link } from 'react-router-dom'

// 섹션 머리 (2026-12-15 시안): 왼쪽 18px 굵은 제목, 오른쪽 "더 보기"(14px 굵게). children은 제목 옆 작은 글(예: "최근 7일")
export default function SectionHeader({ id, title, more, children }) {
  return (
    <div className="ui-section-head">
      <h2 id={id}>{title}{children}</h2>
      {more && <Link to={more.to} state={more.state} className="more">{more.label || '더 보기'}</Link>}
    </div>
  )
}
