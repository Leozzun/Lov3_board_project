import { useEffect, useState } from 'react'
import { getComments, addComment, deleteComment, likeComment, unlikeComment } from '../../api/axios'
import { useAuth } from '../../contexts/AuthContext'
import { writerName, shortDate, errorMessage, ANONYMOUS_HINT } from '../../utils/board'
import LikeButton from './LikeButton'
import ReportModal from './ReportModal'
import VerifiedBadge from '../profile/VerifiedBadge'
import { useConfirm } from '../ui/ConfirmDialog'

/**
 * 댓글·답글 (U3-2): 답글은 1단계(답글에 답하면 같은 댓글 아래로), 수정 없음·삭제만
 * - 익명이면 "익명1·익명2"(같은 글 안에서 고정), 글쓴이가 익명으로 달면 "글쓴이"
 * - 지운·숨긴 댓글은 답글이 남아 있을 때만 "삭제된 댓글이에요" 자리
 * - 비밀 게시판은 항상 익명 (체크 없이 고정)
 * - 신고로 숨긴 댓글은 관리자에게만 "신고로 숨김" 표시와 함께 옴 (답글·공감·신고 버튼 없음)
 * - 2026-12-15 B안: 댓글(+답글)마다 작은 유리 카드, "글쓴이"는 검정 배지, 숨김 표시는 검정 배지
 * canWrite: 학교 인증(관리자 예외). 학교 게시판 권한은 서버가 다시 확인하고 안내 문구를 돌려줌
 */
export default function CommentSection({ board, canWrite, showToast, onCount }) {
  const [confirmEl, confirm] = useConfirm()
  const { isAdmin } = useAuth()
  const [comments, setComments] = useState([])
  const [loading, setLoading] = useState(true)
  const [replyTo, setReplyTo] = useState(null)       // 답글을 달 최상위 댓글 번호
  const [reporting, setReporting] = useState(null)   // 신고 창 대상 댓글
  const secret = board.boardType === 'SECRET'

  const load = () =>
    getComments(board.boardId)
      .then(r => {
        setComments(r.data)
        onCount?.(countOf(r.data))
      })
      .catch(() => {})
      .finally(() => setLoading(false))

  useEffect(() => { load() }, [board.boardId])

  const submit = async (data) => {
    await addComment(board.boardId, data)
    setReplyTo(null)
    await load()
  }

  const remove = async (comment) => {
    if (!(await confirm({ title: '댓글을 지울까요?', confirmLabel: '삭제', danger: true }))) return
    try {
      await deleteComment(board.boardId, comment.commentId)
      await load()
      showToast('댓글을 지웠어요')
    } catch (err) {
      showToast(errorMessage(err, '지우지 못했어요.'))
    }
  }

  // 공감은 서버 결과로 그 댓글만 바꿈
  const setLike = (commentId, { liked, likeCount }) => setComments(list => list.map(c => {
    const update = (x) => (x.commentId === commentId ? { ...x, liked, likeCount } : x)
    return { ...update(c), replies: c.replies.map(update) }
  }))

  const item = (c, topId) => (
    <CommentItem key={c.commentId} comment={c} isAdmin={isAdmin} canWrite={canWrite}
      onReply={() => setReplyTo(replyTo === topId ? null : topId)}
      onDelete={() => remove(c)}
      onReport={() => setReporting(c)}
      onLike={async () => setLike(c.commentId, (await likeComment(board.boardId, c.commentId)).data)}
      onUnlike={async () => setLike(c.commentId, (await unlikeComment(board.boardId, c.commentId)).data)}
      onError={showToast} />
  )

  const total = countOf(comments)

  return (
    <section aria-labelledby="comments-title" style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
      {confirmEl}
      <h2 id="comments-title" style={{ fontSize: 'var(--fs-18)', fontWeight: 'var(--fw-title)', margin: '0 4px' }}>댓글 {total}</h2>

      {canWrite && <CommentForm secret={secret} onSubmit={submit} placeholder="댓글을 남겨 주세요" />}

      {loading ? (
        <div className="loading">불러오는 중</div>
      ) : comments.length === 0 ? (
        <p className="ui-meta" style={{ padding: '8px 4px', margin: 0 }}>첫 댓글을 남겨 보세요.</p>
      ) : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'flex', flexDirection: 'column', gap: '10px' }}>
          {comments.map(c => (
            <li key={c.commentId} className="ui-card sm" style={{ padding: '0 16px' }}>
              {item(c, c.commentId)}
              {(c.replies.length > 0 || replyTo === c.commentId) && (
                <ul style={{ listStyle: 'none', margin: '0 0 12px', padding: '0 0 0 14px', borderLeft: '2px solid rgba(0,0,0,0.08)' }}>
                  {c.replies.map(r => <li key={r.commentId}>{item(r, c.commentId)}</li>)}
                  {replyTo === c.commentId && (
                    <li style={{ paddingTop: '8px' }}>
                      <CommentForm secret={secret} parentId={c.commentId} onSubmit={submit} onCancel={() => setReplyTo(null)} placeholder="답글을 남겨 주세요" autoFocus />
                    </li>
                  )}
                </ul>
              )}
            </li>
          ))}
        </ul>
      )}

      {reporting && (
        <ReportModal target={{ targetType: 'COMMENT', targetId: reporting.commentId, title: '댓글' }}
          onClose={() => setReporting(null)}
          onDone={(msg) => { setReporting(null); showToast(msg) }} />
      )}
    </section>
  )
}

