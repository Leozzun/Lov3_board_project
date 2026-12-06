package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import web.mvc.support.TestImages;
import web.mvc.support.TestMembers;

import java.net.URL;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * 실제 Tomcat + 실제 S3FileServiceImpl 검증 로직으로 업로드 크기 제한 확인
 * (S3 전송 부분인 S3Client·S3Presigner만 Mock)
 * 브라우저처럼 파일을 끝까지 보낸 뒤 응답을 읽어도 이유가 담긴 JSON을 받는지 본다
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UploadSizeLimitTest {

    private static final int MB = 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private TestMembers testMembers;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private S3Client s3Client;

    @MockBean
    private S3Presigner s3Presigner;

    @BeforeEach
    void setUp() throws Exception {
        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        given(presigned.url()).willReturn(new URL("https://signed.example.com/k.png"));
        given(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).willReturn(presigned);
    }

    @AfterEach
    void cleanUp() {
        testMembers.cleanUp();
    }

    private ResponseEntity<String> uploadPng(int size) {
        byte[] content = new byte[size];
        System.arraycopy(PNG_SIGNATURE, 0, content, 0, PNG_SIGNATURE.length);
        return upload(content);
    }

    private ResponseEntity<String> upload(byte[] content) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.set("Authorization", testMembers.bearer("ROLE_USER"));   // 실제 회원 (JWTFilter가 DB에서 확인)

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return "screenshot.png";
            }
        });

        return restTemplate.postForEntity("/upload/image", new HttpEntity<>(body, headers), String.class);
    }

    @Test
    void 십MB_이하_PNG는_업로드된다() {
        // 10MB에 가까운 진짜 PNG (무작위 픽셀이라 압축이 거의 안 됨)
        byte[] png = TestImages.noisePng(1800, 1800);
        assertThat(png.length).isBetween(9 * MB, 10 * MB - 1024);

        ResponseEntity<String> res = upload(png);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).contains("\"imageKey\":\"profile/").contains(".jpg\"");
    }

    @Test
    void 십MB를_넘으면_400과_이유가_ErrorResDto로_나간다() throws Exception {
        ResponseEntity<String> res = uploadPng(10 * MB + MB / 2);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        JsonNode json = objectMapper.readTree(res.getBody());
        assertThat(json.get("error").asText()).isEqualTo("BAD_REQUEST");
        assertThat(json.get("message").asText()).isEqualTo("파일은 10MB 이하만 올릴 수 있습니다.");
        assertThat(json.get("uri").asText()).isEqualTo("/upload/image");
    }
}
