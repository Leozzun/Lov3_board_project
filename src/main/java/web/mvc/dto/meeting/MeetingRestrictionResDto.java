package web.mvc.dto.meeting;

import web.mvc.service.impl.MeetingWarningService;

import java.time.LocalDateTime;
import java.util.List;

// 내 미팅 경고·신청 제한 (U5-4, SPEC 9-10). restrictedUntil이 있으면 그때까지 신청 불가. warnings = 지금 셈에 들어가는(90일 안) 경고
public record MeetingRestrictionResDto(LocalDateTime restrictedUntil, long total, int limit, List<Warning> warnings) {

    public record Warning(String reason, int count, LocalDateTime regDate) {
    }

    public static MeetingRestrictionResDto of(MeetingWarningService.Restriction r) {
        return new MeetingRestrictionResDto(r.until(), r.total(), r.limit(),
                r.items().stream().map(i -> new Warning(i.reason(), i.count(), i.regDate())).toList());
    }
}
