package web.mvc.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 S3(dev/ 경로)에 올리고 → 서명 URL로 받고 → 지우는 확인
 * 평소 테스트에서는 건너뜀. 수동 실행: S3_IT=true MYSQL_PASSWORD=... ./mvnw test -Dtest=S3FileServiceIntegrationTest
 * (로컬 ~/.aws의 lov3-dev 프로필 필요)
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "S3_IT", matches = "true")
class S3FileServiceIntegrationTest {

    @Autowired
    private S3FileService s3FileService;

    @Value("${aws.s3.bucket}")
    private String bucket;

    @Value("${aws.region}")
    private String region;

    @Value("${aws.s3.prefix}")
    private String prefix;

    @Autowired
    private S3Client s3Client;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    private int getStatus(String url) throws Exception {
        return httpClient.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @Test
    void 업로드_서명URL조회_비서명조회차단_삭제() throws Exception {
        // 1x1 PNG 생성
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", out);
        byte[] png = out.toByteArray();

        String key = s3FileService.upload(new MockMultipartFile("file", "it.png", "image/png", png), "test");
        try {
            assertThat(key).startsWith("test/").endsWith(".jpg");

            // 서명 URL로는 받아짐
            String signedUrl = s3FileService.getUrl(key);
            HttpResponse<byte[]> res = httpClient.send(HttpRequest.newBuilder(URI.create(signedUrl)).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            assertThat(res.statusCode()).isEqualTo(200);
            assertThat(res.headers().firstValue("Content-Type")).hasValue("image/jpeg");
            assertThat(ImageIO.read(new java.io.ByteArrayInputStream(res.body())).getWidth()).isEqualTo(1);

            // 서명 없는 주소로는 막힘 (비공개 버킷)
            String plainUrl = "https://" + bucket + ".s3." + region + ".amazonaws.com/" + prefix + "/" + key;
            assertThat(getStatus(plainUrl)).isEqualTo(403);
        } finally {
            s3FileService.delete(key);
        }

        // 삭제 후에는 서명 URL로도 못 받음 (ListBucket 권한이 없어서 404 대신 403)
        assertThat(getStatus(s3FileService.getUrl(key))).isNotEqualTo(200);
    }

    @Test
    void 한글_공백_대문자_확장자_파일명도_서명URL로_받아진다() throws Exception {
        // 기존 사진(legacy/)처럼 원래 파일명을 그대로 쓴 키
        String[] keys = {"test/미술관.JPG", "test/1781069874925_제미나이 사진.jpeg", "test/롯데월드몰.JPEG"};
        byte[] body = "legacy-image".getBytes();

        for (String key : keys) {
            s3Client.putObject(PutObjectRequest.builder().bucket(bucket).key(prefix + "/" + key).build(),
                    RequestBody.fromBytes(body));
        }
        try {
            for (String key : keys) {
                HttpResponse<byte[]> res = httpClient.send(
                        HttpRequest.newBuilder(URI.create(s3FileService.getUrl(key))).GET().build(),
                        HttpResponse.BodyHandlers.ofByteArray());
                assertThat(res.statusCode()).as(key).isEqualTo(200);
                assertThat(res.body()).as(key).isEqualTo(body);
            }
        } finally {
            for (String key : keys) {
                s3FileService.delete(key);
            }
        }
    }
}
