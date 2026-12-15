// 디자인 토큰 (2026-12-15, docs/DESIGN_SPEC.md): 시안 값 그대로인지, 유리 대체 규칙, 글꼴 직접 포함
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const tokens = readFileSync(new URL('./styles/tokens.css', import.meta.url), 'utf8')
const html = readFileSync(new URL('../index.html', import.meta.url), 'utf8')
const main = readFileSync(new URL('./main.jsx', import.meta.url), 'utf8')

test('색: 흑백 + 빨강 하나(위험 안내 전용)', () => {
  for (const [name, value] of [['--c-bg', '#F2F2F2'], ['--c-text', '#111111'], ['--c-sub1', '#3A3A3C'], ['--c-sub2', '#5C5C60'], ['--c-sub3', '#8E8E93'], ['--c-danger', '#C8102E']]) {
    assert.match(tokens, new RegExp(`${name}: ${value};`), name)
  }
})

test('유리: 카드·검은 카드·바 값이 시안 그대로', () => {
  assert.match(tokens, /--glass-card-bg: rgba\(255,255,255,0\.22\);/)
  assert.match(tokens, /--glass-card-shadow: inset 0 0 0 1px rgba\(255,255,255,0\.7\), inset 0 1px 0 #FFFFFF, 0 8px 24px rgba\(0,0,0,0\.06\);/)
  assert.match(tokens, /--glass-dark-bg: rgba\(17,17,17,0\.85\);/)                 // 2026-12-15 사용자 확인: 0.62 → 0.85
  assert.match(tokens, /--course-line: rgba\(0,0,0,0\.08\);/)                       // 과목 칸 테두리 (칸 색은 파스텔 PALETTE, 흑백의 예외)
  assert.match(tokens, /--glass-bar-bg: rgba\(255,255,255,0\.28\);/)
})

test('blur는 바(.ui-bar)·세그먼트에만, 카드에는 없음 (결정 1)', () => {
  const card = /\.ui-card \{[^}]*\}/.exec(tokens)[0]
  assert.doesNotMatch(card, /backdrop-filter/)
  assert.match(/\.ui-bar \{[^}]*\}/.exec(tokens)[0], /-webkit-backdrop-filter: var\(--glass-bar-blur\); backdrop-filter: var\(--glass-bar-blur\)/)
})

test('미지원 브라우저·투명도 줄이기 대체', () => {
  assert.match(tokens, /@supports not \(\(backdrop-filter: blur\(1px\)\) or \(-webkit-backdrop-filter: blur\(1px\)\)\) \{\s*\.ui-bar \{ background: rgba\(255,255,255,0\.85\); \}/)
  assert.match(tokens, /@media \(prefers-reduced-transparency: reduce\)/)
})

test('글자 크기 토큰에 11px 없음', () => {
  assert.doesNotMatch(tokens, /--fs-11/)
  assert.doesNotMatch(tokens, /font-size: 11px/)
})

test('글꼴: Pretendard 직접 포함, 외부 글꼴 요청 없음', () => {
  assert.match(main, /pretendard\/dist\/web\/variable\/pretendardvariable-dynamic-subset\.css/)
  assert.doesNotMatch(html, /fonts\.googleapis\.com|fonts\.gstatic\.com/)
  assert.match(tokens, /--font: 'Pretendard Variable', Pretendard/)
})

test('칩: span이어도 높이 고정·세로 가운데 (2026-12-16 프로필 태그 글자가 위로 뜨던 문제)', () => {
  const chip = /\.ui-chip \{[^}]*\}/.exec(tokens)[0]
  assert.match(chip, /display: inline-flex;/)
  assert.match(chip, /align-items: center;/)
  assert.match(chip, /line-height: 1;/)
  assert.match(chip, /height: var\(--h-36\);/)
})

test('파괴 버튼 두 단계 (2026-12-16): danger-soft(연한 분홍·빨강 글자·옅은 테두리, 누르면 조금 진하게) < danger(빨강 바탕·흰 글자)', () => {
  assert.match(tokens, /\.ui-btn\.danger \{ background: var\(--c-danger\); color: var\(--c-white\); \}/)
  assert.match(tokens, /\.ui-btn\.danger-soft \{ background: rgba\(200,16,46,0\.08\); color: var\(--c-danger\); box-shadow: inset 0 0 0 1px rgba\(200,16,46,0\.2\); \}/)
  assert.match(tokens, /\.ui-btn\.danger-soft:active:not\(:disabled\) \{ background: rgba\(200,16,46,0\.14\); \}/)
})

test('키보드 포커스는 검정 2px (파란 기본 테두리 없음, 2026-12-16)', () => {
  assert.match(tokens, /:where\(a, button, \[role="button"\], \[tabindex\], summary\):focus-visible \{ outline: 2px solid var\(--c-text\); outline-offset: 2px; \}/)
})
