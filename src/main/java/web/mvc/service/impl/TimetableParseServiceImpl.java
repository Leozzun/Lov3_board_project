package web.mvc.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import web.mvc.ai.AiClient;
import web.mvc.ai.AiFeature;
import web.mvc.ai.AiUnavailableException;
import web.mvc.domain.Member;
import web.mvc.domain.MemberAgreement;
import web.mvc.dto.timetable.ParseTextResDto;
import web.mvc.dto.timetable.ParseUsageResDto;
import web.mvc.dto.timetable.PhotoUsageResDto;
import web.mvc.exception.TimetableException;
import web.mvc.image.ImageProcessor;
import web.mvc.repository.MemberAgreementRepository;
import web.mvc.repository.MemberDailyUsageRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.service.TimetableParseService;
import web.mvc.util.PersonalInfoMasker;
import web.mvc.util.TimetableDraftParser;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 시간표 글 붙여넣기(U4-4)·사진(U4-5) → AI 초안
 * - 글·사진은 이 요청 안에서만 씀: DB·로그·S3에 남기지 않음 (로그는 글자 수·바이트 수·과목 수만)
 * - 글: 보내기 전에 메일·전화번호·7자리 이상 숫자(학번)를 가림 (PersonalInfoMasker)
 * - 사진: 처음 한 번 동의(member_agreement TIMETABLE_PHOTO_AI)가 있어야 함, 10MB 이하 JPEG·PNG·WebP,
 *   ImageProcessor로 긴 변 1600px JPEG(회전 반영, 사진 정보 제거)로 줄여서 base64로 보냄. 모델은 표를 칸 그대로 옮기고 요일·시각은 TimetableGridParser가 계산
 * - 회원당 하루 횟수는 글 10번·사진 3번 따로 (설정값). 먼저 1을 더하고, 서버가 Lambda를 부르기 전에 거절된 경우
 *   (설정 없음·동시 호출·전체 한도)만 되돌림. Lambda까지 간 호출은 성공·실패·형식 오류 모두 셈
 * - 형식 오류는 재시도하지 않음
 * - 트랜잭션 없음: 횟수는 바로 반영되고, AI를 기다리는 동안 DB 잠금을 잡지 않음
 */
@Slf4j
@Service
public class TimetableParseServiceImpl implements TimetableParseService {

    static final int MIN_CHARS = 10;
    static final int MAX_CHARS = 3000;
    static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;      // 올리는 파일 10MB (사진 업로드와 같음)
    static final int IMAGE_MAX_SIDE = 1600;                       // AI로 보내는 크기 (긴 변)
    static final int IMAGE_SEND_MAX_BYTES = 3_000_000;            // 줄인 뒤에도 넘으면 한 번 더 줄임 (Bedrock 3.75MB 안쪽)
    private static final Set<AiUnavailableException.Reason> NOT_SENT =
            EnumSet.of(AiUnavailableException.Reason.NOT_CONFIGURED, AiUnavailableException.Reason.BUSY, AiUnavailableException.Reason.DAILY_LIMIT);

    private final AiClient aiClient;
    private final MemberDailyUsageRepository memberUsageRepository;
    private final MemberAgreementRepository agreementRepository;
    private final MemberRepository memberRepository;
    private final ImageProcessor imageProcessor;
    private final Clock clock;
    private final int textPerMember;
    private final int textPerAdmin;              // 관리자 시간표 탭에서 수강편람을 넣느라 많이 씀 (U4-6). 전체 하루 한도에는 같이 셈
    private final int imagePerMember;
    private final String photoAgreementVersion;
    private final int mergeGapMinutes;
    private final boolean logRawOutput;

