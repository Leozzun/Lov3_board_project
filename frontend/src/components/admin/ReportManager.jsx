import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { adminGetReports, adminHandleReport, adminRevealWriter, adminGetRevealLogs } from '../../api/axios'
import { reportReasonLabel } from '../../utils/board'
import { useConfirm } from '../ui/ConfirmDialog'

const TARGET_LABEL = { BOARD: '글', COMMENT: '댓글', MEMBER: '사용자' }
const STATUS_LABEL = { ACTIVE: '보이는 중', HIDDEN: '숨김', DELETED: '삭제됨', SUSPENDED: '정지', WITHDRAWN: '탈퇴' }
const ACTION_LABEL = { HIDE: '숨김', RESTORE: '복구', DELETE: '삭제', DISMISS: '문제 없음' }

/**
 * 관리자: 게시판 신고 (U3-4·U3-5, SPEC 8-4·13)
 * - 신고된 대상 하나당 카드 하나. 신고한 사람은 보이지 않음, "인증"은 학교 인증 회원 신고 (자동 숨김 기준)
 * - 처리: 숨김 / 복구 / 삭제(30일 보관) / 문제 없음. 사용자 신고는 문제 없음만 (정지는 회원 관리 탭)
 * - 익명 글·댓글은 "작성자 확인"(사유 필수) → 열람 기록에 남음
 */
