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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.domain.MemberPhoto;
import web.mvc.domain.Place;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.MemberPhotoRepository;
import web.mvc.repository.PlaceRepository;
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
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 4-4: 회원 사진 6장, 장소 사진 임시 경로 흐름 (로컬 MySQL, S3 통신만 Mock)
 * 키 검사·복사·커밋 후 삭제는 실제 S3FileServiceImpl이 처리 → S3로 나가는 요청을 확인
 */
@SpringBootTest
@AutoConfigureMockMvc
class PhotoApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MemberPhotoRepository memberPhotoRepository;
    @Autowired private PlaceRepository placeRepository;
    @Autowired private BoardRepository boardRepository;

    @MockBean private S3Client s3Client;
    @MockBean private S3Presigner s3Presigner;

    private final List<Long> places = new ArrayList<>();
    private Board board;

    @BeforeEach
    void setUp() throws Exception {
        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        given(presigned.url()).willReturn(new URL("https://signed.example.com/x.jpg"));
        given(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).willReturn(presigned);
    }

    @AfterEach
    void cleanUp() {
        if (board != null) boardRepository.deleteById(board.getBoardId());
        places.forEach(placeRepository::deleteById);
        testMembers.cleanUp();
    }

    // 사진을 실제 API로 올려 임시 키를 받음
    private String upload(String bearer, String path) throws Exception {
        String body = mockMvc.perform(multipart(path)
                        .file(new MockMultipartFile("file", "a.png", "image/png", TestImages.png(60, 40)))
                        .header("Authorization", bearer))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("imageKey").asText();
    }

    private ResultActions savePhotos(String bearer, List<String> keys) throws Exception {
        return mockMvc.perform(put("/members/my/photos").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("keys", keys))));
    }

    private List<String> photoKeys(ResultActions result) throws Exception {
        JsonNode photos = objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("photos");
        List<String> keys = new ArrayList<>();
        photos.forEach(p -> keys.add(p.get("key").asText()));
        return keys;
    }

    private List<String> deletedKeys() {
        ArgumentCaptor<DeleteObjectRequest> captor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client, org.mockito.Mockito.atLeast(0)).deleteObject(captor.capture());
        return captor.getAllValues().stream().map(DeleteObjectRequest::key).toList();
    }

    @Test
    void 업로드하면_내_임시_경로에_처리된_JPEG로_저장된다() throws Exception {
        Member me = testMembers.create("ROLE_USER");

        String key = upload(testMembers.bearer(me), "/upload/image");

        assertThat(key).matches("tmp/" + me.getMemberNo() + "/[0-9a-f\\-]{36}\\.jpg");
        ArgumentCaptor<PutObjectRequest> put = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(put.capture(), any(RequestBody.class));
        assertThat(put.getValue().key()).isEqualTo("dev/" + key);
        assertThat(put.getValue().contentType()).isEqualTo("image/jpeg");
    }

    @Test
    void 임시_사진을_저장하면_profile로_복사되고_임시_원본은_커밋_후_삭제() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        String t1 = upload(bearer, "/upload/image");
        String t2 = upload(bearer, "/upload/image");

        List<String> keys = photoKeys(savePhotos(bearer, List.of(t1, t2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos.length()").value(2))
                .andExpect(jsonPath("$.profileImg").value("https://signed.example.com/x.jpg")));

        assertThat(keys).allMatch(k -> k.matches("profile/[0-9a-f\\-]{36}\\.jpg"));
        ArgumentCaptor<CopyObjectRequest> copy = ArgumentCaptor.forClass(CopyObjectRequest.class);
        verify(s3Client, org.mockito.Mockito.times(2)).copyObject(copy.capture());
        assertThat(copy.getAllValues()).extracting(CopyObjectRequest::sourceKey).containsExactly("dev/" + t1, "dev/" + t2);
        assertThat(deletedKeys()).containsExactlyInAnyOrder("dev/" + t1, "dev/" + t2);
    }

    @Test
    void 순서를_바꾸면_첫_번째가_대표가_되고_빠진_사진은_커밋_후_삭제() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        List<String> saved = photoKeys(savePhotos(bearer, List.of(upload(bearer, "/upload/image"),
                upload(bearer, "/upload/image"), upload(bearer, "/upload/image"))));
        clearInvocations(s3Client);

        // [a, b, c] → [c, a] : c가 대표, b는 삭제
        List<String> reordered = photoKeys(savePhotos(bearer, List.of(saved.get(2), saved.get(0))).andExpect(status().isOk()));

        assertThat(reordered).containsExactly(saved.get(2), saved.get(0));
        assertThat(memberPhotoRepository.findAll().stream()
                .filter(p -> p.getMember().getMemberNo().equals(me.getMemberNo()))
                .filter(p -> p.getSortOrder() == 0).map(MemberPhoto::getImageKey)).containsExactly(saved.get(2));
        assertThat(deletedKeys()).containsExactly("dev/" + saved.get(1));
        verify(s3Client, never()).copyObject(any(CopyObjectRequest.class));   // 이미 있는 사진은 복사 안 함
    }

    @Test
    void 남의_임시_키_남의_사진_임의_경로_7장_중복은_거부하고_아무것도_바꾸지_않는다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        Member other = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        String otherBearer = testMembers.bearer(other);
        String othersTemp = upload(otherBearer, "/upload/image");
        String othersSaved = photoKeys(savePhotos(otherBearer, List.of(upload(otherBearer, "/upload/image")))).get(0);
        String mine = photoKeys(savePhotos(bearer, List.of(upload(bearer, "/upload/image")))).get(0);
        clearInvocations(s3Client);

        for (List<String> bad : List.of(
                List.of(mine, othersTemp),                         // 남의 임시 키
                List.of(mine, othersSaved),                        // 남의 profile 키
                List.of("legacy/피크닉.jpg"),                       // 내 목록에 없는 legacy
                List.of("profile/11111111-2222-3333-4444-555555555555.jpg"))) {
            savePhotos(bearer, bad).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("올릴 수 없는 사진이에요."));
        }
        savePhotos(bearer, List.of(mine, mine)).andExpect(status().isBadRequest());
        List<String> seven = new ArrayList<>();
        for (int i = 0; i < 7; i++) seven.add(mine);
        savePhotos(bearer, seven).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("사진은 최대 6장까지 올릴 수 있어요."));

        // 거부된 요청은 복사·삭제를 하나도 안 함 + 내 사진 그대로
        verify(s3Client, never()).copyObject(any(CopyObjectRequest.class));
        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(jsonPath("$.photos.length()").value(1))
                .andExpect(jsonPath("$.photos[0].key").value(mine));
    }

    @Test
    void legacy_사진은_다른_회원이_쓰면_목록에서_빼도_지우지_않는다() throws Exception {
        String shared = "legacy/shared-photo.jpg";
        Member me = testMembers.create("ROLE_USER");
        Member other = testMembers.create("ROLE_USER");
        for (Member m : List.of(me, other)) {
            MemberPhoto photo = new MemberPhoto();
            photo.setMember(m);
            photo.setImageKey(shared);
            photo.setSortOrder(0);
            photo.setRegDate(LocalDateTime.now());
            memberPhotoRepository.save(photo);
        }

        savePhotos(testMembers.bearer(me), List.of()).andExpect(status().isOk()).andExpect(jsonPath("$.photos.length()").value(0));
        assertThat(deletedKeys()).doesNotContain("dev/" + shared);

        savePhotos(testMembers.bearer(other), List.of()).andExpect(status().isOk());
        assertThat(deletedKeys()).contains("dev/" + shared);
    }

    @Test
    void 비로그인에게는_작성자_사진을_주지_않고_로그인하면_사진_목록을_준다() throws Exception {
        Member writer = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(writer);
        savePhotos(bearer, List.of(upload(bearer, "/upload/image"), upload(bearer, "/upload/image")));
        Place place = new Place();
        place.setPlaceName("테스트장소");
        place = placeRepository.save(place);
        places.add(place.getPlaceId());
        board = new Board();
        board.setTitle("t");
        board.setContent("c");
        board.setMember(writer);
        board.setPlace(place);
        board = boardRepository.save(board);

        mockMvc.perform(get("/boards/" + board.getBoardId()))
                .andExpect(jsonPath("$.member.photos").doesNotExist())
                .andExpect(jsonPath("$.member.profileImg").doesNotExist());
        mockMvc.perform(get("/boards/" + board.getBoardId()).header("Authorization", testMembers.bearer("ROLE_USER")))
                .andExpect(jsonPath("$.member.photos.length()").value(2))
                .andExpect(jsonPath("$.member.profileImg").exists());
    }

    // ---------- 장소 사진 ----------

    private ResultActions savePlace(String bearer, String path, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                                    String image) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("placeName", "장소");
        body.put("placeInfo", "설명");
        body.put("placeImg", image);
        return mockMvc.perform(builder.header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    @Test
    void 장소_사진은_내_임시_키만_받고_place로_옮기며_바꾸면_예전_사진은_커밋_후_삭제() throws Exception {
        Member admin = testMembers.create("ROLE_ADMIN");
        Member otherAdmin = testMembers.create("ROLE_ADMIN");
        String bearer = testMembers.bearer(admin);

        // 다른 관리자의 임시 키는 거부
        String othersTemp = upload(testMembers.bearer(otherAdmin), "/admin/upload/image");
        savePlace(bearer, "/places", post("/places"), othersTemp)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("올릴 수 없는 사진이에요."));

        // 내 임시 키 → place/
        String body = savePlace(bearer, "/places", post("/places"), upload(bearer, "/admin/upload/image"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode created = objectMapper.readTree(body);
        places.add(created.get("placeId").asLong());
        String firstKey = created.get("placeImgKey").asText();
        assertThat(firstKey).matches("place/[0-9a-f\\-]{36}\\.jpg");
        clearInvocations(s3Client);

        // 같은 키 그대로 → 유지
        savePlace(bearer, null, put("/places/" + created.get("placeId").asLong()), firstKey)
                .andExpect(status().isOk()).andExpect(jsonPath("$.placeImgKey").value(firstKey));
        assertThat(deletedKeys()).isEmpty();

        // 새 사진으로 교체 → 예전 사진 삭제
        savePlace(bearer, null, put("/places/" + created.get("placeId").asLong()), upload(bearer, "/admin/upload/image"))
                .andExpect(status().isOk());
        assertThat(deletedKeys()).contains("dev/" + firstKey);
    }

    @Test
    void 저장_중에_실패하면_먼저_복사한_사진도_지운다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        String t1 = upload(bearer, "/upload/image");
        String t2 = upload(bearer, "/upload/image");
        clearInvocations(s3Client);
        // 첫 번째 복사는 성공, 두 번째 복사에서 실패 (임시 파일이 만료된 경우 등) → 트랜잭션 롤백
        given(s3Client.copyObject(any(CopyObjectRequest.class)))
                .willReturn(null)
                .willThrow(software.amazon.awssdk.services.s3.model.S3Exception.builder().statusCode(403).message("denied").build());

        savePhotos(bearer, List.of(t1, t2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("업로드한 사진을 찾을 수 없어요. 사진을 다시 올려주세요."));

        ArgumentCaptor<CopyObjectRequest> copy = ArgumentCaptor.forClass(CopyObjectRequest.class);
        verify(s3Client, org.mockito.Mockito.times(2)).copyObject(copy.capture());
        String firstCopy = copy.getAllValues().get(0).destinationKey();
        // 첫 번째 복사본은 롤백 후 삭제, 임시 원본은 커밋되지 않았으니 그대로
        assertThat(deletedKeys()).containsExactly(firstCopy);
        assertThat(memberPhotoRepository.findAll()).noneMatch(p -> p.getMember().getMemberNo().equals(me.getMemberNo()));
    }
}
