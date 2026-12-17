import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getSharedTimetables, getSharedTimetable, importSharedTimetable, reportSharedTimetable } from '../../api/axios'
import { DAYS, hhmm, semesterLabel } from '../../utils/timetable'
import { replaceLine } from '../../utils/timetableShare'
import ConfirmDialog, { useConfirm } from '../ui/ConfirmDialog'
import WeekGrid from './WeekGrid'

const timesText = (times) => (times.length ? times.map(t => `${DAYS[t.dayOfWeek - 1]} ${hhmm(t.startTime)}~${hhmm(t.endTime)}`).join(', ') : '시간 없음')

/**
 * 우리 과 시간표 창 (U4-6, SPEC 7-6): 목록 → 미리보기(주간 표 + 과목 목록) → 가져오기 확인 창 → 결과
 * - 누가 공유했는지는 서버가 보내지 않음. "N명이 사용 중"만
 * - 합치기(기본): 건너뛴 과목·시간 겹침이 있으면 결과로 보여 줌. 없으면 토스트만 띄우고 닫음
 * - 덮어쓰기: 지워질 과목·성적 수를 보여 주고 그 숫자를 같이 보냄. 409면 미리보기를 다시 불러와 새 숫자로 다시 확인
 * - onImported: 가져온 직후(창은 열려 있을 수 있음), onShare: 빈 목록의 "공유하기"
 */
export default function SharedSheet({ year, term, shared, onShare, onClose, onImported, showToast }) {
  const [confirmEl, confirm] = useConfirm()
  const [list, setList] = useState(null)          // { department, timetables }
  const [preview, setPreview] = useState(null)
  const [choice, setChoice] = useState(null)      // 가져오기 확인 창: { mode, notice }
  const [result, setResult] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const loadList = () => getSharedTimetables(year, term)
    .then(r => { setList(r.data); setError('') })
    .catch(err => setError(err.response?.data?.message || '목록을 불러오지 못했어요.'))
  useEffect(() => { loadList() }, [year, term, shared])

  // 보는 사이 공유가 꺼지거나 숨겨짐 → 목록으로 돌아가서 새로 불러옴
  const gone = () => {
    setChoice(null)
    setPreview(null)
    showToast('지금은 볼 수 없는 시간표예요')
    loadList()
  }

  const open = async (key) => {
    if (busy) return
    setBusy(true)
    setError('')
    try {
      setPreview((await getSharedTimetable(year, term, key)).data)
    } catch (err) {
      if (err.response?.status === 404) gone()
      else setError(err.response?.data?.message || '시간표를 불러오지 못했어요.')
    } finally {
      setBusy(false)
    }
  }

  const doImport = async () => {
    const { mode } = choice
    setBusy(true)
    setError('')
    try {
      const { data } = await importSharedTimetable(year, term, preview.key, {
        mode, ...(mode === 'REPLACE' ? { expectedCourses: preview.replace.courses, expectedGrades: preview.replace.grades } : {}),
      })
      setChoice(null)
      onImported()
      if (data.skipped.length || data.overlaps.length) setResult(data)
      else { showToast(`${data.added}과목을 가져왔어요`); onClose() }
    } catch (err) {
      const status = err.response?.status
      if (status === 404) gone()
      else if (status === 409) await refresh(mode)
      else { setChoice(null); setError(err.response?.data?.message || '가져오지 못했어요.') }
    } finally {
      setBusy(false)
    }
  }

  // 409: 그 사이 내 시간표가 바뀜 → 새 숫자를 보여 주고 사용자가 다시 눌러야 함
  const refresh = async (mode) => {
    try {
      const { data } = await getSharedTimetable(year, term, preview.key)
      setPreview(data)
      setChoice(data.mine ? null : { mode: data.replace.courses ? mode : 'MERGE', notice: '그 사이 내 시간표가 바뀌었어요. 다시 확인해 주세요.' })
    } catch (err) {
      if (err.response?.status === 404) gone()
      else { setChoice(null); setError('시간표를 다시 불러오지 못했어요. 잠시 뒤 다시 시도해 주세요.') }
    }
  }

  const handleReport = async () => {
    if (!(await confirm({ title: '이 시간표를 신고할까요?', message: '욕설이나 개인정보처럼 시간표가 아닌 내용이 있을 때 신고해 주세요. 누가 신고했는지는 보이지 않아요.', confirmLabel: '신고' }))) return
    try {
      await reportSharedTimetable(year, term, preview.key)
      showToast('신고했어요')
      setPreview(null)
      loadList()
    } catch (err) {
      if (err.response?.status === 404) gone()
      else showToast(err.response?.data?.message || '신고하지 못했어요.')
    }
  }

  const title = result ? '가져왔어요' : preview ? '시간표 미리보기' : '우리 과 시간표'
  return (
    <div className="modal-overlay tt-sheet-overlay" onClick={busy ? undefined : onClose}>
      <div className="modal tt-sheet ts-sheet" role="dialog" aria-modal="true" aria-labelledby="shared-title" onClick={e => e.stopPropagation()}>
        {confirmEl}
        <h2 id="shared-title" className="modal-title">{title}</h2>
        <p className="ui-meta ts-sub">{semesterLabel(year, term)}{!preview && list?.department ? ` · ${list.department}` : ''}</p>

        {result ? <ImportResult result={result} onClose={onClose} />
          : preview ? (
            <>
              <p className="ui-warn ts-check">학교 포털과 비교해 확인하세요</p>
              <PreviewHead item={preview} />
              <SharedGrid courses={preview.courses} />
              <ul className="ts-courses">
                {preview.courses.map((c, i) => (
                  <li key={i}>
                    <strong>{c.name}</strong>
                    <span>{timesText(c.times)}</span>
                    <span>{[c.professor, c.room, `${Number(c.credit)}학점`, c.major && '전공'].filter(Boolean).join(' · ')}</span>
                  </li>
                ))}
              </ul>
              {error && <p role="alert" className="ui-error">{error}</p>}
              {preview.mine && <p className="ui-meta ts-mine">지금 내 시간표와 같아요</p>}
              <div className="ts-actions">
                {!preview.mine && <button type="button" className="ui-btn quiet" onClick={handleReport} disabled={busy}>신고</button>}
                <span className="ts-gap" />
                <button type="button" className="ui-btn soft" onClick={() => { setPreview(null); setError('') }} disabled={busy}>목록</button>
                {!preview.mine && <button type="button" className="ui-btn primary" onClick={() => setChoice({ mode: 'MERGE' })} disabled={busy}>가져오기</button>}
              </div>
            </>
          ) : (
            <>
              {error ? <p role="alert" className="ui-error">{error}</p>
                : !list ? <p className="ui-meta">불러오는 중</p>
                  : !list.department ? (
                    <div className="ts-empty">
                      <p>학과를 입력하면 같은 과 시간표를 볼 수 있어요.</p>
                      <Link to="/mypage" className="ui-btn primary">학과 입력하러 가기</Link>
                    </div>
                  ) : list.timetables.length === 0 ? (
                    <div className="ts-empty">
                      <p>아직 공유된 시간표가 없어요.{!shared && ' 먼저 공유해 볼까요?'}</p>
                      {!shared && <button type="button" className="ui-btn primary" onClick={onShare}>공유하기</button>}
                    </div>
                  ) : (
                    <ul className="ts-list">
                      {list.timetables.map(t => (
                        <li key={t.key}>
                          <button type="button" className="ui-card sm ts-item" onClick={() => open(t.key)}>
                            <PreviewHead item={t} />
                            <span className="ts-names">{t.courseNames.join(', ')}</span>
                          </button>
                        </li>
                      ))}
                    </ul>
                  )}
              <div className="ts-actions"><span className="ts-gap" /><button type="button" className="ui-btn soft" onClick={onClose}>닫기</button></div>
            </>
          )}
      </div>

      {choice && (
        <ConfirmDialog title="내 시간표로 가져올까요?" message={choice.notice} busy={busy}
          confirmLabel={busy ? '가져오는 중' : choice.mode === 'REPLACE' ? '덮어쓰기' : '가져오기'} danger={choice.mode === 'REPLACE'}
          onClose={ok => { if (busy) return; if (ok) doImport(); else setChoice(null) }}>
          {preview.replace.courses > 0 ? (
            <div role="group" aria-label="가져오는 방법" className="ts-modes">
              <button type="button" aria-pressed={choice.mode === 'MERGE'} disabled={busy} onClick={() => setChoice(c => ({ ...c, mode: 'MERGE' }))}>
                <strong>합치기</strong>
                <span>지금 시간표에 더해요. 이름이 같은 과목은 건너뛰어요</span>
              </button>
              <button type="button" aria-pressed={choice.mode === 'REPLACE'} disabled={busy} onClick={() => setChoice(c => ({ ...c, mode: 'REPLACE' }))}>
                <strong>덮어쓰기</strong>
                <span>{replaceLine(preview.replace)}. 되돌릴 수 없어요</span>
              </button>
            </div>
          ) : <p className="confirm-message">{preview.courses.length}과목을 넣어요.</p>}
        </ConfirmDialog>
      )}
    </div>
  )
}

