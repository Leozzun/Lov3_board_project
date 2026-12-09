package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.AnonymousRevealLog;
import web.mvc.domain.Board;
import web.mvc.domain.BoardComment;
import web.mvc.domain.Member;
import web.mvc.domain.Report;
import web.mvc.dto.report.AdminReportResDto;
import web.mvc.dto.report.AnonymousRevealLogResDto;
import web.mvc.dto.report.AnonymousRevealReqDto;
import web.mvc.dto.report.AnonymousRevealResDto;
import web.mvc.dto.report.ReportHandleReqDto;
import web.mvc.exception.BoardException;
import web.mvc.repository.AnonymousRevealLogRepository;
import web.mvc.repository.BoardCommentRepository;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.ReportRepository;
import web.mvc.service.AdminReportService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 관리자 "게시판 신고" (UNIV3 U3-4, SPEC 8-4·13)
 * - 목록은 신고된 대상 하나당 한 줄 (최근 신고 순). 신고한 사람은 보여주지 않음
 * - 처리: 숨김 / 복구(숨김 해제) / 삭제(30일 보관 뒤 완전 삭제) / 문제 없음. 처리하면 그 대상의 처리 전 신고가 모두 처리 완료가 됨
 *   (복구한 뒤 다시 숨기려면 처리 전 신고가 새로 기준 수만큼 쌓여야 함)
 * - 익명 작성자 확인: 신고된 익명 글·댓글만, 사유 필수, 확인할 때마다 열람 기록(지우는 기능 없음)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminReportServiceImpl implements AdminReportService {

    private static final int HANDLED_LIST_MAX = 200;
    private static final int REVEAL_LOG_MAX = 100;
    private static final int REASON_MAX = 500;

    private final ReportRepository reportRepository;
    private final AnonymousRevealLogRepository anonymousRevealLogRepository;
    private final BoardRepository boardRepository;
    private final BoardCommentRepository boardCommentRepository;
    private final MemberRepository memberRepository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<AdminReportResDto> getReports(String status) {
        String reportStatus = Report.STATUS_HANDLED.equalsIgnoreCase(status) ? Report.STATUS_HANDLED : Report.STATUS_PENDING;
        Pageable page = Report.STATUS_HANDLED.equals(reportStatus) ? PageRequest.of(0, HANDLED_LIST_MAX) : Pageable.unpaged();
        Map<String, List<Report>> byTarget = reportRepository.findByStatusOrderByReportIdDesc(reportStatus, page).stream()
                .collect(Collectors.groupingBy(r -> r.getTargetType() + ":" + r.getTargetId(), LinkedHashMap::new, Collectors.toList()));

        Map<Long, Board> boards = byId(ids(byTarget, Report.TARGET_BOARD), boardRepository::findAllById, Board::getBoardId);
        Map<Long, BoardComment> comments = byId(ids(byTarget, Report.TARGET_COMMENT), boardCommentRepository::findAllById, BoardComment::getBoardCommentId);
        Map<Long, Member> members = byId(ids(byTarget, Report.TARGET_MEMBER), memberRepository::findAllById, Member::getMemberNo);

        List<AdminReportResDto> result = new ArrayList<>();
        for (List<Report> reports : byTarget.values()) {
            Report first = reports.get(0);
            AdminReportResDto dto = switch (first.getTargetType()) {
                case Report.TARGET_BOARD -> {
                    Board b = boards.get(first.getTargetId());
                    yield b == null ? null : toResDto(reports, b.getBoardId(), b.getTitle(), b.getContent(), b.getStatus(),
                            b.isAnonymous(), b.getMember(), b);
                }
                case Report.TARGET_COMMENT -> {
                    BoardComment c = comments.get(first.getTargetId());
                    yield c == null ? null : toResDto(reports, c.getBoard().getBoardId(), c.getBoard().getTitle(), c.getContent(), c.getStatus(),
                            c.isAnonymous(), c.getMember(), c.getBoard());
                }
                default -> {
                    Member m = members.get(first.getTargetId());
                    yield m == null ? null : toResDto(reports, null, null, null, m.getStatus(), false, m, null);
                }
            };
            if (dto != null) result.add(dto);       // 완전 삭제된 대상은 건너뜀 (신고는 04:30에 정리)
        }
        return result;
    }

    @Override
    public void handle(ReportHandleReqDto dto, Long adminNo) {
        String targetType = ReportServiceImpl.targetType(dto.getTargetType());
        Long targetId = dto.getTargetId();
        String action = dto.getAction() == null ? "" : dto.getAction().strip().toUpperCase(Locale.ROOT);
        if (!Report.ACTIONS.contains(action)) throw new BoardException("처리 방법이 올바르지 않아요.");
        requireReported(targetType, targetId);

        switch (targetType) {
            case Report.TARGET_BOARD -> {
                Board board = boardRepository.findByIdForUpdate(targetId).orElseThrow(this::targetGone);
                switch (action) {
                    case Report.ACTION_HIDE -> ReportServiceImpl.hideBoard(board);
                    case Report.ACTION_RESTORE -> {
                        if (Board.STATUS_HIDDEN.equals(board.getStatus())) board.setStatus(Board.STATUS_ACTIVE);
                    }
                    case Report.ACTION_DELETE -> {
                        if (!Board.STATUS_DELETED.equals(board.getStatus())) {
                            board.setStatus(Board.STATUS_DELETED);
                            board.setDeleteDate(LocalDateTime.now(clock));
                        }
                    }
                    default -> { }
                }
            }
            case Report.TARGET_COMMENT -> {
                BoardComment comment = boardCommentRepository.findById(targetId).orElseThrow(this::targetGone);
                Board board = boardRepository.findByIdForUpdate(comment.getBoard().getBoardId()).orElseThrow(this::targetGone);  // 댓글 수
                switch (action) {
                    case Report.ACTION_HIDE -> ReportServiceImpl.hideComment(comment);
                    case Report.ACTION_RESTORE -> {
                        if (BoardComment.STATUS_HIDDEN.equals(comment.getStatus())) {
                            comment.setStatus(BoardComment.STATUS_ACTIVE);
                            board.setCommentCount(board.getCommentCount() + 1);
                        }
                    }
                    case Report.ACTION_DELETE -> {
                        if (BoardComment.STATUS_ACTIVE.equals(comment.getStatus())) {
                            board.setCommentCount(Math.max(0, board.getCommentCount() - 1));
                        }
                        if (!BoardComment.STATUS_DELETED.equals(comment.getStatus())) {
                            comment.setStatus(BoardComment.STATUS_DELETED);
                            comment.setDeleteDate(LocalDateTime.now(clock));
                        }
                    }
                    default -> { }
                }
            }
            default -> {
                // 사용자 신고는 확인만 (경고·정지는 회원 관리 탭)
                if (!Report.ACTION_DISMISS.equals(action)) throw new BoardException("사용자 신고는 '문제 없음'으로만 처리할 수 있어요. 정지는 회원 관리에서 해 주세요.");
            }
        }
        reportRepository.markHandled(targetType, targetId, action, adminNo, LocalDateTime.now(clock));
    }

    @Override
    public AnonymousRevealResDto reveal(AnonymousRevealReqDto dto, Long adminNo) {
        String targetType = ReportServiceImpl.targetType(dto.getTargetType());
        Long targetId = dto.getTargetId();
        if (Report.TARGET_MEMBER.equals(targetType)) throw new BoardException("익명 글·댓글만 작성자를 확인할 수 있어요.");
        String reason = dto.getReason() == null ? "" : dto.getReason().strip();
        if (reason.isEmpty()) throw new BoardException("확인 사유를 적어 주세요.");
        if (reason.codePointCount(0, reason.length()) > REASON_MAX) throw new BoardException("확인 사유는 " + REASON_MAX + "자 이하로 입력해 주세요.");
        requireReported(targetType, targetId);       // 신고된 글·댓글만

        Member writer;
        boolean anonymous;
        if (Report.TARGET_BOARD.equals(targetType)) {
            Board board = boardRepository.findById(targetId).orElseThrow(this::targetGone);
            writer = board.getMember();
            anonymous = board.isAnonymous();
        } else {
            BoardComment comment = boardCommentRepository.findById(targetId).orElseThrow(this::targetGone);
            writer = comment.getMember();
            anonymous = comment.isAnonymous();
        }
        if (!anonymous) throw new BoardException("익명 글·댓글이 아니에요. 목록에서 작성자를 볼 수 있어요.");

        AnonymousRevealLog log = new AnonymousRevealLog();
        log.setAdminMemberNo(adminNo);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setWriterMemberNo(writer.getMemberNo());
        log.setReason(reason);
        log.setRegDate(LocalDateTime.now(clock));
        anonymousRevealLogRepository.save(log);

        return new AnonymousRevealResDto(writer.getMemberNo(), writer.getName(), writer.getStatus(),
                writer.getSchool() == null ? null : writer.getSchool().getSchoolName());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnonymousRevealLogResDto> getRevealLogs() {
        List<AnonymousRevealLog> logs = anonymousRevealLogRepository.findAllByOrderByAnonymousRevealLogIdDesc(PageRequest.of(0, REVEAL_LOG_MAX));
        Map<Long, Member> admins = byId(logs.stream().map(AnonymousRevealLog::getAdminMemberNo).collect(Collectors.toSet()),
                memberRepository::findAllById, Member::getMemberNo);
        return logs.stream().map(l -> new AnonymousRevealLogResDto(l.getAnonymousRevealLogId(), l.getAdminMemberNo(),
                admins.containsKey(l.getAdminMemberNo()) ? admins.get(l.getAdminMemberNo()).getName() : null,
                l.getTargetType(), l.getTargetId(), l.getWriterMemberNo(), l.getReason(), l.getRegDate())).toList();
    }

    private void requireReported(String targetType, Long targetId) {
        if (targetId == null || !reportRepository.existsByTargetTypeAndTargetId(targetType, targetId)) {
            throw new BoardException("신고된 대상이 아니에요.", HttpStatus.NOT_FOUND);
        }
    }

    private BoardException targetGone() {
        return new BoardException("이미 완전히 지워진 대상이에요.", HttpStatus.NOT_FOUND);
    }

    // 실명 글·댓글·사용자 신고만 작성자 표시, 익명은 "작성자 확인"으로
    private AdminReportResDto toResDto(List<Report> reports, Long boardId, String title, String content, String targetStatus,
                                       boolean anonymous, Member writer, Board board) {
        Report first = reports.get(0);
        List<AdminReportResDto.Item> items = reports.stream()
                .map(r -> new AdminReportResDto.Item(r.getReason(), r.getDetail(), r.isCounted(), r.getRegDate())).toList();
        int counted = (int) reports.stream().filter(Report::isCounted).count();
        String schoolName = board != null && board.getSchool() != null ? board.getSchool().getSchoolName() : null;
        return new AdminReportResDto(first.getTargetType(), first.getTargetId(), boardId, title, content, targetStatus, anonymous,
                anonymous ? null : writer.getMemberNo(), anonymous ? null : writer.getName(), schoolName,
                reports.size(), counted, first.getRegDate(), first.getHandledAction(), first.getHandledDate(), items);
    }

    private static Set<Long> ids(Map<String, List<Report>> byTarget, String targetType) {
        return byTarget.values().stream().map(l -> l.get(0)).filter(r -> targetType.equals(r.getTargetType()))
                .map(Report::getTargetId).collect(Collectors.toSet());
    }

    private static <T> Map<Long, T> byId(Set<Long> ids, Function<Iterable<Long>, List<T>> finder, Function<T, Long> idOf) {
        if (ids.isEmpty()) return Map.of();
        return finder.apply(ids).stream().collect(Collectors.toMap(idOf, t -> t));
    }
}
