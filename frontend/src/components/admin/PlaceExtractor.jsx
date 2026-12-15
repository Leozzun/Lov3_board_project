import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  adminPingAi, adminGetGoogleStatus, adminExtractPlaces, adminSearchGooglePlaces, adminConfirmPlaces, getRegions,
} from '../../api/axios'
import { sidoShortName, regionOptionLabel } from '../../utils/regionLabel'
import GoogleMapsAttribution from '../place/GoogleMapsAttribution'
import { PLACE_CATEGORIES, placeCategoryLabel } from '../../utils/placeCategory'
import { useConfirm } from '../ui/ConfirmDialog'


const CONFIDENCE = {
  HIGH: { label: '확실', color: 'var(--c-text)', help: '1위 후보를 미리 골라 뒀어요. 확인만 하세요.' },
  MEDIUM: { label: '후보 중 선택', color: 'var(--c-sub1)', help: '주소와 지도를 보고 맞는 곳을 고르세요.' },
  LOW: { label: '직접 검색', color: 'var(--c-text)', help: '맞는 후보가 없을 수 있어요. 직접 검색하세요.' },
  NOT_FOUND: { label: '못 찾음', color: 'var(--c-text)', help: '검색 결과가 없어요. 이름을 바꿔 직접 검색하세요.' },
  MANUAL: { label: '직접 추가', color: 'var(--c-sub2)', help: '직접 검색해서 고른 장소예요.' },
}

const MAX_TEXT = 6000

// 점수(0~1) → 쉬운 표시. 기준은 서버 신뢰도와 같음 (높음 ≥ 0.85, 보통 ≥ 0.60)
const scoreLevel = (score) => score >= 0.85 ? { label: '높음', color: 'var(--c-text)' }
  : score >= 0.6 ? { label: '보통', color: 'var(--c-sub1)' } : { label: '낮음', color: 'var(--c-text)' }

let nextUid = 1

/**
 * 카드 하나 = 장소 하나: { uid, item(추출 결과), pick(선택·입력), search(카드 안 직접 검색), touched(관리자가 직접 바꾼 칸) }
 * - 이름 기본값은 글에서 뽑은 이름(직접 추가는 검색어). Google 이름은 참고로만 보여주고 저장하지 않음
 * - 후보를 바꾸면 지역·카테고리는 새 후보의 추천값으로. 관리자가 직접 바꾼 칸은 유지하고 추천값 버튼을 보여줌
 */
const newCard = (item, candidate = null) => {
  const card = {
    uid: nextUid++,
    item,
    pick: { candidate: null, name: item.name, regionId: '', category: 'ETC', info: '', publicConfirmed: false },
    search: { open: item.confidence === 'LOW' || item.confidence === 'NOT_FOUND', query: [item.region, item.name].filter(Boolean).join(' '), results: null, loading: false },
    touched: { region: false, category: false },
  }
  return candidate ? applyCandidate(card, candidate) : card
}

function applyCandidate(card, candidate) {
  return {
    ...card,
    pick: {
      ...card.pick,
      candidate,
      regionId: card.touched.region ? card.pick.regionId : (candidate.suggestedRegionId ?? ''),
      category: card.touched.category ? card.pick.category : (candidate.suggestedCategory || 'ETC'),
      publicConfirmed: false,      // 장소가 바뀌면 공개 장소 확인을 다시 받음
    },
  }
}

/**
 * 관리자: AI 장소 추출 → 후보 확인 → 확정 (확정한 장소는 장소 관리에 바로 추가, 과팅 모임 장소로 사용)
 * - 후보 이름·주소는 Google 데이터 → 같은 상자 안에 "Google Maps" 출처 표시
 * - AI를 못 써도 "직접 검색으로 추가"는 사용 가능 (Google 키가 있으면)
 */