// 댓글 수: 보이는 댓글만 (자리만 남은 댓글·관리자에게만 오는 숨긴 댓글은 빼서 서버 commentCount와 같게)
function countOf(list) {
  return list.reduce((n, c) => n + (c.deleted || c.hidden ? 0 : 1) + c.replies.filter(r => !r.hidden).length, 0)
}

function CommentItem({ comment: c, isAdmin, canWrite, onReply, onDelete, onReport, onLike, onUnlike, onError }) {
  if (c.deleted) {
    return <p className="ui-meta" style={{ padding: '14px 0', margin: 0 }}>삭제된 댓글이에요.</p>
  }
  const isWriter = c.anonymous && c.writerLabel === '글쓴이'
  return (
    <div style={{ padding: '14px 0' }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: '6px', marginBottom: '6px', flexWrap: 'wrap' }}>
        <span className={isWriter ? 'ui-badge' : undefined} style={isWriter ? { background: 'var(--c-text)', color: 'var(--c-white)' } : { fontSize: 'var(--fs-14)', fontWeight: 'var(--fw-strong)' }}>
          {writerName(c)}
          {!c.anonymous && c.member?.verified && <VerifiedBadge size={13} schoolName={c.member.schoolName} />}
        </span>
        {c.mine && <span className="ui-meta" style={{ fontSize: 'var(--fs-12)' }}>(나)</span>}
        {c.hidden && <span className="board-hidden">신고로 숨김 (관리자만 보여요)</span>}
        <span className="ui-meta" style={{ fontSize: 'var(--fs-12)' }}>{shortDate(c.regDate)}</span>
      </div>
      <p style={{ fontSize: 'var(--fs-15)', lineHeight: 1.7, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere', margin: '0 0 10px' }}>{c.content}</p>
      <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
        {canWrite && !c.hidden && <button type="button" className="board-small-btn" onClick={onReply}>답글</button>}
        {!c.hidden && <LikeButton liked={c.liked} count={c.likeCount} disabled={c.mine} onLike={onLike} onUnlike={onUnlike} onError={onError} />}
        {!c.mine && !c.hidden && <button type="button" className="board-small-btn" onClick={onReport}>신고</button>}
        {(c.mine || isAdmin) && <button type="button" className="board-small-btn danger" onClick={onDelete}>삭제{!c.mine && ' (관리자)'}</button>}
      </div>
    </div>
  )
}

function CommentForm({ secret, parentId, onSubmit, onCancel, placeholder, autoFocus }) {
  const [content, setContent] = useState('')
  const [anonymous, setAnonymous] = useState(false)
  const hintId = `comment-anon-hint-${parentId ?? 'new'}`
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!content.trim()) return
    setSaving(true)
    setError('')
    try {
      await onSubmit({ content, anonymous: secret || anonymous, parentCommentId: parentId ?? null })
      setContent('')
    } catch (err) {
      setError(errorMessage(err, '등록하지 못했어요.'))     // 예: 연락처가 들어간 댓글, 다른 학교 게시판
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} className={parentId ? undefined : 'ui-card sm'} style={parentId ? { paddingBottom: '4px' } : { padding: '12px' }}>
      <label className="sr-only" htmlFor={`comment-${parentId ?? 'new'}`}>{placeholder}</label>
      <textarea id={`comment-${parentId ?? 'new'}`} value={content} maxLength={1000} onChange={e => setContent(e.target.value)}
        placeholder={placeholder} autoFocus={autoFocus} required
        style={{ width: '100%', minHeight: '72px', padding: '10px 12px', fontSize: 'var(--fs-15)', border: '1px solid rgba(0,0,0,0.12)', borderRadius: '10px', background: 'var(--c-white)', resize: 'vertical', fontFamily: 'inherit' }} />
      {error && <p role="alert" className="ui-error" style={{ margin: '4px 0' }}>{error}</p>}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '8px', marginTop: '6px', flexWrap: 'wrap' }}>
        <label className="board-check" style={{ fontSize: '13px' }}>
          <input type="checkbox" checked={secret || anonymous} disabled={secret} aria-describedby={secret ? undefined : hintId}
            onChange={e => setAnonymous(e.target.checked)} />
          익명{secret && ' (비밀 게시판은 항상 익명)'}
        </label>
        <div style={{ display: 'flex', gap: '6px' }}>
          {onCancel && <button type="button" className="board-small-btn" onClick={onCancel}>취소</button>}
          <button type="submit" disabled={saving || !content.trim()} className="ui-btn primary sm">
            {saving ? '등록 중...' : '등록'}
          </button>
        </div>
      </div>
      {!secret && <p id={hintId} className="ui-meta" style={{ margin: '4px 0 0', fontSize: '12px' }}>{ANONYMOUS_HINT}</p>}
    </form>
  )
}
