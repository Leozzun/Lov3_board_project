package web.mvc.dto.meeting;

import web.mvc.domain.School;

// 모임에 들어간 학교 (학팅 카드의 이니셜 배지 색은 schoolId로 정함)
public record MeetingSchoolDto(Long schoolId, String schoolName) {

    public static MeetingSchoolDto of(School s) {
        return new MeetingSchoolDto(s.getSchoolId(), s.getSchoolName());
    }
}
