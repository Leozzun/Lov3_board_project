package web.mvc.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.Report;

import java.time.LocalDateTime;
import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByTargetTypeAndTargetIdAndMemberNo(String targetType, Long targetId, Long memberNo);

    boolean existsByTargetTypeAndTargetId(String targetType, Long targetId);

    // 자동 숨김 숫자: 처리 전 + 학교 인증 회원 신고 (같은 사람은 유니크 키로 1번)
    long countByTargetTypeAndTargetIdAndStatusAndCountedTrue(String targetType, Long targetId, String status);

    List<Report> findByStatusOrderByReportIdDesc(String status, Pageable pageable);

    // 관리자 처리: 그 대상의 처리 전 신고를 모두 처리 완료로
    @Modifying
    @Query("UPDATE Report r SET r.status = 'HANDLED', r.handledAction = :action, r.handlerMemberNo = :handlerNo, r.handledDate = :now " +
           "WHERE r.targetType = :targetType AND r.targetId = :targetId AND r.status = 'PENDING'")
    int markHandled(@Param("targetType") String targetType, @Param("targetId") Long targetId,
                    @Param("action") String action, @Param("handlerNo") Long handlerNo, @Param("now") LocalDateTime now);

    // 탈퇴: 내가 한 신고 + 나를 대상으로 한 사용자 신고
    @Modifying
    @Query("DELETE FROM Report r WHERE r.memberNo = :memberNo OR (r.targetType = 'MEMBER' AND r.targetId = :memberNo)")
    int deleteOfMember(@Param("memberNo") Long memberNo);

    // 완전 삭제된 글·댓글의 신고 정리 (대상이 여러 종류라 FK가 없음)
    @Modifying
    @Query(value = "DELETE r FROM report r LEFT JOIN board b ON b.board_id = r.target_id " +
                   "WHERE r.target_type = 'BOARD' AND b.board_id IS NULL", nativeQuery = true)
    int deleteOrphanBoardReports();

    @Modifying
    @Query(value = "DELETE r FROM report r LEFT JOIN board_comment c ON c.board_comment_id = r.target_id " +
                   "WHERE r.target_type = 'COMMENT' AND c.board_comment_id IS NULL", nativeQuery = true)
    int deleteOrphanCommentReports();

    // 보관 기간 (U8): 처리 완료 후 cutoff보다 오래된 신고 (대기 중인 신고는 남김)
    @Modifying
    @Query("DELETE FROM Report r WHERE r.status = 'HANDLED' AND r.handledDate < :cutoff")
    int deleteHandledBefore(@Param("cutoff") LocalDateTime cutoff);
}