// 목록 카드·미리보기 공용 첫 줄: 사용 인원(관리자 등록분은 0명일 수 있음)·제목·학점
function PreviewHead({ item }) {
  return (
    <span className="ts-head">
      {item.official && <span className="ui-badge free">학과 시간표</span>}
      {item.mine && <span className="ui-badge class">내 시간표</span>}
      {item.titles.map(t => <strong key={t}>{t}</strong>)}
      {item.users > 0 && <strong>{item.users}명이 사용 중</strong>}
      <span className="ui-meta">{item.courses?.length ?? item.courseNames.length}과목 · {Number(item.credits)}학점</span>
    </span>
  )
}

// 미리보기 주간 표: 색은 순서대로 (공유에는 색이 없음, 가져오면 서버가 안 쓴 색으로 정함)
function SharedGrid({ courses }) {
  const timed = courses.map((c, i) => ({ ...c, courseId: i, colorIndex: i })).filter(c => c.times.length > 0)
  if (timed.length === 0) return null
  return <div className="ui-card tt-card"><WeekGrid courses={timed} /></div>
}

function ImportResult({ result, onClose }) {
  return (
    <div role="status" className="ts-result">
      <p><strong>{result.added > 0 ? `${result.added}과목을 넣었어요` : '새로 넣은 과목이 없어요'}</strong></p>
      {result.skipped.length > 0 && (
        <div className="tt-panel">
          <p><strong>이름이 같아서 건너뛴 과목 {result.skipped.length}개</strong></p>
          <ul>{result.skipped.map((n, i) => <li key={i}>{n}</li>)}</ul>
        </div>
      )}
      {result.overlaps.length > 0 && (
        <div className="ui-warn">
          <p><strong>⚠ 시간이 겹치는 과목</strong></p>
          <ul>{result.overlaps.map((o, i) => <li key={i}>{o.course} ↔ {o.existing}</li>)}</ul>
        </div>
      )}
      <div className="ts-actions"><span className="ts-gap" /><button type="button" className="ui-btn primary" onClick={onClose}>시간표 보기</button></div>
    </div>
  )
}
