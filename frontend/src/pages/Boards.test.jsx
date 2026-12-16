import { describe, test, expect, vi, afterEach } from 'vitest'
import { render, screen, cleanup, fireEvent, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'

// 게시판 목록 (2026-12-15 B안 흑백 시안): 범위 세그먼트, 종류 칩, 인기글 카드(순위·제목·공감), 검색 칸, 글 목록 한 줄 정보, 떠 있는 글쓰기
vi.mock('../api/axios', () => ({
  getBoards: vi.fn(),
  searchBoards: vi.fn(),
  addBoard: vi.fn(),
  adminGetSchools: vi.fn(() => Promise.resolve({ data: [{ schoolId: 1, schoolName: '신구대학교', active: true }, { schoolId: 3, schoolName: '한빛대학교', active: true }, { schoolId: 4, schoolName: '꺼진대학교', active: false }] })),
  getPopularBoards: vi.fn(),
}))
const auth = { member: { memberNo: 1, role: 'ROLE_USER', schoolVerified: true, schoolName: '신구대학교' }, isAdmin: false }
vi.mock('../contexts/AuthContext', () => ({ useAuth: () => auth }))

import { getBoards, getPopularBoards, searchBoards } from '../api/axios'
import Boards from './Boards'

const row = (id, title, extra = {}) => ({ boardId: id, title, content: '내용', scope: 'SCHOOL', boardType: 'FREE', anonymous: true, writerLabel: '익명',
  member: null, likeCount: 0, commentCount: 0, viewCount: 3, regDate: '2026-12-01T09:00:00', hidden: false, ...extra })

const show = (path = '/boards') => render(<MemoryRouter initialEntries={[path]}><Boards /></MemoryRouter>)

describe('게시판 목록 (시안)', () => {
  afterEach(() => { cleanup(); vi.clearAllMocks() })

  test('검은 머리 띠 없이: 제목(769px 이상) + 범위 세그먼트 + 종류 칩, 칩을 누르면 그 종류로', async () => {
    getBoards.mockResolvedValue({ data: { content: [row(1, '첫 글')], totalPages: 1 } })
    getPopularBoards.mockResolvedValue({ data: [] })
    const { container } = show()
    expect(await screen.findByText('첫 글')).toBeTruthy()
    expect(screen.getByRole('heading', { level: 1, name: '신구대학교' }).className).toBe('board-title')
    const seg = screen.getByRole('tablist', { name: '게시판 범위' })
    expect(seg.classList.contains('ui-seg')).toBe(true)
    expect(within(seg).getByRole('tab', { name: '우리 학교' }).getAttribute('aria-selected')).toBe('true')
    const chips = screen.getByRole('group', { name: '게시판 종류' })
    expect(within(chips).getAllByRole('button').map(b => b.textContent)).toEqual(['자유', '비밀', '정보', '과팅 후기'])
    expect(within(chips).getByRole('button', { name: '자유' }).getAttribute('aria-pressed')).toBe('true')
    fireEvent.click(within(chips).getByRole('button', { name: '정보' }))
    expect(await screen.findByRole('button', { name: '정보', pressed: true })).toBeTruthy()
    expect(getBoards).toHaveBeenLastCalledWith(expect.objectContaining({ scope: 'SCHOOL', boardType: 'INFO' }))
    expect(container.querySelector('[style*="#0a0a0a"]')).toBeNull()
  })

  test('글 한 줄 정보: 종류 · 작성자 · 날짜 · 공감 · 댓글 · 조회 (0인 공감·댓글은 뺌), 숨긴 글 표시', async () => {
    getBoards.mockResolvedValue({ data: { content: [
      row(1, '스터디 구해요', { likeCount: 2, commentCount: 1 }),
      row(2, '전공책 팝니다', { commentCount: 2, hidden: true }),
    ], totalPages: 1 } })
    getPopularBoards.mockResolvedValue({ data: [] })
    show()
    const first = (await screen.findByText('스터디 구해요')).closest('a')
    expect(first.querySelector('.board-meta').textContent).toBe('자유 · 익명 · 26.12.01 · 공감 2 · 댓글 1 · 조회 3')
    const second = screen.getByText('전공책 팝니다').closest('a')
    expect(second.querySelector('.board-meta').textContent).toBe('자유 · 익명 · 26.12.01 · 댓글 2 · 조회 3')
    expect(second.querySelector('.board-hidden').textContent).toBe('신고로 숨김')
  })

  test('인기글 카드: 순위 / 제목 / 공감 수, "최근 7일"', async () => {
    getBoards.mockResolvedValue({ data: { content: [], totalPages: 0 } })
    getPopularBoards.mockResolvedValue({ data: [row(10, '시험 기간 카페 추천', { likeCount: 12 })] })
    show()
    const sec = (await screen.findByRole('heading', { name: /인기글/ })).closest('section')
    expect(sec.classList.contains('ui-card')).toBe(true)
    expect(within(sec).getByText('최근 7일')).toBeTruthy()
    const link = within(sec).getByRole('link')
    expect([...link.children].map(el => el.textContent)).toEqual(['1', '시험 기간 카페 추천', '공감 12'])
    expect(link.getAttribute('href')).toBe('/boards/10')
  })

  test('검색: 칸에 쓰고 제출하면 검색 결과, 지우기', async () => {
    getBoards.mockResolvedValue({ data: { content: [], totalPages: 0 } })
    getPopularBoards.mockResolvedValue({ data: [] })
    searchBoards.mockResolvedValue({ data: [row(3, '카페 찾음')] })
    show()
    await screen.findByText('아직 글이 없어요. 첫 글을 남겨 보세요')
    fireEvent.change(screen.getByLabelText('글 검색'), { target: { value: '카페' } })
    fireEvent.click(within(screen.getByRole('search')).getByRole('button', { name: '검색' }))
    expect(await screen.findByText('카페 찾음')).toBeTruthy()
    expect(searchBoards).toHaveBeenCalledWith('카페', expect.objectContaining({ scope: 'SCHOOL', boardType: 'FREE' }))
    fireEvent.click(screen.getByRole('button', { name: '검색 지우기' }))
    expect(await screen.findByText('아직 글이 없어요. 첫 글을 남겨 보세요')).toBeTruthy()
  })

  test('떠 있는 글쓰기 알약 → 글쓰기 카드(지금 게시판), 열려 있는 동안 알약은 숨김, 취소하면 다시', async () => {
    getBoards.mockResolvedValue({ data: { content: [], totalPages: 0 } })
    getPopularBoards.mockResolvedValue({ data: [] })
    window.scrollTo = vi.fn()
    show()
    const fab = await screen.findByRole('button', { name: '글쓰기' })
    expect(fab.classList.contains('ui-fab')).toBe(true)
    fireEvent.click(fab)
    expect(screen.getByText('우리 학교 자유 게시판에 글쓰기')).toBeTruthy()
    expect(screen.queryByRole('button', { name: '글쓰기' })).toBeNull()
    fireEvent.click(screen.getByRole('button', { name: '취소' }))
    expect(screen.getByRole('button', { name: '글쓰기' })).toBeTruthy()
  })

  test('관리자 볼 학교 (2026-12-16): 홈에서 고른 학교(저장값)로 바로 열리고, 여기서 바꾸면 저장값도 바뀜, 꺼진 학교면 고르기 상태', async () => {
    auth.member = { memberNo: 9, role: 'ROLE_ADMIN', schoolVerified: false, schoolName: null }
    auth.isAdmin = true
    getBoards.mockResolvedValue({ data: { content: [row(1, '한빛 글')], totalPages: 1 } })
    getPopularBoards.mockResolvedValue({ data: [] })
    try {
      localStorage.setItem('adminViewSchoolId', '3')
      show('/boards?scope=SCHOOL')
      expect(await screen.findByText('한빛 글')).toBeTruthy()
      expect(getBoards).toHaveBeenLastCalledWith(expect.objectContaining({ scope: 'SCHOOL', schoolId: 3 }))
      expect(screen.getByRole('heading', { level: 1, name: '한빛대학교' })).toBeTruthy()
      const pick = screen.getByLabelText('학교 (관리자)')
      expect([...pick.options].map(o => o.textContent)).toEqual(['학교 고르기', '신구대학교', '한빛대학교'])
      fireEvent.change(pick, { target: { value: '1' } })
      expect(localStorage.getItem('adminViewSchoolId')).toBe('1')
      await vi.waitFor(() => expect(getBoards).toHaveBeenLastCalledWith(expect.objectContaining({ schoolId: 1 })))
      cleanup()
      vi.clearAllMocks()
      localStorage.setItem('adminViewSchoolId', '4')                                    // 꺼진 학교 → 400 대신 고르기 상태
      show('/boards?scope=SCHOOL')
      expect(await screen.findByText('볼 학교를 골라 주세요.')).toBeTruthy()
      expect(getBoards).not.toHaveBeenCalled()
    } finally {
      localStorage.removeItem('adminViewSchoolId')
      auth.member = { memberNo: 1, role: 'ROLE_USER', schoolVerified: true, schoolName: '신구대학교' }
      auth.isAdmin = false
    }
  })

  test('실명/익명 안내 (U8): 글쓰기 익명 칸 아래 한 줄, 칸에 aria-describedby로 연결. 비밀 게시판은 항상 익명이라 안 보임', async () => {
    getBoards.mockResolvedValue({ data: { content: [], totalPages: 0 } })
    getPopularBoards.mockResolvedValue({ data: [] })
    window.scrollTo = vi.fn()
    show()
    fireEvent.click(await screen.findByRole('button', { name: '글쓰기' }))
    const hint = screen.getByText('실명으로 쓰면 사진·자기소개 등 프로필이 보여요. 익명은 안 보여요')
    expect(screen.getByRole('checkbox', { name: '익명으로 쓰기' }).getAttribute('aria-describedby')).toBe(hint.id)
    cleanup()

    show('/boards?type=SECRET')
    fireEvent.click(await screen.findByRole('button', { name: '글쓰기' }))
    expect(screen.getByRole('checkbox', { name: /익명으로 쓰기/ }).disabled).toBe(true)
    expect(screen.queryByText('실명으로 쓰면 사진·자기소개 등 프로필이 보여요. 익명은 안 보여요')).toBeNull()
  })
})
