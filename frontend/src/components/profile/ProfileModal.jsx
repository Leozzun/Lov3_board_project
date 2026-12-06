import ProfileCard from './ProfileCard'

// 프로필 카드를 창으로 띄움. actions: 아래 버튼 자리 (예: 데이트 신청하기)
export default function ProfileModal({ profile, onClose, actions, title }) {
  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal" onClick={e => e.stopPropagation()} role="dialog" aria-modal="true"
        aria-label={title || `${profile?.name} 프로필`} style={{ maxWidth: '420px', maxHeight: '90vh', overflowY: 'auto' }}>
        {title && <p style={{ fontSize: '11px', fontWeight: '700', letterSpacing: '2px', color: '#a0a0a0', marginBottom: '16px' }}>{title}</p>}
        <ProfileCard profile={profile} />
        <div className="modal-actions" style={{ marginTop: '24px' }}>
          <button onClick={onClose} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>닫기</button>
          {actions}
        </div>
      </div>
    </div>
  )
}
