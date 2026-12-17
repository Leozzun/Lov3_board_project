package web.mvc.service;

import web.mvc.domain.TimetableSemester;

/**
 * 과목 목록에 셀 시간표 표시 (SPEC 7-6)
 * 표시 = timetable_semester의 학교·학과·묶음 비교값 + timetable_course의 검색 이름·과목 비교값. 목록은 이 표시가 있는 원본을 볼 때마다 셈
 */
public interface TimetableCatalogService {

    // 회원 행을 잠금. 과목을 바꾸기 전에 먼저 불러서 같은 회원의 과목 변경·설정·학과·학교 변경을 차례로 처리 (READ COMMITTED에서 부를 것)
    void lock(Long memberNo);

    // 과목이 바뀐 학기의 표시를 다시 계산 (lock을 잡은 같은 트랜잭션에서)
    void refresh(TimetableSemester semester);

    // 학과를 바꾼 뒤: 새 학과로 다시 표시 (READ COMMITTED에서 부를 것)
    void onDepartmentChanged(Long memberNo);

    // 다른 학교로 바꾼 뒤: 이전 학교에서 센 표시를 지움. 과목을 다시 바꾸면 새 학교 기준으로 붙음
    void onSchoolChanged(Long memberNo);

    // 탈퇴: 설정 삭제 (시간표는 TimetableService가 지움)
    void onWithdraw(Long memberNo);

    /**
     * 비교값 규칙(TimetableShareHash.VERSION)이 바뀌었으면 저장된 값을 다시 계산. 서버가 켜질 때 TimetableKeyScheduler가 부름
     * 회원(관리자 등록분은 학기)마다 자기 트랜잭션. 숨긴 것은 새 비교값으로 옮겨 계속 숨김. 하나라도 실패하면 옛 숨김 기록을 남겨 두고 다음에 켜질 때 이어서 함
     */
    RecalculateResult recalculateOldKeys();

    record RecalculateResult(int done, int failed) {
    }
}