    public TimetableParseServiceImpl(AiClient aiClient, MemberDailyUsageRepository memberUsageRepository,
                                     MemberAgreementRepository agreementRepository, MemberRepository memberRepository,
                                     ImageProcessor imageProcessor, Clock clock,
                                     @Value("${ai.limit.timetable-text-per-member:10}") int textPerMember,
                                     @Value("${ai.limit.timetable-text-per-admin:50}") int textPerAdmin,
                                     @Value("${ai.limit.timetable-image-per-member:3}") int imagePerMember,
                                     @Value("${agreement.version.timetable-photo-ai:v1}") String photoAgreementVersion,
                                     @Value("${timetable.ai.merge-gap-minutes:15}") int mergeGapMinutes,
                                     @Value("${timetable.ai.log-raw-output:false}") boolean logRawOutput,
                                     Environment environment) {
        this.aiClient = aiClient;
        this.memberUsageRepository = memberUsageRepository;
        this.agreementRepository = agreementRepository;
        this.memberRepository = memberRepository;
        this.imageProcessor = imageProcessor;
        this.clock = clock;
        this.textPerMember = textPerMember;
        this.textPerAdmin = textPerAdmin;
        this.imagePerMember = imagePerMember;
        this.photoAgreementVersion = photoAgreementVersion;
        this.mergeGapMinutes = mergeGapMinutes;
        // 모델 출력 원문 로그는 로컬 원인 찾기용 (과목 이름이 남음). prod 프로필에서는 설정이 true여도 끔
        if (logRawOutput && isProd(environment)) log.warn("timetable.ai.log-raw-output은 운영에서 쓸 수 없어서 끕니다.");
        this.logRawOutput = rawOutputLogEnabled(logRawOutput, environment);
        if (this.logRawOutput) log.warn("시간표 AI 출력 원문을 로그에 남깁니다 (로컬 전용 timetable.ai.log-raw-output=true).");
    }

    @Override
    public ParseTextResDto parseText(Long memberNo, String text) {
        String t = text == null ? "" : text.strip();
        if (t.length() < MIN_CHARS) throw new TimetableException(MIN_CHARS + "자 이상 붙여넣어 주세요.");
        if (t.length() > MAX_CHARS) throw new TimetableException(MAX_CHARS + "자까지 붙여넣을 수 있어요.");

        int limit = textLimit(memberNo);
        JsonNode body = invoke(memberNo, AiFeature.TIMETABLE_TEXT, limit, "글 정리",
                Map.of("mode", "text", "text", PersonalInfoMasker.mask(t)));
        TimetableDraftParser.Result result = parse(AiFeature.TIMETABLE_TEXT, body, "입력 " + t.length() + "자", "글을 정리하지 못했어요. 글을 줄이거나 직접 입력해 주세요.");
        return new ParseTextResDto(result.courses(), result.notices(), remaining(memberNo, AiFeature.TIMETABLE_TEXT, limit), result.checkDays());
    }

    @Override
    public ParseUsageResDto usage(Long memberNo) {
        int limit = textLimit(memberNo);
        return new ParseUsageResDto(remaining(memberNo, AiFeature.TIMETABLE_TEXT, limit), limit, MAX_CHARS);
    }

    // 글 정리 하루 횟수: 관리자는 따로 (ai.limit.timetable-text-per-admin)
    private int textLimit(Long memberNo) {
        boolean admin = memberRepository.findById(memberNo).map(m -> "ROLE_ADMIN".equals(m.getRole())).orElse(false);
        return admin ? textPerAdmin : textPerMember;
    }

    @Override
    public ParseTextResDto parseImage(Long memberNo, byte[] image) {
        if (!agreementRepository.existsByMember_MemberNoAndAgreementType(memberNo, MemberAgreement.TIMETABLE_PHOTO_AI)) {
            throw new TimetableException("시간표 사진 AI 인식에 먼저 동의해 주세요.");
        }
        if (image == null || image.length == 0) throw new TimetableException("사진을 골라 주세요.");
        if (image.length > MAX_IMAGE_BYTES) throw new TimetableException("사진은 10MB 이하만 올릴 수 있어요.");
        checkImageType(image);

        byte[] jpeg = imageProcessor.toJpeg(image, IMAGE_MAX_SIDE);          // 회전 반영·사진 정보 제거, 메모리에서만
        if (jpeg.length > IMAGE_SEND_MAX_BYTES) jpeg = imageProcessor.toJpeg(jpeg, IMAGE_MAX_SIDE * 3 / 4);
        int sentBytes = jpeg.length;

        JsonNode body = invoke(memberNo, AiFeature.TIMETABLE_IMAGE, imagePerMember, "사진 인식",
                Map.of("mode", "image", "format", "jpeg", "image", Base64.getEncoder().encodeToString(jpeg)));
        TimetableDraftParser.Result result = parse(AiFeature.TIMETABLE_IMAGE, body, "사진 " + image.length + "B → " + sentBytes + "B", "사진을 읽지 못했어요. 더 선명한 사진이나 글 붙여넣기, 직접 입력을 써 주세요.");
        return new ParseTextResDto(result.courses(), result.notices(), remaining(memberNo, AiFeature.TIMETABLE_IMAGE, imagePerMember), result.checkDays());
    }

