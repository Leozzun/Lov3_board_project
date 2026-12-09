package web.mvc.service;

import web.mvc.dto.timetable.CourseReqDto;
import web.mvc.dto.timetable.CourseResDto;
import web.mvc.dto.timetable.SemesterListResDto;
import web.mvc.dto.timetable.SemesterResDto;

// 시간표 (U4-1, SPEC 7). 모두 내 시간표만 (남의 과목 번호는 404)
public interface TimetableService {

    SemesterListResDto getSemesters(Long memberNo);

    SemesterResDto getSemester(Long memberNo, int year, String term);

    // 학기가 없으면 만들고 과목 추가 → 겹치는 과목 번호와 함께 응답 (겹쳐도 저장)
    CourseResDto addCourse(Long memberNo, int year, String term, CourseReqDto dto);

    CourseResDto updateCourse(Long memberNo, Long courseId, CourseReqDto dto);

    void deleteCourse(Long memberNo, Long courseId);

    void deleteSemester(Long memberNo, int year, String term);

    // 탈퇴 시 내 시간표 전부 삭제
    void onWithdraw(Long memberNo);
}
