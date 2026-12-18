package web.mvc.dto.timetable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 관리자 시간표 탭 (U4-6 5단계, SPEC 7-6). 회원 번호·학기 번호(관리자 등록분 제외)·인원수는 넣지 않음 (필드를 바꾸면 AdminTimetableApiTest도)
 * - department: 고른 학과(없으면 null → 과목은 학교 전체, 등록분·묶음은 비어 있음), departments: 관리자가 등록한 학과들
 * - entries: 관리자 등록분 (courseList면 제목 "과목 목록"인 행)
 * - bundles·courses: 회원 목록에 지금 보이는 것 (2명 이상이거나 관리자 등록분, 숨긴 것은 빠짐)
 * - hidden: 숨긴 것 (과목은 학교 전체, 묶음은 그 학과)
 */
public record AdminTimetableResDto(String department, List<String> departments, List<Entry> entries,
                                   List<BundleListResDto.Item> bundles, List<CatalogCourseListResDto.Course> courses, List<Hidden> hidden) {

    public record Entry(Long id, String title, boolean courseList, List<Course> courses) {
    }

    // key: 이 과목의 비교값 (수정할 때 originKey로 다시 보냄)
    public record Course(String key, String name, String professor, String room, BigDecimal credit, List<CourseTimeDto> times) {
    }

    public record Hidden(Long id, String kind, String summary, LocalDate hiddenDate) {
    }
}
