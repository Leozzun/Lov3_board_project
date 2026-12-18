import { useEffect, useId, useRef, useState } from 'react'
import { getMyDepartments } from '../../api/axios'

const MIN_LENGTH = 2        // 공백을 뺀 글자 수
const MAX_ITEMS = 20

// 비교용: 전각·공백·가운뎃점·괄호 무시, 소문자, 끝의 학과·과·학부·부·전공 하나 뗌 (서버 DepartmentKey와 비슷하게, 찾기에만 씀)
export const deptSearchKey = (name) => {
  const k = (name || '').normalize('NFKC').replace(/[\s\p{Z}\p{Cc}\p{Cf}·・()（）]+/gu, '').toLowerCase()
  return k.replace(/(학과|학부|전공|과|부)$/u, '') || k
}

// 같은 학교 목록은 화면마다 다시 받지 않음 (학교를 바꾸면 새로고침 전까지 옛 목록일 수 있지만 서버가 저장할 때 다시 확인)
let cached = null
export const loadDepartments = () => {
  if (!cached) cached = Promise.resolve().then(() => getMyDepartments()).then(r => r.data).catch(() => { cached = null; return null })
  return cached
}
export const clearDepartmentCache = () => { cached = null }

/**
 * 학과 입력칸 + 내 학교 학과 목록 (U4-7, SPEC 2-6). 프로필 학교 인증 칸·과팅 신청에서 씀
 * - value = { name, departmentId }. 목록에서 고르면 공식 이름 + 번호, 글자를 고치면 번호가 빠지고 직접 입력
 * - 2글자부터 목록에서 찾음(최대 20개), 마지막 줄은 "직접 입력". 목록을 못 받으면 그냥 입력칸
 * - 키보드: 위·아래로 고르고 Enter, Esc는 목록만 닫음. 한글 조합 중 Enter는 무시. 아래 공간이 모자라면 위로 펼침
 */
export default function DepartmentInput({ id, value, onChange, required = false, placeholder = '예: 컴퓨터공학과' }) {
  const [data, setData] = useState(null)        // { departments, source }
  const [items, setItems] = useState([])
  const [active, setActive] = useState(-1)
  const [place, setPlace] = useState({ up: false, maxHeight: undefined })
  const listId = useId()
  const box = useRef(null)
  const name = value?.name ?? ''
  const picked = value?.departmentId != null

  useEffect(() => { let alive = true; loadDepartments().then(d => { if (alive) setData(d) }); return () => { alive = false } }, [])

  const close = () => { setItems([]); setActive(-1) }
  const find = (text) => {
    const key = deptSearchKey(text)
    if (!data?.departments?.length || [...key].length < MIN_LENGTH) return []
    const hits = data.departments.filter(d => deptSearchKey(d.departmentName).includes(key))
    hits.sort((a, b) => Number(!deptSearchKey(a.departmentName).startsWith(key)) - Number(!deptSearchKey(b.departmentName).startsWith(key)))
    return hits.slice(0, MAX_ITEMS)
  }
  // 펼칠 자리: 화면과 스크롤되는 부모(창 안의 시트 등) 중 좁은 쪽 기준으로 아래·위 중 넓은 쪽, 높이는 그 안에 맞춤
  const openWith = (list) => {
    if (list.length && box.current) {
      const r = box.current.getBoundingClientRect()
      let top = 0, bottom = window.innerHeight
      for (let el = box.current.parentElement; el && el !== document.body; el = el.parentElement) {
        if (/(auto|scroll|hidden)/.test(getComputedStyle(el).overflowY)) {
          const b = el.getBoundingClientRect(); top = Math.max(top, b.top); bottom = Math.min(bottom, b.bottom); break
        }
      }
      const below = bottom - r.bottom - 8, above = r.top - top - 8
      const up = below < 220 && above > below
      setPlace({ up, maxHeight: Math.max(120, Math.min(264, up ? above : below)) })
    }
    setItems(list); setActive(-1)
  }
  const type = (text) => { onChange({ name: text, departmentId: null }); openWith(find(text)) }
  const pick = (d) => { close(); onChange({ name: d.departmentName, departmentId: d.departmentId }) }

  const options = items.length ? [...items, null] : []     // null = 직접 입력
  const choose = (o) => (o ? pick(o) : close())
  const move = (i) => { setActive(i); document.getElementById(`${listId}-${i}`)?.scrollIntoView?.({ block: 'nearest' }) }
  const onKeyDown = (e) => {
    if (e.nativeEvent.isComposing || options.length === 0) return
    if (e.key === 'ArrowDown') { e.preventDefault(); move((active + 1) % options.length) }
    else if (e.key === 'ArrowUp') { e.preventDefault(); move(active <= 0 ? options.length - 1 : active - 1) }
    else if (e.key === 'Enter' && active >= 0) { e.preventDefault(); choose(options[active]) }
    else if (e.key === 'Escape') { e.stopPropagation(); close() }
  }

  const hasList = !!data?.departments?.length
  const open = options.length > 0
  return (
    <>
    <div className="ts-suggest" ref={box}>
      <input id={id} value={name} maxLength={50} placeholder={placeholder} autoComplete="off" required={required}
        role={hasList ? 'combobox' : undefined} aria-autocomplete={hasList ? 'list' : undefined}
        aria-expanded={hasList ? open : undefined} aria-controls={open ? listId : undefined}
        aria-activedescendant={active >= 0 ? `${listId}-${active}` : undefined}
        onChange={e => type(e.target.value)} onKeyDown={onKeyDown} onBlur={close} onFocus={() => { if (!picked) openWith(find(name)) }} />
      {open && (
        <ul id={listId} role="listbox" aria-label="학과 찾기 결과" className={`ts-options${place.up ? ' up' : ''}`} style={{ maxHeight: place.maxHeight }} onMouseDown={e => e.preventDefault()}>
          {options.map((d, i) => d ? (
            <li key={d.departmentId} id={`${listId}-${i}`} role="option" aria-selected={i === active} onClick={() => pick(d)}>
              <strong>{d.departmentName}</strong>
            </li>
          ) : (
            <li key="direct" id={`${listId}-${i}`} role="option" aria-selected={i === active} className="dept-direct" onClick={close}>
              ‘{name.trim()}’ 직접 입력
            </li>
          ))}
        </ul>
      )}
    </div>
      {hasList && name.trim() !== '' && (
        <span className="dept-note">{picked ? '✓ 학과 목록에서 골랐어요' : '직접 입력한 학과예요. 목록에서 고르면 같은 과 사람과 더 잘 묶여요'}</span>
      )}
      {data?.source && <span className="dept-note">학과 목록 출처: {data.source}</span>}
    </>
  )
}
