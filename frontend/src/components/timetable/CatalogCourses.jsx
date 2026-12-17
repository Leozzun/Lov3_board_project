import { useEffect, useState } from 'react'
import { getCatalogCourses, addTimetableCourses } from '../../api/axios'
import { hhmm, overlapsOthers } from '../../utils/timetable'
import { courseInfo, nameKey, timesText } from '../../utils/timetableCatalog'
import CatalogEmpty from './CatalogEmpty'

/**
 * 우리 과 과목 (U4-6, SPEC 7-6): 이름으로 거르기 + 여러 개 체크 + 겹침 경고 → "N과목 넣기"
 * - 목록은 한 번만 불러오고 검색은 받은 목록 안에서만 (호출 한도에 안 걸리게)
 * - 겹침: 내 시간표와, 또 같이 고른 과목끼리. 막지 않고 알려 줌 (직접 추가와 같음)
 * - 학점을 모르는 과목은 서버가 3학점으로 넣음 → onAdded로 이름을 넘겨 결과에서 알려 줌
 */
export default function CatalogCourses({ year, term, existingCourses, onAdded, onClose }) {
  const [list, setList] = useState(null)          // { department, courses }
  const [query, setQuery] = useState('')
  const [picked, setPicked] = useState(() => new Set())
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const load = () => {
    setError('')
    getCatalogCourses(year, term).then(r => setList(r.data)).catch(err => setError(err.response?.data?.message || '과목을 불러오지 못했어요.'))
  }
  useEffect(load, [year, term])

  if (!list) return (
    <>
      {error ? <p role="alert" className="ui-error">{error}</p> : <p className="ui-meta">불러오는 중</p>}
      <div className="ts-actions">
        <span className="ts-gap" />
        <button type="button" className="ui-btn soft" onClick={onClose}>닫기</button>
        {error && <button type="button" className="ui-btn primary" onClick={load}>다시 불러오기</button>}
      </div>
    </>
  )
  if (!list.department || list.courses.length === 0) return <CatalogEmpty department={list.department} onClose={onClose} />

  const existing = new Set(existingCourses.map(c => nameKey(c.name)))
  const shown = list.courses.filter(c => nameKey(c.name).includes(nameKey(query)))
  const chosen = list.courses.filter(c => picked.has(c.key))
  const overlaps = (c) => overlapsOthers(c.times, [...existingCourses, ...chosen.map(o => ({ ...o, courseId: o.key }))], c.key)
  const anyOverlap = chosen.some(overlaps)
  const toggle = (key) => setPicked(s => { const n = new Set(s); if (!n.delete(key)) n.add(key); return n })

  const add = async () => {
    setBusy(true)
    setError('')
    try {
      await addTimetableCourses(year, term, {
        source: 'CATALOG',
        courses: chosen.map(c => ({
          name: c.name, professor: c.professor, room: c.room, credit: c.credit, major: false,
          times: c.times.map(t => ({ dayOfWeek: t.dayOfWeek, startTime: hhmm(t.startTime), endTime: hhmm(t.endTime) })),
        })),
      })
      onAdded({ added: chosen.length, skipped: [], overlaps: [], creditUnknown: chosen.filter(c => c.credit == null).map(c => c.name) })
    } catch (err) {
      setError(err.response?.data?.message || '넣지 못했어요.')
      setBusy(false)
    }
  }

  return (
    <>
      <div className="form-group ts-search">
        <label className="sr-only" htmlFor="catalog-query">과목 이름으로 찾기</label>
        <input id="catalog-query" type="search" value={query} maxLength={50} placeholder="과목 이름으로 찾기" autoComplete="off" onChange={e => setQuery(e.target.value)} />
      </div>
      {shown.length === 0 ? (
        <p className="ts-none">찾는 과목이 우리 과 목록에 없어요. 직접 추가에서 이름을 적으면 우리 학교 과목도 찾아 줘요.</p>
      ) : (
        <ul className="ts-list">
          {shown.map(c => (
            <li key={c.key}>
              <label className={`ui-card sm ts-check-item${picked.has(c.key) ? ' on' : ''}`}>
                <input type="checkbox" checked={picked.has(c.key)} disabled={busy} onChange={() => toggle(c.key)} />
                <span className="ts-course">
                  <span className="ts-head">
                    <strong>{c.name}</strong>
                    {c.official && <span className="ui-badge free">학과 등록</span>}
                    {existing.has(nameKey(c.name)) && <span className="ui-badge class">이미 있어요</span>}
                  </span>
                  <span>{timesText(c.times)}</span>
                  {courseInfo(c) && <span>{courseInfo(c)}</span>}
                  {picked.has(c.key) && overlaps(c) && <span className="ts-overlap">⚠ 시간이 겹쳐요</span>}
                </span>
              </label>
            </li>
          ))}
        </ul>
      )}
      <div className="ts-foot">
        {anyOverlap && <p role="status" className="ts-overlap">⚠ 시간이 겹치는 과목이 있어요 (넣을 수는 있어요)</p>}
        {error && <p role="alert" className="ui-error">{error}</p>}
        <div className="ts-actions">
          <span className="ts-gap" />
          <button type="button" className="ui-btn soft" onClick={onClose} disabled={busy}>닫기</button>
          <button type="button" className="ui-btn primary" onClick={add} disabled={busy || chosen.length === 0}>{busy ? '넣는 중' : chosen.length ? `${chosen.length}과목 넣기` : '과목 넣기'}</button>
        </div>
      </div>
    </>
  )
}
