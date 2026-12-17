package web.mvc.dto.timetable;

import java.util.List;

/**
 * 가져오기 결과. added: 새로 넣은 과목 수, skipped: 이름이 같아서 건너뛴 과목, removedCourses·removedGrades: 덮어써서 지운 수
 * creditUnknown: 새로 넣은 과목 중 학점을 몰라 기본값 3학점으로 넣은 과목 이름 (화면이 확인해 달라고 안내)
 * overlaps: 가져온 과목과 원래 있던 과목의 시간 겹침 (경고용, 저장은 됨), timetable: 가져온 뒤 내 시간표
 */
public record ImportResDto(int added, List<String> skipped, List<String> creditUnknown, int removedCourses, int removedGrades, List<Overlap> overlaps, SemesterResDto timetable) {

    public record Overlap(String course, String existing) {
    }
}
