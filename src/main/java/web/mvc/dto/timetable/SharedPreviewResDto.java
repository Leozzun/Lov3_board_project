package web.mvc.dto.timetable;

import java.math.BigDecimal;
import java.util.List;

/**
 * 공유 시간표 미리보기 (SPEC 7-6). 회원 번호·학기 번호·과목 번호·시각 없음. 성적도 없음
 * replace: 덮어쓰면 지워질 내 과목 수·성적 수 → 덮어쓰기를 누를 때 그대로 다시 보냄
 */
public record SharedPreviewResDto(String key, long users, boolean official, List<String> titles, boolean mine, BigDecimal credits,
                                  List<Course> courses, Replace replace) {

    public record Course(String name, String professor, String room, BigDecimal credit, boolean major, List<CourseTimeDto> times) {
    }

    public record Replace(int courses, int grades) {
    }
}
