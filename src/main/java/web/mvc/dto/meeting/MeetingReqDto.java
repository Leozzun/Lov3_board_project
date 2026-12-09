package web.mvc.dto.meeting;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

// 관리자 모임 등록(전부) / 수정(보낸 항목만, null = 그대로. 초안은 시각·정원·소개글, 모집 중은 정원·소개글만)
@Getter @Setter @NoArgsConstructor
public class MeetingReqDto {

    private String kind;              // DEPT(과팅, 학교 1개) / SCHOOL(학팅, 학교 2개 이상) — 등록 때만
    private Integer teamSize;         // 2·3·4 — 등록 때만
    private List<Long> schoolIds;     // 등록 때만
    private LocalDateTime meetAt;
    private LocalDateTime applyEnd;   // 비우면 만나는 시각 - 48시간(설정값)
    private Integer genderCap;        // 비우면 형태별 기본값
    private String intro;             // 500자
}
