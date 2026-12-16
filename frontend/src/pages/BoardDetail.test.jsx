import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within } from '@testing-library/react'
import { MemoryRouter, Routes, Route } from 'react-router-dom'

// 글 상세 (2026-12-15 B안): 글은 큰 유리 카드, 공감은 알약(누르면 검정), 숨김 안내는 왼쪽 빨간 선, 댓글은 작은 카드, 글쓴이 배지
vi.mock('../api/axios', () => ({
  getBoard: vi.fn(),
  updateBoard: vi.fn(),
  deleteBoard: vi.fn(),
  likeBoard: vi.fn(),
  unlikeBoard: vi.fn(),
  getComments: vi.fn(),
  addComment: vi.fn(),
  deleteComment: vi.fn(),
  likeComment: vi.fn(),
  unlikeComment: vi.fn(),
  reportTarget: vi.fn(),
}))
const auth = { member: { memberNo: 1, role: 'ROLE_USER', schoolVerified: true, schoolName: '신구대학교' }, isAdmin: false }
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => auth }))

import { getBoard, getComments, likeBoard, deleteBoard } from '../api/axios'
import BoardDetail from './BoardDetail'

const board = (over = {}) => ({ boardId: 7, scope: 'SCHOOL', boardType: 'FREE', schoolName: '신구대학교', title: '기말 스터디 구해요', content: '같이 해요',
  anonymous: true, writerLabel: '익명', member: null, mine: false, liked: false, likeCount: 2, commentCount: 1, viewCount: 30,
  regDate: '2026-12-15T10:00:00', hidden: false, ...over })
const comment = (id, over = {}) => ({ commentId: id, content: '저요', anonymous: true, writerLabel: '익명1', member: null, mine: false, liked: false, likeCount: 0,
  regDate: '2026-12-15T11:00:00', deleted: false, hidden: false, replies: [], ...over })

const show = (b = board(), comments = [comment(1), comment(2, { writerLabel: '글쓴이' })]) => {
  getBoard.mockResolvedValue({ data: b })
  getComments.mockResolvedValue({ data: comments })
  return render(<MemoryRouter initialEntries={['/boards/7']}><Routes><Route path="/boards/:boardId" element={<BoardDetail />} /></Routes></MemoryRouter>)
}

describe('글 상세 (B안)', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks() })

  test('글은 유리 카드, 공감 알약을 누르면 검정(눌림), 목록으로', async () => {
    likeBoard.mockResolvedValue({ data: { liked: true, likeCount: 3 } })
    show()
    const h1 = await screen.findByRole('heading', { level: 1, name: '기말 스터디 구해요' })
    expect(h1.closest('article').classList.contains('ui-card')).toBe(true)
    const like = screen.getByRole('button', { name: '공감 2' })
    expect(like.classList.contains('like-pill')).toBe(true)
    fireEvent.click(like)
    expect((await screen.findByRole('button', { name: '공감 3, 공감함' })).getAttribute('aria-pressed')).toBe('true')
    expect(screen.getAllByRole('link', { name: '목록으로' }).some(a => a.getAttribute('href') === '/boards?scope=SCHOOL')).toBe(true)
  })

  test('댓글은 작은 카드마다, 글쓴이는 검정 배지', async () => {
    show()
    const heading = await screen.findByRole('heading', { name: '댓글 2' })
    const cards = [...heading.closest('section').querySelectorAll('li.ui-card')]
    expect(cards).toHaveLength(2)
    const writer = within(cards[1]).getByText('글쓴이')
    expect(writer.classList.contains('ui-badge')).toBe(true)
  })

  test('숨긴 글 안내는 왼쪽 빨간 선(ui-warn)', async () => {
    show(board({ hidden: true }), [])
    expect((await screen.findByText(/신고로 숨겨진 글이에요/)).classList.contains('ui-warn')).toBe(true)
  })

  test('내 글 삭제: 공용 확인 창(빨간 삭제 버튼), 취소하면 안 지움, 확인하면 지움 (2026-12-16)', async () => {
    deleteBoard.mockResolvedValue({})
    show(board({ mine: true }), [])
    fireEvent.click(await screen.findByRole('button', { name: '삭제' }))
    const dialog = screen.getByRole('alertdialog', { name: '게시글을 삭제할까요?' })
    fireEvent.click(within(dialog).getByRole('button', { name: '취소' }))
    expect(deleteBoard).not.toHaveBeenCalled()
    fireEvent.click(screen.getByRole('button', { name: '삭제' }))
    const ok = within(screen.getByRole('alertdialog')).getByRole('button', { name: '삭제' })
    expect(ok.className).toBe('ui-btn danger')
    fireEvent.click(ok)
    await vi.waitFor(() => expect(deleteBoard).toHaveBeenCalled())
  })

  test('실명/익명 안내 (U8): 댓글 칸과 글 수정 창의 익명 칸 아래 한 줄, 비밀 게시판 댓글에는 없음', async () => {
    show(board({ mine: true }), [])
    const hints = await screen.findAllByText('실명으로 쓰면 사진·자기소개 등 프로필이 보여요. 익명은 안 보여요')
    expect(hints).toHaveLength(1)   // 새 댓글 칸
    expect(screen.getByRole('checkbox', { name: '익명' }).getAttribute('aria-describedby')).toBe(hints[0].id)

    fireEvent.click(screen.getByRole('button', { name: '수정' }))
    const editHint = document.getElementById('edit-board-anon-hint')
    expect(editHint.textContent).toBe('실명으로 쓰면 사진·자기소개 등 프로필이 보여요. 익명은 안 보여요')
    expect(screen.getByRole('checkbox', { name: '익명으로 쓰기' }).getAttribute('aria-describedby')).toBe('edit-board-anon-hint')
    cleanup()

    show(board({ boardType: 'SECRET' }), [])
    await screen.findByRole('checkbox', { name: /익명/ })
    expect(screen.queryByText('실명으로 쓰면 사진·자기소개 등 프로필이 보여요. 익명은 안 보여요')).toBeNull()
  })
})
