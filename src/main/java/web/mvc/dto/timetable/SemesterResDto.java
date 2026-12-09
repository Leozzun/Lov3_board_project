package web.mvc.dto.timetable;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

// 한 학기 시간표 (U4-1). 아직 과목이 없는 학기면 courses가 빈 목록
@Getter @AllArgsConstructor
public class SemesterResDto {

    private final int year;
    private final String term;
    private final List<CourseResDto> courses;
}
