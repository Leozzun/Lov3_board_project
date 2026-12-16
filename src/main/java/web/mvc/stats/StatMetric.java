package web.mvc.stats;

import java.util.Arrays;
import java.util.List;

// stat_daily.metric 값 (U8 관리자 지표). 이름을 바꾸면 지난 집계와 끊기므로 바꾸지 않음
public enum StatMetric {
    // 그날 상태 (스냅샷을 찍은 날만 있음, 과거는 되살릴 수 없음)
    MEMBER_TOTAL, VERIFIED_TOTAL,
    // 그날 생긴 건수
    SIGNUP,
    WITHDRAW,                 // 탈퇴하면 학교 정보가 지워져서 전체만
    POST, COMMENT, REPORT,
    WARNING_LINK_MISSED, WARNING_LATE_CANCEL, WARNING_NO_SHOW,
    WARNING_CANCELED,         // 관리자가 취소한 경고 (취소한 날)
    NOSHOW_REPORT,
    // 그 주(월요일) 건수
    MEET_DEPT_MEETINGS, MEET_DEPT_APPLY, MEET_DEPT_USER_CANCEL, MEET_DEPT_MATCHED, MEET_DEPT_LEFT, MEET_DEPT_OTHER_CANCEL,
    MEET_SCHOOL_MEETINGS, MEET_SCHOOL_APPLY, MEET_SCHOOL_USER_CANCEL, MEET_SCHOOL_MATCHED, MEET_SCHOOL_LEFT, MEET_SCHOOL_OTHER_CANCEL;

    public boolean isState() {
        return this == MEMBER_TOTAL || this == VERIFIED_TOTAL;
    }

    public boolean isWeekly() {
        return name().startsWith("MEET_");
    }

    public static List<StatMetric> dailyCounts() {
        return Arrays.stream(values()).filter(m -> !m.isState() && !m.isWeekly()).toList();
    }

    public static List<StatMetric> weeklyCounts() {
        return Arrays.stream(values()).filter(StatMetric::isWeekly).toList();
    }
}
