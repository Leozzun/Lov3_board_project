package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Board;
import web.mvc.domain.BoardComment;
import web.mvc.domain.Member;
import web.mvc.domain.Report;
import web.mvc.dto.report.ReportReqDto;
import web.mvc.exception.BoardException;
import web.mvc.exception.MemberException;
import web.mvc.repository.BoardCommentRepository;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.ReportRepository;
import web.mvc.service.ReportService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 신고 (UNIV3 U3-4, SPEC 13)
 * - 대상: 글·댓글·사용자. 읽을 수 있는 글·댓글만 신고할 수 있고, 내 글·댓글·나 자신은 안 됨. 같은 대상은 1번
 * - 학교 인증 전 회원도 신고할 수 있지만 기록만 하고 자동 숨김 숫자에는 안 셈 (counted)
 * - 서로 다른 학교 인증 회원의 처리 전 신고가 board.report.hide-threshold(3)에 닿으면 글·댓글 자동 숨김 → 관리자가 복구·삭제
 * - 글 행을 잠그고 세서, 동시에 신고가 들어와도 숨김 판단이 겹치지 않음 (댓글은 그 댓글이 달린 글 행)
 * - 사용자 신고는 숨김 없이 관리자 목록에만
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ReportServiceImpl implements ReportService {

    private static final int DETAIL_MAX = 500;

    private final ReportRepository reportRepository;
    private final BoardRepository boardRepository;
    private final BoardCommentRepository boardCommentRepository;
    private final MemberRepository memberRepository;
    private final BoardAccess boardAccess;
    private final Clock clock;

    @Value("${board.report.hide-threshold:3}")
    private int hideThreshold;

    @Override
    public void report(ReportReqDto dto, Long memberNo) {
        Member reporter = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원 번호 없음"));
        String targetType = targetType(dto.getTargetType());
        Long targetId = dto.getTargetId();
        if (targetId == null) throw new BoardException("신고할 대상을 골라 주세요.");
        String reason = reason(dto.getReason());
        String detail = detail(dto.getDetail(), reason);

        Board board = null;
        BoardComment comment = null;
        switch (targetType) {
            case Report.TARGET_BOARD -> {
                board = boardAccess.readable(targetId, reporter, true);          // 글 행 잠금
                if (board.getMember().getMemberNo().equals(memberNo)) throw new BoardException("내 글은 신고할 수 없어요.");
            }
            case Report.TARGET_COMMENT -> {
                comment = boardCommentRepository.findById(targetId)
                        .filter(c -> BoardComment.STATUS_ACTIVE.equals(c.getStatus()))
                        .orElseThrow(() -> new BoardException("댓글이 없어요.", HttpStatus.NOT_FOUND));
                board = boardAccess.readable(comment.getBoard().getBoardId(), reporter, true);
                if (comment.getMember().getMemberNo().equals(memberNo)) throw new BoardException("내 댓글은 신고할 수 없어요.");
            }
            default -> {
                Member target = memberRepository.findById(targetId)
                        .filter(m -> !Member.STATUS_WITHDRAWN.equals(m.getStatus()))
                        .orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다.", HttpStatus.NOT_FOUND));
                if (target.getMemberNo().equals(memberNo)) throw new MemberException("나 자신은 신고할 수 없어요.");
            }
        }

        if (reportRepository.existsByTargetTypeAndTargetIdAndMemberNo(targetType, targetId, memberNo)) {
            throw new BoardException("이미 신고했어요.", HttpStatus.CONFLICT);
        }
        Report report = new Report();
        report.setTargetType(targetType);
        report.setTargetId(targetId);
        report.setMemberNo(memberNo);
        report.setReason(reason);
        report.setDetail(detail);
        report.setCounted(reporter.isSchoolVerified());
        report.setRegDate(LocalDateTime.now(clock));
        try {
            reportRepository.saveAndFlush(report);
        } catch (DataIntegrityViolationException e) {                          // 사용자 신고를 동시에 두 번 보낸 경우
            throw new BoardException("이미 신고했어요.", HttpStatus.CONFLICT);
        }

        if (!report.isCounted() || Report.TARGET_MEMBER.equals(targetType)) return;
        long counted = reportRepository.countByTargetTypeAndTargetIdAndStatusAndCountedTrue(targetType, targetId, Report.STATUS_PENDING);
        if (counted < hideThreshold) return;
        if (comment != null) hideComment(comment);
        else hideBoard(board);
    }

    @Override
    public void onWithdraw(Long memberNo) {
        reportRepository.deleteOfMember(memberNo);
        purgeOrphans();                                                          // 탈퇴로 지워진 내 글·댓글의 신고
    }

    @Override
    public int purgeOrphans() {
        return reportRepository.deleteOrphanBoardReports() + reportRepository.deleteOrphanCommentReports();
    }

    // 숨김·복구 (자동 숨김과 관리자 처리 공용). 댓글 수는 보이는(ACTIVE) 댓글만 셈
    static void hideBoard(Board board) {
        if (Board.STATUS_ACTIVE.equals(board.getStatus())) board.setStatus(Board.STATUS_HIDDEN);
    }

    static void hideComment(BoardComment comment) {
        if (!BoardComment.STATUS_ACTIVE.equals(comment.getStatus())) return;
        comment.setStatus(BoardComment.STATUS_HIDDEN);
        Board board = comment.getBoard();
        board.setCommentCount(Math.max(0, board.getCommentCount() - 1));
    }

    static String targetType(String value) {
        String type = value == null ? "" : value.strip().toUpperCase(Locale.ROOT);
        if (!Report.TARGET_TYPES.contains(type)) throw new BoardException("신고 대상 종류가 올바르지 않아요.");
        return type;
    }

    private String reason(String value) {
        String reason = value == null ? "" : value.strip().toUpperCase(Locale.ROOT);
        if (!Report.REASONS.contains(reason)) throw new BoardException("신고 사유를 골라 주세요.");
        return reason;
    }

    private String detail(String value, String reason) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) {
            if (Report.REASON_ETC.equals(reason)) throw new BoardException("기타 사유를 적어 주세요.");
            return null;
        }
        if (text.codePointCount(0, text.length()) > DETAIL_MAX) throw new BoardException("신고 내용은 " + DETAIL_MAX + "자 이하로 입력해 주세요.");
        return text;
    }
}
