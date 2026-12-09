package web.mvc.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import web.mvc.ai.AiClient;
import web.mvc.ai.AiFeature;
import web.mvc.ai.AiUnavailableException;
import web.mvc.dto.timetable.ParseTextResDto;
import web.mvc.dto.timetable.ParseUsageResDto;
import web.mvc.exception.TimetableException;
import web.mvc.repository.MemberDailyUsageRepository;
import web.mvc.service.TimetableParseService;
import web.mvc.util.PersonalInfoMasker;
import web.mvc.util.TimetableDraftParser;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 시간표 글 붙여넣기 → AI 초안 (U4-4)
 * - 붙여넣은 글은 이 요청 안에서만 씀: DB·로그에 남기지 않음 (로그는 글자 수·과목 수만)
 * - 보내기 전에 메일·전화번호·7자리 이상 숫자(학번)를 가림 (PersonalInfoMasker)
 * - 회원당 하루 10번(설정값): 먼저 1을 더하고, 서버가 Lambda를 부르기 전에 거절된 경우(설정 없음·동시 호출·전체 한도)만 되돌림.
 *   Lambda까지 간 호출은 성공·실패·형식 오류 모두 셈
 * - 형식 오류는 재시도하지 않음
 * - 트랜잭션 없음: 횟수는 바로 반영되고, AI를 기다리는 동안 DB 잠금을 잡지 않음
 */
@Slf4j
@Service
public class TimetableParseServiceImpl implements TimetableParseService {

    static final int MIN_CHARS = 10;
    static final int MAX_CHARS = 3000;
    private static final Set<AiUnavailableException.Reason> NOT_SENT =
            EnumSet.of(AiUnavailableException.Reason.NOT_CONFIGURED, AiUnavailableException.Reason.BUSY, AiUnavailableException.Reason.DAILY_LIMIT);

    private final AiClient aiClient;
    private final MemberDailyUsageRepository memberUsageRepository;
    private final Clock clock;
    private final int perMemberLimit;

    public TimetableParseServiceImpl(AiClient aiClient, MemberDailyUsageRepository memberUsageRepository, Clock clock,
                                     @Value("${ai.limit.timetable-text-per-member:10}") int perMemberLimit) {
        this.aiClient = aiClient;
        this.memberUsageRepository = memberUsageRepository;
        this.clock = clock;
        this.perMemberLimit = perMemberLimit;
    }

    @Override
    public ParseTextResDto parseText(Long memberNo, String text) {
        String t = text == null ? "" : text.strip();
        if (t.length() < MIN_CHARS) throw new TimetableException(MIN_CHARS + "자 이상 붙여넣어 주세요.");
        if (t.length() > MAX_CHARS) throw new TimetableException(MAX_CHARS + "자까지 붙여넣을 수 있어요.");

        LocalDate today = LocalDate.now(clock);
        String feature = AiFeature.TIMETABLE_TEXT.name();
        memberUsageRepository.ensureRow(today, memberNo, feature);
        if (!memberUsageRepository.incrementIfBelow(today, memberNo, feature, perMemberLimit)) {
            throw new TimetableException("오늘은 글 정리를 더 쓸 수 없어요. 내일 다시 시도해 주세요. (하루 " + perMemberLimit + "번)", HttpStatus.TOO_MANY_REQUESTS);
        }

        JsonNode body;
        try {
            body = aiClient.invoke(AiFeature.TIMETABLE_TEXT, Map.of("mode", "text", "text", PersonalInfoMasker.mask(t)));
        } catch (AiUnavailableException e) {
            if (NOT_SENT.contains(e.getReason())) memberUsageRepository.decrement(today, memberNo, feature);
            throw e;
        }

        TimetableDraftParser.Result result;
        try {
            result = TimetableDraftParser.parse(body.path("text").asText(""));
        } catch (TimetableDraftParser.FormatException e) {
            log.warn("시간표 글 정리 형식 오류: 입력 {}자", t.length());
            throw new TimetableException("글을 정리하지 못했어요. 글을 줄이거나 직접 입력해 주세요.", HttpStatus.SERVICE_UNAVAILABLE);
        }
        log.info("시간표 글 정리: 입력 {}자 → {}과목", t.length(), result.courses().size());
        return new ParseTextResDto(result.courses(), result.notices(), remaining(today, memberNo));
    }

    @Override
    public ParseUsageResDto usage(Long memberNo) {
        return new ParseUsageResDto(remaining(LocalDate.now(clock), memberNo), perMemberLimit, MAX_CHARS);
    }

    private int remaining(LocalDate today, Long memberNo) {
        return Math.max(0, perMemberLimit - memberUsageRepository.count(today, memberNo, AiFeature.TIMETABLE_TEXT.name()));
    }
}
