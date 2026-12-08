import { useEffect, useState } from 'react'
import { useParams, useNavigate, Link } from 'react-router-dom'
import { getBoard, updateBoard, deleteBoard } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import ProfileModal from '../components/profile/ProfileModal'

export default function BoardDetail() {
  const { boardId } = useParams()
  const [board, setBoard] = useState(null)
  const [loading, setLoading] = useState(true)
  const [showEditModal, setShowEditModal] = useState(false)
  const [showProfileModal, setShowProfileModal] = useState(false)
  const [toast, setToast] = useState('')
  const { member, isAdmin } = useAuth()
  const navigate = useNavigate()

  const fetchBoard = () =>
    getBoard(boardId)
      .then(r => setBoard(r.data))
      .catch(() => navigate('/boards'))
      .finally(() => setLoading(false))

  useEffect(() => { fetchBoard() }, [boardId])

  const showToast = (msg) => { setToast(msg); setTimeout(() => setToast(''), 3000) }

  const handleDelete = async () => {
    if (!window.confirm('게시글을 삭제할까요?')) return
    await deleteBoard(boardId)
    showToast('삭제되었습니다')
    setTimeout(() => navigate('/boards'), 1200)
  }

  const isOwner = member && board && member.memberNo === board.member?.memberNo
  const canDelete = isOwner || isAdmin
  const author = board?.member

  if (loading) return <div className="page loading">불러오는 중</div>
  if (!board) return null

  return (
    <div className="page" style={{ background: '#fff' }}>

      <div className="container" style={{ maxWidth: '800px', padding: '64px 40px' }}>
        {/* Breadcrumb */}
        <div style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '12px', color: '#a0a0a0', marginBottom: '48px' }}>
          <Link to="/boards" style={{ color: '#a0a0a0' }}>게시판</Link>
          <span>/</span>
          <span style={{ color: '#0a0a0a' }}>상세</span>
        </div>

        {/* 제목 */}
        <h1 style={{ fontSize: 'clamp(26px, 4vw, 44px)', fontWeight: '800', letterSpacing: '-1px', lineHeight: 1.1, marginBottom: '36px' }}>
          {board.title}
        </h1>

        {/* 메타 */}
        <div style={{ display: 'flex', gap: '32px', flexWrap: 'wrap', paddingBottom: '36px', borderBottom: '1px solid #e8e8e8', marginBottom: '52px' }}>
          {/* 작성자 — 클릭 시 프로필 모달 */}
          <div
            onClick={() => setShowProfileModal(true)}
            style={{ cursor: 'pointer' }}
          >
            <p style={{ fontSize: '10px', fontWeight: '700', letterSpacing: '2px', textTransform: 'uppercase', color: '#c0c0c0', marginBottom: '6px' }}>작성자</p>
            <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
              {author?.profileImg ? (
                <img src={author.profileImg} alt="" style={{ width: '28px', height: '28px', borderRadius: '50%', objectFit: 'cover', border: '1px solid #e8e8e8' }} />
              ) : (
                <div style={{ width: '28px', height: '28px', borderRadius: '50%', background: '#0a0a0a', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                  <span style={{ fontSize: '11px', color: '#fff', fontWeight: '700' }}>{author?.name?.[0]}</span>
                </div>
              )}
              <p style={{ fontSize: '14px', fontWeight: '600', color: '#0a0a0a', borderBottom: '1px solid #0a0a0a' }}>{author?.name}</p>
            </div>
          </div>

          {[
            { label: '조회', value: `${board.viewCount || 0}회` },
            { label: '작성일', value: board.regDate?.slice(0, 10) },
          ].map(({ label, value }) => (
            <div key={label}>
              <p style={{ fontSize: '10px', fontWeight: '700', letterSpacing: '2px', textTransform: 'uppercase', color: '#c0c0c0', marginBottom: '6px' }}>{label}</p>
              <p style={{ fontSize: '14px', fontWeight: '600', color: '#0a0a0a' }}>{value}</p>
            </div>
          ))}
        </div>

        {/* 본문 */}
        <div style={{ fontSize: '16px', lineHeight: 2, color: '#1a1a1a', marginBottom: '80px', whiteSpace: 'pre-wrap' }}>
          {board.content}
        </div>

        {/* 액션 */}
        <div style={{ display: 'flex', gap: '12px', paddingTop: '40px', borderTop: '1px solid #e8e8e8' }}>
          {isOwner ? (
            <>
              <button onClick={() => setShowEditModal(true)} className="btn btn-dark" style={{ fontSize: '12px' }}>수정</button>
              <button onClick={handleDelete} className="btn btn-outline-dark" style={{ fontSize: '12px', color: '#c8102e', borderColor: '#c8102e' }}>삭제</button>
            </>
          ) : canDelete ? (
            <button onClick={handleDelete} className="btn btn-outline-dark" style={{ fontSize: '12px', color: '#c8102e', borderColor: '#c8102e' }}>삭제 (관리자)</button>
          ) : null}
          <Link to="/boards" className="btn btn-outline-dark" style={{ fontSize: '12px' }}>목록</Link>
        </div>
      </div>

      {/* 작성자 프로필 모달 (비로그인이면 사진·자기소개 없이 로그인 안내) */}
      {showProfileModal && (
        <ProfileModal profile={author} onClose={() => setShowProfileModal(false)} />
      )}

      {/* 게시글 수정 모달 */}
      {showEditModal && (
        <EditModal
          board={board}
          onClose={() => setShowEditModal(false)}
          onSaved={(updated) => { setBoard(updated); setShowEditModal(false); showToast('수정했습니다') }}
        />
      )}

      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}

function EditModal({ board, onClose, onSaved }) {
  const [form, setForm] = useState({ title: board.title, content: board.content })
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  const handleSubmit = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    try {
      const res = await updateBoard(board.boardId, form)
      onSaved(res.data)
    } catch (err) {
      setError(err.response?.data?.message || '수정하지 못했어요.')   // 예: 학교 인증 전 (U2)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal" onClick={e => e.stopPropagation()} style={{ maxWidth: '560px' }}>
        <p style={{ fontSize: '11px', letterSpacing: '2px', color: '#a0a0a0', textTransform: 'uppercase', marginBottom: '16px' }}>Edit Post</p>
        <h2 className="modal-title" style={{ marginBottom: '32px' }}>게시글 수정</h2>
        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '24px' }}>
          <div className="form-group">
            <label>제목</label>
            <input value={form.title} onChange={e => setForm(p => ({ ...p, title: e.target.value }))} required />
          </div>
          <div className="form-group">
            <label>내용</label>
            <textarea value={form.content} onChange={e => setForm(p => ({ ...p, content: e.target.value }))} required style={{ minHeight: '140px' }} />
          </div>
          {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e' }}>{error}</p>}
          <div className="modal-actions">
            <button type="button" onClick={onClose} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>취소</button>
            <button type="submit" disabled={saving} className="btn btn-dark" style={{ fontSize: '12px' }}>
              {saving ? '저장 중...' : '저장'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}
