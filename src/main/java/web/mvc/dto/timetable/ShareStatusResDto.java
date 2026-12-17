package web.mvc.dto.timetable;

import java.util.List;

/**
 * 내 시간표 공유 상태 (SPEC 7-6)
 * shared: true 켬 / false 끔 / null 아직 안 물어봄. department: 내 학과 (없으면 null → 공유를 켜도 목록에 안 나옴)
 * semesters: 이번 학기 이후 내 학기마다 목록에 나오는지와 안 나오는 이유
 * hiddenBy: reason이 HIDDEN일 때만 — REPORT(신고가 들어와 확인 중) / ADMIN(관리자가 숨김). 누가 몇 건 신고했는지는 보내지 않음
 */
public record ShareStatusResDto(Boolean shared, String department, List<Semester> semesters) {

    // reason: listed가 true면 null
    public record Semester(int year, String term, boolean listed, Reason reason, String hiddenBy) {
    }

    public enum Reason {
        OFF,            // 공유를 안 켬
        NO_SCHOOL,      // 학교 인증 전 (관리자 포함)
        NO_DEPARTMENT,  // 학과를 안 적음
        FEW_COURSES,    // 시간 있는 과목이 3개 미만
        CONTACT,        // 과목 이름·교수·강의실에 연락처가 있음
        HIDDEN          // 관리자·신고로 숨김 (같은 내용이 숨겨져 있어도)
    }
}
