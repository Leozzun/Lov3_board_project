import { useState } from 'react'

// 공감 알약 (글·댓글 공용, U3-3, 2026-12-15 B안: 공감하면 검정). 누르면 서버 결과({ liked, likeCount })로 바로 바꿈. 내 글·댓글은 누를 수 없음
export default function LikeButton({ liked, count, disabled, onLike, onUnlike, onError, label = '공감' }) {
  const [busy, setBusy] = useState(false)

  const toggle = async () => {
    setBusy(true)
    try {
      await (liked ? onUnlike() : onLike())
    } catch (err) {
      onError?.(err.response?.data?.message || '공감하지 못했어요.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <button type="button" className="board-small-btn like-pill" aria-pressed={liked} disabled={disabled || busy} onClick={toggle}
      aria-label={`${label} ${count}${liked ? ', 공감함' : ''}`} title={disabled ? '내 글에는 공감할 수 없어요' : undefined}>
      <span aria-hidden="true">{liked ? '♥' : '♡'}</span> {label} {count}
    </button>
  )
}
