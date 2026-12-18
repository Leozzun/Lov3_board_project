package web.mvc.service;

import web.mvc.dto.timetable.CatalogCourseListResDto;

import java.util.List;

/**
 * 과목 하나씩 찾기 (SPEC 7-6). 나 말고 2명 이상이 넣었거나 관리자가 등록한 과목만 (CatalogRule)
 * 볼 수 없으면(미인증·정지·지난 학기) 이유를 구분하지 않고 같은 404
 */
public interface TimetableCourseCatalogService {

    // 우리 과 과목: 같은 학교·학과·학기
    CatalogCourseListResDto getDepartmentCourses(Long memberNo, int year, String term);

    // 관리자 화면: 그 학교·학기에서 보이는 과목, departmentKey가 null이면 학교 전체 (아무도 빼지 않고 셈, 최대 300개)
    List<CatalogCourseListResDto.Course> adminList(Long schoolId, int year, String term, String departmentKey);

    // 과목 이름 자동완성: 같은 학교·학기 (학과 무관). 공백을 뺀 2글자보다 짧으면 빈 목록
    CatalogCourseListResDto search(Long memberNo, int year, String term, String name);
}
