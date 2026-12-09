package web.mvc.dto.meeting;

import java.util.List;

/**
 * 신청 인원 (짝 찾는 중만, SPEC 9-3). 작은 과·학교의 신청자를 추정할 수 없게:
 * - 성별 인원은 넣지 않음
 * - 다른 그룹(과팅 학과 / 학팅 학교)은 3명 이상만 이름과 숫자, 나머지는 otherCount로 합침
 * - 우리 그룹도 3명 미만이면 myGroupCount = null, myGroupUnder3 = true ("3명 미만")
 * - myGenderClosed: 내 성별 정원이 찼는지 (내 성별에게만 의미 있음)
 */
public record MeetingStatsResDto(long total, String myGroup, Long myGroupCount, boolean myGroupUnder3,
                                 List<Group> groups, long otherCount, boolean myGenderClosed) {

    public record Group(String label, long count) {
    }
}
