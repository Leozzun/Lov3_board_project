package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import web.mvc.domain.Member;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.PhotoChangeReviewRepository;
import web.mvc.service.impl.IdentityVerificationScheduler;
import web.mvc.support.TestImages;
import web.mvc.support.TestMembers;

import java.net.URL;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U2: 본인확인을 끈 상태(운영 기본값) — API 404, 만료 작업 없음, 대표 사진을 바꿔도 확인 대기열 없음
@SpringBootTest(properties = "feature.identity-verification=false")
@AutoConfigureMockMvc
class IdentityVerificationDisabledTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MemberRepository memberRepository;
    @Autowired private PhotoChangeReviewRepository photoChangeReviewRepository;
    @Autowired private ApplicationContext context;
    @MockBean private S3Client s3Client;
    @MockBean private S3Presigner s3Presigner;

    @BeforeEach
    void setUp() throws Exception {
        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        given(presigned.url()).willReturn(new URL("https://signed.example.com/x.jpg"));
        given(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).willReturn(presigned);
    }

    @AfterEach
    void cleanUp() {
        testMembers.cleanUp();
    }

    @Test
    void 기능_목록에_꺼짐으로_나오고_API는_없는_주소처럼_404() throws Exception {
        mockMvc.perform(get("/features")).andExpect(status().isOk()).andExpect(jsonPath("$.identityVerification").value(false));

        String user = testMembers.bearer("ROLE_USER");
        mockMvc.perform(get("/members/my/verification").header("Authorization", user))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("NOT_FOUND"));
        mockMvc.perform(post("/members/my/verification").header("Authorization", user)).andExpect(status().isNotFound());

        String admin = testMembers.bearer("ROLE_ADMIN");
        mockMvc.perform(get("/admin/verifications").header("Authorization", admin)).andExpect(status().isNotFound());
        mockMvc.perform(post("/admin/verifications/1/approve").header("Authorization", admin)).andExpect(status().isNotFound());
        mockMvc.perform(get("/admin/photo-reviews").header("Authorization", admin)).andExpect(status().isNotFound());
        mockMvc.perform(post("/admin/photo-reviews/1/approve").header("Authorization", admin)).andExpect(status().isNotFound());
        // 관리자 전용은 그대로 (일반 회원은 403)
        mockMvc.perform(get("/admin/verifications").header("Authorization", user)).andExpect(status().isForbidden());
    }

    @Test
    void 매일_만료_작업이_등록되지_않는다() {
        assertThat(context.getBeanNamesForType(IdentityVerificationScheduler.class)).isEmpty();
    }

    @Test
    void 배지가_있던_회원이_새_사진을_대표로_바꿔도_확인_대기열이_없다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        List<String> keys = savePhotos(bearer, List.of(upload(bearer)));
        me = memberRepository.findById(me.getMemberNo()).orElseThrow();
        me.setVerifiedDate(LocalDateTime.now());
        me.setVerifiedPhotoKeys(String.join(",", keys));
        memberRepository.save(me);

        String newPhoto = upload(bearer);
        savePhotos(bearer, List.of(newPhoto, keys.get(0)));
        assertThat(photoChangeReviewRepository.findByMember_MemberNoAndStatus(me.getMemberNo(), "PENDING")).isEmpty();
    }

    private String upload(String bearer) throws Exception {
        String body = mockMvc.perform(multipart("/upload/image")
                        .file(new MockMultipartFile("file", "a.png", "image/png", TestImages.png(60, 40)))
                        .header("Authorization", bearer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("imageKey").asText();
    }

    private List<String> savePhotos(String bearer, List<String> keys) throws Exception {
        String body = mockMvc.perform(put("/members/my/photos").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("keys", keys))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<String> saved = new ArrayList<>();
        objectMapper.readTree(body).get("photos").forEach(p -> saved.add(p.get("key").asText()));
        return saved;
    }
}