export default function PlaceExtractor({ showToast }) {
  const [confirmEl, ask] = useConfirm()
  const [ai, setAi] = useState(null)              // /admin/ai/ping 결과
  const [google, setGoogle] = useState(null)      // /admin/places/google-status 결과
  const [regions, setRegions] = useState([])
  const [text, setText] = useState('')
  const [extracting, setExtracting] = useState(false)
  const [summary, setSummary] = useState(null)    // { count, elapsedMs, overallRegion } 마지막 추출
  const [cards, setCards] = useState([])
  const [manual, setManual] = useState({ open: false, query: '', results: null, loading: false })
  const [confirming, setConfirming] = useState(false)
  const [scrollTo, setScrollTo] = useState(null)  // 직접 추가한 카드 uid → 그쪽으로 스크롤
  const [notice, setNotice] = useState(null)      // 확정 성공 안내 { total, created } (닫기 전까지)
  const [confirmError, setConfirmError] = useState('')
  const cardRefs = useRef({})

  const loadStatus = async () => {
    const [aiRes, googleRes] = await Promise.allSettled([adminPingAi(), adminGetGoogleStatus()])
    setAi(aiRes.status === 'fulfilled' ? aiRes.value.data : { ok: false, message: 'FAILED' })
    setGoogle(googleRes.status === 'fulfilled' ? googleRes.value.data : null)
  }

  useEffect(() => {
    loadStatus()
    getRegions().then(r => setRegions(r.data)).catch(() => showToast('지역 목록을 불러오지 못했어요'))
  }, [])

  useEffect(() => {
    if (scrollTo != null) {
      cardRefs.current[scrollTo]?.scrollIntoView({ behavior: 'smooth', block: 'start' })
      setScrollTo(null)
    }
  }, [scrollTo, cards])

  const updateCard = (uid, fn) => setCards(cs => cs.map(c => c.uid === uid ? fn(c) : c))
  const setPick = (uid, patch) => updateCard(uid, c => ({ ...c, pick: { ...c.pick, ...patch } }))
  const setSearch = (uid, patch) => updateCard(uid, c => ({ ...c, search: { ...c.search, ...patch } }))
  const choose = (uid, candidate) => updateCard(uid, c => applyCandidate(c, candidate))

  const extract = async (e) => {
    e.preventDefault()
    if (!text.trim()) return
    if (cards.some(c => c.pick.candidate) && !(await ask({ title: '새로 뽑을까요?', message: '아직 확정하지 않은 선택이 있어요. 새로 뽑으면 지금 결과가 사라져요.', confirmLabel: '새로 뽑기' }))) return
    setExtracting(true)
    setNotice(null)
    setConfirmError('')
    try {
      const { data } = await adminExtractPlaces(text)
      setCards(data.items.map(item => newCard(item, item.confidence === 'HIGH' && item.candidates.length > 0 ? item.candidates[0] : null)))
      setSummary({ count: data.items.length, elapsedMs: data.elapsedMs, overallRegion: data.overallRegion })
      if (data.items.length === 0) showToast('글에서 장소를 찾지 못했어요')
    } catch (err) {
      showToast(err.response?.data?.message || '장소 추출에 실패했어요')
    } finally {
      setExtracting(false)
      loadStatus()
    }
  }

  const runSearch = async (query, onResults, setLoading) => {
    const q = query.trim()
    if (!q) return
    setLoading(true)
    try {
      const { data } = await adminSearchGooglePlaces(q)
      onResults(data)
      if (data.length === 0) showToast('검색 결과가 없어요')
    } catch (err) {
      showToast(err.response?.data?.message || '검색에 실패했어요')
    } finally {
      setLoading(false)
      loadStatus()
    }
  }

  // 버튼 바로 아래 검색 패널에서 고르면 → 카드 목록 맨 위에 추가 (이름 기본값은 검색어)
  const addManual = (candidate) => {
    const query = manual.query.trim()
    const item = { name: query, region: '', category: '', evidence: '', confidence: 'MANUAL', searchLimited: false, candidates: [candidate] }
    const card = newCard(item, candidate)
    setCards(cs => [card, ...cs])
    setManual({ open: true, query: '', results: null, loading: false })
    setScrollTo(card.uid)
  }

  const selected = cards.filter(c => c.pick.candidate)

  // 확정 성공 → 처음 상태로 (입력 글, 카드, 직접 검색 패널·검색어)
  const reset = () => {
    setText('')
    setCards([])
    setSummary(null)
    setManual({ open: false, query: '', results: null, loading: false })
    setConfirmError('')
  }

  const confirm = async () => {
    const missing = selected.find(c => !c.pick.name.trim() || !c.pick.regionId || !c.pick.publicConfirmed)
    if (missing) {
      showToast(`'${missing.pick.name || missing.item.name || '이름 없음'}': 이름·지역을 넣고 "공개 장소예요"를 체크해 주세요`)
      setScrollTo(missing.uid)
      return
    }
    if (!(await ask({ title: `${selected.length}곳을 장소로 등록할까요?`, confirmLabel: '등록' }))) return
    setConfirming(true)
    setConfirmError('')
    try {
      const { data } = await adminConfirmPlaces(selected.map(c => ({
        googlePlaceId: c.pick.candidate.googlePlaceId,
        placeName: c.pick.name.trim(),
        regionId: Number(c.pick.regionId),
        placeCategory: c.pick.category,
        placeInfo: c.pick.info.trim() || null,
        publicConfirmed: c.pick.publicConfirmed,
      })))
      setNotice({ total: data.length, created: data.filter(r => r.created).length })
      reset()
      window.scrollTo?.({ top: 0, behavior: 'smooth' })
    } catch (err) {
      // 서버는 하나라도 틀리면 전부 저장하지 않음 → 카드는 그대로 두고 이유를 버튼 옆에 계속 표시
      setConfirmError(err.response?.data?.message || '확정에 실패했어요. 아무 장소도 저장되지 않았어요.')
    } finally {
      setConfirming(false)
      loadStatus()
    }
  }

  const small = { fontSize: 'var(--fs-12)', padding: '6px 10px' }
  const field = { display: 'block', width: '100%', boxSizing: 'border-box', marginTop: '4px', padding: '8px', fontSize: '14px', border: '1px solid rgba(0,0,0,0.12)', background: 'var(--c-white)' }
  const sidoList = [...new Set(regions.map(r => r.sido))]
  const regionName = (id) => regions.find(r => r.regionId === id)?.name
  const aiCount = ai?.todayCounts?.PLACE_EXTRACT ?? 0
  const aiLimit = ai?.limits?.PLACE_EXTRACT
  const googleOff = google?.configured === false

  // Google 후보 목록 (출처 표시 포함). onPick: 고를 때, chosenId: 지금 고른 후보
  const candidateList = (list, title, onPick, chosenId, radioName) => (
    <div style={{ border: '1px solid rgba(0,0,0,0.12)', padding: '8px 12px', marginBottom: '8px', background: 'var(--c-white)' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '4px' }}>
        <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)' }}>{title}</span>
        <GoogleMapsAttribution />
      </div>
      {list.map(c => {
        const chosen = chosenId === c.googlePlaceId
        const level = c.score != null ? scoreLevel(c.score) : null
        return (
          <label key={c.googlePlaceId} style={{ display: 'flex', gap: '8px', alignItems: 'flex-start', padding: '8px 0', borderTop: '1px solid var(--c-shade)', cursor: 'pointer' }}>
            <input type="radio" name={radioName} checked={chosen} onChange={() => onPick(c)} style={{ marginTop: '4px' }} />
            <div style={{ flex: 1, minWidth: 0 }}>
              <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
                <span style={{ fontSize: '14px', fontWeight: chosen ? 700 : 400 }}>{c.name}</span>
                {level && (
                  <span title={`점수 ${c.score.toFixed(2)}`} style={{ display: 'inline-flex', alignItems: 'center', gap: '4px', fontSize: 'var(--fs-12)', fontWeight: 'var(--fw-strong)', color: level.color }}>
                    <span style={{ width: '48px', height: '6px', background: 'var(--c-shade)', borderRadius: '12px', display: 'inline-block' }}>
                      <span style={{ display: 'block', height: '100%', width: `${Math.round(c.score * 100)}%`, background: level.color }} />
                    </span>
                    {level.label}
                  </span>
                )}
                {c.registeredPlaceId && <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-sub2)', border: '1px solid rgba(0,0,0,0.12)', padding: '0 4px' }}>이미 등록됨</span>}
                {c.lodging && <span style={{ fontSize: 'var(--fs-12)', color: 'var(--c-white)', background: 'var(--c-text)', padding: '0 6px', borderRadius: '6px', fontWeight: 'var(--fw-strong)' }}>숙박</span>}
              </div>
              <div style={{ fontSize: '12px', color: 'var(--c-sub2)', marginTop: '2px' }}>
                {c.address}
                {' · '}
                <a href={c.mapsUrl} target="_blank" rel="noopener noreferrer">지도에서 보기</a>
              </div>
            </div>
          </label>
        )
      })}
    </div>
  )

  return (
    <section>
      {confirmEl}
      <h2 style={{ fontSize: '20px', fontWeight: '800', marginBottom: '8px' }}>AI 장소 추출</h2>
      <p style={{ fontSize: '13px', color: 'var(--c-sub2)', marginBottom: '16px' }}>
        인스타 캡션·블로그 글·메모를 붙여넣으면 AI가 장소를 뽑고 Google에서 찾아요. 확정한 장소는 장소 관리에 바로 추가돼요.
      </p>

      {notice && (
        <div role="status" style={{ display: 'flex', gap: '12px', alignItems: 'center', flexWrap: 'wrap', padding: '12px', marginBottom: '16px', background: 'var(--c-shade)', borderRadius: '12px', color: 'var(--c-text)', fontSize: '13px' }}>
          <span style={{ fontWeight: 700 }}>{notice.total}곳 추가했어요 (새로 등록 {notice.created}곳 / 이미 있던 장소 {notice.total - notice.created}곳)</span>
          <Link to="/admin?tab=places">장소 관리에서 보기</Link>
          <button type="button" className="btn btn-outline-dark" style={{ ...small, marginLeft: 'auto' }} onClick={() => setNotice(null)}>닫기</button>
        </div>
      )}

      {/* 상태: AI 연결, 오늘 사용량 */}
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px 16px', alignItems: 'center', fontSize: '12px', padding: '10px 12px', background: 'var(--c-shade)', borderRadius: '12px', marginBottom: '16px' }}>
        {ai === null ? <span>상태 확인 중…</span> : (
          <>
            <span style={{ fontWeight: 'var(--fw-strong)', color: ai.ok ? 'var(--c-text)' : 'var(--c-text)' }}>
              AI {ai.ok ? '연결됨' : `사용 불가 (${ai.message})`}
            </span>
            {ai.ok && <span style={{ color: 'var(--c-sub2)' }}>모델 {ai.models?.place_extract || '설정 없음'}</span>}
            <span>오늘 장소 추출 {aiCount}{aiLimit != null && ` / ${aiLimit}`}</span>
          </>
        )}
        {google && (
          <span style={{ fontWeight: 'var(--fw-strong)', color: google.configured ? 'var(--c-text)' : 'var(--c-text)' }}>
            {google.configured ? `Google 검색 ${google.textSearchCount} / ${google.textSearchLimit}` : 'Google 키 없음'}
          </span>
        )}
        <button type="button" className="btn btn-outline-dark" style={small} onClick={loadStatus}>다시 확인</button>
      </div>

      <form onSubmit={extract} style={{ marginBottom: '12px' }}>
        <textarea value={text} onChange={e => setText(e.target.value)} maxLength={MAX_TEXT} rows={5}
          placeholder="예) 성수동 카페 어니언 갔다가 서울숲 산책하고 저녁은 을지로 노가리골목" aria-label="장소를 뽑을 글"
          style={{ ...field, marginTop: 0, padding: '10px', resize: 'vertical' }} />
        <div style={{ display: 'flex', gap: '8px', alignItems: 'center', marginTop: '8px', flexWrap: 'wrap' }}>
          <button type="submit" className="btn btn-dark" disabled={extracting || !text.trim() || ai?.ok === false || googleOff}
            style={{ fontSize: '12px' }}>
            {extracting ? '뽑는 중… (최대 30초)' : '장소 뽑기'}
          </button>
          <button type="button" className="btn btn-outline-dark" disabled={googleOff} style={{ fontSize: '12px' }}
            onClick={() => setManual(m => ({ ...m, open: !m.open }))}>
            {manual.open ? '직접 검색 닫기' : '직접 검색으로 추가'}
          </button>
          <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>{text.length} / {MAX_TEXT}</span>
          {ai?.ok === false && <span style={{ fontWeight: 'var(--fw-strong)', fontSize: '12px', color: 'var(--c-text)' }}>지금은 AI를 쓸 수 없어요. 직접 검색으로 추가할 수 있어요.</span>}
        </div>
      </form>

      {/* 직접 검색 패널: 버튼 바로 아래. 고르면 카드 목록 맨 위에 추가 */}
      {manual.open && (
        <div style={{ background: 'var(--c-shade)', borderRadius: '12px', padding: '12px', marginBottom: '16px' }}>
          <form onSubmit={e => { e.preventDefault(); runSearch(manual.query, results => setManual(m => ({ ...m, results })), loading => setManual(m => ({ ...m, loading }))) }}
            style={{ display: 'flex', gap: '6px', marginBottom: manual.results ? '8px' : 0, maxWidth: '480px' }}>
            <input value={manual.query} onChange={e => setManual(m => ({ ...m, query: e.target.value }))} maxLength={100}
              placeholder="예) 성수동 어니언" aria-label="직접 검색으로 추가할 장소" style={{ ...field, marginTop: 0, flex: 1 }} />
            <button type="submit" className="btn btn-dark" disabled={manual.loading || !manual.query.trim()} style={small}>
              {manual.loading ? '검색 중…' : 'Google 검색'}
            </button>
          </form>
          {manual.results?.length > 0 && candidateList(manual.results, '고르면 아래 목록 맨 위에 추가돼요', addManual, null, 'manual-add')}
        </div>
      )}

      {summary && (
        <p style={{ fontSize: '12px', color: 'var(--c-sub2)', marginBottom: '8px' }}>
          마지막 추출: {summary.count}곳 · {(summary.elapsedMs / 1000).toFixed(1)}초
          {summary.overallRegion && ` · 글 전체 지역: ${summary.overallRegion}`}
        </p>
      )}

      {cards.map((card, idx) => {
        const { uid, item, pick, search, touched } = card
        const conf = CONFIDENCE[item.confidence] || CONFIDENCE.LOW
        const c = pick.candidate
        const regionHint = c && touched.region && c.suggestedRegionId && String(c.suggestedRegionId) !== String(pick.regionId)
        const categoryHint = c && touched.category && c.suggestedCategory && c.suggestedCategory !== pick.category
        return (
          <div key={uid} ref={el => { cardRefs.current[uid] = el }} style={{ borderTop: '1px solid rgba(0,0,0,0.08)', padding: '16px 0', scrollMarginTop: '80px' }}>
            <div style={{ display: 'flex', alignItems: 'baseline', gap: '8px', flexWrap: 'wrap' }}>
              <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>{idx + 1}</span>
              <strong style={{ fontSize: '16px' }}>{item.name}</strong>
              <span style={{ fontSize: 'var(--fs-12)', fontWeight: 700, color: 'var(--c-white)', background: conf.color, padding: '2px 8px', borderRadius: '7px' }}>{conf.label}</span>
              {item.category && <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>{item.category}</span>}
              {item.region && <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>· {item.region}</span>}
            </div>
            {item.evidence && <p style={{ fontSize: '12px', color: 'var(--c-sub2)', margin: '4px 0 0' }}>“{item.evidence}”</p>}
            <p style={{ fontSize: '12px', color: 'var(--c-sub2)', margin: '4px 0 8px' }}>{conf.help}</p>
            {item.searchLimited && (
              <p style={{ fontWeight: 'var(--fw-strong)', fontSize: '12px', color: 'var(--c-text)', margin: '0 0 8px' }}>오늘 Google 검색 한도 때문에 일부만 검색했어요.</p>
            )}

            <>
                {item.candidates.length > 0 && candidateList(item.candidates, item.confidence === 'MANUAL' ? '고른 장소' : '후보',
                  cand => choose(uid, cand), c?.googlePlaceId, `pick-${uid}`)}
                {search.results?.length > 0 && candidateList(search.results, '검색 결과', cand => choose(uid, cand), c?.googlePlaceId, `pick-${uid}`)}

                {/* 이 장소를 다른 검색어로 다시 찾기 */}
                {item.confidence !== 'MANUAL' && (search.open ? (
                  <form onSubmit={e => { e.preventDefault(); runSearch(search.query, results => setSearch(uid, { results }), loading => setSearch(uid, { loading })) }}
                    style={{ display: 'flex', gap: '6px', marginBottom: '8px', maxWidth: '480px' }}>
                    <input value={search.query} onChange={e => setSearch(uid, { query: e.target.value })} maxLength={100}
                      placeholder="예) 성수동 어니언" aria-label={`${item.name} 다시 검색`} style={{ ...field, marginTop: 0, flex: 1 }} />
                    <button type="submit" className="btn btn-dark" disabled={search.loading || !search.query.trim()} style={small}>
                      {search.loading ? '검색 중…' : 'Google 검색'}
                    </button>
                  </form>
                ) : (
                  <button type="button" className="btn btn-outline-dark" style={{ ...small, marginBottom: '8px' }} onClick={() => setSearch(uid, { open: true })}>
                    이 장소 다시 검색
                  </button>
                ))}

                {/* 고른 장소 → 확정 정보 */}
                {c && (
                  <div style={{ background: 'var(--c-shade)', borderRadius: '12px', padding: '12px', display: 'grid', gap: '8px', maxWidth: '520px' }}>
                    <div style={{ border: '1px solid rgba(0,0,0,0.12)', background: 'var(--c-white)', padding: '8px 10px', fontSize: '12px', color: 'var(--c-sub2)' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', gap: '8px' }}>
                        <span>선택한 장소 (참고용, 저장하지 않음)</span>
                        <GoogleMapsAttribution />
                      </div>
                      <div style={{ marginTop: '4px' }}>Google 이름: <strong style={{ color: 'var(--c-text)' }}>{c.name}</strong></div>
                      <div>{c.address} · <a href={c.mapsUrl} target="_blank" rel="noopener noreferrer">지도에서 보기</a></div>
                    </div>
                    <label style={{ fontSize: '12px' }}>
                      장소 이름 (과팅 모임에 보이는 이름. 기본값은 {item.confidence === 'MANUAL' ? '검색어' : '글에서 뽑은 이름'}, 위 Google 이름을 보고 직접 고치세요)
                      <input value={pick.name} onChange={e => setPick(uid, { name: e.target.value })} maxLength={100} style={field} />
                    </label>
                    <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                      <label style={{ fontSize: '12px', flex: 1, minWidth: '160px' }}>
                        지역
                        <select value={pick.regionId} style={field}
                          onChange={e => updateCard(uid, cd => ({ ...cd, pick: { ...cd.pick, regionId: e.target.value }, touched: { ...cd.touched, region: true } }))}>
                          <option value="">골라 주세요</option>
                          {sidoList.map(sido => (
                            <optgroup key={sido} label={sidoShortName(regions, sido)}>
                              {regions.filter(r => r.sido === sido).map(r => <option key={r.regionId} value={r.regionId}>{regionOptionLabel(r)}</option>)}
                            </optgroup>
                          ))}
                        </select>
                      </label>
                      <label style={{ fontSize: '12px', flex: 1, minWidth: '120px' }}>
                        카테고리
                        <select value={pick.category} style={field}
                          onChange={e => updateCard(uid, cd => ({ ...cd, pick: { ...cd.pick, category: e.target.value }, touched: { ...cd.touched, category: true } }))}>
                          {PLACE_CATEGORIES.map(cat => <option key={cat.code} value={cat.code}>{cat.label}</option>)}
                        </select>
                      </label>
                    </div>
                    <label style={{ fontSize: '12px' }}>
                      설명 (선택, 장소 상세에 보임. 관리자가 직접 쓰는 글 · {pick.info.length}/500)
                      <textarea value={pick.info} onChange={e => setPick(uid, { info: e.target.value })} maxLength={500} rows={2}
                        placeholder="예) 창가 자리가 넓은 2층 카페" style={{ ...field, resize: 'vertical' }} />
                    </label>
                    {(regionHint || categoryHint) && (
                      <p style={{ fontSize: '12px', color: 'var(--c-sub1)', margin: 0 }}>
                        직접 고른 값을 유지했어요. 이 장소의 추천:
                        {regionHint && ` 지역 ${regionName(c.suggestedRegionId) || ''}`}
                        {categoryHint && ` 카테고리 ${placeCategoryLabel(c.suggestedCategory)}`}
                        {' '}
                        <button type="button" className="btn btn-outline-dark" style={{ ...small, padding: '2px 8px' }}
                          onClick={() => updateCard(uid, cd => applyCandidate({ ...cd, touched: { region: false, category: false } }, c))}>
                          추천값으로
                        </button>
                      </p>
                    )}
                    {!c.suggestedRegionId && (
                      <p style={{ fontSize: '12px', color: 'var(--c-sub1)', margin: 0 }}>주소에서 지역을 찾지 못했어요. 직접 골라 주세요.</p>
                    )}
                    {c.lodging && (
                      <p style={{ fontWeight: 'var(--fw-strong)', fontSize: '12px', color: 'var(--c-text)', margin: 0 }}>Google 유형이 숙박이에요. 숙박업소는 등록하지 마세요.</p>
                    )}
                    {c.registeredPlaceId && (
                      <p style={{ fontSize: '12px', color: 'var(--c-sub2)', margin: 0 }}>이미 등록된 장소예요. 확정하면 기존 장소를 그대로 써요 (이름·지역은 바뀌지 않음).</p>
                    )}
                    <label style={{ fontSize: '13px', display: 'flex', gap: '6px', alignItems: 'center' }}>
                      <input type="checkbox" checked={pick.publicConfirmed} onChange={e => setPick(uid, { publicConfirmed: e.target.checked })} />
                      공개 장소예요 (숙박업소·개인 공간 아님)
                    </label>
                    <div style={{ display: 'flex', gap: '6px' }}>
                      <button type="button" className="btn btn-outline-dark" style={small}
                        onClick={() => setPick(uid, { candidate: null, publicConfirmed: false })}>선택 해제</button>
                      {item.confidence === 'MANUAL' && (
                        <button type="button" className="btn btn-outline-dark" style={small}
                          onClick={() => setCards(cs => cs.filter(x => x.uid !== uid))}>목록에서 빼기</button>
                      )}
                    </div>
                  </div>
                )}
            </>
          </div>
        )
      })}

      {cards.length > 0 && (
        <div style={{ borderTop: '1px solid rgba(0,0,0,0.08)', paddingTop: '16px', display: 'flex', gap: '12px', alignItems: 'center', flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-dark" disabled={confirming || selected.length === 0} onClick={confirm} style={{ fontSize: '12px' }}>
            {confirming ? '등록 중…' : `선택한 ${selected.length}곳 확정`}
          </button>
          {confirmError
            ? <span role="alert" style={{ fontSize: '12px', color: 'var(--c-danger)' }}>{confirmError}</span>
            : <span style={{ fontSize: '12px', color: 'var(--c-sub2)' }}>확정하면 장소 관리에 추가돼요. Google 이름·주소는 저장하지 않아요.</span>}
        </div>
      )}
    </section>
  )
}
