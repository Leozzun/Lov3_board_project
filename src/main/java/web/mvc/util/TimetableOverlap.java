package web.mvc.util;

import java.time.LocalTime;
import java.util.*;

/**
 * 시간 겹치는 과목 찾기 (순수 함수, U4-1). 겹쳐도 저장은 막지 않고 화면이 "다른 과목과 시간이 겹쳐요" 경고만 보여줌
 * 같은 요일에 [시작, 끝)이 겹치면 겹침. 끝 시각 = 다음 과목 시작 시각이면 겹치지 않음
 */
public final class TimetableOverlap {

    private TimetableOverlap() {
    }

    public record Slot(long courseId, int dayOfWeek, LocalTime start, LocalTime end) {
    }

    // 과목 번호 → 그 과목과 겹치는 다른 과목 번호들 (겹치는 게 없는 과목은 빠짐)
    public static Map<Long, Set<Long>> find(List<Slot> slots) {
        Map<Long, Set<Long>> result = new HashMap<>();
        for (int i = 0; i < slots.size(); i++) {
            Slot a = slots.get(i);
            for (int j = i + 1; j < slots.size(); j++) {
                Slot b = slots.get(j);
                if (a.courseId() == b.courseId() || a.dayOfWeek() != b.dayOfWeek()) continue;
                if (a.start().isBefore(b.end()) && b.start().isBefore(a.end())) {
                    result.computeIfAbsent(a.courseId(), k -> new TreeSet<>()).add(b.courseId());
                    result.computeIfAbsent(b.courseId(), k -> new TreeSet<>()).add(a.courseId());
                }
            }
        }
        return result;
    }
}
