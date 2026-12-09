package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import web.mvc.domain.Board;
import web.mvc.domain.IdentityVerification;
import web.mvc.domain.Member;
import web.mvc.domain.PhotoChangeReview;
import web.mvc.domain.Place;
import web.mvc.domain.VerificationPose;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.IdentityVerificationRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.PhotoChangeReviewRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.service.IdentityVerificationService;
import web.mvc.support.TestImages;
import web.mvc.support.TestMembers;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicLong;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 5단계: 본인확인 배지 (로컬 MySQL, S3 통신만 Mock)
 */
@SpringBootTest
@AutoConfigureMockMvc
class IdentityVerificationApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private IdentityVerificationRepository verificationRepository;
    @Autowired private IdentityVerificationService verificationService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private PhotoChangeReviewRepository photoChangeReviewRepository;
    @Autowired private PlaceRepository placeRepository;
    @Autowired private BoardRepository boardRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockBean private S3Client s3Client;
    @MockBean private S3Presigner s3Presigner;
    // 기준 시각을 오늘 정오에서 시작: 신청 시각을 31분씩 당기는 테스트가 자정 직후에 돌면 전날로 넘어가 "오늘 남은 횟수"가 안 줄어듦
    // 완전히 멈추면 신청·검토 시각이 같아져 "앞뒤" 비교가 실제와 달라지므로, 부를 때마다 1ms씩 흐르게 함
    @MockBean private Clock clock;
    private final AtomicLong ticks = new AtomicLong();

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    private Board board;
    private Place place;

    @BeforeEach
    void setUp() throws Exception {
        given(clock.getZone()).willReturn(ZONE);
        Instant noon = LocalDate.now(ZONE).atTime(12, 0).atZone(ZONE).toInstant();
        given(clock.instant()).willAnswer(inv -> noon.plusMillis(ticks.incrementAndGet()));
        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        given(presigned.url()).willReturn(new URL("https://signed.example.com/x.jpg"));
        given(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).willReturn(presigned);
    }

    @AfterEach
    void cleanUp() {
        if (board != null) boardRepository.deleteById(board.getBoardId());
        if (place != null) placeRepository.deleteById(place.getPlaceId());
        testMembers.cleanUp();
    }

    // ---------- 도우미 ----------

    private String uploadTemp(String bearer) throws Exception {
        String body = mockMvc.perform(multipart("/upload/image")
                        .file(new MockMultipartFile("file", "a.png", "image/png", TestImages.png(60, 40)))
                        .header("Authorization", bearer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("imageKey").asText();
    }

    private JsonNode savePhotos(String bearer, List<String> keys) throws Exception {
        String body = mockMvc.perform(put("/members/my/photos").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("keys", keys))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(body);
    }

    // 사진 n장을 가진 회원, 저장된 사진 키 반환
    private List<String> withPhotos(String bearer, int count) throws Exception {
        List<String> temps = new ArrayList<>();
        for (int i = 0; i < count; i++) temps.add(uploadTemp(bearer));
        List<String> keys = new ArrayList<>();
        savePhotos(bearer, temps).get("photos").forEach(p -> keys.add(p.get("key").asText()));
        return keys;
    }

    private ResultActions request(String bearer) throws Exception {
        return mockMvc.perform(post("/members/my/verification").header("Authorization", bearer));
    }

    private ResultActions submit(String bearer) throws Exception {
        return mockMvc.perform(multipart("/members/my/verification/selfie")
                .file(new MockMultipartFile("file", "selfie.jpg", "image/jpeg", TestImages.jpeg(80, 100)))
                .header("Authorization", bearer));
    }

    private IdentityVerification latest(Member member) {
        return verificationRepository.findFirstByMember_MemberNoOrderByVerificationIdDesc(member.getMemberNo()).orElseThrow();
    }

    private void shiftRequestDate(Member member, long minutes) {
        IdentityVerification v = latest(member);
        v.setRequestDate(v.getRequestDate().minusMinutes(minutes));
        verificationRepository.save(v);
    }

    // 신청 → 셀카까지, 저장된 셀카 키(dev/ 포함) 반환
    private String submitted(Member member, String bearer) throws Exception {
        request(bearer).andExpect(status().isOk());
        clearInvocations(s3Client);
        submit(bearer).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUBMITTED"));
        ArgumentCaptor<PutObjectRequest> put = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(put.capture(), any(RequestBody.class));
        clearInvocations(s3Client);
        return put.getValue().key();
    }

    private List<String> deletedKeys() {
        ArgumentCaptor<DeleteObjectRequest> captor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client, atLeast(0)).deleteObject(captor.capture());
        return captor.getAllValues().stream().map(DeleteObjectRequest::key).toList();
    }

    private String admin() {
        return testMembers.bearer("ROLE_ADMIN");
    }

    // ---------- 신청 ----------

    @Test
    void 대표_사진이_없으면_신청할_수_없다() throws Exception {
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));

        request(bearer).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("대표 사진을 먼저 올려 주세요."));
    }

    @Test
    void 신청하면_포즈를_주고_유효한_동안은_같은_포즈_하루_3번까지() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        withPhotos(bearer, 1);
        List<String> labels = Arrays.stream(VerificationPose.values()).map(VerificationPose::getLabel).toList();

        String pose = objectMapper.readTree(request(bearer).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.poseExpireDate").exists())
                .andExpect(jsonPath("$.remainingToday").value(2))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("pose").asText();
        assertThat(labels).contains(pose);
        request(bearer).andExpect(jsonPath("$.pose").value(pose)).andExpect(jsonPath("$.remainingToday").value(2));

        shiftRequestDate(me, 31);
        request(bearer).andExpect(status().isOk()).andExpect(jsonPath("$.remainingToday").value(1));
        shiftRequestDate(me, 31);
        request(bearer).andExpect(status().isOk()).andExpect(jsonPath("$.remainingToday").value(0));
        shiftRequestDate(me, 31);
        request(bearer).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("본인확인 신청은 하루 3번까지 할 수 있어요. 내일 다시 신청해 주세요."));
    }

    @Test
    void 포즈_30분이_지나면_셀카를_올릴_수_없고_만료로_남는다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        withPhotos(bearer, 1);
        request(bearer).andExpect(status().isOk());
        shiftRequestDate(me, 30);
        clearInvocations(s3Client);

        submit(bearer).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("포즈 유효 시간(30분)이 지났어요. 다시 신청해 주세요."));
        assertThat(latest(me).getStatus()).isEqualTo(IdentityVerification.STATUS_EXPIRED);
        verify(s3Client, org.mockito.Mockito.never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void 셀카는_verify_경로에_저장되고_사용자_응답에는_셀카가_없다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        withPhotos(bearer, 1);

        String selfie = submitted(me, bearer);

        assertThat(selfie).matches("dev/verify/" + me.getMemberNo() + "/[0-9a-f\\-]{36}\\.jpg");
        String my = mockMvc.perform(get("/members/my/verification").header("Authorization", bearer))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String info = mockMvc.perform(get("/members/my").header("Authorization", bearer)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(my + info).doesNotContain("verify/", "selfie");
        request(bearer).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("검수 중인 신청이 있어요."));
    }

    // ---------- 관리자 ----------

    @Test
    void 관리자만_검수할_수_있다() throws Exception {
        String user = testMembers.bearer("ROLE_USER");
        mockMvc.perform(get("/admin/verifications").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/verifications/1/approve").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/verifications/1/reject").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"OTHER\"}")).andExpect(status().isForbidden());
    }

    @Test
    void 승인하면_배지가_붙어_모두에게_보이고_셀카는_커밋_후_삭제() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        List<String> photos = withPhotos(bearer, 2);
        String selfie = submitted(me, bearer);
        Long id = latest(me).getVerificationId();

        mockMvc.perform(get("/admin/verifications").header("Authorization", admin()))
                .andExpect(jsonPath("$[?(@.verificationId == " + id + ")].selfieUrl").exists())
                .andExpect(jsonPath("$[?(@.verificationId == " + id + ")].photoUrls[1]").exists());
        mockMvc.perform(post("/admin/verifications/" + id + "/approve").header("Authorization", admin())).andExpect(status().isNoContent());

        assertThat(deletedKeys()).containsExactly(selfie);
        IdentityVerification done = latest(me);
        assertThat(done.getStatus()).isEqualTo(IdentityVerification.STATUS_APPROVED);
        assertThat(done.getSelfieKey()).isNull();
        assertThat(done.getReviewerNo()).isNotNull();
        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.photos[0].verified").value(true))
                .andExpect(jsonPath("$.photos[1].verified").value(true));
        assertThat(memberRepository.findById(me.getMemberNo()).orElseThrow().getVerifiedPhotoKeyList()).containsExactlyElementsOf(photos);

        place = new Place();
        place.setPlaceName("테스트장소");
        place = placeRepository.save(place);
        board = new Board();
        board.setTitle("t");
        board.setContent("c");
        board.setMember(me);
        board = boardRepository.save(board);

        request(bearer).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("이미 본인확인 배지가 있어요."));
        mockMvc.perform(post("/admin/verifications/" + id + "/approve").header("Authorization", admin())).andExpect(status().isBadRequest());

        // U2부터 공개 배지는 학교 인증 여부 (본인확인 승인만으로는 배지 없음). 테스트 회원은 기본이 학교 인증이라 인증 전으로 되돌림
        Member unverified = memberRepository.findById(me.getMemberNo()).orElseThrow();
        unverified.setSchool(null);
        unverified.setSchoolVerifiedDate(null);
        unverified.setSchoolEmailHash(null);
        memberRepository.save(unverified);
        mockMvc.perform(get("/boards/" + board.getBoardId()).header("Authorization", testMembers.bearer("ROLE_USER")))
                .andExpect(jsonPath("$.member.verified").value(false));
    }

    @Test
    void 거절은_사유가_필요하고_셀카를_지운다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        withPhotos(bearer, 1);
        String selfie = submitted(me, bearer);
        Long id = latest(me).getVerificationId();

        mockMvc.perform(post("/admin/verifications/" + id + "/reject").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"BAD\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("거절 사유를 골라 주세요."));
        mockMvc.perform(post("/admin/verifications/" + id + "/reject").header("Authorization", admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"POSE_MISMATCH\"}")).andExpect(status().isNoContent());

        assertThat(deletedKeys()).containsExactly(selfie);
        mockMvc.perform(get("/members/my/verification").header("Authorization", bearer))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("포즈가 달라요"))
                .andExpect(jsonPath("$.verified").value(false));
        request(bearer).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REQUESTED"));   // 다시 신청 가능
    }

    // ---------- 대표 사진 변경 ----------

    // 승인까지 마친 회원, 사진 키 반환
    private List<String> verifiedWithPhotos(Member me, String bearer, int count) throws Exception {
        List<String> photos = withPhotos(bearer, count);
        submitted(me, bearer);
        mockMvc.perform(post("/admin/verifications/" + latest(me).getVerificationId() + "/approve").header("Authorization", admin()))
                .andExpect(status().isNoContent());
        return photos;
    }

    private PhotoChangeReview pendingReview(Member me) {
        List<PhotoChangeReview> pending = photoChangeReviewRepository.findByMember_MemberNoAndStatus(me.getMemberNo(), PhotoChangeReview.STATUS_PENDING);
        assertThat(pending).hasSize(1);
        return pending.get(0);
    }

    @Test
    void 승인_때_사진을_대표로_바꾸면_확인_없이_유지_새_사진이_대표면_배지_유지하고_확인_대기열() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        List<String> photos = verifiedWithPhotos(me, bearer, 2);

        // 승인 때 있던 사진끼리 순서 변경 → 대기열 없음
        assertThat(savePhotos(bearer, List.of(photos.get(1), photos.get(0))).get("verified").asBoolean()).isTrue();
        assertThat(photoChangeReviewRepository.findByMember_MemberNoAndStatus(me.getMemberNo(), PhotoChangeReview.STATUS_PENDING)).isEmpty();

        // 새 사진을 대표로 → 배지 유지 + 대기열
        String temp = uploadTemp(bearer);
        JsonNode after = savePhotos(bearer, List.of(temp, photos.get(0)));
        assertThat(after.get("verified").asBoolean()).isTrue();
        String newKey = after.get("photos").get(0).get("key").asText();
        PhotoChangeReview review = pendingReview(me);
        assertThat(review.getNewPhotoKey()).isEqualTo(newKey);
        mockMvc.perform(get("/members/my/verification").header("Authorization", bearer))
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.photoReviewPending").value(true));

        // 관리자 화면: 새 대표 + 지금도 남아 있는 승인 사진(photos[0])만
        mockMvc.perform(get("/admin/photo-reviews").header("Authorization", admin()))
                .andExpect(jsonPath("$[?(@.reviewId == " + review.getReviewId() + ")].newPhotoUrl").exists())
                .andExpect(jsonPath("$[?(@.reviewId == " + review.getReviewId() + ")].verifiedPhotoUrls.length()").value(1));

        // 같은 사람 → 새 사진이 승인 사진에 추가
        mockMvc.perform(post("/admin/photo-reviews/" + review.getReviewId() + "/approve").header("Authorization", admin()))
                .andExpect(status().isNoContent());
        assertThat(memberRepository.findById(me.getMemberNo()).orElseThrow().getVerifiedPhotoKeyList()).contains(newKey);
        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.photos[0].verified").value(true));
        mockMvc.perform(post("/admin/photo-reviews/" + review.getReviewId() + "/approve").header("Authorization", admin()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 다른_사람이면_배지를_해제하고_사유를_본인확인_카드에_보여준다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        List<String> photos = verifiedWithPhotos(me, bearer, 1);
        savePhotos(bearer, List.of(uploadTemp(bearer), photos.get(0)));
        Long reviewId = pendingReview(me).getReviewId();

        mockMvc.perform(post("/admin/photo-reviews/" + reviewId + "/reject").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"POSE_MISMATCH\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/admin/photo-reviews/" + reviewId + "/reject").header("Authorization", admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"NOT_SAME_PERSON\"}")).andExpect(status().isNoContent());

        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getVerifiedDate()).isNull();
        assertThat(saved.getVerifiedPhotoKeys()).isNull();
        mockMvc.perform(get("/members/my/verification").header("Authorization", bearer))
                .andExpect(jsonPath("$.verified").value(false))
                .andExpect(jsonPath("$.revokedReason").value("승인 때 사진과 같은 사람으로 보기 어려워요"));

        // 다시 신청하면 해제 사유는 더 안 보임
        request(bearer).andExpect(status().isOk()).andExpect(jsonPath("$.revokedReason").doesNotExist());
    }

    @Test
    void 확인_전에_대표_사진이_다시_바뀌면_이전_확인은_취소된다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        List<String> photos = verifiedWithPhotos(me, bearer, 1);

        JsonNode first = savePhotos(bearer, List.of(uploadTemp(bearer), photos.get(0)));
        Long firstReview = pendingReview(me).getReviewId();
        // 다른 새 사진으로 → 이전 건 취소, 새 건 1개
        savePhotos(bearer, List.of(uploadTemp(bearer), photos.get(0)));
        assertThat(photoChangeReviewRepository.findById(firstReview).orElseThrow().getStatus()).isEqualTo(PhotoChangeReview.STATUS_CANCELED);
        Long secondReview = pendingReview(me).getReviewId();
        // 승인 때 사진으로 되돌림 → 대기 없음
        savePhotos(bearer, List.of(photos.get(0)));
        assertThat(photoChangeReviewRepository.findById(secondReview).orElseThrow().getStatus()).isEqualTo(PhotoChangeReview.STATUS_CANCELED);
        assertThat(photoChangeReviewRepository.findByMember_MemberNoAndStatus(me.getMemberNo(), PhotoChangeReview.STATUS_PENDING)).isEmpty();
        assertThat(first.get("verified").asBoolean()).isTrue();
    }

    @Test
    void 사진_변경_확인도_관리자만() throws Exception {
        String user = testMembers.bearer("ROLE_USER");
        mockMvc.perform(get("/admin/photo-reviews").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/photo-reviews/1/approve").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/photo-reviews/1/reject").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"OTHER\"}")).andExpect(status().isForbidden());
    }

    @Test
    void 검수_중에_대표_사진이_바뀌면_신청을_취소하고_셀카를_지운다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        List<String> photos = withPhotos(bearer, 2);
        String selfie = submitted(me, bearer);

        savePhotos(bearer, List.of(photos.get(1), photos.get(0)));

        assertThat(latest(me).getStatus()).isEqualTo(IdentityVerification.STATUS_CANCELED);
        assertThat(latest(me).getSelfieKey()).isNull();
        assertThat(deletedKeys()).contains(selfie);
    }

    // ---------- 만료, 탈퇴 ----------

    @Test
    void 일주일_동안_검수_안_된_셀카와_30분_지난_포즈는_만료() throws Exception {
        Member submittedMember = testMembers.create("ROLE_USER");
        String b1 = testMembers.bearer(submittedMember);
        withPhotos(b1, 1);
        String selfie = submitted(submittedMember, b1);
        IdentityVerification v = latest(submittedMember);
        v.setSubmitDate(v.getSubmitDate().minusDays(8));
        verificationRepository.save(v);

        Member requestedMember = testMembers.create("ROLE_USER");
        String b2 = testMembers.bearer(requestedMember);
        withPhotos(b2, 1);
        request(b2);
        shiftRequestDate(requestedMember, 40);
        clearInvocations(s3Client);

        assertThat(verificationService.expireStale()).isGreaterThanOrEqualTo(2);

        assertThat(latest(submittedMember).getStatus()).isEqualTo(IdentityVerification.STATUS_EXPIRED);
        assertThat(latest(submittedMember).getSelfieKey()).isNull();
        assertThat(latest(requestedMember).getStatus()).isEqualTo(IdentityVerification.STATUS_EXPIRED);
        assertThat(deletedKeys()).contains(selfie);
    }

    @Test
    void 탈퇴하면_진행_중_신청을_취소하고_셀카를_지운다() throws Exception {
        Member me = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        String bearer = testMembers.bearer(me);
        withPhotos(bearer, 1);
        String selfie = submitted(me, bearer);

        mockMvc.perform(post("/members/my/withdraw").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"pwd\":\"abcd1234\"}")).andExpect(status().isNoContent());

        assertThat(latest(me).getStatus()).isEqualTo(IdentityVerification.STATUS_CANCELED);
        assertThat(deletedKeys()).contains(selfie);
        assertThat(memberRepository.findById(me.getMemberNo()).orElseThrow().getVerifiedDate()).isNull();
    }
}
