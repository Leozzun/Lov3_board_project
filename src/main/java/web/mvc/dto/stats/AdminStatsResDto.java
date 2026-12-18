package web.mvc.dto.stats;

import java.time.LocalDate;
import java.util.List;

/**
 * 관리자 지표 (U8). 건수·비율만 있고 회원 정보는 없음
 * - schoolId null = 전체. 탈퇴 수는 학교별로 나눌 수 없어(탈퇴하면 학교를 지움) 학교를 고르면 null
 * - 비율(%)은 소수 한 자리, 분모가 0이면 null
 */
public record AdminStatsResDto(
        Long schoolId,
        String schoolName,
        LocalDate today,
        LocalDate thisWeek,                 // 이번 주 월요일
        LocalDate recordedFrom,             // 매일 집계를 시작한 날. 그 전 숫자는 남아 있던 기록으로 채워서 일부 빠졌을 수 있음 (아직 없으면 null)
        Members members,
        List<Week> weeks,                   // 최근 12주 (이번 주까지), 오래된 주부터
        List<Day> days,                     // 최근 30일 (오늘까지)
        List<MeetingWeek> meetingWeeks,     // 최근 12주 (다음 주까지). 만나는 주 기준
        List<SchoolCount> topSchools,       // 회원이 많은 학교 10곳 (고른 학교와 상관없음)
        Ai ai,                              // 학교 구분이 없어 항상 전체
        Timetable timetable                 // 우리 과 시간표·과목 목록 (U4-6), 이번 학기
) {
    public record Members(int total, int verified, int signupToday, int signupThisWeek, Integer withdrawThisWeek) {
    }

    public record Week(LocalDate weekStart, int signup, Integer withdraw, int post, int comment, int report,
                       int warningLinkMissed, int warningLateCancel, int warningNoShow, int warningCanceled, int noShowReport) {
    }

    public record Day(LocalDate date, int signup, int post, int comment, int report) {
    }

    public record MeetingWeek(LocalDate weekStart, MeetingCount dept, MeetingCount school, MeetingCount total) {
    }

    // matchRate = 매칭된 신청 ÷ (신청 − 짝 찾기 전 본인 취소), leaveRate = 매칭 뒤 본인 취소 ÷ 매칭된 신청
    // otherCanceled: 상대가 취소했거나 대표가 링크를 안 올려 같이 취소된 신청 (leaveRate에는 안 들어감)
    public record MeetingCount(int meetings, int applied, int userCanceled, int matched, int left, int otherCanceled, Double matchRate, Double leaveRate) {
    }

    // visibleBundles·visibleCourses: 지금 회원 목록에 보이는 묶음·과목 수 (숨긴 것 빼고). 학교·학과별 세부는 없음
    // sources: 이번 학기 회원 과목을 넣은 방법 (MANUAL·AI_TEXT·AI_IMAGE·CATALOG 순서), excluded: "쓰지 않기"를 켠 회원 수
    public record Timetable(int year, String term, int visibleBundles, int visibleCourses, List<SourceCount> sources, int excluded) {
    }

    public record SourceCount(String source, int courses, Double rate) {
    }

    public record SchoolCount(long schoolId, String schoolName, int members) {
    }

    // failTrackedFrom: 실패를 세기 시작한 날. 실패율은 그날부터만 계산
    public record Ai(LocalDate failTrackedFrom, AiCount today, AiCount last30Days, List<AiDay> days, List<AiFeatureCount> features) {
    }

    // failRate = (실패 + 시간 초과 + 형식 오류) ÷ 호출. 거절은 보내기 전이라 호출에도 실패율에도 안 들어감
    public record AiCount(int calls, int failed, int timeout, int format, int rejected, Double failRate) {
    }

    public record AiDay(LocalDate date, AiCount count) {
    }

    public record AiFeatureCount(String feature, AiCount count) {
    }
}
