package web.mvc.dto.report;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 관리자 "게시판 신고" 목록 한 줄 = 신고된 대상 하나
 * - boardId: 글이면 그 글, 댓글이면 댓글이 달린 글 (사용자 신고는 null)
 * - title: 글 제목 (댓글이면 댓글이 달린 글의 제목)
 * - targetStatus: 글·댓글은 ACTIVE / HIDDEN / DELETED, 사용자는 회원 상태
 * - writerNo·writerName: 실명 글·댓글·사용자 신고만. 익명이면 null ("작성자 확인"으로 따로 봄)
 * - countedCount: 학교 인증 회원 신고 수 (자동 숨김 기준)
 */
public record AdminReportResDto(String targetType, Long targetId, Long boardId, String title, String content,
                                String targetStatus, boolean anonymous, Long writerNo, String writerName, String schoolName,
                                int reportCount, int countedCount, LocalDateTime lastReportDate,
                                String handledAction, LocalDateTime handledDate, List<Item> reports) {

    // 신고 한 건 (신고한 사람은 보여주지 않음)
    public record Item(String reason, String detail, boolean counted, LocalDateTime regDate) {
    }
}
