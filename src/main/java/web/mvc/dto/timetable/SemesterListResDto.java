package web.mvc.dto.timetable;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

// 내 학기 목록 + 날짜로 정한 기본 학기 (U4-1)
@Getter @AllArgsConstructor
public class SemesterListResDto {

    private final int currentYear;
    private final String currentTerm;
    private final List<Item> semesters;   // 최근 학기부터

    @Getter @AllArgsConstructor
    public static class Item {
        private final int year;
        private final String term;
        private final long courseCount;
    }
}
