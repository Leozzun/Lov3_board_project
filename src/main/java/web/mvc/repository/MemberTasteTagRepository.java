package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MemberTasteTag;

public interface MemberTasteTagRepository extends JpaRepository<MemberTasteTag, Long> {

    // 회원의 보이는 태그만 삭제 (숨긴 태그는 회원이 다시 고를 수 없으므로 그대로 유지)
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("DELETE FROM MemberTasteTag m WHERE m.member.memberNo = :memberNo AND m.tag.tagId IN (SELECT t.tagId FROM TasteTag t WHERE t.active = true)")
    void deleteActiveByMemberNo(@Param("memberNo") Long memberNo);

    // 탈퇴: 숨긴 태그 포함 전부 삭제
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("DELETE FROM MemberTasteTag m WHERE m.member.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);
}
