import { useEffect, useState } from 'react'
import { getBlocks, unblockMember } from '../../api/axios'

// 차단한 사람 (U5-2): 차단하면 미팅에서 같은 매칭에 묶이지 않음. 차단은 매칭 결과 화면에서
export default function BlockList({ showToast }) {
  const [blocks, setBlocks] = useState(null)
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
  return (
    <section className="ui-card mp-card" aria-labelledby="block-title">
      <h3 id="block-title" className="mp-h3" style={{ marginBottom: '4px' }}>차단한 사람</h3>
      <p className="ui-meta" style={{ margin: '0 0 12px' }}>차단한 사람과는 미팅에서 같은 매칭에 묶이지 않아요. 상대에게 알리지 않아요.</p>
      {blocks === null ? <div className="loading">불러오는 중</div> : blocks.length === 0 ? (
        <p className="ui-meta" style={{ margin: 0 }}>차단한 사람이 없어요.</p>
      ) : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0 }}>
          {blocks.map(b => (
            <li key={b.memberNo} style={{ display: 'flex', alignItems: 'center', padding: '8px 0', borderBottom: '1px solid rgba(0,0,0,0.06)', fontSize: 'var(--fs-15)' }}>
              <span style={{ flex: 1 }}>{b.name}</span>
              <button type="button" className="ui-btn soft sm" onClick={() => unblock(b)}>차단 풀기</button>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
