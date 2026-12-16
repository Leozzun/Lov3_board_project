// 색·글자 규칙 검사 (4단계, 2026-12-16, docs/DESIGN_SPEC.md)
// - 흑백 + 빨강 하나. 옛 회색 #a0a0a0·파랑·11px 없음
// - 빨강(--c-danger·#C8102E)은 허용 파일에만: 오류 문구·마지막 파괴 버튼·경고 띠 선 (상태 글자는 검정 굵게)
// - 파스텔 PALETTE(과목 칸 색, 흑백의 예외)는 utils/timetable.js에만
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync, statSync } from 'node:fs'
import { join, relative } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = fileURLToPath(new URL('.', import.meta.url))
const walk = (dir) => readdirSync(dir).flatMap(n => {
  const p = join(dir, n)
  return statSync(p).isDirectory() ? walk(p) : [p]
})
const files = walk(root).filter(p => /\.(jsx?|css)$/.test(p) && !/\.test\./.test(p)).map(p => relative(root, p).split('\\').join('/'))
const code = (f) => readFileSync(join(root, f), 'utf8').replace(/\/\*[\s\S]*?\*\//g, '').replace(/^\s*\/\/.*$/gm, '')

const PALETTE_FILE = 'utils/timetable.js'
const RED_ALLOWED = new Set([
  'styles/tokens.css', 'index.css',                                                     // --c-danger 정의, ui-error·ui-warn·경고 선, 파괴 버튼 ui-btn.danger·danger-soft (2026-12-16 버튼은 클래스로만)
  'components/admin/DevPanel.jsx', 'components/admin/MeetingStatsPanel.jsx', 'components/admin/PlaceExtractor.jsx', 'components/profile/VerificationCard.jsx',
  'components/school/SchoolVerificationForm.jsx', 'components/timetable/PasteSheet.jsx', 'components/timetable/PhotoSheet.jsx',
  'pages/Onboarding.jsx', 'pages/Register.jsx',                                       // 오류 문구
])

const rgb = (h) => { let x = h.slice(1); if (x.length === 3) x = [...x].map(c => c + c).join(''); return [0, 2, 4].map(i => parseInt(x.slice(i, i + 2), 16)) }
const hexes = (s) => s.match(/#[0-9a-fA-F]{6}\b|#[0-9a-fA-F]{3}\b/g) || []

test('옛 회색 #a0a0a0 없음', () => {
  for (const f of files) assert.doesNotMatch(code(f), /#a0a0a0/i, f)
})

test('11px 글자 없음', () => {
  for (const f of files) assert.doesNotMatch(code(f), /font-size:\s*11px|fontSize:\s*'11px'|fontSize:\s*11\b/, f)
})

test('파랑 없음 (시간표 PALETTE 파일 제외)', () => {
  for (const f of files) {
    if (f === PALETTE_FILE) continue
    for (const h of hexes(code(f))) { const [r, g, b] = rgb(h); assert.ok(!(b - Math.max(r, g) > 24), `${f}: ${h}`) }
    assert.doesNotMatch(code(f), /\bcolor:\s*['"]?blue\b/, f)
  }
})

test('색 있는 hex는 빨강 토큰·PALETTE 파일뿐 (나머지는 회색 계열)', () => {
  for (const f of files) {
    if (f === PALETTE_FILE) continue
    for (const h of hexes(code(f))) {
      const c = rgb(h)
      if (h.toUpperCase() === '#C8102E') { assert.equal(f, 'styles/tokens.css', `${f}: 빨강은 var(--c-danger)로`); continue }
      assert.ok(Math.max(...c) - Math.min(...c) <= 12, `${f}: ${h}`)
    }
  }
})

test('빨강은 허용 파일에만', () => {
  for (const f of files) {
    const s = code(f)
    if (/--c-danger|#C8102E|200,\s*16,\s*46/i.test(s)) assert.ok(RED_ALLOWED.has(f), `${f}: 빨강 허용 파일 아님 (상태 글자는 검정 굵게)`)
  }
})

test('PALETTE는 시간표 파일에만', () => {
  for (const f of files) {
    if (f === PALETTE_FILE) assert.match(code(f), /export const PALETTE/)
    else assert.doesNotMatch(code(f), /\bPALETTE\s*=/, f)
  }
})

test('window.confirm·alert() 없음 — 확인은 공용 ConfirmDialog, 오류는 화면 글자·토스트 (2026-12-16)', () => {
  for (const f of files) {
    if (!/\.jsx?$/.test(f) || /\.test\./.test(f)) continue
    const s = code(f)
    assert.ok(!/window\.confirm\(|\balert\(/.test(s), `${f}: window.confirm 또는 alert() 사용`)
  }
})

test('<label>은 칸에 이어짐 — htmlFor 또는 칸을 감쌈 (2026-12-16, 화면 읽기·라벨 눌러 칸으로)', () => {
  const bad = []
  for (const f of files) {
    if (!/\.jsx$/.test(f)) continue
    const s = code(f)
    for (const m of s.matchAll(/<label\b([^>]*)>/g)) {
      if (m[1].includes('htmlFor')) continue
      const inner = s.slice(m.index + m[0].length, s.indexOf('</label>', m.index))
      if (!/<(input|select|textarea)\b/.test(inner)) bad.push(`${f}: ${inner.trim().slice(0, 20)}`)
    }
  }
  assert.deepEqual(bad, [])
})
