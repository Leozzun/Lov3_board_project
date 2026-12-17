package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import web.mvc.domain.TimetableShareSetting;

public interface TimetableShareSettingRepository extends JpaRepository<TimetableShareSetting, Long> {

    @Modifying
    @Query("DELETE FROM TimetableShareSetting s WHERE s.memberNo = :memberNo")
    int deleteByMemberNo(@Param("memberNo") Long memberNo);
}
