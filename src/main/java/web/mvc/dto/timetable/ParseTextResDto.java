package web.mvc.dto.timetable;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

// AI 정리 결과 (U4-4, 저장 안 됨) + 오늘 남은 횟수
@Getter @AllArgsConstructor
public class ParseTextResDto {

    private final List<CourseDraftDto> courses;
    private final List<String> notices;
    private final int remainingToday;
}
