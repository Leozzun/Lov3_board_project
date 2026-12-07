import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  adminPingAi, adminGetGoogleStatus, adminExtractPlaces, adminSearchGooglePlaces, adminConfirmPlaces, getRegions,
} from '../../api/axios'
import GoogleMapsAttribution from '../place/GoogleMapsAttribution'

const CATEGORIES = [
  { code: 'CAFE', label: '카페' },
  { code: 'FOOD', label: '식당' },
  { code: 'BAR', label: '술집' },
  { code: 'CULTURE', label: '전시·문화' },
  { code: 'ATTRACTION', label: '관광·산책' },
  { code: 'ETC', label: '기타' },
]

const CONFIDENCE = {
  HIGH: { label: '확실', color: '#1a7f37', help: '1위 후보를 미리 골라 뒀어요. 확인만 하세요.' },
  MEDIUM: { label: '후보 중 선택', color: '#9a6700', help: '주소와 지도를 보고 맞는 곳을 고르세요.' },
  LOW: { label: '직접 검색', color: '#cf222e', help: '맞는 후보가 없을 수 있어요. 직접 검색하세요.' },
  NOT_FOUND: { label: '못 찾음', color: '#cf222e', help: '검색 결과가 없어요. 이름을 바꿔 직접 검색하세요.' },
  MANUAL: { label: '직접 추가', color: '#57606a', help: '검색해서 장소를 고르세요.' },
}

const MAX_TEXT = 6000

// 점수(0~1) → 쉬운 표시. 기준은 서버 신뢰도와 같음 (높음 ≥ 0.85, 보통 ≥ 0.60)
const scoreLevel = (score) => score >= 0.85 ? { label: '높음', color: '#1a7f37' }
  : score >= 0.6 ? { label: '보통', color: '#9a6700' } : { label: '낮음', color: '#cf222e' }

const emptyPick = (name) => ({ candidate: null, name, regionId: '', category: 'ETC', publicConfirmed: false, done: null })

/**
 * 관리자: AI 장소 추출 → 후보 확인 → 확정 (확정한 장소는 장소 탭에 바로 추가)
 * - 이름 기본값은 글에서 뽑은 이름 (Google 이름은 저장하지 않음)
 * - 후보 이름·주소는 Google 데이터 → 같은 상자 안에 "Google Maps" 출처 표시
 * - AI를 못 써도 "직접 검색으로 추가"는 사용 가능 (Google 키가 있으면)
 */
