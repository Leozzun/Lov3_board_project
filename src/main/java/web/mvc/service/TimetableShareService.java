package web.mvc.service;

import web.mvc.domain.TimetableSemester;
import web.mvc.dto.timetable.ShareStatusResDto;

/**
 * 시간표 공유 켜기·끄기와 공유 표시 (SPEC 7-6)
 * 공유 표시 = timetable_semester의 학교·학과·해시. 목록은 이 표시가 있는 원본을 읽음
 */
public interface TimetableShareService {

    ShareStatusResDto getStatus(Long memberNo);

    // 켜면 동의 기록 + 이번 학기 이후 시간표에 표시, 끄면 모든 학기에서 표시를 지움
    ShareStatusResDto setShared(Long memberNo, boolean shared);

    // 회원 행을 잠금. 과목을 바꾸기 전에 먼저 불러서 같은 회원의 과목 변경·공유 설정·학과·학교 변경을 차례로 처리 (READ COMMITTED에서 부를 것)
    void lock(Long memberNo);

    // 과목이 바뀐 학기의 표시를 다시 계산 (lock을 잡은 같은 트랜잭션에서)
    void refresh(TimetableSemester semester);

    // 학과를 바꾼 뒤: 새 학과로 다시 표시, 비웠으면 표시를 지움 (READ COMMITTED에서 부를 것)
    void onDepartmentChanged(Long memberNo);

    // 다른 학교로 바꾼 뒤: 공유를 끄고 다음에 다시 물어봄
    void onSchoolChanged(Long memberNo);

    // 탈퇴: 공유 설정·내가 한 신고 삭제 (시간표는 TimetableService가 지움)
    void onWithdraw(Long memberNo);
}
