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
import org.springframework.test.web.servlet.MockMvc;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import web.mvc.domain.Member;
import web.mvc.domain.MemberPhoto;
import web.mvc.domain.Place;
import web.mvc.repository.MemberPhotoRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.support.TestImages;
import web.mvc.support.TestMembers;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 4-4: 기존 사진 재처리 관리자 API (S3 통신만 Mock)
 * 로컬 DB에 원래 있던 사진 키도 대상에 들어가므로, 이 테스트가 만든 키만 골라서 확인
 */
@SpringBootTest
@AutoConfigureMockMvc
class ImageReprocessApiTest {

    private static final String DONE = "legacy/it-processed.jpg";      // 이미 처리됨 → 건너뜀
    private static final String TODO = "legacy/it-original.jpg";       // 메타데이터가 남은 원본 → 처리
    private static final String MISSING = "place/it-missing.jpg";      // S3에 없음 → 실패

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MemberPhotoRepository memberPhotoRepository;
    @Autowired private PlaceRepository placeRepository;

    @MockBean private S3Client s3Client;

    private final List<Long> places = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Member member = testMembers.create("ROLE_USER");
        for (String key : List.of(DONE, TODO)) {
            MemberPhoto photo = new MemberPhoto();
            photo.setMember(member);
            photo.setImageKey(key);
            photo.setSortOrder(key.equals(DONE) ? 0 : 1);
            photo.setRegDate(LocalDateTime.now());
            memberPhotoRepository.save(photo);
        }
        Place place = new Place();
        place.setPlaceName("재처리 테스트");
        place.setPlaceImg(MISSING);
        places.add(placeRepository.save(place).getPlaceId());

        // 기본: 처리 표시 없음 (로컬 DB에 원래 있던 키들도 이 응답을 받음)
        given(s3Client.headObject(any(HeadObjectRequest.class))).willReturn(HeadObjectResponse.builder().build());
        given(s3Client.headObject(argThat((HeadObjectRequest r) -> r != null && r.key().equals("dev/" + DONE))))
                .willReturn(HeadObjectResponse.builder().metadata(Map.of("lov3-processed", "1")).build());
        given(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .willReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), TestImages.resource("exif-gps-orientation6.jpg")));
        given(s3Client.headObject(argThat((HeadObjectRequest r) -> r != null && r.key().equals("dev/" + MISSING))))
                .willThrow(S3Exception.builder().statusCode(403).message("denied").build());
    }

    @AfterEach
    void cleanUp() {
        places.forEach(placeRepository::deleteById);
        testMembers.cleanUp();
    }

    private JsonNode reprocess(boolean dryRun) throws Exception {
        String body = mockMvc.perform(post("/admin/images/reprocess").param("dryRun", String.valueOf(dryRun))
                        .header("Authorization", testMembers.bearer("ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private List<String> texts(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(v -> values.add(v.isObject() ? v.get("key").asText() : v.asText()));
        return values;
    }

    @Test
    void 관리자만_실행할_수_있다() throws Exception {
        mockMvc.perform(post("/admin/images/reprocess")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/admin/images/reprocess").header("Authorization", testMembers.bearer("ROLE_USER")))
                .andExpect(status().isForbidden());
        verify(s3Client, never()).headObject(any(HeadObjectRequest.class));
    }

    @Test
    void dryRun은_대상만_알려주고_덮어쓰지_않는다() throws Exception {
        JsonNode result = reprocess(true);

        assertThat(result.get("dryRun").asBoolean()).isTrue();
        assertThat(texts(result.get("processed"))).contains(TODO).doesNotContain(DONE, MISSING);
        assertThat(texts(result.get("skipped"))).contains(DONE);
        assertThat(texts(result.get("failed"))).contains(MISSING);
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void 처리되지_않은_사진만_같은_키에_처리_표시와_함께_덮어쓴다() throws Exception {
        JsonNode result = reprocess(false);

        assertThat(texts(result.get("processed"))).contains(TODO);
        assertThat(texts(result.get("skipped"))).contains(DONE);
        assertThat(texts(result.get("failed"))).contains(MISSING);   // 한 장이 실패해도 나머지는 계속

        ArgumentCaptor<PutObjectRequest> put = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client, org.mockito.Mockito.atLeastOnce()).putObject(put.capture(), any(RequestBody.class));
        PutObjectRequest todo = put.getAllValues().stream().filter(r -> r.key().equals("dev/" + TODO)).findFirst().orElseThrow();
        assertThat(todo.contentType()).isEqualTo("image/jpeg");
        assertThat(todo.metadata()).containsEntry("lov3-processed", "1");
        assertThat(put.getAllValues()).noneMatch(r -> r.key().equals("dev/" + DONE));
    }
}
