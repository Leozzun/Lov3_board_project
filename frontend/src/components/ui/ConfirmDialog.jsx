import { useCallback, useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'

/**
 * 확인 창 (2026-12-16, window.confirm 대신). B안 모달(덮개 45% 검정 + 페이지 색 창)
 * - 화면 읽기: role="alertdialog" + aria-modal, 제목·본문 연결
 * - 열리면 "취소"에 포커스(실수로 지우는 것 방지), Tab은 창 안에서만, Esc·덮개 = 취소, 닫히면 원래 버튼으로 포커스
 * - 파괴 동작(삭제·탈퇴·강제탈퇴 등)은 danger: true → 확인 버튼이 빨강(.ui-btn.danger)
 * - children: 본문 아래 고르는 칸(우리 과 시간표 가져오기), busy: 처리하는 동안 버튼 잠금
 */
export default function ConfirmDialog({ title, message, confirmLabel = '확인', cancelLabel = '취소', danger = false, busy = false, children, onClose }) {
  const boxRef = useRef(null)
  const cancelRef = useRef(null)
  useEffect(() => {
    const before = document.activeElement
    cancelRef.current?.focus()
    return () => { if (before && typeof before.focus === 'function' && document.contains(before)) before.focus() }
  }, [])
  const onKeyDown = (e) => {
    if (e.key === 'Escape') { e.stopPropagation(); onClose(false); return }
    if (e.key !== 'Tab') return
    const items = [...boxRef.current.querySelectorAll('button:not([disabled])')]
    const first = items[0], last = items[items.length - 1]
    if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus() }
    else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus() }
  }
  return createPortal(
    <div className="modal-overlay confirm-overlay" onClick={e => { e.stopPropagation(); onClose(false) }}>
      <div ref={boxRef} className="modal confirm-dialog" role="alertdialog" aria-modal="true"
        aria-labelledby="confirm-title" aria-describedby={message ? 'confirm-message' : undefined}
        onClick={e => e.stopPropagation()} onKeyDown={onKeyDown}>
        <h2 id="confirm-title" className="confirm-title">{title}</h2>
        {message && <p id="confirm-message" className="confirm-message">{message}</p>}
        {children}
        <div className="confirm-actions">
          <button ref={cancelRef} type="button" className="ui-btn soft" disabled={busy} onClick={() => onClose(false)}>{cancelLabel}</button>
          <button type="button" className={danger ? 'ui-btn danger' : 'ui-btn primary'} disabled={busy} onClick={() => onClose(true)}>{confirmLabel}</button>
        </div>
      </div>
    </div>,
    document.body)
}

// 쓰는 쪽: const [confirmEl, confirm] = useConfirm() → if (!(await confirm({ title, message, confirmLabel, danger }))) return
// 그리고 화면 어딘가에 {confirmEl}. 결과는 true(확인)·false(취소·Esc·덮개)
export function useConfirm() {
  const [req, setReq] = useState(null)
  const pending = useRef(null)
  const confirm = useCallback((opts) => new Promise(resolve => {
    pending.current?.(false)            // 이미 열린 창이 있으면 취소로 끝냄
    pending.current = resolve
    setReq(typeof opts === 'string' ? { title: opts } : opts)
  }), [])
  const close = useCallback((ok) => {
    const resolve = pending.current
    pending.current = null
    setReq(null)
    resolve?.(ok)
  }, [])
  useEffect(() => () => pending.current?.(false), [])
  return [req ? <ConfirmDialog {...req} onClose={close} /> : null, confirm]
}
