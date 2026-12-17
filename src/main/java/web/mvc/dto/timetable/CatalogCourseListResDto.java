package web.mvc.dto.timetable;

import java.math.BigDecimal;
import java.util.List;

/**
 * 우리 과 과목 목록·과목 이름 자동완성 (SPEC 7-6). 회원 번호·학기 번호·과목 번호·시각·인원수는 넣지 않음 (필드를 바꾸면 TimetableCourseCatalogApiTest도)
 * department: 내 학과 (없으면 null. 우리 과 과목은 비어 있음 → 화면이 학과 입력을 안내, 자동완성은 학과와 무관)
 */
public record CatalogCourseListResDto(String department, List<Course> courses) {

    // key: 이름+시간으로 만든 값, official: 관리자가 등록한 과목. 교수·강의실·학점은 2명 이상 같게 넣었을 때만, 아니면 null (관리자 등록분은 그대로)
    public record Course(String key, boolean official, String name, String professor, String room, BigDecimal credit, List<CourseTimeDto> times) {
    }
}
