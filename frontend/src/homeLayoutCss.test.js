import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

// 홈 모바일·PC 두 벌(U6): jsdom은 미디어쿼리를 계산하지 않으므로, 하나만 보이게 하는 CSS 규칙이 있는지 글자로 확인
const css = readFileSync(new URL('./index.css', import.meta.url), 'utf8')
const block = (query) => {
  const start = css.indexOf(`@media ${query} {`)
  assert.ok(start >= 0, `${query} 블록이 없음`)
  let depth = 0
  for (let i = css.indexOf('{', start); i < css.length; i++) {
    if (css[i] === '{') depth++
    if (css[i] === '}' && --depth === 0) return css.slice(start, i + 1)
  }
  throw new Error('닫히지 않은 블록')
}

test('기본(1023px 이하)은 PC용을 숨김', () => {
  const outside = css.replace(/@media[^{]*\{(?:[^{}]*\{[^{}]*\})*[^{}]*\}/g, '')
  assert.match(outside, /\.home-pc-only\s*\{\s*display:\s*none\s*!important;\s*\}/)
  assert.doesNotMatch(outside, /\.home-mobile-only\s*\{\s*display:\s*none/)
})

test('1024px 이상은 모바일용을 숨기고 PC용을 보임 + 2단', () => {
  const pc = block('(min-width: 1024px)')
  assert.match(pc, /\.home-mobile-only\s*\{\s*display:\s*none\s*!important;\s*\}/)
  assert.match(pc, /\.home-pc-only\s*\{\s*display:\s*block\s*!important;\s*\}/)
  assert.match(pc, /\.home-layout\s*\{[^}]*grid-template-columns:\s*minmax\(0, 1\.75fr\) minmax\(0, 1fr\)/)
  assert.match(pc, /\.home-section\s*\{[^}]*border-radius:\s*12px/)
  assert.match(pc, /\.home-stack\s*\{\s*gap:\s*12px;/)
  assert.match(pc, /\.home-meetings\s*\{[^}]*repeat\(4/)
  assert.match(pc, /\.home-preview\s*\{[^}]*repeat\(2/)
})

test('모바일(768px 이하) 홈은 위쪽 바를 숨김, 움직임 줄이기면 스켈레톤 멈춤', () => {
  assert.ok(css.includes('.nav-top-home { display: none !important; }'))
  assert.match(css, /@media \(prefers-reduced-motion: reduce\) \{ \.home-skeleton \{ animation: none; \} \}/)
})

test('모바일 하단 탭: 반투명 유리 고정(2026-12-15 시안, .ui-bar가 바탕을 맡음) + 위 1px 선, 높이 60 + 안전 영역', () => {
  const mobile = block('(max-width: 768px)')
  assert.doesNotMatch(mobile, /\.nav-bottom\s*\{[^}]*background:/)       // 바탕은 .ui-bar(rgba 0.28 + blur)
  assert.match(mobile, /\.nav-bottom\s*\{[^}]*border-top:\s*1px solid var\(--c-line\)/)
  assert.match(mobile, /--nav-bottom-h:\s*60px/)
})

test('769px 이상은 홈 헤더의 배지·아이콘만 숨기고 학교 제목(h1)은 보임, 카드 간격은 home-stack(flex gap)', () => {
  const wide = block('(min-width: 769px)')
  assert.match(wide, /\.home-header-badge, \.home-header \.home-icon-btn \{ display: none !important; \}/)
  assert.match(wide, /\.home-header h1 \{ font-size: 22px; \}/)
  assert.doesNotMatch(wide, /\.home-header\s*\{[^}]*display:\s*none/)
  assert.doesNotMatch(css, /nav-school-badge/)
  assert.match(css, /\.home-stack\s*\{\s*display:\s*flex;\s*flex-direction:\s*column;\s*gap:/)
  assert.match(css, /\.home-swipe > li\s*\{[^}]*height:\s*112px/)
})
