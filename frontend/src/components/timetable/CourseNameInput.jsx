import { useEffect, useId, useRef, useState } from 'react'
import { searchCatalogCourses } from '../../api/axios'
import { courseInfo, nameKey, timesText } from '../../utils/timetableCatalog'

export const SEARCH_DELAY = 300          // 입력이 멈춘 뒤 (ms)
export const LIMIT_PAUSE = 60_000        // 429면 이만큼 찾지 않음 (서버 한도가 1분 단위)
const MIN_LENGTH = 2                     // 공백을 뺀 글자 수 (서버와 같음)

/**
 * 과목 이름 칸 + 자동완성 (U4-6, SPEC 7-6). 같은 학교·학기에서 찾고, 고르면 onPick(과목)
 * - 실패·한도 초과(429)는 알리지 않고 목록만 안 보임. 직접 입력은 그대로
 * - 키보드: 위·아래로 고르고 Enter로 넣기, Esc는 목록만 닫음. 한글 조합 중 Enter는 무시
 */
export default function CourseNameInput({ id, year, term, value, onChange, onPick }) {
  const [items, setItems] = useState([])
  const [active, setActive] = useState(-1)
  const listId = useId()
  const timer = useRef(0)
  const seq = useRef(0)                  // 늦게 온 옛 응답은 버림
  const cache = useRef(new Map())
  const pausedUntil = useRef(0)
  useEffect(() => () => { clearTimeout(timer.current); seq.current++ }, [])

  const close = () => { clearTimeout(timer.current); seq.current++; setItems([]); setActive(-1) }
  const show = (list) => { setItems(list); setActive(-1) }

  const search = async (key, name) => {
    if (cache.current.has(key)) { show(cache.current.get(key)); return }
    if (Date.now() < pausedUntil.current) { show([]); return }
    const mine = ++seq.current
    try {
      const { data } = await searchCatalogCourses(year, term, name)
      cache.current.set(key, data.courses)
      if (seq.current === mine) show(data.courses)
    } catch (err) {
      if (err.response?.status === 429) pausedUntil.current = Date.now() + LIMIT_PAUSE
      if (seq.current === mine) show([])
    }
  }

  const type = (name) => {
    onChange(name)
    clearTimeout(timer.current)
    seq.current++
    const key = nameKey(name)
    if ([...key].length < MIN_LENGTH) { show([]); return }
    timer.current = setTimeout(() => search(key, name.trim()), SEARCH_DELAY)
  }
  const pick = (course) => { close(); onPick(course) }

  const move = (index) => {
    setActive(index)
    document.getElementById(`${listId}-${index}`)?.scrollIntoView?.({ block: 'nearest' })
  }
  const onKeyDown = (e) => {
    if (e.nativeEvent.isComposing || items.length === 0) return
    if (e.key === 'ArrowDown') { e.preventDefault(); move((active + 1) % items.length) }
    else if (e.key === 'ArrowUp') { e.preventDefault(); move(active <= 0 ? items.length - 1 : active - 1) }
    else if (e.key === 'Enter' && active >= 0) { e.preventDefault(); pick(items[active]) }
    else if (e.key === 'Escape') { e.stopPropagation(); close() }
  }

  const open = items.length > 0
  return (
    <div className="ts-suggest">
      <input id={id} value={value} maxLength={50} placeholder="예: 자료구조" autoComplete="off" role="combobox" aria-autocomplete="list"
        aria-expanded={open} aria-controls={open ? listId : undefined} aria-activedescendant={active >= 0 ? `${listId}-${active}` : undefined}
        onChange={e => type(e.target.value)} onKeyDown={onKeyDown} onBlur={close} />
      {open && (
        // 누를 때 이름 칸의 포커스가 빠지면 목록이 먼저 닫히므로 막음
        <ul id={listId} role="listbox" aria-label="과목 찾기 결과" className="ts-options" onMouseDown={e => e.preventDefault()}>
          {items.map((c, i) => (
            <li key={c.key} id={`${listId}-${i}`} role="option" aria-selected={i === active} onClick={() => pick(c)}>
              <strong>{c.name}</strong>
              <span>{timesText(c.times)}</span>
              {courseInfo(c) && <span>{courseInfo(c)}</span>}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