    @Override
    public PhotoUsageResDto photoUsage(Long memberNo) {
        return new PhotoUsageResDto(remaining(memberNo, AiFeature.TIMETABLE_IMAGE, imagePerMember), imagePerMember, MAX_IMAGE_BYTES,
                agreementRepository.existsByMember_MemberNoAndAgreementType(memberNo, MemberAgreement.TIMETABLE_PHOTO_AI));
    }

    @Override
    public void consentPhoto(Long memberNo) {
        if (agreementRepository.existsByMember_MemberNoAndAgreementType(memberNo, MemberAgreement.TIMETABLE_PHOTO_AI)) return;
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new TimetableException("회원을 찾을 수 없어요.", HttpStatus.NOT_FOUND));
        MemberAgreement agreement = new MemberAgreement();
        agreement.setMember(member);
        agreement.setAgreementType(MemberAgreement.TIMETABLE_PHOTO_AI);
        agreement.setAgreementVersion(photoAgreementVersion);
        agreement.setAgreeDate(LocalDateTime.now(clock));
        agreementRepository.save(agreement);
    }

    // 회원 하루 횟수를 먼저 차감하고 AI 호출. 서버가 보내기 전에 거절되면 되돌림
    private JsonNode invoke(Long memberNo, AiFeature feature, int perMember, String label, Map<String, Object> payload) {
        LocalDate today = LocalDate.now(clock);
        memberUsageRepository.ensureRow(today, memberNo, feature.name());
        if (!memberUsageRepository.incrementIfBelow(today, memberNo, feature.name(), perMember)) {
            throw new TimetableException("오늘은 " + label + "을(를) 더 쓸 수 없어요. 내일 다시 시도해 주세요. (하루 " + perMember + "번)", HttpStatus.TOO_MANY_REQUESTS);
        }
        try {
            return aiClient.invoke(feature, payload);
        } catch (AiUnavailableException e) {
            if (NOT_SENT.contains(e.getReason())) memberUsageRepository.decrement(today, memberNo, feature.name());
            throw e;
        }
    }

    // 원문 로그는 설정이 true이고 prod 프로필이 아닐 때만
    static boolean rawOutputLogEnabled(boolean setting, Environment environment) {
        return setting && !isProd(environment);
    }

    private static boolean isProd(Environment environment) {
        return environment.acceptsProfiles(Profiles.of("prod"));
    }

    private TimetableDraftParser.Result parse(AiFeature feature, JsonNode body, String logLabel, String failMessage) {
        try {
            String raw = body.path("text").asText("");
            if (logRawOutput) log.info("시간표 AI 출력 원문 ({}):\n{}", logLabel, raw);
            TimetableDraftParser.Result result = TimetableDraftParser.parse(raw, mergeGapMinutes);
            log.info("시간표 AI 정리: {} → {}과목", logLabel, result.courses().size());
            return result;
        } catch (TimetableDraftParser.FormatException e) {
            log.warn("시간표 AI 정리 형식 오류: {}", logLabel);
            aiClient.recordFormatError(feature);
            throw new TimetableException(failMessage, HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    // 파일 앞부분으로 형식 확인 (Content-Type은 바꿀 수 있어서). HEIC는 따로 안내
    private void checkImageType(byte[] b) {
        boolean jpeg = b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
        boolean png = b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
        boolean webp = b.length >= 12 && new String(b, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
                && new String(b, 8, 4, StandardCharsets.US_ASCII).equals("WEBP");
        if (jpeg || png || webp) return;
        boolean heic = b.length >= 12 && new String(b, 4, 4, StandardCharsets.US_ASCII).equals("ftyp");
        throw new TimetableException(heic ? "HEIC 사진은 아직 못 읽어요. JPG·PNG로 올려 주세요." : "JPG·PNG·WebP 사진만 올릴 수 있어요.");
    }

    private int remaining(Long memberNo, AiFeature feature, int perMember) {
        return Math.max(0, perMember - memberUsageRepository.count(LocalDate.now(clock), memberNo, feature.name()));
    }
}
