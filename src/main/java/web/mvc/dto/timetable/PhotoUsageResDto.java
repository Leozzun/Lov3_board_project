package web.mvc.dto.timetable;

import lombok.AllArgsConstructor;
import lombok.Getter;

// 시간표 사진 인식 오늘 남은 횟수·하루 한도·파일 크기 한도·동의 여부 (U4-5, 화면 안내용)
@Getter @AllArgsConstructor
public class PhotoUsageResDto {

    private final int remainingToday;
    private final int dailyLimit;
    private final long maxBytes;
    private final boolean consented;
}
