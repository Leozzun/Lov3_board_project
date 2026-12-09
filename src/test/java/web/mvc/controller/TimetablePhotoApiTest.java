package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import web.mvc.domain.Member;
import web.mvc.service.S3FileService;
import web.mvc.support.TestMembers;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U4-5: 시간표 사진 → AI 초안 (동의 필요, 저장 안 함, 1600px JPEG·사진 정보 제거, 회원당 하루 3번 글과 따로)
@SpringBootTest
@AutoConfigureMockMvc
class TimetablePhotoApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @MockBean private LambdaClient lambdaClient;
    @MockBean private S3FileService s3FileService;

    private final List<Long> members = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (Long no : members) {
            jdbcTemplate.update("DELETE FROM member_daily_usage WHERE member_no = ?", no);
            jdbcTemplate.update("DELETE FROM member_agreement WHERE member_no = ?", no);
        }
        jdbcTemplate.update("DELETE FROM ai_daily_usage WHERE feature IN ('TIMETABLE_IMAGE', 'TIMETABLE_TEXT')");
        members.clear();
        testMembers.cleanUp();
    }

    private Member student() {
        Member m = testMembers.create("ROLE_USER");
        members.add(m.getMemberNo());
        return m;
    }

    // 가로 3000 × 세로 2000 JPEG + 위치 정보처럼 보이는 EXIF(APP1) 조각
    private static byte[] bigJpegWithExif() throws Exception {
        BufferedImage img = new BufferedImage(3000, 2000, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 3000, 2000);
        g.setColor(Color.BLACK);
        g.drawString("자료구조 월 09:00-10:15", 100, 100);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", out);
        byte[] jpeg = out.toByteArray();
        byte[] payload = "Exif\0\0SECRET-GPS-37.5,127.0".getBytes(StandardCharsets.ISO_8859_1);
        int len = payload.length + 2;
        ByteArrayOutputStream withExif = new ByteArrayOutputStream();
        withExif.write(jpeg, 0, 2);                                   // SOI
        withExif.write(new byte[]{(byte) 0xFF, (byte) 0xE1, (byte) (len >> 8), (byte) len});
        withExif.write(payload);
        withExif.write(jpeg, 2, jpeg.length - 2);
        return withExif.toByteArray();
    }

    private void lambdaReturns(String modelText) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("text", modelText, "inputTokens", 1500, "outputTokens", 80));
        String envelope = objectMapper.writeValueAsString(Map.of("statusCode", 200, "body", body));
        given(lambdaClient.invoke(any(InvokeRequest.class))).willReturn(InvokeResponse.builder().statusCode(200).payload(SdkBytes.fromUtf8String(envelope)).build());
    }

    private ResultActions upload(Member m, byte[] bytes) throws Exception {
        return mockMvc.perform(multipart("/timetables/parse-image").file(new MockMultipartFile("image", "tt.jpg", "image/jpeg", bytes))
                .header("Authorization", testMembers.bearer(m)));
    }

    private void consent(Member m) throws Exception {
        mockMvc.perform(post("/timetables/parse-image/consent").header("Authorization", testMembers.bearer(m))).andExpect(status().isNoContent());
    }

    @Test
    void 동의가_없으면_400_동의하면_한_번만_기록() throws Exception {
        Member me = student();
        upload(me, bigJpegWithExif()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("시간표 사진 AI 인식에 먼저 동의해 주세요."));
        mockMvc.perform(get("/timetables/parse-image/usage").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.consented").value(false)).andExpect(jsonPath("$.dailyLimit").value(3)).andExpect(jsonPath("$.remainingToday").value(3));
        consent(me);
        consent(me);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member_agreement WHERE member_no = ? AND agreement_type = 'TIMETABLE_PHOTO_AI' AND agreement_version = 'v1'",
                Integer.class, me.getMemberNo())).isEqualTo(1);
        mockMvc.perform(get("/timetables/parse-image/usage").header("Authorization", testMembers.bearer(me))).andExpect(jsonPath("$.consented").value(true));
        verify(lambdaClient, never()).invoke(any(InvokeRequest.class));
    }

    @Test
    void 사진은_1600px_JPEG로_줄이고_사진_정보를_지워_보내며_저장하지_않는다() throws Exception {
        Member me = student();
        consent(me);
        lambdaReturns("{\"courses\":[{\"name\":\"자료구조\",\"times\":[{\"day\":\"MON\",\"start\":\"09:00\",\"end\":\"10:15\"}]}]}");
        byte[] original = bigJpegWithExif();

        upload(me, original).andExpect(status().isOk())
                .andExpect(jsonPath("$.courses[0].name").value("자료구조"))
                .andExpect(jsonPath("$.remainingToday").value(2));

        ArgumentCaptor<InvokeRequest> req = ArgumentCaptor.forClass(InvokeRequest.class);
        verify(lambdaClient).invoke(req.capture());
        var sent = objectMapper.readTree(req.getValue().payload().asUtf8String());
        assertThat(sent.get("task").asText()).isEqualTo("timetable_parse");
        assertThat(sent.get("mode").asText()).isEqualTo("image");
        assertThat(sent.get("format").asText()).isEqualTo("jpeg");
        byte[] jpeg = Base64.getDecoder().decode(sent.get("image").asText());
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(jpeg));
        assertThat(Math.max(img.getWidth(), img.getHeight())).isEqualTo(1600);
        assertThat(new String(jpeg, StandardCharsets.ISO_8859_1)).doesNotContain("SECRET-GPS", "Exif");
        verifyNoInteractions(s3FileService);                                                       // S3에 안 올림
    }

    @Test
    void 형식_크기는_횟수에_안_세고_사진은_글과_따로_하루_3번() throws Exception {
        Member me = student();
        consent(me);
        upload(me, "그냥 글자 파일".getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());
        byte[] heic = new byte[32];
        System.arraycopy("ftypheic".getBytes(StandardCharsets.US_ASCII), 0, heic, 4, 8);
        upload(me, heic).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("HEIC 사진은 아직 못 읽어요. JPG·PNG로 올려 주세요."));
        verify(lambdaClient, never()).invoke(any(InvokeRequest.class));

        lambdaReturns("{\"courses\":[]}");
        byte[] photo = bigJpegWithExif();
        for (int i = 0; i < 3; i++) upload(me, photo).andExpect(status().isOk());
        upload(me, photo).andExpect(status().isTooManyRequests());
        mockMvc.perform(get("/timetables/parse-text/usage").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.remainingToday").value(10));                                // 글 횟수는 그대로
    }

    @Test
    void 형식_오류는_503이고_횟수에_센다() throws Exception {
        Member me = student();
        consent(me);
        lambdaReturns("사진에서 과목을 찾았어요");
        upload(me, bigJpegWithExif()).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("사진을 읽지 못했어요. 더 선명한 사진이나 글 붙여넣기, 직접 입력을 써 주세요."));
        mockMvc.perform(get("/timetables/parse-image/usage").header("Authorization", testMembers.bearer(me))).andExpect(jsonPath("$.remainingToday").value(2));
    }

    @Test
    void batch에_AI_IMAGE로_저장() throws Exception {
        Member me = student();
        mockMvc.perform(post("/timetables/2027/SPRING/courses/batch").header("Authorization", testMembers.bearer(me))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("source", "AI_IMAGE", "courses", List.of(Map.of("name", "사진 과목"))))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.courses[0].source").value("AI_IMAGE"));
        jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", me.getMemberNo());
    }
}
