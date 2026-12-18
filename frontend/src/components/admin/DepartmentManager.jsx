import { useEffect, useState } from 'react'
import {
  adminGetDepartments, adminAddDepartment, adminUpdateDepartment, adminGetFreeTextDepartments, adminMergeDepartment,
} from '../../api/axios'
import { useConfirm } from '../ui/ConfirmDialog'

// 관리자: 한 학교의 학과 목록 (U4-7, SPEC 2-6)
// - 직접 입력 학과 합치기: 목록에 없는 이름을 회원 수 많은 순으로, 비슷한 목록 학과를 후보로. 합치면 같은 과로 보고 과목 목록·과팅에 바로 반영
// - 목록 학과: 추가·이름 바꾸기·숨김(지우지 않음)
// 회원 정보는 보이지 않음 (이름과 회원 수만)
const small = { fontSize: 'var(--fs-12)', padding: '6px 10px' }
const sub = { fontSize: 'var(--fs-12)', color: 'var(--c-sub2)' }
const norm = (v) => (v || '').toLowerCase().replace(/\s+/g, '')

export default function DepartmentManager({ school, showToast }) {
  const [departments, setDepartments] = useState(null)
  const [freeText, setFreeText] = useState([])
  const [picks, setPicks] = useState({})               // 직접 입력 이름 → 고른 목록 학과 id ('' = 안 고름)
  const [newName, setNewName] = useState('')
  const [renaming, setRenaming] = useState(null)       // { departmentId, departmentName }
  const [query, setQuery] = useState('')
  const [showHidden, setShowHidden] = useState(false)
  const [busy, setBusy] = useState(false)
  const [confirmEl, confirm] = useConfirm()
  const schoolId = school.schoolId

  const load = async () => {
    const [d, f] = await Promise.all([adminGetDepartments(schoolId), adminGetFreeTextDepartments(schoolId)])
    setDepartments(d.data)
    setFreeText(f.data)
  }

  useEffect(() => {
    load().catch(() => showToast('학과 목록을 불러오지 못했어요'))
  }, [schoolId])

  const run = async (action, doneMessage) => {
    setBusy(true)
    try {
      const message = await action()
      await load()
      showToast(message || doneMessage)
    } catch (err) {
      showToast(err.response?.data?.message || '처리에 실패했습니다')
    } finally {
      setBusy(false)
    }
  }

  const visible = (departments || []).filter(d => !d.hidden)
  const q = norm(query)
  const shown = (departments || []).filter(d => (showHidden || !d.hidden) && (!q || norm(d.departmentName).includes(q)))
  const totalMembers = freeText.reduce((n, f) => n + f.memberCount, 0)

  const merge = async (item, target) => {
    const ok = await confirm({
      title: `'${item.name}'을(를) '${target.departmentName}'(으)로 합칠까요?`,
      message: `직접 입력한 회원 ${item.memberCount}명이 같은 과로 묶여요. 우리 과 과목 목록과 과팅(짝 찾는 중 신청 포함)에 바로 반영되고, 인원이 차면 그 자리에서 매칭돼요. 되돌리는 화면은 아직 없어요.`,
      confirmLabel: '합치기',
    })
    if (!ok) return
    run(async () => {
      const r = (await adminMergeDepartment(schoolId, target.departmentId, { mergeName: item.name })).data
      return `합쳤어요.${r.meetingApplications > 0 ? ` 짝 찾는 중 신청 ${r.meetingApplications}건을 다시 묶었어요.` : ''}${r.matches > 0 ? ` 매칭 ${r.matches}건이 생겼어요.` : ''}`
    })
  }

  const add = (e) => {
    e.preventDefault()
    run(async () => { await adminAddDepartment(schoolId, newName); setNewName('') }, '학과를 추가했어요')
  }

  const saveRename = (e) => {
    e.preventDefault()
    run(async () => { await adminUpdateDepartment(schoolId, renaming.departmentId, { departmentName: renaming.departmentName }); setRenaming(null) }, '이름을 바꿨어요')
  }

  const toggleHidden = async (d) => {
    if (!d.hidden && !(await confirm({ title: `'${d.departmentName}'을(를) 숨길까요?`, message: '학과 입력칸 목록에서 빠져요. 이미 고른 회원은 그대로예요.', confirmLabel: '숨김' }))) return
    run(() => adminUpdateDepartment(schoolId, d.departmentId, { hidden: !d.hidden }), d.hidden ? '다시 보이게 했어요' : '숨겼어요')
  }

  if (departments === null) return <p style={{ ...sub, padding: '8px 0' }}>학과 목록을 불러오는 중…</p>

  return (
    <div className="dept-admin" style={{ marginTop: '12px', padding: '16px', border: '1px solid rgba(0,0,0,0.08)' }}>
      {confirmEl}
      <h4 style={{ fontSize: '14px', fontWeight: 'var(--fw-strong)', marginBottom: '4px' }}>
        직접 입력 학과 합치기 {freeText.length > 0 && <span>{freeText.length}개 · {totalMembers}명</span>}
      </h4>
      <p style={{ ...sub, lineHeight: 1.6, marginBottom: '10px' }}>목록에 없는 이름을 회원 수 많은 순으로 보여 줘요. 같은 학과면 목록 학과로 합쳐 주세요.</p>
      {freeText.length === 0 && <p style={{ ...sub, marginBottom: '16px' }}>합칠 학과가 없어요.</p>}
      <ul style={{ listStyle: 'none', padding: 0, margin: '0 0 20px' }}>
        {freeText.map(item => {
          const picked = visible.find(d => String(d.departmentId) === picks[item.name])
          return (
            <li key={item.name} style={{ padding: '10px 0', borderBottom: '1px solid rgba(0,0,0,0.06)' }}>
              <div style={{ display: 'flex', gap: '8px', alignItems: 'baseline', flexWrap: 'wrap' }}>
                <span style={{ fontSize: '14px', fontWeight: 700, overflowWrap: 'anywhere' }}>{item.name}</span>
                <span style={sub}>{item.memberCount}명</span>
                {item.otherNames.length > 0 && <span style={{ ...sub, overflowWrap: 'anywhere' }}>같이 묶인 이름: {item.otherNames.join(', ')}</span>}
              </div>
              <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginTop: '6px', alignItems: 'center' }}>
                {item.candidates.length === 0 && <span style={sub}>비슷한 학과 없음</span>}
                {item.candidates.map(c => (
                  <button key={c.departmentId} type="button" className="btn btn-outline-dark" disabled={busy} style={{ ...small, whiteSpace: 'normal', textAlign: 'left' }}
                    onClick={() => merge(item, c)}>{c.departmentName}(으)로 합치기</button>
                ))}
                <select value={picks[item.name] || ''} onChange={e => setPicks(p => ({ ...p, [item.name]: e.target.value }))}
                  aria-label={`${item.name} 합칠 학과 고르기`} style={{ flex: '1 1 160px', maxWidth: '260px', minWidth: 0 }}>
                  <option value="">다른 학과 고르기</option>
                  {visible.map(d => <option key={d.departmentId} value={d.departmentId}>{d.departmentName}</option>)}
                </select>
                <button type="button" className="btn btn-dark" disabled={busy || !picked} style={small} onClick={() => merge(item, picked)}>합치기</button>
              </div>
            </li>
          )
        })}
      </ul>

      <h4 style={{ fontSize: '14px', fontWeight: 'var(--fw-strong)', marginBottom: '8px' }}>목록 학과 {visible.length}개</h4>
      <form onSubmit={add} style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', marginBottom: '10px' }}>
        <input value={newName} onChange={e => setNewName(e.target.value)} maxLength={50} required placeholder="학과 이름 (예: 간호학과)"
          aria-label={`${school.schoolName} 새 학과 이름`} style={{ flex: '1 1 180px', minWidth: 0 }} />
        <button type="submit" className="btn btn-outline-dark" disabled={busy} style={small}>학과 추가</button>
      </form>
      <div style={{ display: 'flex', gap: '10px', alignItems: 'center', flexWrap: 'wrap', marginBottom: '6px' }}>
        <input type="search" value={query} onChange={e => setQuery(e.target.value)} placeholder="학과 찾기" aria-label="목록 학과 찾기" style={{ flex: '1 1 160px', minWidth: 0 }} />
        <label style={{ fontSize: '12px', display: 'inline-flex', alignItems: 'center', gap: '4px', cursor: 'pointer' }}>
          <input type="checkbox" checked={showHidden} onChange={e => setShowHidden(e.target.checked)} /> 숨긴 학과도
        </label>
      </div>
      <ul style={{ listStyle: 'none', padding: 0, margin: 0, maxHeight: '360px', overflowY: 'auto' }}>
        {shown.length === 0 && <li style={{ ...sub, padding: '8px 0' }}>{departments.length === 0 ? '아직 학과가 없어요.' : '찾는 학과가 없어요.'}</li>}
        {shown.map(d => (
          <li key={d.departmentId} style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap', padding: '8px 0', borderBottom: '1px solid rgba(0,0,0,0.06)', opacity: d.hidden ? 0.6 : 1 }}>
            {renaming?.departmentId === d.departmentId ? (
              <form onSubmit={saveRename} style={{ display: 'flex', gap: '6px', flexWrap: 'wrap', flex: '1 1 100%' }}>
                <input value={renaming.departmentName} onChange={e => setRenaming(p => ({ ...p, departmentName: e.target.value }))} maxLength={50} required autoFocus
                  aria-label="학과 이름" style={{ flex: '1 1 180px', minWidth: 0 }} />
                <button type="submit" className="btn btn-dark" disabled={busy} style={small}>저장</button>
                <button type="button" className="btn btn-outline-dark" onClick={() => setRenaming(null)} style={small}>취소</button>
              </form>
            ) : (
              <>
                <span style={{ fontSize: '13px', overflowWrap: 'anywhere', flex: '1 1 140px' }}>{d.departmentName}</span>
                <span style={sub}>{d.source === 'PUBLIC' ? '대학알리미' : '관리자'}{d.hidden ? ' · 숨김' : ''}</span>
                <span style={{ display: 'flex', gap: '6px' }}>
                  <button type="button" className="btn btn-outline-dark" disabled={busy} style={small}
                    onClick={() => setRenaming({ departmentId: d.departmentId, departmentName: d.departmentName })}>이름</button>
                  <button type="button" className="btn btn-outline-dark" disabled={busy} style={small} onClick={() => toggleHidden(d)}>{d.hidden ? '다시 보이기' : '숨김'}</button>
                </span>
              </>
            )}
          </li>
        ))}
      </ul>
    </div>
  )
}
