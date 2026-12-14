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

  // 시안(2026-12-15): 유리 카드, 순위 / 제목 / 공감 수
  return (
    <section aria-labelledby="popular-title" className="ui-card board-popular">
      <h2 id="popular-title" className="board-popular-head">인기글 <span>최근 7일</span></h2>
      <ol>
        {boards.map((b, i) => (
          <li key={b.boardId}>
            <Link to={`/boards/${b.boardId}`} aria-label={`${i + 1}위 ${b.title}, ${scope === 'SCHOOL' ? `${boardTypeLabel(b.boardType)}, ` : ''}${writerName(b)}, 공감 ${b.likeCount}, 댓글 ${b.commentCount}`}>
              <span className="board-rank" aria-hidden="true">{i + 1}</span>
              <span className="board-popular-title" aria-hidden="true">{b.title}</span>
              <span className="board-popular-like" aria-hidden="true">공감 {b.likeCount}</span>
            </Link>
          </li>
        ))}
      </ol>
    </section>
  )
}
