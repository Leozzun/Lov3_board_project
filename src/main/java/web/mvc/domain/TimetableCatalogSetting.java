package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 과목 목록 안내를 본 시각과 "내 과목을 과목 목록에 쓰지 않기" (V46, SPEC 7-6). 회원당 1줄, 없으면 안내를 아직 안 봄 → 목록에 안 셈
@Entity
@Table(name = "timetable_catalog_setting")
@Getter @Setter @NoArgsConstructor
public class TimetableCatalogSetting {

    @Id
    @Column(name = "member_no")
    private Long memberNo;

    @Column(name = "excluded", nullable = false)
    private boolean excluded;

    @Column(name = "notice_date", nullable = false)
    private LocalDateTime noticeDate;

    @Column(name = "mod_date", nullable = false)
    private LocalDateTime modDate;
}
