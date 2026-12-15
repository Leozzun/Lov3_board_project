// 신고 사유 이름표 (2026-12-16): 백엔드 Report.REASONS와 같은 목록, 모르는 값은 "기타"
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { REPORT_REASONS, reportReasonLabel } from './board.js'

test('화면 이름표 목록 = 백엔드 Report.REASONS', () => {
  const java = readFileSync(new URL('../../../src/main/java/web/mvc/domain/Report.java', import.meta.url), 'utf8')
  const line = /REASONS = List\.of\(([^)]*)\)/.exec(java)[1]
  const etc = /REASON_ETC = "(\w+)"/.exec(java)?.[1] || 'ETC'
  const backend = line.split(',').map(s => s.trim()).map(s => s === 'REASON_ETC' ? etc : s.replace(/"/g, ''))
  assert.deepEqual(REPORT_REASONS.map(r => r.key).sort(), backend.sort())
})

test('알면 한국어, 모르는 값·빈 값은 "기타"', () => {
  assert.equal(reportReasonLabel('CONTACT'), '연락처 유도')
  assert.equal(reportReasonLabel('ETC'), '기타')
  assert.equal(reportReasonLabel('SPAM'), '기타')
  assert.equal(reportReasonLabel(undefined), '기타')
})
