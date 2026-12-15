import { useEffect, useState } from 'react'
import { getBlocks, unblockMember } from '../../api/axios'

// 차단한 계정 (U5-2, 2026-12-16 이름 변경·반 폭 카드): 차단하면 미팅에서 같은 매칭에 묶이지 않음. 차단은 매칭 결과 화면에서
// 0명 "없어요" / 1~2명 이름 + 해제 / 3명 이상은 2명만, "외 N명 · 전체 보기"로 펼침
const LONG_NOTE = '차단한 계정과는 미팅에서 같은 매칭에 묶이지 않아요. 상대에게 알리지 않아요.'
const PREVIEW = 2

export default function BlockList({ showToast }) {
  const [blocks, setBlocks] = useState(null)
  const [expanded, setExpanded] = useState(false)
  const load = () => getBlocks().then(r => setBlocks(r.data)).catch(() => setBlocks([]))
  useEffect(() => { load() }, [])
  const unblock = async (b) => {
    try {
      await unblockMember(b.memberNo)
      showToast('차단을 풀었어요')
      load()
    } catch (err) {
      showToast(err.response?.data?.message || '차단을 풀지 못했어요')
    }
  }
  const shown = blocks && (expanded ? blocks : blocks.slice(0, PREVIEW))
  const hidden = blocks ? blocks.length - shown.length : 0
  return (
    <section className="ui-card mp-card" aria-labelledby="block-title" style={{ minWidth: 0 }}>
      <h3 id="block-title" className="mp-h3" style={{ margin: 0 }}>차단한 계정</h3>
      <p className="ui-meta" title={LONG_NOTE} style={{ fontSize: 'var(--fs-12)', margin: '2px 0 12px' }}>
        <span aria-hidden="true">매칭에서 제외돼요</span><span className="sr-only">{LONG_NOTE}</span>
      </p>
      {blocks === null ? <div className="loading">불러오는 중</div> : blocks.length === 0 ? (
        <p className="ui-meta" style={{ margin: 0 }}>없어요</p>
      ) : (
        <>
          <ul className="mp-block-list">
            {shown.map(b => (
              <li key={b.memberNo}>
                <span className="mp-block-name">{b.name}</span>
                <button type="button" className="ui-btn soft sm" aria-label={`${b.name} 차단 해제`} onClick={() => unblock(b)}>해제</button>
              </li>
            ))}
          </ul>
          {hidden > 0 && (
            <button type="button" className="mp-block-more" aria-expanded={false} onClick={() => setExpanded(true)}>
              외 {hidden}명 · 전체 보기
            </button>
          )}
        </>
      )}
    </section>
  )
}