export default function PlaceExtractor({ showToast }) {
  const [ai, setAi] = useState(null)              // /admin/ai/ping 결과
  const [google, setGoogle] = useState(null)      // /admin/places/google-status 결과
  const [regions, setRegions] = useState([])
  const [text, setText] = useState('')
  const [extracting, setExtracting] = useState(false)
  const [result, setResult] = useState(null)      // { overallRegion, elapsedMs, items }
  const [picks, setPicks] = useState([])          // 항목별 선택 상태 (items와 같은 순서)
  const [searches, setSearches] = useState([])    // 항목별 직접 검색 { open, query, results, loading }
  const [confirming, setConfirming] = useState(false)

  const loadStatus = async () => {
    const [aiRes, googleRes] = await Promise.allSettled([adminPingAi(), adminGetGoogleStatus()])
    setAi(aiRes.status === 'fulfilled' ? aiRes.value.data : { ok: false, message: 'FAILED' })
    setGoogle(googleRes.status === 'fulfilled' ? googleRes.value.data : null)
  }

  useEffect(() => {
    loadStatus()
    getRegions().then(r => setRegions(r.data))
  }, [])

  const setPick = (i, patch) => setPicks(p => p.map((x, idx) => idx === i ? { ...x, ...patch } : x))
  const setSearch = (i, patch) => setSearches(s => s.map((x, idx) => idx === i ? { ...x, ...patch } : x))

  const choose = (i, candidate) => setPick(i, {
    candidate,
    regionId: candidate.suggestedRegionId ?? '',
    category: candidate.suggestedCategory || 'ETC',
    publicConfirmed: false,
  })

  const extract = async (e) => {
    e.preventDefault()
    if (!text.trim()) return
    setExtracting(true)
    try {
      const { data } = await adminExtractPlaces(text)
      setResult(data)
      setPicks(data.items.map(item => {
        const pick = emptyPick(item.name)
        if (item.confidence === 'HIGH' && item.candidates.length > 0) {
          const c = item.candidates[0]
          return { ...pick, candidate: c, regionId: c.suggestedRegionId ?? '', category: c.suggestedCategory || 'ETC' }
        }
        return pick
      }))
      setSearches(data.items.map(item => ({
        open: item.confidence === 'LOW' || item.confidence === 'NOT_FOUND',
        query: [item.region, item.name].filter(Boolean).join(' '),
        results: null, loading: false,
      })))
      if (data.items.length === 0) showToast('글에서 장소를 찾지 못했어요')
    } catch (err) {
      showToast(err.response?.data?.message || '장소 추출에 실패했어요')
    } finally {
      setExtracting(false)
      loadStatus()
    }
  }

  // AI 없이 검색으로 한 곳 추가 (AI를 못 쓸 때, 글에 없던 장소)
  const addManual = () => {
    const item = { name: '', region: '', category: '', evidence: '', confidence: 'MANUAL', searchLimited: false, candidates: [] }
    setResult(r => r ? { ...r, items: [...r.items, item] } : { overallRegion: '', elapsedMs: 0, items: [item] })
    setPicks(p => [...p, emptyPick('')])
    setSearches(s => [...s, { open: true, query: '', results: null, loading: false }])
  }

  const search = async (i) => {
    const query = searches[i].query.trim()
    if (!query) return
    setSearch(i, { loading: true })
    try {
      const { data } = await adminSearchGooglePlaces(query)
      setSearch(i, { results: data })
      if (!picks[i].name) setPick(i, { name: query })      // 직접 추가는 검색어를 이름 기본값으로
      if (data.length === 0) showToast('검색 결과가 없어요')
    } catch (err) {
      showToast(err.response?.data?.message || '검색에 실패했어요')
    } finally {
      setSearch(i, { loading: false })
      loadStatus()
    }
  }

  const selected = picks.map((p, i) => ({ ...p, i })).filter(p => p.candidate && !p.done)

  const confirm = async () => {
    const missing = selected.find(p => !p.name.trim() || !p.regionId || !p.publicConfirmed)
    if (missing) {
      showToast(`${missing.i + 1}번: 이름·지역을 넣고 "공개 장소예요"를 체크해 주세요`)
      return
    }
    if (!window.confirm(`${selected.length}곳을 장소 탭에 등록할까요?`)) return
    setConfirming(true)
    try {
      const { data } = await adminConfirmPlaces(selected.map(p => ({
        googlePlaceId: p.candidate.googlePlaceId,
        placeName: p.name.trim(),
        regionId: Number(p.regionId),
        placeCategory: p.category,
        publicConfirmed: p.publicConfirmed,
      })))
      const byId = Object.fromEntries(data.map(r => [r.googlePlaceId, r]))
      setPicks(prev => prev.map(p => p.candidate && !p.done && byId[p.candidate.googlePlaceId]
        ? { ...p, done: byId[p.candidate.googlePlaceId] } : p))
      const created = data.filter(r => r.created).length
      showToast(`${data.length}곳 등록 (새로 ${created}곳, 이미 있던 장소 ${data.length - created}곳)`)
    } catch (err) {
      showToast(err.response?.data?.message || '확정에 실패했어요')
    } finally {
      setConfirming(false)
    }
  }

  const small = { fontSize: '11px', padding: '6px 10px' }
  const field = { display: 'block', width: '100%', boxSizing: 'border-box', marginTop: '4px', padding: '8px', fontSize: '14px', border: '1px solid #d0d7de', background: '#fff' }
  const sidoList = [...new Set(regions.map(r => r.sido))]
  const aiCount = ai?.todayCounts?.PLACE_EXTRACT ?? 0
  const aiLimit = ai?.limits?.PLACE_EXTRACT

  return (
    <section style={{ marginTop: '80px' }}>
      <h2 style={{ fontSize: '20px', fontWeight: '800', marginBottom: '8px' }}>AI 장소 추출</h2>
      <p style={{ fontSize: '13px', color: '#a0a0a0', marginBottom: '16px' }}>
        인스타 캡션·블로그 글·메모를 붙여넣으면 AI가 장소를 뽑고 Google에서 찾아요. 확정한 장소는 장소 탭에 바로 추가돼요.
      </p>

      {/* 상태: AI 연결, 오늘 사용량 */}
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px 16px', alignItems: 'center', fontSize: '12px', padding: '10px 12px', background: '#f6f8fa', marginBottom: '16px' }}>
        {ai === null ? <span>상태 확인 중…</span> : (
          <>
            <span style={{ fontWeight: 700, color: ai.ok ? '#1a7f37' : '#cf222e' }}>
              AI {ai.ok ? '연결됨' : `사용 불가 (${ai.message})`}
            </span>
            {ai.ok && <span style={{ color: '#57606a' }}>모델 {ai.models?.place_extract || '설정 없음'}</span>}
            <span>오늘 장소 추출 {aiCount}{aiLimit != null && ` / ${aiLimit}`}</span>
          </>
        )}
        {google && (
          <span style={{ color: google.configured ? '#0a0a0a' : '#cf222e' }}>
            {google.configured ? `Google 검색 ${google.textSearchCount} / ${google.textSearchLimit}` : 'Google 키 없음'}
          </span>
        )}
        <button type="button" className="btn btn-outline-dark" style={small} onClick={loadStatus}>다시 확인</button>
      </div>

      <form onSubmit={extract} style={{ marginBottom: '16px' }}>
        <textarea value={text} onChange={e => setText(e.target.value)} maxLength={MAX_TEXT} rows={5}
          placeholder="예) 성수동 카페 어니언 갔다가 서울숲 산책하고 저녁은 을지로 노가리골목" aria-label="장소를 뽑을 글"
          style={{ ...field, marginTop: 0, padding: '10px', resize: 'vertical' }} />
        <div style={{ display: 'flex', gap: '8px', alignItems: 'center', marginTop: '8px', flexWrap: 'wrap' }}>
          <button type="submit" className="btn btn-dark" disabled={extracting || !text.trim() || ai?.ok === false || google?.configured === false}
            style={{ fontSize: '12px' }}>
            {extracting ? '뽑는 중… (최대 30초)' : '장소 뽑기'}
          </button>
          <button type="button" className="btn btn-outline-dark" disabled={google?.configured === false} onClick={addManual} style={{ fontSize: '12px' }}>
            직접 검색으로 추가
          </button>
          <span style={{ fontSize: '12px', color: '#a0a0a0' }}>{text.length} / {MAX_TEXT}</span>
          {ai?.ok === false && <span style={{ fontSize: '12px', color: '#cf222e' }}>지금은 AI를 쓸 수 없어요. 직접 검색으로 추가할 수 있어요.</span>}
        </div>
      </form>

      {result && (
        <>
          {result.elapsedMs > 0 && (
            <p style={{ fontSize: '12px', color: '#a0a0a0', marginBottom: '8px' }}>
              {result.items.filter(it => it.confidence !== 'MANUAL').length}곳 · {(result.elapsedMs / 1000).toFixed(1)}초
              {result.overallRegion && ` · 글 전체 지역: ${result.overallRegion}`}
            </p>
          )}

          {result.items.map((item, i) => {
            const pick = picks[i]
            const s = searches[i]
            const conf = CONFIDENCE[item.confidence] || CONFIDENCE.LOW
            const lists = [item.candidates, s?.results].filter(l => l && l.length > 0)
            return (
              <div key={i} style={{ borderTop: '2px solid #0a0a0a', padding: '16px 0' }}>
                <div style={{ display: 'flex', alignItems: 'baseline', gap: '8px', flexWrap: 'wrap' }}>
                  <span style={{ fontSize: '12px', color: '#a0a0a0' }}>{i + 1}</span>
                  <strong style={{ fontSize: '16px' }}>{item.name || '직접 추가'}</strong>
                  <span style={{ fontSize: '11px', fontWeight: 700, color: '#fff', background: conf.color, padding: '2px 6px' }}>{conf.label}</span>
                  {item.category && <span style={{ fontSize: '12px', color: '#57606a' }}>{item.category}</span>}
                  {item.region && <span style={{ fontSize: '12px', color: '#57606a' }}>· {item.region}</span>}
                </div>
                {item.evidence && <p style={{ fontSize: '12px', color: '#57606a', margin: '4px 0 0' }}>“{item.evidence}”</p>}
                <p style={{ fontSize: '12px', color: '#a0a0a0', margin: '4px 0 8px' }}>{conf.help}</p>
                {item.searchLimited && (
                  <p style={{ fontSize: '12px', color: '#cf222e', margin: '0 0 8px' }}>오늘 Google 검색 한도 때문에 일부만 검색했어요.</p>
                )}

                {pick?.done ? (
                  <p style={{ fontSize: '13px', color: '#1a7f37' }}>
                    등록됨: {pick.done.placeName} ({pick.done.created ? '새로 등록' : '이미 있던 장소'}) · <Link to="/places">장소 탭에서 보기</Link>
                  </p>
                ) : (
                  <>
                    {/* 후보 (Google 데이터 → 출처 표시) */}
                    {lists.map((list, li) => (
                      <div key={li} style={{ border: '1px solid #d0d7de', padding: '8px 12px', marginBottom: '8px' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '4px' }}>
                          <span style={{ fontSize: '11px', color: '#57606a' }}>{li === 0 && item.candidates.length > 0 ? '후보' : '검색 결과'}</span>
                          <GoogleMapsAttribution />
                        </div>
                        {list.map(c => {
                          const chosen = pick?.candidate?.googlePlaceId === c.googlePlaceId
                          const level = c.score != null ? scoreLevel(c.score) : null
                          return (
                            <label key={c.googlePlaceId} style={{ display: 'flex', gap: '8px', alignItems: 'flex-start', padding: '8px 0', borderTop: '1px solid #f0f0f0', cursor: 'pointer' }}>
                              <input type="radio" name={`pick-${i}`} checked={chosen} onChange={() => choose(i, c)} style={{ marginTop: '4px' }} />
                              <div style={{ flex: 1, minWidth: 0 }}>
                                <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
                                  <span style={{ fontSize: '14px', fontWeight: chosen ? 700 : 400 }}>{c.name}</span>
                                  {level && (
                                    <span title={`점수 ${c.score.toFixed(2)}`} style={{ display: 'inline-flex', alignItems: 'center', gap: '4px', fontSize: '11px', color: level.color }}>
                                      <span style={{ width: '48px', height: '6px', background: '#eaeef2', display: 'inline-block' }}>
                                        <span style={{ display: 'block', height: '100%', width: `${Math.round(c.score * 100)}%`, background: level.color }} />
                                      </span>
                                      {level.label}
                                    </span>
                                  )}
                                  {c.registeredPlaceId && <span style={{ fontSize: '11px', color: '#57606a', border: '1px solid #d0d7de', padding: '0 4px' }}>이미 등록됨</span>}
                                  {c.lodging && <span style={{ fontSize: '11px', color: '#fff', background: '#cf222e', padding: '0 4px' }}>숙박</span>}
                                </div>
                                <div style={{ fontSize: '12px', color: '#57606a', marginTop: '2px' }}>
                                  {c.address}
                                  {' · '}
                                  <a href={c.mapsUrl} target="_blank" rel="noopener noreferrer" onClick={e => e.stopPropagation()}>지도에서 보기</a>
                                </div>
                              </div>
                            </label>
                          )
                        })}
                      </div>
                    ))}

                    {/* 직접 검색 */}
                    {s?.open ? (
                      <form onSubmit={e => { e.preventDefault(); search(i) }} style={{ display: 'flex', gap: '6px', marginBottom: '8px', maxWidth: '480px' }}>
                        <input value={s.query} onChange={e => setSearch(i, { query: e.target.value })} maxLength={100}
                          placeholder="예) 성수동 어니언" aria-label={`${i + 1}번 장소 직접 검색`} style={{ ...field, marginTop: 0, flex: 1 }} />
                        <button type="submit" className="btn btn-dark" disabled={s.loading || !s.query.trim()} style={small}>
                          {s.loading ? '검색 중…' : 'Google 검색'}
                        </button>
                      </form>
                    ) : (
                      <button type="button" className="btn btn-outline-dark" style={{ ...small, marginBottom: '8px' }} onClick={() => setSearch(i, { open: true })}>
                        다른 장소 직접 검색
                      </button>
                    )}

                    {/* 고른 후보 → 확정 정보 */}
                    {pick?.candidate && (
                      <div style={{ background: '#f6f8fa', padding: '12px', display: 'grid', gap: '8px', maxWidth: '480px' }}>
                        <label style={{ fontSize: '12px' }}>
                          장소 이름 (장소 탭에 보이는 이름, 글에서 뽑은 이름이 기본값)
                          <input value={pick.name} onChange={e => setPick(i, { name: e.target.value })} maxLength={100} style={field} />
                        </label>
                        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                          <label style={{ fontSize: '12px', flex: 1, minWidth: '160px' }}>
                            지역
                            <select value={pick.regionId} onChange={e => setPick(i, { regionId: e.target.value })} style={field}>
                              <option value="">골라 주세요</option>
                              {sidoList.map(sido => (
                                <optgroup key={sido} label={sido}>
                                  {regions.filter(r => r.sido === sido).map(r => <option key={r.regionId} value={r.regionId}>{r.sigungu}</option>)}
                                </optgroup>
                              ))}
                            </select>
                          </label>
                          <label style={{ fontSize: '12px', flex: 1, minWidth: '120px' }}>
                            카테고리
                            <select value={pick.category} onChange={e => setPick(i, { category: e.target.value })} style={field}>
                              {CATEGORIES.map(c => <option key={c.code} value={c.code}>{c.label}</option>)}
                            </select>
                          </label>
                        </div>
                        {!pick.candidate.suggestedRegionId && (
                          <p style={{ fontSize: '12px', color: '#9a6700', margin: 0 }}>주소에서 지역을 찾지 못했어요. 직접 골라 주세요.</p>
                        )}
                        {pick.candidate.lodging && (
                          <p style={{ fontSize: '12px', color: '#cf222e', margin: 0 }}>Google 유형이 숙박이에요. 숙박업소는 등록하지 마세요.</p>
                        )}
                        {pick.candidate.registeredPlaceId && (
                          <p style={{ fontSize: '12px', color: '#57606a', margin: 0 }}>이미 등록된 장소예요. 확정하면 기존 장소를 그대로 써요 (이름·지역은 바뀌지 않음).</p>
                        )}
                        <label style={{ fontSize: '13px', display: 'flex', gap: '6px', alignItems: 'center' }}>
                          <input type="checkbox" checked={pick.publicConfirmed} onChange={e => setPick(i, { publicConfirmed: e.target.checked })} />
                          공개 장소예요 (숙박업소·개인 공간 아님)
                        </label>
                        <button type="button" className="btn btn-outline-dark" style={{ ...small, justifySelf: 'start' }}
                          onClick={() => setPick(i, { candidate: null, publicConfirmed: false })}>선택 해제</button>
                      </div>
                    )}
                  </>
                )}
              </div>
            )
          })}

          <div style={{ borderTop: '2px solid #0a0a0a', paddingTop: '16px', display: 'flex', gap: '12px', alignItems: 'center', flexWrap: 'wrap' }}>
            <button type="button" className="btn btn-dark" disabled={confirming || selected.length === 0} onClick={confirm} style={{ fontSize: '12px' }}>
              {confirming ? '등록 중…' : `선택한 ${selected.length}곳 확정`}
            </button>
            <span style={{ fontSize: '12px', color: '#a0a0a0' }}>확정하면 장소 탭에 추가돼요. Google 이름·주소는 저장하지 않아요.</span>
          </div>
        </>
      )}
    </section>
  )
}
