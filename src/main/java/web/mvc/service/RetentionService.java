package web.mvc.service;

/**
 * 보관 기간이 지난 기록 정리 (U8, 개인정보처리방침 보관 기간과 같은 값). 매일 04:30 BoardPurgeScheduler가 부름.
 * 메서드마다 자기 트랜잭션, 지운(비운) 행 수를 돌려줌
 */
public interface RetentionService {

    // 모임 시각에서 1년 지난 미팅 기록: 관리자 열람 기록 → 경고 → 노쇼 신고 → 신청 → 매칭 멤버 → 매칭 (모임 행은 남김)
    int purgeOldMeetingRecords();

    // 둘 중 한 명이라도 탈퇴한 차단 (탈퇴할 때도 바로 지움, 여기서는 예전 탈퇴분)
    int purgeWithdrawnBlocks();

    // 만든 지 24시간 지난 이메일 인증 기록
    int purgeOldEmailVerifications();

    // 1년 지난 가입 차단 메일 해시
    int purgeOldBlockedEmails();

    // 1년 지난 익명 작성자 확인 기록
    int purgeOldRevealLogs();

    // 탈퇴 1년 지난 회원의 약관 동의 기록
    int purgeWithdrawnAgreements();

    // 탈퇴 1년 지난 회원의 정지 이유 비우기
    int clearWithdrawnStatusReasons();

    // 30일 지난 회원별 하루 사용 횟수
    int purgeOldDailyUsage();

    // 처리 완료 1년 지난 신고
    int purgeHandledReports();

    // 처리 90일 지난 학교 추가 요청
    int purgeHandledDomainRequests();

    // 지난 학기 시간표의 공유 표시 지우기 (시간표는 그대로, 관리자 등록 학과 시간표는 안 건드림, SPEC 7-6)
    int clearPastTimetableShares();

    // 1년 지난 공유 시간표 신고 (처리 여부와 상관없이)
    int purgeOldTimetableShareReports();

    // 숨긴 지 1년 지난 공유 시간표 숨김 기록 (관리자가 해제하면 그때 바로 지워짐)
    int purgeOldTimetableShareHidden();
}
