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
    private final boolean checkDays;      // 사진 표에서 요일을 잘못 읽었을 수 있음 → 화면이 확인을 부탁 (글 붙여넣기는 항상 false)
}
