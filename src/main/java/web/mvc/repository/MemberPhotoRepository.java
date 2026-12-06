package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.MemberPhoto;

public interface MemberPhotoRepository extends JpaRepository<MemberPhoto, Long> {

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM MemberPhoto p WHERE p.member.memberNo = :memberNo")
    void deleteByMemberNo(@Param("memberNo") Long memberNo);

    // 같은 사진 키를 다른 회원이 쓰는지 (legacy/ 사진 삭제 판단)
    boolean existsByImageKeyAndMember_MemberNoNot(String imageKey, Long memberNo);

    boolean existsByImageKey(String imageKey);
}
