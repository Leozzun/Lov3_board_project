package web.mvc.dto.timetable;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

// AI가 정리한 과목 초안 (U4-4, 저장 안 됨). 미리보기에서 고친 뒤 batch로 저장. problems: 못 읽었거나 고친 칸 안내
@Getter @AllArgsConstructor
public class CourseDraftDto {

    private final String name;
    private final String professor;
    private final String room;
    private final BigDecimal credit;            // 모르면 null
    private final List<CourseTimeDto> times;
    private final String periods;               // 교시만 있을 때 원문 요약 (예: "월 1-2, 수 3")
    private final List<String> problems;
}
