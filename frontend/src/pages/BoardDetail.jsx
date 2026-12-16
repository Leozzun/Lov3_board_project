import { useEffect, useState } from 'react'
import { useParams, useNavigate, useLocation, Link } from 'react-router-dom'
import { getBoard, updateBoard, deleteBoard, likeBoard, unlikeBoard } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import { boardLabel, writerName, errorMessage, ANONYMOUS_HINT } from '../utils/board'
import ProfileModal from '../components/profile/ProfileModal'
import VerifiedBadge from '../components/profile/VerifiedBadge'
import LikeButton from '../components/board/LikeButton'
import ReportModal from '../components/board/ReportModal'
import CommentSection from '../components/board/CommentSection'
import Icon from '../components/Icon'
import Toast, { useToast } from '../components/ui/Toast'
import { useConfirm } from '../components/ui/ConfirmDialog'

/**
 * 글 상세 (U3-5, 모바일 먼저)
 * - 익명 글은 작성자 정보 없이 "익명" (수정·삭제 버튼은 mine으로)
 * - 공감(내 글은 불가), 신고(내 글 말고), 댓글·답글
 * - 다른 학교 글(403)·없는 글(404)은 안내만
 * - 목록으로 돌아가기: 목록에서 왔으면 보던 탭·종류·쪽 그대로 (Link state.from), 아니면 그 글의 게시판 첫 쪽
 *   위쪽은 "<" 아이콘(넓은 화면만, 모바일은 앱 바 뒤로 가기가 같은 곳으로), 글 아래는 큰 "목록으로" 버튼
 *   앱 바(Navbar)도 같은 곳으로 가도록 글을 불러오면 history state.from에 목록 주소를 넣어 둠
 * - 2026-12-15 B안: 글은 큰 유리 카드, 공감은 알약, 댓글은 작은 카드 목록, 숨김 안내는 왼쪽 빨간 선
 */
