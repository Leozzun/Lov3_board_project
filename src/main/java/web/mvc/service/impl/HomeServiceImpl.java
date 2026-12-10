package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import web.mvc.domain.Meeting;
import web.mvc.dto.board.BoardResDto;
import web.mvc.dto.home.HomeMeetingsResDto;
import web.mvc.dto.home.HomeResDto;
import web.mvc.dto.home.HomeSection;
import web.mvc.dto.meeting.MeetingListResDto;
import web.mvc.dto.meeting.MeetingRestrictionResDto;
import web.mvc.exception.MemberException;
import web.mvc.repository.MemberRepository;
import web.mvc.service.BoardService;
import web.mvc.service.HomeService;
import web.mvc.service.MeetingService;
import web.mvc.service.TimetableService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Supplier;

/**
 * 홈 (U6, SPEC 10)
 * - 일부러 @Transactional을 붙이지 않음: 섹션마다 기존 서비스를 각자의 트랜잭션으로 부르고 DTO로 받음.
 *   하나로 묶으면 안쪽 서비스 예외가 바깥 트랜잭션을 rollback-only로 만들어, 잡아도 응답 전체가 실패함
 * - 섹션이 실패하면 그 섹션만 HomeSection.failed() (로그에는 섹션 이름과 예외 종류만, 사용자 글은 남기지 않음)
 * - 오늘 날짜·요일은 JVM 기본 시간대가 아니라 Asia/Seoul로 계산
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HomeServiceImpl implements HomeService {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final int MEETINGS_PER_KIND = 2;
    static final int LATEST_SIZE = 5;
    private static final String ROLE_ADMIN = "ROLE_ADMIN";
    private static final String SCOPE_ALL = "ALL";
    private static final String SCOPE_SCHOOL = "SCHOOL";

    private final MemberRepository memberRepository;
    private final TimetableService timetableService;
    private final MeetingService meetingService;
    private final BoardService boardService;
    private final Clock clock;

    @Override
    public HomeResDto getHome(Long memberNo) {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), SEOUL);
        boolean admin = ROLE_ADMIN.equals(memberRepository.findRoleByMemberNo(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다.")));

        // 관리자(학교 없음): 전체 인기글만
        if (admin) {
            return new HomeResDto(now, true, null, null, null,
                    section("popular", () -> boardService.getPopular(SCOPE_ALL, null, memberNo)), null);
        }

        HomeSection<List<BoardResDto>> popular = section("popular", () -> boardService.getPopular(SCOPE_SCHOOL, null, memberNo));
        List<Long> popularIds = popular.data() == null ? List.of() : popular.data().stream().map(BoardResDto::getBoardId).toList();
        return new HomeResDto(now, false,
                section("timetable", () -> timetableService.getToday(memberNo, now.toLocalDate())),
                section("myMeetings", () -> meetingService.getMine(memberNo)),
                section("openMeetings", () -> openMeetings(memberNo)),
                popular,
                section("latest", () -> boardService.getSchoolLatest(memberNo, popularIds, LATEST_SIZE)));
    }

    // 과팅·학팅 모집 중 각각 최대 2개 + 전체 개수, 신청 제한 중일 때만 제한 정보
    private HomeMeetingsResDto openMeetings(Long memberNo) {
        MeetingListResDto dept = meetingService.getOpenMeetings(memberNo, Meeting.KIND_DEPT);
        MeetingListResDto school = meetingService.getOpenMeetings(memberNo, Meeting.KIND_SCHOOL);
        MeetingRestrictionResDto restriction = dept.restriction() != null && dept.restriction().restrictedUntil() != null ? dept.restriction() : null;
        return new HomeMeetingsResDto(dept.meetings().stream().limit(MEETINGS_PER_KIND).toList(), dept.meetings().size(),
                school.meetings().stream().limit(MEETINGS_PER_KIND).toList(), school.meetings().size(), restriction);
    }

    private <T> HomeSection<T> section(String name, Supplier<T> loader) {
        try {
            return HomeSection.ok(loader.get());
        } catch (RuntimeException e) {
            log.warn("홈 섹션 실패: {} ({})", name, e.getClass().getSimpleName());
            return HomeSection.failed();
        }
    }
}
