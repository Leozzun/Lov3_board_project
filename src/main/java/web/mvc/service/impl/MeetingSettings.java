package web.mvc.service.impl;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalTime;

// 미팅 설정값 (U5-1, SPEC 9-2). application.properties의 meeting.*
@Getter
@Component
public class MeetingSettings {

    private final DayOfWeek meetDay;          // 자동 생성 모임의 만나는 요일 (다음 주)
    private final LocalTime meetTime;         // 만나는 시각
    private final int applyCloseHours;        // 모집 마감 = 만나는 시각 - N시간
    private final int durationMinutes;        // 모임 끝 = 만나는 시각 + N분
    private final int genderCap2;
    private final int genderCap3;
    private final int genderCap4;
    private final int linkHours;              // 오픈채팅 링크 마감 = min(매칭 + N시간, 모임 M시간 전)
    private final int linkBeforeHours;

    public MeetingSettings(@Value("${meeting.draft.meet-day:FRIDAY}") DayOfWeek meetDay,
                           @Value("${meeting.draft.meet-time:18:00}") LocalTime meetTime,
                           @Value("${meeting.apply-close-hours:48}") int applyCloseHours,
                           @Value("${meeting.duration-minutes:120}") int durationMinutes,
                           @Value("${meeting.gender-cap.2:16}") int genderCap2,
                           @Value("${meeting.gender-cap.3:24}") int genderCap3,
                           @Value("${meeting.gender-cap.4:32}") int genderCap4,
                           @Value("${meeting.link-hours:12}") int linkHours,
                           @Value("${meeting.link-before-hours:24}") int linkBeforeHours) {
        this.meetDay = meetDay;
        this.meetTime = meetTime;
        this.applyCloseHours = applyCloseHours;
        this.durationMinutes = durationMinutes;
        this.genderCap2 = genderCap2;
        this.genderCap3 = genderCap3;
        this.genderCap4 = genderCap4;
        this.linkHours = linkHours;
        this.linkBeforeHours = linkBeforeHours;
    }

    public int genderCap(int teamSize) {
        return switch (teamSize) {
            case 2 -> genderCap2;
            case 4 -> genderCap4;
            default -> genderCap3;
        };
    }
}
