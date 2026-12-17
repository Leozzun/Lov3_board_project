package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 시간표 공유 설정 (V44, SPEC 7-6). 회원당 1줄, 없으면 아직 안 물어봄 (학교를 바꾸면 지워서 다시 물어봄)
@Entity
@Table(name = "timetable_share_setting")
@Getter @Setter @NoArgsConstructor
public class TimetableShareSetting {

    @Id
    @Column(name = "member_no")
    private Long memberNo;

    @Column(name = "shared", nullable = false)
    private boolean shared;

    @Column(name = "mod_date", nullable = false)
    private LocalDateTime modDate;
}
