package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.domain.School;
import web.mvc.dto.board.BoardReqDto;
import web.mvc.dto.board.BoardResDto;
import web.mvc.dto.home.BoardPreviewResDto;
import web.mvc.exception.BoardException;
import web.mvc.exception.MemberException;
import web.mvc.repository.BoardLikeRepository;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.BoardViewRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.SchoolRepository;
import web.mvc.service.BoardService;
import web.mvc.service.S3FileService;
import web.mvc.service.SchoolVerificationService;
import web.mvc.text.ContactPatternChecker;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;

/**
 * 게시판 (UNIV3 U3, SPEC 8장)
 * - 우리 학교 게시판(자유·비밀·정보·과팅 후기): 같은 학교 인증 회원만 읽기·쓰기 (관리자는 schoolId로 읽기)
 * - 전체 게시판(자유): 로그인 회원 읽기, 학교 인증 회원 쓰기
 * - 비밀 게시판은 항상 익명, 나머지는 글마다 익명 선택. 익명 글은 작성자 정보를 응답에 넣지 않음
 * - 삭제는 상태만 DELETED (30일 뒤 BoardPurgeScheduler가 완전 삭제, 신고 처리·익명 작성자 확인용). 탈퇴는 바로 완전 삭제
 * - 학교를 바꾸면 이전 학교 글은 그 학교에 남고, 작성자는 보기·삭제만 가능
 * - 글 내용은 연락처 검사 커뮤니티 모드 (개인 연락처·연락 수단 링크만 차단, 일반 링크 허용)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class BoardServiceImpl implements BoardService {

    static final int DELETED_KEEP_DAYS = 30;
    private static final int TITLE_MAX = 100;
    private static final int CONTENT_MAX = 2000;
    private static final int SEARCH_MAX = 50;
    private static final String SCOPE_SCHOOL = "SCHOOL";
    private static final String SCOPE_ALL = "ALL";

    private final MemberRepository memberRepository;

    private final BoardRepository boardRepository;

    private final SchoolRepository schoolRepository;

    private final S3FileService s3FileService;

    private final SchoolVerificationService schoolVerificationService;

    private final ContactPatternChecker contactPatternChecker;

    private final Clock clock;

    private final BoardAccess boardAccess;

    private final BoardLikeRepository boardLikeRepository;

    private final BoardViewRepository boardViewRepository;

    // 인기글 점수 = 공감×3 + 댓글×2 + 조회수×0.1, 최근 7일 중 최대 3개 (설정값, SPEC 8-2)
    @Value("${board.popular.like-weight:3}")
    private double popularLikeWeight;
    @Value("${board.popular.comment-weight:2}")
    private double popularCommentWeight;
    @Value("${board.popular.view-weight:0.1}")
    private double popularViewWeight;
    @Value("${board.popular.days:7}")
    private int popularDays;
    @Value("${board.popular.size:3}")
    private int popularSize;

    @Override
    @Transactional(readOnly = true)
    public Page<BoardResDto> getBoards(String scope, String boardType, Long schoolId, int page, int size, Long viewerNo) {
        Member viewer = member(viewerNo);
        String type = boardType(scope, boardType);
        Long listSchoolId = listSchoolId(scope, schoolId, viewer);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), Sort.by(Sort.Direction.DESC, "boardId"));
        boolean admin = BoardAccess.isAdmin(viewer);                 // 관리자는 정지 회원 글·숨긴 글도 봄
        Page<Board> boards = boardRepository.findList(listSchoolId, type, admin, admin, pageable);
        Set<Long> liked = likedIds(boards.getContent(), viewerNo);
        return boards.map(b -> toResDto(b, viewerNo, liked));
    }

    @Override
    public BoardResDto getBoard(Long boardId, Long viewerNo) {
        Member viewer = member(viewerNo);
        Board board = boardAccess.readable(boardId, viewer, false);

        // 조회수: 같은 회원은 하루 1번, 본인 글은 안 셈 (새로고침으로 부풀리지 않게, U3-3)
        boolean mine = board.getMember().getMemberNo().equals(viewerNo);
        if (!mine && boardViewRepository.insertIgnore(boardId, viewerNo, LocalDate.now(clock)) == 1) {
            board.setViewCount(board.getViewCount() + 1);
        }

        return toResDto(board, viewerNo, boardLikeRepository.existsByBoardIdAndMemberNo(boardId, viewerNo) ? Set.of(boardId) : Set.of());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BoardResDto> getMyBoards(Long memberNo) {
        List<Board> boards = boardRepository.findByMember_MemberNoAndStatusNotOrderByBoardIdDesc(memberNo, Board.STATUS_DELETED);
        return boards.stream().map(b -> toResDto(b, memberNo, Set.of())).toList();     // 내 글은 공감할 수 없음
    }

    @Override
    @Transactional(readOnly = true)
    public List<BoardResDto> searchBoards(String keyword, String scope, String boardType, Long schoolId, Long viewerNo) {
        Member viewer = member(viewerNo);
        String type = boardType(scope, boardType);
        Long listSchoolId = listSchoolId(scope, schoolId, viewer);
        String word = keyword == null ? "" : keyword.strip();
        if (word.isEmpty()) return List.of();
        boolean admin = BoardAccess.isAdmin(viewer);
        List<Board> boards = boardRepository.search(listSchoolId, type, word, admin, admin, PageRequest.of(0, SEARCH_MAX));
        Set<Long> liked = likedIds(boards, viewerNo);
        return boards.stream().map(b -> toResDto(b, viewerNo, liked)).toList();
    }

    @Override
    public BoardResDto addBoard(BoardReqDto dto, Long memberNo) {

        Member member = member(memberNo);
        schoolVerificationService.requireSchoolVerified(member);      // 글쓰기는 학교 인증 후 (관리자 예외, U2)

        String scope = scope(dto.getScope());
        String type = boardType(scope, dto.getBoardType());
        School school = null;
        if (SCOPE_SCHOOL.equals(scope) && BoardAccess.isAdmin(member)) {
            // 관리자는 학교 인증 없이 고른 학교 게시판에 씀
            if (dto.getSchoolId() == null) throw new BoardException("학교를 골라 주세요.");
            school = schoolRepository.findById(dto.getSchoolId()).orElseThrow(() -> new BoardException("학교를 골라 주세요."));
        } else if (SCOPE_SCHOOL.equals(scope)) {
            if (member.getSchool() == null) {
                throw new BoardException("우리 학교 게시판은 학교 인증 회원만 쓸 수 있어요.", HttpStatus.FORBIDDEN);
            }
            school = member.getSchool();
        }

        Board board = new Board();
        board.setTitle(checkText(dto.getTitle(), TITLE_MAX, "제목"));
        board.setContent(checkText(dto.getContent(), CONTENT_MAX, "내용"));
        board.setBoardType(type);
        board.setSchool(school);
        board.setAnonymous(Board.TYPE_SECRET.equals(type) || Boolean.TRUE.equals(dto.getAnonymous()));
        board.setMember(member);

        return toResDto(boardRepository.save(board), memberNo, Set.of());
    }

    @Override
    public BoardResDto updateBoard(Long boardId, BoardReqDto dto, Long memberNo) {

        Board board = boardRepository.findById(boardId)
                .filter(b -> !Board.STATUS_DELETED.equals(b.getStatus()))
                .orElseThrow(() -> new BoardException("글번호 없음", HttpStatus.NOT_FOUND));

        if (!board.getMember().getMemberNo().equals(memberNo)) {
            throw new BoardException("본인 게시글만 수정 가능");
        }
        schoolVerificationService.requireSchoolVerified(board.getMember());   // 수정도 학교 인증 후 (U2)
        if (board.getSchool() != null && !BoardAccess.isAdmin(board.getMember()) && !BoardAccess.sameSchool(board.getSchool(), board.getMember().getSchool())) {
            throw new BoardException("이전 학교 게시판 글은 삭제만 할 수 있어요.", HttpStatus.FORBIDDEN);
        }

        board.setTitle(checkText(dto.getTitle(), TITLE_MAX, "제목"));
        board.setContent(checkText(dto.getContent(), CONTENT_MAX, "내용"));
        // 익명 여부는 비밀 게시판이 아니면 바꿀 수 있음 (보내지 않으면 그대로)
        if (dto.getAnonymous() != null && !Board.TYPE_SECRET.equals(board.getBoardType())) {
            board.setAnonymous(dto.getAnonymous());
        }

        return toResDto(board, memberNo, Set.of());
    }

    @Override
    public void deleteBoard(Long boardId, Long memberNo, String role) {

        Board board = boardRepository.findById(boardId)
                .filter(b -> !Board.STATUS_DELETED.equals(b.getStatus()))
                .orElseThrow(() -> new BoardException("글번호 없음", HttpStatus.NOT_FOUND));

        if (!board.getMember().getMemberNo().equals(memberNo) && !"ROLE_ADMIN".equals(role)) {
            throw new BoardException("권한 없음");
        }
        // 바로 지우지 않고 30일 보관 (신고 처리·익명 작성자 확인용), 화면에서는 바로 사라짐
        board.setStatus(Board.STATUS_DELETED);
        board.setDeleteDate(LocalDateTime.now(clock));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BoardResDto> getPopular(String scope, Long schoolId, Long viewerNo) {
        Member viewer = member(viewerNo);
        Long popularSchoolId = listSchoolId(scope, schoolId, viewer);
        List<Board> boards = boardRepository.findPopular(popularSchoolId, LocalDateTime.now(clock).minusDays(popularDays),
                popularLikeWeight, popularCommentWeight, popularViewWeight, PageRequest.of(0, popularSize));
        Set<Long> liked = likedIds(boards, viewerNo);
        return boards.stream().map(b -> toResDto(b, viewerNo, liked)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BoardPreviewResDto> getSchoolPreview(Long viewerNo, LocalDateTime since) {
        Member viewer = member(viewerNo);
        if (viewer.getSchool() == null) return List.of();
        return schoolPreview(viewer.getSchool().getSchoolId(), since);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BoardPreviewResDto> getSchoolPreviewBySchool(Long schoolId, LocalDateTime since) {
        return schoolPreview(schoolId, since);
    }

    private List<BoardPreviewResDto> schoolPreview(Long schoolId, LocalDateTime since) {
        // 쿼리 2번: ① 종류별 최신 글 번호·새 글 수 ② 그 글들 (종류마다 따로 조회하지 않음)
        Map<String, Object[]> byType = new HashMap<>();
        for (Object[] row : boardRepository.summarizeSchool(schoolId, since)) byType.put((String) row[0], row);
        List<Long> ids = byType.values().stream().map(r -> (Long) r[1]).toList();
        Map<Long, Board> boards = new HashMap<>();
        if (!ids.isEmpty()) boardRepository.findWithMemberByIdIn(ids).forEach(b -> boards.put(b.getBoardId(), b));
        return Board.SCHOOL_TYPES.stream().map(type -> {
            Object[] row = byType.get(type);
            if (row == null) return new BoardPreviewResDto(type, null, 0);
            Board b = boards.get((Long) row[1]);
            BoardPreviewResDto.Item item = b == null ? null : new BoardPreviewResDto.Item(b.getBoardId(), b.getTitle(), b.getRegDate(),
                    b.isAnonymous(), b.isAnonymous() ? null : b.getMember().getName());
            return new BoardPreviewResDto(type, item, ((Number) row[2]).longValue());
        }).toList();
    }

    @Override
    public int purgeOldViews() {
        return boardViewRepository.deleteBefore(LocalDate.now(clock));
    }

    @Override
    public int purgeDeleted() {
        return boardRepository.purgeDeletedBefore(LocalDateTime.now(clock).minusDays(DELETED_KEEP_DAYS));
    }

    // 목록·검색의 학교: 전체면 null, 우리 학교면 내 학교 (관리자는 schoolId 필수)
    private Long listSchoolId(String scope, Long schoolId, Member viewer) {
        if (!SCOPE_SCHOOL.equals(scope(scope))) return null;
        if (BoardAccess.isAdmin(viewer)) {
            if (schoolId == null || !schoolRepository.existsById(schoolId)) {
                throw new BoardException("학교를 골라 주세요.");
            }
            return schoolId;
        }
        if (viewer.getSchool() == null) {
            throw new BoardException("학교 인증을 하면 우리 학교 게시판을 볼 수 있어요.", HttpStatus.FORBIDDEN);
        }
        return viewer.getSchool().getSchoolId();
    }

    private String scope(String value) {
        if (value == null || value.isBlank()) return SCOPE_ALL;
        String s = value.strip().toUpperCase(Locale.ROOT);
        if (!SCOPE_SCHOOL.equals(s) && !SCOPE_ALL.equals(s)) throw new BoardException("게시판이 올바르지 않아요.");
        return s;
    }

    // 게시판 종류: 기본 자유, 전체 게시판은 자유만
    private String boardType(String scope, String value) {
        String type = value == null || value.isBlank() ? Board.TYPE_FREE : value.strip().toUpperCase(Locale.ROOT);
        if (!Board.SCHOOL_TYPES.contains(type)) throw new BoardException("게시판 종류가 올바르지 않아요.");
        if (SCOPE_ALL.equals(scope(scope)) && !Board.TYPE_FREE.equals(type)) {
            throw new BoardException("전체 게시판은 자유 게시판만 있어요.");
        }
        return type;
    }

    // 길이 + 연락처 검사(커뮤니티 모드)
    private String checkText(String value, int max, String label) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) throw new BoardException(label + "을(를) 입력해 주세요.");
        if (text.codePointCount(0, text.length()) > max) throw new BoardException(label + "은(는) " + max + "자 이하로 입력해 주세요.");
        contactPatternChecker.findContact(text, ContactPatternChecker.Mode.COMMUNITY).ifPresent(found -> {
            throw new BoardException(ContactPatternChecker.rejectMessage(found));
        });
        return text;
    }

    private Member member(Long memberNo) {
        return memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원 번호 없음"));
    }

    // 목록에서 보는 사람이 공감한 글
    private Set<Long> likedIds(List<Board> boards, Long viewerNo) {
        if (boards.isEmpty()) return Set.of();
        return new HashSet<>(boardLikeRepository.findLikedBoardIds(viewerNo, boards.stream().map(Board::getBoardId).toList()));
    }

    // 게시글 응답 DTO 생성 (사진 키 → 서명 URL). 익명 글은 작성자 정보를 넣지 않으므로 URL도 만들지 않음
    private BoardResDto toResDto(Board board, Long viewerNo, Set<Long> liked) {
        List<String> writerPhotoUrls = board.isAnonymous() ? List.of() : photoUrls(board.getMember());
        return new BoardResDto(board, true, writerPhotoUrls, viewerNo, liked.contains(board.getBoardId()));
    }

    private List<String> photoUrls(Member member) {
        return member.getPhotos().stream().map(p -> s3FileService.getUrl(p.getImageKey())).toList();
    }
}
