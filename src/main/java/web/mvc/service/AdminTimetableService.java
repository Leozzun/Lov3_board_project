package web.mvc.service;

import web.mvc.dto.timetable.AdminCatalogHideReqDto;
import web.mvc.dto.timetable.AdminTimetableReqDto;
import web.mvc.dto.timetable.AdminTimetableResDto;

/**
 * 관리자 시간표 탭 (U4-6 5단계, SPEC 7-6)
 * - 관리자 등록분(member_no NULL): 묶음("1학년 A반")·과목 목록 등록·수정·삭제. 1개여도 회원 목록에 바로 보임
 * - 회원 목록에 보이는 묶음·과목 숨김·해제. 숨긴 과목이 든 묶음도 같이 안 보임
 * 회원 정보·인원수는 다루지 않음
 */
public interface AdminTimetableService {

    AdminTimetableResDto get(Long schoolId, Integer year, String term, String department);

    AdminTimetableResDto.Entry create(AdminTimetableReqDto dto);

    AdminTimetableResDto.Entry update(Long id, AdminTimetableReqDto dto);

    void delete(Long id);

    AdminTimetableResDto.Hidden hide(AdminCatalogHideReqDto dto);

    void unhide(Long hiddenId);
}