export default function ReportManager({ showToast, onCount }) {
  const [confirmEl, confirm] = useConfirm()
  const [view, setView] = useState('PENDING')     // PENDING | HANDLED | LOGS
  const [items, setItems] = useState([])
  const [logs, setLogs] = useState([])
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [revealing, setRevealing] = useState(null)   // { key, reason }
  const [revealed, setRevealed] = useState({})       // key → 작성자

  const load = async () => {
    setLoading(true)
    try {
      if (view === 'LOGS') {
        setLogs((await adminGetRevealLogs()).data)
      } else {
        const data = (await adminGetReports(view)).data
        setItems(data)
        if (view === 'PENDING') onCount?.(data.length)
      }
    } catch {
      showToast('불러오지 못했어요')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { load() }, [view])

  const key = (r) => `${r.targetType}:${r.targetId}`

  const handle = async (r, action) => {
    if (action === 'DELETE' && !(await confirm({ title: `이 ${TARGET_LABEL[r.targetType]}을(를) 삭제할까요?`, message: '30일 보관 뒤 완전히 지워져요.', confirmLabel: '삭제', danger: true }))) return
    setBusy(true)
    try {
      await adminHandleReport({ targetType: r.targetType, targetId: r.targetId, action })
      showToast(`${ACTION_LABEL[action]} 처리했어요`)
      await load()
    } catch (err) {
      showToast(err.response?.data?.message || '처리하지 못했어요')
    } finally {
      setBusy(false)
    }
  }

  const reveal = async (e, r) => {
    e.preventDefault()
    setBusy(true)
    try {
      const res = await adminRevealWriter({ targetType: r.targetType, targetId: r.targetId, reason: revealing.reason })
      setRevealed(v => ({ ...v, [key(r)]: res.data }))
      setRevealing(null)
    } catch (err) {
      showToast(err.response?.data?.message || '확인하지 못했어요')
    } finally {
      setBusy(false)
    }
  }

  const tabs = [
    { key: 'PENDING', label: '처리 전' },
    { key: 'HANDLED', label: '처리 완료' },
    { key: 'LOGS', label: '작성자 확인 기록' },
  ]

  return (
    <div style={{ maxWidth: '800px' }}>
      {confirmEl}
      <div className="ui-chips" role="group" aria-label="보기" style={{ marginBottom: '20px' }}>
        {tabs.map(t => <button key={t.key} type="button" className="ui-chip" aria-pressed={view === t.key} onClick={() => setView(t.key)}>{t.label}</button>)}
      </div>

      {loading ? (
        <div className="loading">불러오는 중</div>
      ) : view === 'LOGS' ? (
        logs.length === 0 ? <p style={{ fontSize: '14px', color: 'var(--c-sub2)' }}>확인 기록이 없어요.</p> : (
          <ul style={{ listStyle: 'none', padding: 0, margin: 0 }}>
            <li style={{ fontSize: '12px', color: 'var(--c-sub2)', marginBottom: '8px' }}>기록은 지울 수 없어요 (최근 100건).</li>
            {logs.map(l => (
              <li key={l.logId} style={{ borderTop: '1px solid rgba(0,0,0,0.08)', padding: '12px 0', fontSize: '13px', lineHeight: 1.7 }}>
                <div><strong>{l.regDate?.slice(0, 16).replace('T', ' ')}</strong> · 관리자 {l.adminName || `#${l.adminNo}`}</div>
                <div>{TARGET_LABEL[l.targetType]} #{l.targetId} → 작성자 회원 #{l.writerNo}</div>
                <div style={{ color: 'var(--c-sub2)' }}>사유: {l.reason}</div>
              </li>
            ))}
          </ul>
        )
      ) : items.length === 0 ? (
        <p style={{ fontSize: '14px', color: 'var(--c-sub2)' }}>{view === 'PENDING' ? '처리할 신고가 없어요.' : '처리한 신고가 없어요.'}</p>
      ) : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '12px' }}>
          {items.map(r => {
            const k = key(r)
            const writer = revealed[k]
            const isPost = r.targetType !== 'MEMBER'
            return (
              <li key={k} className="ui-card sm" style={{ padding: '16px' }}>
                <div style={{ display: 'flex', gap: '6px', alignItems: 'center', flexWrap: 'wrap', marginBottom: '8px', fontSize: '12px' }}>
                  <span className="ui-badge" style={{ background: 'var(--c-text)', color: 'var(--c-white)' }}>{TARGET_LABEL[r.targetType]}</span>
                  <span style={{ fontWeight: 'var(--fw-strong)', color: r.targetStatus === 'HIDDEN' ? 'var(--c-text)' : 'var(--c-sub2)' }}>{STATUS_LABEL[r.targetStatus] || r.targetStatus}</span>
                  {r.schoolName && <span style={{ color: 'var(--c-sub2)' }}>{r.schoolName}</span>}
                  <span style={{ color: 'var(--c-sub2)' }}>신고 {r.reportCount} (인증 {r.countedCount}) · 최근 {r.lastReportDate?.slice(5, 16).replace('T', ' ')}</span>
                </div>

                {isPost && (
                  <>
                    {r.title && (
                      <Link to={`/boards/${r.boardId}`} target="_blank" rel="noreferrer" style={{ display: 'block', fontSize: '15px', fontWeight: 700, marginBottom: '4px', textDecoration: 'underline' }}>
                        {r.targetType === 'COMMENT' ? `글: ${r.title}` : r.title}
                      </Link>
                    )}
                    <p style={{ fontSize: '14px', lineHeight: 1.6, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere', background: 'var(--c-shade)', borderRadius: '12px', padding: '10px 12px', marginBottom: '8px', maxHeight: '160px', overflow: 'auto' }}>
                      {r.content || '(내용 없음)'}
                    </p>
                  </>
                )}

                <p style={{ fontSize: '13px', marginBottom: '8px' }}>
                  {r.targetType === 'MEMBER' ? '대상' : '작성자'}:{' '}
                  {r.anonymous ? (
                    writer ? <strong>{writer.writerName} (회원 #{writer.writerNo}{writer.schoolName ? ` · ${writer.schoolName}` : ''}{writer.writerStatus !== 'ACTIVE' ? ` · ${STATUS_LABEL[writer.writerStatus] || writer.writerStatus}` : ''})</strong> : '익명'
                  ) : (
                    <strong>{r.writerName} (회원 #{r.writerNo})</strong>
                  )}
                </p>

                <ul style={{ listStyle: 'none', padding: 0, margin: '0 0 12px', fontSize: '12px', color: 'var(--c-sub2)', lineHeight: 1.7 }}>
                  {r.reports.map((it, i) => (
                    <li key={i}>
                      · {reportReasonLabel(it.reason)}{!it.counted && ' (인증 전 회원)'} — {it.regDate?.slice(5, 16).replace('T', ' ')}
                      {it.detail && <span style={{ display: 'block', paddingLeft: '10px', color: 'var(--c-text)' }}>“{it.detail}”</span>}
                    </li>
                  ))}
                </ul>

                {view === 'HANDLED' && (
                  <p style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>처리: {ACTION_LABEL[r.handledAction] || r.handledAction} · {r.handledDate?.slice(0, 16).replace('T', ' ')}</p>
                )}

                {revealing?.key === k ? (
                  <form onSubmit={e => reveal(e, r)} style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginBottom: '8px' }}>
                    <label htmlFor={`reveal-${k}`} className="sr-only">확인 사유</label>
                    <input id={`reveal-${k}`} value={revealing.reason} maxLength={500} autoFocus required placeholder="확인 사유 (기록에 남아요)"
                      onChange={e => setRevealing(v => ({ ...v, reason: e.target.value }))}
                      style={{ flex: 1, minWidth: '180px', padding: '8px 10px', border: '1.5px solid rgba(0,0,0,0.08)', fontSize: '13px' }} />
                    <button type="submit" disabled={busy || !revealing.reason.trim()} className="board-small-btn">확인</button>
                    <button type="button" className="board-small-btn" onClick={() => setRevealing(null)}>취소</button>
                  </form>
                ) : null}

                <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                  {view === 'PENDING' && isPost && (
                    <>
                      {r.targetStatus === 'ACTIVE' && <button type="button" disabled={busy} className="board-small-btn" onClick={() => handle(r, 'HIDE')}>숨김</button>}
                      {r.targetStatus === 'HIDDEN' && <button type="button" disabled={busy} className="board-small-btn" onClick={() => handle(r, 'RESTORE')}>복구</button>}
                      {r.targetStatus !== 'DELETED' && <button type="button" disabled={busy} className="board-small-btn danger" onClick={() => handle(r, 'DELETE')}>삭제</button>}
                    </>
                  )}
                  {view === 'PENDING' && <button type="button" disabled={busy} className="board-small-btn" onClick={() => handle(r, 'DISMISS')}>문제 없음</button>}
                  {view === 'PENDING' && r.targetType === 'MEMBER' && <Link to="/admin?tab=members" className="board-small-btn">회원 관리에서 정지</Link>}
                  {r.anonymous && !writer && revealing?.key !== k && (
                    <button type="button" className="board-small-btn" onClick={() => setRevealing({ key: k, reason: '' })}>작성자 확인</button>
                  )}
                </div>
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )
}
