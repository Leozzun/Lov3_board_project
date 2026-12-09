import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getPopularBoards } from '../../api/axios'
import { boardTypeLabel, writerName } from '../../utils/board'

// 인기글 (U3-3): 최근 7일, 점수 = 공감×3 + 댓글×2 + 조회수×0.1, 최대 3개. 우리 학교(모든 게시판) / 전체(자유) 따로
// 진짜 홈(U6) 전까지 게시판 위쪽에 둠
export default function PopularBoards({ scope, schoolId }) {
  const [boards, setBoards] = useState([])

  useEffect(() => {
    if (scope === 'SCHOOL' && schoolId === null) { setBoards([]); return }     // 관리자: 학교를 고르기 전
    getPopularBoards({ scope, ...(schoolId ? { schoolId } : {}) })
      .then(r => setBoards(r.data))
      .catch(() => setBoards([]))
  }, [scope, schoolId])

  if (boards.length === 0) return null

  return (
    <section aria-labelledby="popular-title" style={{ background: '#f5f5f5', padding: '16px', marginBottom: '24px' }}>
      <h2 id="popular-title" style={{ fontSize: '13px', fontWeight: 800, letterSpacing: '1px', marginBottom: '8px' }}>🔥 인기글 <span style={{ fontWeight: 500, color: '#a0a0a0' }}>최근 7일</span></h2>
      <ol style={{ listStyle: 'none', padding: 0, margin: 0 }}>
        {boards.map((b, i) => (
          <li key={b.boardId}>
            <Link to={`/boards/${b.boardId}`} style={{ display: 'flex', alignItems: 'center', gap: '10px', minHeight: '44px', color: '#0a0a0a' }}>
              <span style={{ fontSize: '14px', fontWeight: 800, width: '14px' }}>{i + 1}</span>
              <span style={{ flex: 1, minWidth: 0 }}>
                <span style={{ display: 'block', fontSize: '14px', fontWeight: 600, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{b.title}</span>
                <span style={{ display: 'block', fontSize: '11px', color: '#a0a0a0' }}>
                  {scope === 'SCHOOL' && `${boardTypeLabel(b.boardType)} · `}{writerName(b)} · ♥ {b.likeCount} · 댓글 {b.commentCount}
                </span>
              </span>
            </Link>
          </li>
        ))}
      </ol>
    </section>
  )
}
