package web.mvc.service.impl;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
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
    private final int linkQuietStart;         // 마감이 [시작, 끝) 시에 걸리면 그날 linkDeferTo 시로 미룸 (서울 시각, U5-3)
    private final int linkQuietEnd;
    private final int linkDeferTo;

    public MeetingSettings(@Value("${meeting.draft.meet-day:FRIDAY}") DayOfWeek meetDay,
                           @Value("${meeting.draft.meet-time:18:00}") LocalTime meetTime,
                           @Value("${meeting.apply-close-hours:48}") int applyCloseHours,
                           @Value("${meeting.duration-minutes:120}") int durationMinutes,
                           @Value("${meeting.gender-cap.2:16}") int genderCap2,
                           @Value("${meeting.gender-cap.3:24}") int genderCap3,
                           @Value("${meeting.gender-cap.4:32}") int genderCap4,
                           @Value("${meeting.link-hours:12}") int linkHours,
                           @Value("${meeting.link-before-hours:24}") int linkBeforeHours,
                           @Value("${meeting.link-quiet-start:0}") int linkQuietStart,
                           @Value("${meeting.link-quiet-end:9}") int linkQuietEnd,
                           @Value("${meeting.link-defer-to:12}") int linkDeferTo) {
        this.meetDay = meetDay;
        this.meetTime = meetTime;
        this.applyCloseHours = applyCloseHours;
        this.durationMinutes = durationMinutes;
        this.genderCap2 = genderCap2;
        this.genderCap3 = genderCap3;
        this.genderCap4 = genderCap4;
        this.linkHours = linkHours;
        this.linkBeforeHours = linkBeforeHours;
        this.linkQuietStart = linkQuietStart;
        this.linkQuietEnd = linkQuietEnd;
        this.linkDeferTo = linkDeferTo;
    }

    // 오픈채팅 링크 마감 (SPEC 9-5): 매칭 + N시간, 새벽(0~9시)에 걸리면 그날 12:00으로 미룸, 단 모임 M시간 전을 넘지 않음
    public LocalDateTime linkDeadline(LocalDateTime matchedAt, LocalDateTime meetAt) {
        return linkDeadline(matchedAt, meetAt, linkHours, linkBeforeHours, linkQuietStart, linkQuietEnd, linkDeferTo);
    }

    static LocalDateTime linkDeadline(LocalDateTime matchedAt, LocalDateTime meetAt, int hours, int beforeHours,
                                      int quietStart, int quietEnd, int deferTo) {
        LocalDateTime d = matchedAt.plusHours(hours);
        int h = d.getHour();
        boolean quiet = quietStart <= quietEnd ? h >= quietStart && h < quietEnd : h >= quietStart || h < quietEnd;
        if (quiet) {
            // 끝이 다음 날로 넘어가는 범위(예: 23~9시)에서 23시에 걸리면 다음 날 deferTo
            LocalDateTime deferred = d.toLocalDate().atTime(deferTo, 0);
            d = deferred.isBefore(d) ? deferred.plusDays(1) : deferred;
        }
        LocalDateTime latest = meetAt.minusHours(beforeHours);
        return latest.isBefore(d) ? latest : d;
    }

    public int genderCap(int teamSize) {
        return switch (teamSize) {
            case 2 -> genderCap2;
            case 4 -> genderCap4;
            default -> genderCap3;
        };
    }
}
