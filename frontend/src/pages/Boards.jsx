import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { getBoards, searchBoards, addBoard, adminGetSchools } from '../api/axios'
import { useAuth } from '../contexts/AuthContext'
import { SCOPES, boardTypesOf, boardLabel, writerName, shortDate, errorMessage } from '../utils/board'
import PopularBoards from '../components/board/PopularBoards'

const PAGE_SIZE = 20

/**
 * 게시판 목록 (U3-5, 모바일 먼저)
 * - 우리 학교(자유·비밀·정보·과팅 후기, 같은 학교 인증 회원만) / 전체(자유) 탭. 탭·종류·쪽은 주소(?scope&type&page)에 남겨서 뒤로 가기에도 그대로
 * - 관리자는 우리 학교 탭에서 학교를 골라서 봄 (?schoolId)
 * - 학교 인증 전: 전체 게시판 읽기만, 우리 학교 탭은 인증 안내
 * - 위쪽에 인기글(최근 7일 3개), 글쓰기는 익명 체크(비밀 게시판은 항상 익명)
 */
export default function Boards() {
  const { member, isAdmin } = useAuth()
  const verified = member?.schoolVerified === true
  const [searchParams, setSearchParams] = useSearchParams()
  const scope = searchParams.get('scope') || (verified ? 'SCHOOL' : 'ALL')
  const types = boardTypesOf(scope)
  const type = types.find(t => t.key === searchParams.get('type'))?.key || 'FREE'
  const page = Math.max(0, Number(searchParams.get('page')) || 0)
  const schoolId = isAdmin && scope === 'SCHOOL' ? (Number(searchParams.get('schoolId')) || null) : undefined

  const [boards, setBoards] = useState([])
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [keyword, setKeyword] = useState('')
  const [searched, setSearched] = useState('')       // 검색 중인 단어 (비어 있으면 일반 목록)
  const [showForm, setShowForm] = useState(false)
  const [toast, setToast] = useState('')
  const [schools, setSchools] = useState([])

  const blockedSchool = scope === 'SCHOOL' && !isAdmin && !verified    // 학교 인증 전
  const needsSchoolPick = scope === 'SCHOOL' && isAdmin && schoolId === null
  // 글쓰기: 학교 인증 후 (전체 게시판은 관리자도), 우리 학교 게시판은 그 학교 회원만
  const canWrite = scope === 'ALL' ? (isAdmin || verified) : verified
  const listParams = { scope, boardType: type, ...(schoolId ? { schoolId } : {}) }

  const showToast = (msg) => { setToast(msg); setTimeout(() => setToast(''), 3000) }

  const update = (changes) => {
    if (['scope', 'type', 'schoolId'].some(k => k in changes)) { setSearched(''); setKeyword(''); setShowForm(false) }   // 다른 게시판으로 가면 검색·글쓰기 닫기
    const next = { scope, type, page: 0, ...(schoolId ? { schoolId } : {}), ...changes }
    Object.keys(next).forEach(k => { if (next[k] === null || next[k] === undefined || (k === 'page' && !next[k]) || (k === 'type' && next[k] === 'FREE')) delete next[k] })
    setSearchParams(next)
  }

  const load = async () => {
    if (blockedSchool || needsSchoolPick) { setBoards([]); setLoading(false); return }
    setLoading(true)
    setError('')
    try {
      if (searched) {
        const res = await searchBoards(searched, listParams)
        setBoards(res.data)
        setTotalPages(0)
      } else {
        const res = await getBoards({ ...listParams, page, size: PAGE_SIZE })
        setBoards(res.data.content)
        setTotalPages(res.data.totalPages)
      }
    } catch (err) {
      setBoards([])
      setError(errorMessage(err, '글을 불러오지 못했어요.'))
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { load() }, [scope, type, page, schoolId, searched])
  useEffect(() => {
    if (isAdmin) adminGetSchools().then(r => setSchools(r.data.filter(s => s.active))).catch(() => {})
  }, [isAdmin])

  const handleSearch = (e) => {
    e.preventDefault()
    setSearched(keyword.trim())
  }

  const title = scope === 'SCHOOL'
    ? (isAdmin ? (schools.find(s => s.schoolId === schoolId)?.schoolName || '학교 게시판') : (member?.schoolName || '우리 학교'))
    : '전체 게시판'

  return (
    <div className="page">
      <div style={{ background: '#0a0a0a', padding: '32px 0 0' }}>
        <div className="container">
          <p style={{ fontSize: '11px', fontWeight: 700, letterSpacing: '4px', color: 'rgba(255,255,255,0.35)', marginBottom: '8px' }}>COMMUNITY</p>
          <h1 style={{ fontSize: 'clamp(26px, 6vw, 44px)', fontWeight: 800, color: '#fff', letterSpacing: '-1px', marginBottom: '20px' }}>{title}</h1>
          <div role="tablist" aria-label="게시판 범위" className="board-scope-tabs">
            {SCOPES.map(s => (
              <button key={s.key} type="button" role="tab" aria-selected={scope === s.key} onClick={() => update({ scope: s.key, type: null })}>
                {s.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="container" style={{ padding: '20px 20px 64px', maxWidth: '800px' }}>
        {isAdmin && scope === 'SCHOOL' && (
          <div className="form-group" style={{ marginBottom: '16px' }}>
            <label htmlFor="admin-school">학교 (관리자)</label>
            <select id="admin-school" value={schoolId || ''} onChange={e => update({ schoolId: e.target.value ? Number(e.target.value) : null })}>
              <option value="">학교 고르기</option>
              {schools.map(s => <option key={s.schoolId} value={s.schoolId}>{s.schoolName}</option>)}
            </select>
          </div>
        )}

        {scope === 'SCHOOL' && !blockedSchool && (
          <div className="board-type-chips" role="group" aria-label="게시판 종류" style={{ marginBottom: '16px' }}>
            {types.map(t => (
              <button key={t.key} type="button" aria-pressed={type === t.key} onClick={() => update({ type: t.key })}>{t.label}</button>
            ))}
          </div>
        )}

        {blockedSchool ? (
          <div style={{ padding: '24px 20px', background: '#f5f5f5' }}>
            <p style={{ fontSize: '15px', fontWeight: 700, marginBottom: '8px' }}>우리 학교 게시판은 학교 인증 회원만 볼 수 있어요.</p>
            <p style={{ fontSize: '13px', color: '#5a5a5a', lineHeight: 1.7, marginBottom: '16px' }}>학교 메일로 인증하면 자유·비밀·정보·과팅 후기 게시판이 열려요. 지금은 전체 게시판을 읽을 수 있어요.</p>
            <Link to="/mypage" className="btn btn-dark" style={{ fontSize: '12px', padding: '10px 18px' }}>학교 인증하기</Link>
          </div>
        ) : needsSchoolPick ? (
          <p style={{ fontSize: '14px', color: '#a0a0a0', padding: '24px 0' }}>볼 학교를 골라 주세요.</p>
        ) : (
          <>
            <PopularBoards scope={scope} schoolId={schoolId} />

            <div style={{ display: 'flex', gap: '8px', alignItems: 'center', marginBottom: '8px', flexWrap: 'wrap' }}>
              <form onSubmit={handleSearch} role="search" style={{ flex: 1, minWidth: '180px', display: 'flex', borderBottom: '1.5px solid #0a0a0a' }}>
                <label htmlFor="board-search" className="sr-only">글 검색</label>
                <input id="board-search" type="search" value={keyword} onChange={e => setKeyword(e.target.value)} placeholder="제목·내용 검색"
                  style={{ flex: 1, minWidth: 0, border: 'none', outline: 'none', padding: '10px 0', fontSize: '15px', background: 'transparent' }} />
                <button type="submit" aria-label="검색" style={{ background: 'none', border: 'none', fontSize: '18px', cursor: 'pointer', minWidth: '40px' }}>→</button>
              </form>
              {canWrite && (
                <button type="button" onClick={() => setShowForm(v => !v)} className="btn btn-dark" style={{ fontSize: '12px', padding: '10px 16px' }}>
                  {showForm ? '닫기' : '+ 글쓰기'}
                </button>
              )}
            </div>
            {!canWrite && member && !isAdmin && (
              <p style={{ fontSize: '13px', color: '#5a5a5a', margin: '8px 0 0' }}>
                학교 메일로 인증하면 글을 쓸 수 있어요. <Link to="/mypage" style={{ textDecoration: 'underline' }}>학교 인증하기</Link>
              </p>
            )}
            {searched && (
              <p style={{ fontSize: '13px', color: '#5a5a5a', margin: '8px 0' }}>
                '{searched}' 검색 결과 <button type="button" className="board-small-btn" onClick={() => { setSearched(''); setKeyword('') }}>검색 지우기</button>
              </p>
            )}

            {showForm && (
              <BoardForm scope={scope} boardType={type}
                onCancel={() => setShowForm(false)}
                onSaved={() => { setShowForm(false); showToast('등록했어요'); if (page === 0 && !searched) load(); else { setSearched(''); update({}) } }} />
            )}

            {loading ? (
              <div className="loading">불러오는 중</div>
            ) : error ? (
              <p role="alert" style={{ fontSize: '14px', color: '#c8102e', padding: '24px 0' }}>{error}</p>
            ) : boards.length === 0 ? (
              <div className="empty"><div className="empty-icon">📝</div><p>{searched ? '검색 결과가 없어요' : '아직 글이 없어요. 첫 글을 남겨 보세요'}</p></div>
            ) : (
              <ul style={{ listStyle: 'none', padding: 0, margin: '8px 0 0' }}>
                {boards.map(b => (
                  <li key={b.boardId} style={{ borderBottom: '1px solid #e8e8e8' }}>
                    <Link to={`/boards/${b.boardId}`} className="board-card">
                      <p className="board-card-title">{b.title}</p>
                      <p className="board-card-preview">{b.content}</p>
                      <div className="board-meta">
                        <span style={{ color: '#5a5a5a', fontWeight: 600 }}>
                          {writerName(b)}{scope === 'ALL' && !b.anonymous && b.member?.schoolName && ` · ${b.member.schoolName}`}
                        </span>
                        <span>♥ {b.likeCount}</span>
                        <span>댓글 {b.commentCount}</span>
                        <span>조회 {b.viewCount}</span>
                        <span>{shortDate(b.regDate)}</span>
                      </div>
                    </Link>
                  </li>
                ))}
              </ul>
            )}

            {!searched && totalPages > 1 && (
              <nav aria-label="쪽 이동" style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: '12px', marginTop: '32px' }}>
                <button type="button" className="board-small-btn" disabled={page === 0} onClick={() => { update({ page: page - 1 }); window.scrollTo({ top: 0 }) }}>‹ 이전</button>
                <span style={{ fontSize: '13px', color: '#5a5a5a' }}>{page + 1} / {totalPages}</span>
                <button type="button" className="board-small-btn" disabled={page >= totalPages - 1} onClick={() => { update({ page: page + 1 }); window.scrollTo({ top: 0 }) }}>다음 ›</button>
              </nav>
            )}
          </>
        )}
      </div>

      {toast && <div className="toast">{toast}</div>}
    </div>
  )
}

// 글쓰기: 지금 보고 있는 게시판(범위·종류)에 씀. 비밀 게시판은 항상 익명
function BoardForm({ scope, boardType, onCancel, onSaved }) {
  const secret = boardType === 'SECRET'
  const [form, setForm] = useState({ title: '', content: '', anonymous: false })
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    try {
      await addBoard({ ...form, anonymous: secret || form.anonymous, scope, boardType })
      onSaved()
    } catch (err) {
      setError(errorMessage(err, '등록하지 못했어요.'))     // 예: 연락처가 들어간 글
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '16px', padding: '20px 0', borderTop: '2px solid #0a0a0a', borderBottom: '1px solid #e8e8e8', margin: '12px 0' }}>
      <p style={{ fontSize: '13px', fontWeight: 700 }}>{boardLabel(scope, boardType)}에 글쓰기</p>
      <div className="form-group">
        <label htmlFor="board-title">제목</label>
        <input id="board-title" value={form.title} maxLength={100} onChange={e => setForm(p => ({ ...p, title: e.target.value }))} required />
      </div>
      <div className="form-group">
        <label htmlFor="board-content">내용</label>
        <textarea id="board-content" value={form.content} maxLength={2000} onChange={e => setForm(p => ({ ...p, content: e.target.value }))} required style={{ minHeight: '160px' }} />
        <p style={{ fontSize: '12px', color: '#a0a0a0', marginTop: '6px' }}>전화번호·메신저 ID·오픈채팅 링크는 올릴 수 없어요. 일반 링크는 괜찮아요.</p>
      </div>
      <label className="board-check">
        <input type="checkbox" checked={secret || form.anonymous} disabled={secret} onChange={e => setForm(p => ({ ...p, anonymous: e.target.checked }))} />
        익명으로 쓰기{secret && ' (비밀 게시판은 항상 익명)'}
      </label>
      {error && <p role="alert" style={{ fontSize: '13px', color: '#c8102e' }}>{error}</p>}
      <div style={{ display: 'flex', gap: '8px' }}>
        <button type="submit" disabled={saving} className="btn btn-dark" style={{ fontSize: '12px', flex: 1 }}>{saving ? '등록 중...' : '등록'}</button>
        <button type="button" onClick={onCancel} className="btn btn-outline-dark" style={{ fontSize: '12px' }}>취소</button>
      </div>
    </form>
  )
}
