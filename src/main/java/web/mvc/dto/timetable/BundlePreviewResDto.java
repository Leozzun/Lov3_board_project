package web.mvc.dto.timetable;

import java.math.BigDecimal;
import java.util.List;

/**
 * 우리 과 시간표 미리보기 (SPEC 7-6). 회원 번호·학기 번호·과목 번호·시각·인원수 없음. 성적·전공 여부도 없음
 * 교수·강의실·학점은 2명 이상 같게 넣었을 때만, 아니면 null (관리자 등록분은 그대로)
 * replace: 덮어쓰면 지워질 내 과목 수·성적 수 → 덮어쓰기를 누를 때 그대로 다시 보냄
 */
public record BundlePreviewResDto(String key, boolean official, List<String> titles, boolean mine, BigDecimal credits,
                                  List<Course> courses, Replace replace) {

    public record Course(String name, String professor, String room, BigDecimal credit, List<CourseTimeDto> times) {
    }

    public record Replace(int courses, int grades) {
    }
}