export default function BoardDetail() {
  const [confirmEl, confirm] = useConfirm()
  const { boardId } = useParams()
  const [board, setBoard] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [showEditModal, setShowEditModal] = useState(false)
  const [showProfileModal, setShowProfileModal] = useState(false)
  const [reporting, setReporting] = useState(false)
  const [toast, showToast] = useToast()
  const { member, isAdmin } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const from = location.state?.from

  useEffect(() => {
    setLoading(true)
    getBoard(boardId)
      .then(r => { setBoard(r.data); setError('') })
      .catch(err => setError(err.response?.status === 403 ? errorMessage(err, '볼 수 없는 글이에요.') : '없거나 지워진 글이에요.'))
      .finally(() => setLoading(false))
  }, [boardId])


  const boardPath = board ? `/boards?scope=${board.scope}${board.scope === 'SCHOOL' && board.boardType !== 'FREE' ? `&type=${board.boardType}` : ''}` : '/boards'
  const listPath = typeof from === 'string' && from.startsWith('/boards') ? from : boardPath

  // 앱 바 뒤로 가기(Navbar)가 같은 목록으로 가게: 주소로 바로 열어서 state.from이 없으면 그 글의 게시판 주소를 넣어 둠
  useEffect(() => {
    if (board && listPath !== from) navigate(location.pathname + location.search, { replace: true, state: { ...location.state, from: listPath } })
  }, [board, listPath])

  const handleDelete = async () => {
    if (!(await confirm({ title: '게시글을 삭제할까요?', message: '댓글도 함께 삭제돼요.', confirmLabel: '삭제', danger: true }))) return
    try {
      await deleteBoard(boardId)
    } catch (err) {
      showToast(errorMessage(err, '삭제하지 못했어요.'))
      return
    }
    showToast('삭제했어요')
    setTimeout(() => navigate(listPath), 1000)
  }

  if (loading) return <div className="page loading">불러오는 중</div>
  if (error || !board) return (
    <div className="page">
      <div className="container" style={{ padding: '32px 16px', maxWidth: '800px' }}>
        <div className="ui-card" style={{ padding: '24px 20px' }}>
          <p style={{ fontSize: 'var(--fs-16)', fontWeight: 'var(--fw-title)', margin: '0 0 16px' }}>{error}</p>
          <Link to={typeof from === 'string' && from.startsWith('/boards') ? from : '/boards'} className="ui-btn primary">목록으로</Link>
        </div>
      </div>
    </div>
  )

  const author = board.member
  const canComment = isAdmin || member?.schoolVerified === true
  const setLike = ({ liked, likeCount }) => setBoard(b => ({ ...b, liked, likeCount }))

  return (
    <div className="page">
      {confirmEl}
      <div className="container bd-page">
        <article className="ui-card bd-article">
        <nav aria-label="위치" style={{ display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap', marginBottom: '12px' }}>
          <Link to={listPath} className="nav-icon-btn nav-desktop-only" aria-label="목록으로" style={{ marginLeft: '-12px' }}><Icon name="back" /></Link>
          <span className="ui-meta" style={{ fontWeight: 'var(--fw-strong)' }}>{board.scope === 'SCHOOL' && board.schoolName ? `${board.schoolName} · ` : ''}{boardLabel(board.scope, board.boardType)}</span>
        </nav>

        {board.hidden && (
          <p role="status" className="ui-warn" style={{ fontSize: 'var(--fs-14)', fontWeight: 'var(--fw-strong)', margin: '0 0 16px' }}>
            신고로 숨겨진 글이에요 (관리자만 보여요).
          </p>
        )}

        <h1 style={{ fontSize: 'clamp(22px, 5vw, 28px)', fontWeight: 'var(--fw-title)', letterSpacing: '-0.5px', lineHeight: 1.3, margin: '0 0 14px', overflowWrap: 'anywhere' }}>
          {board.title}
        </h1>

        <div className="bd-meta">
          {board.anonymous || !author ? (
            <span style={{ fontWeight: 'var(--fw-strong)', color: 'var(--c-text)' }}>{writerName(board)}{board.mine && ' (나)'}</span>
          ) : (
            <button type="button" onClick={() => setShowProfileModal(true)}
              style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', background: 'none', border: 'none', padding: 0, cursor: 'pointer', fontSize: 'var(--fs-14)', fontWeight: 'var(--fw-strong)', color: 'var(--c-text)', minHeight: '32px' }}>
              {author.profileImg ? (
                <img src={author.profileImg} alt="" style={{ width: '24px', height: '24px', borderRadius: '50%', objectFit: 'cover' }} />
              ) : (
                <span aria-hidden="true" style={{ width: '24px', height: '24px', borderRadius: '50%', background: 'var(--c-avatar)', color: 'var(--c-sub2)', display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}><Icon name="person" size={14} /></span>
              )}
              <span style={{ textDecoration: 'underline', textUnderlineOffset: '3px' }}>{writerName(board)}</span>
              {author.verified && <VerifiedBadge size={14} schoolName={author.schoolName} />}
              {board.scope === 'ALL' && author.schoolName && <span style={{ fontWeight: 500, color: 'var(--c-sub2)' }}>{author.schoolName}</span>}
            </button>
          )}
          <span>{board.regDate?.slice(0, 16).replace('T', ' ')}</span>
          <span>조회 {board.viewCount}</span>
        </div>

        <div style={{ fontSize: 'var(--fs-16)', lineHeight: 1.8, color: 'var(--c-text)', margin: '18px 0 24px', whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>
          {board.content}
        </div>

        <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', alignItems: 'center' }}>
          <LikeButton liked={board.liked} count={board.likeCount} disabled={board.mine}
            onLike={async () => setLike((await likeBoard(board.boardId)).data)}
            onUnlike={async () => setLike((await unlikeBoard(board.boardId)).data)}
            onError={showToast} />
          {!board.mine && <button type="button" className="board-small-btn" onClick={() => setReporting(true)}>신고</button>}
          <span style={{ flex: 1 }} />
          {board.mine && <button type="button" className="board-small-btn" onClick={() => setShowEditModal(true)}>수정</button>}
          {(board.mine || isAdmin) && (
            <button type="button" className="board-small-btn danger" onClick={handleDelete}>삭제{!board.mine && ' (관리자)'}</button>
          )}
        </div>

        </article>

        <Link to={listPath} className="ui-btn soft" style={{ width: '100%' }}>목록으로</Link>

        <CommentSection board={board} canWrite={canComment} showToast={showToast}
          onCount={(n) => setBoard(b => (b.commentCount === n ? b : { ...b, commentCount: n }))} />
      </div>

      {showProfileModal && author && <ProfileModal profile={author} onClose={() => setShowProfileModal(false)} />}

      {reporting && (
        <ReportModal target={{ targetType: 'BOARD', targetId: board.boardId, title: '글' }}
          onClose={() => setReporting(false)}
          onDone={(msg) => { setReporting(false); showToast(msg) }} />
      )}

      {showEditModal && (
        <EditModal
          board={board}
          onClose={() => setShowEditModal(false)}
          onSaved={(updated) => { setBoard(updated); setShowEditModal(false); showToast('수정했어요') }}
        />
      )}

      <Toast message={toast} />
    </div>
  )
}

// 글 수정: 제목·내용·익명 여부 (비밀 게시판은 항상 익명이라 체크 없음). 이전 학교 게시판 글은 서버가 막고 안내
function EditModal({ board, onClose, onSaved }) {
  const secret = board.boardType === 'SECRET'
  const [form, setForm] = useState({ title: board.title, content: board.content, anonymous: board.anonymous })
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  const handleSubmit = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    try {
      const res = await updateBoard(board.boardId, secret ? { title: form.title, content: form.content } : form)
      onSaved(res.data)
    } catch (err) {
      setError(errorMessage(err, '수정하지 못했어요.'))
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal" role="dialog" aria-modal="true" aria-labelledby="edit-title" onClick={e => e.stopPropagation()} style={{ maxWidth: '560px' }}>
        <h2 id="edit-title" className="modal-title" style={{ marginBottom: '24px' }}>게시글 수정</h2>
        <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <div className="form-group">
            <label htmlFor="edit-board-title">제목</label>
            <input id="edit-board-title" value={form.title} maxLength={100} onChange={e => setForm(p => ({ ...p, title: e.target.value }))} required />
          </div>
          <div className="form-group">
            <label htmlFor="edit-board-content">내용</label>
            <textarea id="edit-board-content" value={form.content} maxLength={2000} onChange={e => setForm(p => ({ ...p, content: e.target.value }))} required style={{ minHeight: '160px' }} />
          </div>
          {!secret && (
            <>
              <label className="board-check">
                <input type="checkbox" checked={form.anonymous} aria-describedby="edit-board-anon-hint" onChange={e => setForm(p => ({ ...p, anonymous: e.target.checked }))} />
                익명으로 쓰기
              </label>
              <p id="edit-board-anon-hint" className="ui-meta" style={{ marginTop: '-4px' }}>{ANONYMOUS_HINT}</p>
            </>
          )}
          {error && <p role="alert" className="ui-error">{error}</p>}
          <div className="modal-actions">
            <button type="button" onClick={onClose} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>취소</button>
            <button type="submit" disabled={saving} className="btn btn-dark" style={{ fontSize: '12px' }}>{saving ? '저장 중...' : '저장'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}
