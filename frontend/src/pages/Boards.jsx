import { useEffect, useState } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router-dom'
import { getBoards, searchBoards, addBoard } from '../api/axios'
import { saveAdminViewSchoolId, useAdminSchools, useAdminViewSchool } from '../utils/adminView'
import { useAuth } from '../contexts/AuthContext'
import { SCOPES, boardTypesOf, boardLabel, boardTypeLabel, writerName, shortDate, errorMessage, ANONYMOUS_HINT } from '../utils/board'
import PopularBoards from '../components/board/PopularBoards'
import Icon from '../components/Icon'
import Segmented from '../components/ui/Segmented'
import Toast, { useToast } from '../components/ui/Toast'

const PAGE_SIZE = 20

/**
 * 게시판 목록 (U3-5, 모바일 먼저)
 * - 우리 학교(자유·비밀·정보·과팅 후기, 같은 학교 인증 회원만) / 전체(자유) 탭. 탭·종류·쪽은 주소(?scope&type&page)에 남겨서 뒤로 가기에도 그대로
 * - 관리자는 우리 학교 탭에서 학교를 골라서 봄 (?schoolId), 학교 인증 없이 쓰기·숨긴 글 보기
 *   2026-12-16: 고른 학교는 홈·미팅과 같은 "볼 학교"(adminViewSchoolId). 주소의 ?schoolId가 먼저
 * - 학교 메일로만 가입해서 회원은 모두 학교 인증 (인증 전 계정은 App.jsx의 SchoolGate)
 * - 위쪽에 인기글(최근 7일 3개), 글쓰기는 익명 체크(비밀 게시판은 항상 익명)
 * - 2026-12-15 B안 흑백 시안: 검은 머리 띠 없음(제목은 769px 이상만, 모바일은 위쪽 바) → 범위 세그먼트 → 종류 칩 → 인기글 카드 → 검색 칸 → 글 목록 카드,
 *   글쓰기는 오른쪽 아래 떠 있는 알약(누르면 목록 위에 글쓰기 카드)
 */
