package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Meeting;
import web.mvc.domain.MeetingApplication;
import web.mvc.domain.Member;
import web.mvc.repository.MeetingApplicationRepository;
import web.mvc.repository.MeetingRepository;
import web.mvc.service.DepartmentKeyService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 과팅 신청의 학과 비교값 (U4-7). 짝을 찾는 중(WAITING)인 신청만 바꿈 — 끝난 매칭·취소는 그대로
 * - 배포 뒤 서버가 켜질 때: 비어 있는 것만 채움 (V47 전 신청)
 * - 관리자가 학과를 합치거나 추가·이름을 바꾼 뒤: 그 학교 신청을 다시 계산
 * 비교값이 바뀐 모임이 모집 중이면 그 자리에서 매칭을 다시 시도 (나뉘어 있던 같은 과가 하나가 되며 인원이 찰 수 있음).
 * 신청과 같은 순서로 모임 행을 먼저 잠그고 바꿈. 매칭 메일·상태는 신청 때 매칭과 같음
 * 신청 당시 학과 이름으로 계산. 회원이 그 이름 그대로 목록 학과를 골라 둔 상태면 그 번호도 씀
 */
@Component
@RequiredArgsConstructor
public class MeetingDepartmentKeys {

    private final MeetingApplicationRepository applicationRepository;
    private final MeetingRepository meetingRepository;
    private final MeetingMatchingService matchingService;
    private final DepartmentKeyService departmentKeyService;
    private final Clock clock;

    public record Result(int changed, int matches) {
    }

    // 잠근 뒤 읽어야 먼저 끝난 신청이 보이므로 READ COMMITTED (부르는 쪽 트랜잭션도 같은 격리로)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result refresh(Long schoolId, boolean onlyMissing) {
        LocalDateTime now = LocalDateTime.now(clock);
        int changed = 0;
        int matches = 0;
        for (Long meetingId : applicationRepository.findMeetingsWithWaitingDepartment(schoolId, onlyMissing)) {
            Meeting meeting = meetingRepository.findForUpdate(meetingId).orElse(null);
            if (meeting == null) continue;
            int n = 0;
            for (MeetingApplication a : applicationRepository.findWaitingWithDepartment(meetingId, schoolId, onlyMissing)) {
                Member m = a.getMember();
                boolean sameAsNow = m.getSchool() != null && m.getSchool().getSchoolId().equals(a.getSchoolId())
                        && m.getDepartment() != null && m.getDepartment().strip().equals(a.getDepartment());
                String key = departmentKeyService.keyOf(a.getSchoolId(), sameAsNow ? m.getDepartmentId() : null, a.getDepartment());
                if (!Objects.equals(key, a.getDepartmentKey())) {
                    a.setDepartmentKey(key);
                    n++;
                }
            }
            changed += n;
            boolean open = Meeting.STATUS_OPEN.equals(meeting.getStatus()) && meeting.getApplyEnd().isAfter(now);
            if (n > 0 && open && Meeting.KIND_DEPT.equals(meeting.getKind())) {
                applicationRepository.flush();
                matches += matchingService.run(meeting, now).size();
            }
        }
        return new Result(changed, matches);
    }
}
