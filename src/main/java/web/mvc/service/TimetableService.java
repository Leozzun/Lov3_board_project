package web.mvc.service;

import web.mvc.dto.home.TodayTimetableResDto;
import web.mvc.dto.timetable.CourseReqDto;
import web.mvc.dto.timetable.CourseResDto;
import web.mvc.dto.timetable.ImportResDto;
import web.mvc.dto.timetable.SemesterListResDto;
import web.mvc.dto.timetable.SemesterResDto;

import java.time.LocalDate;
import java.util.List;

// 시간표 (U4-1, SPEC 7). 모두 내 시간표만 (남의 과목 번호는 404)
public interface TimetableService {

    SemesterListResDto getSemesters(Long memberNo);

    SemesterResDto getSemester(Long memberNo, int year, String term);

    // 홈 오늘 시간표 (U6): 그 날짜가 속한 학기에서 그 요일 수업만 (이름·강의실·시간)
    TodayTimetableResDto getToday(Long memberNo, LocalDate date);

    // 학기가 없으면 만들고 과목 추가 → 겹치는 과목 번호와 함께 응답 (겹쳐도 저장)
    CourseResDto addCourse(Long memberNo, int year, String term, CourseReqDto dto);

    // 여러 과목 한 번에 (U4-4 AI 미리보기 저장). 전부 저장되거나 전부 안 됨, 학기가 없으면 만듦, 기존 과목에 더함
    SemesterResDto addCourses(Long memberNo, int year, String term, String source, List<CourseReqDto> courses);

    CourseResDto updateCourse(Long memberNo, Long courseId, CourseReqDto dto);

    void deleteCourse(Long memberNo, Long courseId);

    void deleteSemester(Long memberNo, int year, String term);

    // 우리 과 시간표 합치기 (U4-6): 이름이 같은 과목은 건너뜀. 합쳐서 30과목을 넘으면 하나도 안 넣음
    ImportResDto mergeCatalog(Long memberNo, int year, String term, List<CourseReqDto> courses);

    // 우리 과 시간표로 덮어쓰기: 그 학기 내 과목·성적을 지우고 넣음. 지울 수가 화면에서 본 값과 다르면 409
    ImportResDto replaceWithCatalog(Long memberNo, int year, String term, List<CourseReqDto> courses, int expectedCourses, int expectedGrades);

    // 탈퇴 시 내 시간표 전부 삭제
    void onWithdraw(Long memberNo);
}