export default function Boards() {
  const { member, isAdmin } = useAuth()
  const verified = member?.schoolVerified === true
  const [searchParams, setSearchParams] = useSearchParams()
  const scope = searchParams.get('scope') || (verified ? 'SCHOOL' : 'ALL')
  const types = boardTypesOf(scope)
  const type = types.find(t => t.key === searchParams.get('type'))?.key || 'FREE'
  const page = Math.max(0, Number(searchParams.get('page')) || 0)
  const [viewSchoolId] = useAdminViewSchool(isAdmin)
  const schools = useAdminSchools(isAdmin)
  // 목록에 있는(사용 중인) 학교만: 목록을 받기 전이나 없는·꺼진 학교면 "학교 고르기" 상태 (400 대신)
  const schoolId = isAdmin && scope === 'SCHOOL' ? (schools.some(s => s.schoolId === viewSchoolId) ? viewSchoolId : null) : undefined

  const [boards, setBoards] = useState([])
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [keyword, setKeyword] = useState('')
  const [searched, setSearched] = useState('')       // 검색 중인 단어 (비어 있으면 일반 목록)
  const location = useLocation()
  const [showForm, setShowForm] = useState(!!location.state?.write)   // 홈 "첫 글을 남겨 보세요"에서 오면 글쓰기 열린 채로 (U6)
  const [toast, showToast] = useToast()

  const needsSchoolPick = scope === 'SCHOOL' && isAdmin && schoolId === null
  // 글쓰기: 학교 인증 회원 (우리 학교 게시판은 내 학교), 관리자는 고른 학교 게시판에도
  const canWrite = isAdmin || verified
  const listParams = { scope, boardType: type, ...(schoolId ? { schoolId } : {}) }


  const update = (changes) => {
    if (['scope', 'type', 'schoolId'].some(k => k in changes)) { setSearched(''); setKeyword(''); setShowForm(false) }   // 다른 게시판으로 가면 검색·글쓰기 닫기
    const next = { scope, type, page: 0, ...(schoolId ? { schoolId } : {}), ...changes }
    Object.keys(next).forEach(k => { if (next[k] === null || next[k] === undefined || (k === 'page' && !next[k]) || (k === 'type' && next[k] === 'FREE')) delete next[k] })
    setSearchParams(next)
  }

  const load = async () => {
    if (needsSchoolPick) { setBoards([]); setLoading(false); return }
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

  const handleSearch = (e) => {
    e.preventDefault()
    setSearched(keyword.trim())
  }

  const title = scope === 'SCHOOL'
    ? (isAdmin ? (schools.find(s => s.schoolId === schoolId)?.schoolName || '학교 게시판') : (member?.schoolName || '우리 학교'))
    : '전체 게시판'

  return (
    <div className="page">
      <div className="container board-page">
        <h1 className="board-title">{title}</h1>
        <Segmented label="게시판 범위" items={SCOPES} value={scope} onChange={k => update({ scope: k, type: null })} />

        {isAdmin && scope === 'SCHOOL' && (
          <div className="form-group" style={{ margin: 0 }}>
            <label htmlFor="admin-school">학교 (관리자)</label>
            <select id="admin-school" value={schools.some(s => s.schoolId === schoolId) ? schoolId : ''} onChange={e => { const id = e.target.value ? Number(e.target.value) : null; saveAdminViewSchoolId(id); update({ schoolId: id }) }}>
              <option value="">학교 고르기</option>
              {schools.map(s => <option key={s.schoolId} value={s.schoolId}>{s.schoolName}</option>)}
            </select>
          </div>
        )}

        {scope === 'SCHOOL' && (
          <div className="ui-chips" role="group" aria-label="게시판 종류">
            {types.map(t => (
              <button key={t.key} type="button" className="ui-chip" aria-pressed={type === t.key} onClick={() => update({ type: t.key })}>{t.label}</button>
            ))}
          </div>
        )}

        {needsSchoolPick ? (
          <p className="ui-meta" style={{ padding: '24px 4px' }}>볼 학교를 골라 주세요.</p>
        ) : (
          <>
            <PopularBoards scope={scope} schoolId={schoolId} />

            <form onSubmit={handleSearch} role="search" className="board-search">
              <button type="submit" aria-label="검색" className="board-search-btn"><Icon name="search" size={18} /></button>
              <label htmlFor="board-search" className="sr-only">글 검색</label>
              <input id="board-search" type="search" autoFocus={!!location.state?.search} value={keyword} onChange={e => setKeyword(e.target.value)} placeholder="제목 · 내용 검색" />
            </form>
            {canWrite && !showForm && (
              <button type="button" onClick={() => { setShowForm(true); window.scrollTo({ top: 0 }) }} className="ui-fab"><Icon name="plus" size={20} />글쓰기</button>
            )}
            {searched && (
              <p className="ui-meta" style={{ margin: 0, padding: '0 4px', display: 'flex', alignItems: 'center', gap: '8px' }}>
                '{searched}' 검색 결과 <button type="button" className="ui-btn soft sm" onClick={() => { setSearched(''); setKeyword('') }}>검색 지우기</button>
              </p>
            )}

            {showForm && (
              <BoardForm scope={scope} boardType={type} schoolId={schoolId}
                onCancel={() => setShowForm(false)}
                onSaved={() => { setShowForm(false); showToast('등록했어요'); if (page === 0 && !searched) load(); else { setSearched(''); update({}) } }} />
            )}

            {loading ? (
              <div className="loading">불러오는 중</div>
            ) : error ? (
              <p role="alert" className="ui-error" style={{ padding: '24px 4px' }}>{error}</p>
            ) : boards.length === 0 ? (
              <p className="ui-card board-empty">{searched ? '검색 결과가 없어요' : '아직 글이 없어요. 첫 글을 남겨 보세요'}</p>
            ) : (
              <ul className="ui-card board-list">
                {boards.map(b => (
                  <li key={b.boardId}>
                    <Link to={`/boards/${b.boardId}`} state={{ from: `/boards?${searchParams}` }} className="board-card">
                      <p className="board-card-title">
                        {b.hidden && <span className="board-hidden">신고로 숨김</span>}
                        {b.title}
                      </p>
                      <p className="board-meta">{metaLine(b, scope)}</p>
                    </Link>
                  </li>
                ))}
              </ul>
            )}

            {!searched && totalPages > 1 && (
              <nav aria-label="쪽 이동" style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', gap: '12px', marginTop: '8px' }}>
                <button type="button" className="ui-btn soft sm" disabled={page === 0} onClick={() => { update({ page: page - 1 }); window.scrollTo({ top: 0 }) }}>‹ 이전</button>
                <span className="ui-meta">{page + 1} / {totalPages}</span>
                <button type="button" className="ui-btn soft sm" disabled={page >= totalPages - 1} onClick={() => { update({ page: page + 1 }); window.scrollTo({ top: 0 }) }}>다음 ›</button>
              </nav>
            )}
          </>
        )}
      </div>

      <Toast message={toast} />
    </div>
  )
}

// 글 한 줄 정보 (시안): 종류 · 작성자(전체 게시판은 학교도) · 날짜 · 공감 · 댓글 · 조회. 0인 공감·댓글은 뺌
function metaLine(b, scope) {
  const writer = writerName(b) + (scope === 'ALL' && !b.anonymous && b.member?.schoolName ? ` · ${b.member.schoolName}` : '')
  return [
    scope === 'SCHOOL' ? boardTypeLabel(b.boardType) : null,
    writer,
    shortDate(b.regDate),
    b.likeCount > 0 ? `공감 ${b.likeCount}` : null,
    b.commentCount > 0 ? `댓글 ${b.commentCount}` : null,
    `조회 ${b.viewCount}`,
  ].filter(Boolean).join(' · ')
}

// 글쓰기: 지금 보고 있는 게시판(범위·종류)에 씀. 비밀 게시판은 항상 익명. schoolId: 관리자가 고른 학교
function BoardForm({ scope, boardType, schoolId, onCancel, onSaved }) {
  const secret = boardType === 'SECRET'
  const [form, setForm] = useState({ title: '', content: '', anonymous: false })
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    try {
      await addBoard({ ...form, anonymous: secret || form.anonymous, scope, boardType, ...(schoolId ? { schoolId } : {}) })
      onSaved()
    } catch (err) {
      setError(errorMessage(err, '등록하지 못했어요.'))     // 예: 연락처가 들어간 글
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} className="ui-card board-form">
      <p style={{ fontSize: 'var(--fs-16)', fontWeight: 'var(--fw-title)', margin: 0 }}>{boardLabel(scope, boardType)}에 글쓰기</p>
      <div className="form-group">
        <label htmlFor="board-title">제목</label>
        <input id="board-title" value={form.title} maxLength={100} onChange={e => setForm(p => ({ ...p, title: e.target.value }))} required />
      </div>
      <div className="form-group">
        <label htmlFor="board-content">내용</label>
        <textarea id="board-content" value={form.content} maxLength={2000} onChange={e => setForm(p => ({ ...p, content: e.target.value }))} required style={{ minHeight: '160px' }} />
        <p className="ui-meta" style={{ marginTop: '6px' }}>전화번호·메신저 ID·오픈채팅 링크는 올릴 수 없어요. 일반 링크는 괜찮아요.</p>
      </div>
      <label className="board-check">
        <input type="checkbox" checked={secret || form.anonymous} disabled={secret} aria-describedby={secret ? undefined : 'board-anon-hint'}
          onChange={e => setForm(p => ({ ...p, anonymous: e.target.checked }))} />
        익명으로 쓰기{secret && ' (비밀 게시판은 항상 익명)'}
      </label>
      {!secret && <p id="board-anon-hint" className="ui-meta" style={{ marginTop: '-4px' }}>{ANONYMOUS_HINT}</p>}
      {error && <p role="alert" className="ui-error">{error}</p>}
      <div style={{ display: 'flex', gap: '8px' }}>
        <button type="submit" disabled={saving} className="ui-btn primary" style={{ flex: 1 }}>{saving ? '등록 중...' : '등록'}</button>
        <button type="button" onClick={onCancel} className="ui-btn soft">취소</button>
      </div>
    </form>
  )
}
