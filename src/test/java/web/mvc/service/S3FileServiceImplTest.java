package web.mvc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import web.mvc.exception.FileException;
import web.mvc.image.ImageProcessor;
import web.mvc.support.TestImages;
import web.mvc.service.impl.S3FileServiceImpl;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// 실제 S3 없이 파일 검증과 저장 키 형식만 확인 (S3Client는 Mock, 사진 처리는 실제 ImageProcessor)
class S3FileServiceImplTest {

    private static final byte[] JPEG = TestImages.jpeg(40, 30);
    private static final byte[] PNG = TestImages.png(40, 30);
    private static final byte[] WEBP = TestImages.resource("sample-1600x800.webp");
    private static final byte[] GIF = "GIF89a\0\0\0\0\0\0".getBytes(StandardCharsets.US_ASCII);

    private S3Client s3Client;
    private S3FileService s3FileService;

    @BeforeEach
    void setUp() {
        s3Client = mock(S3Client.class);
        s3FileService = new S3FileServiceImpl(s3Client, mock(S3Presigner.class), new ImageProcessor(2, 1), "test-bucket", "dev", 60);
    }

    private MockMultipartFile file(String name, String contentType, byte[] content) {
        return new MockMultipartFile("file", name, contentType, content);
    }

    private PutObjectRequest capturePut() {
        ArgumentCaptor<PutObjectRequest> captor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(captor.capture(), any(RequestBody.class));
        return captor.getValue();
    }

    @Test
    void jpg는_profile_UUID_jpg_키를_돌려주고_S3에는_dev_경로로_저장된다() {
        String key = s3FileService.upload(file("me.jpeg", "image/jpeg", JPEG), "profile");

        // DB에 저장할 키에는 dev/·prod/가 없음
        assertThat(key).matches("profile/[0-9a-f\\-]{36}\\.jpg");
        PutObjectRequest put = capturePut();
        assertThat(put.bucket()).isEqualTo("test-bucket");
        assertThat(put.key()).isEqualTo("dev/" + key);
        assertThat(put.contentType()).isEqualTo("image/jpeg");
        assertThat(put.metadata()).containsEntry(S3FileServiceImpl.PROCESSED_METADATA_KEY, "1");
    }

    @Test
    void png와_webp도_허용되고_JPEG로_저장된다() {
        // 원래 파일명 확장자와 상관없이 실제 형식으로 저장
        // png·webp도 처리 후 항상 JPEG로 저장
        assertThat(s3FileService.upload(file("a.png", "image/png", PNG), "place")).endsWith(".jpg");
        assertThat(s3FileService.upload(file("b.webp", "image/webp", WEBP), "place")).endsWith(".jpg");
    }

    @Test
    void 확장자만_jpg인_텍스트_파일은_거부() {
        byte[] text = "hello, not an image".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> s3FileService.upload(file("fake.jpg", "image/jpeg", text), "profile"))
                .isInstanceOf(FileException.class)
                .hasMessage("jpg, png, webp 이미지만 올릴 수 있습니다.");
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void HEIC는_지원하지_않는다고_안내() {
        // HEIC 시그니처: 박스 크기(4) + "ftyp" + 브랜드
        byte[] heic = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'h', 'e', 'i', 'c'};
        byte[] heif = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'm', 'i', 'f', '1'};

        for (byte[] content : new byte[][]{heic, heif}) {
            assertThatThrownBy(() -> s3FileService.upload(file("IMG_0001.HEIC", "image/heic", content), "profile"))
                    .isInstanceOf(FileException.class)
                    .hasMessage("HEIC는 지원하지 않아요. JPG, PNG, WEBP로 올려주세요.");
        }
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void gif는_거부() {
        assertThatThrownBy(() -> s3FileService.upload(file("a.gif", "image/gif", GIF), "profile"))
                .isInstanceOf(FileException.class);
    }

    @Test
    void 용량이_10MB를_넘으면_거부() {
        byte[] big = Arrays.copyOf(JPEG, 10 * 1024 * 1024 + 1);

        assertThatThrownBy(() -> s3FileService.upload(file("big.jpg", "image/jpeg", big), "profile"))
                .isInstanceOf(FileException.class)
                .hasMessage("파일은 10MB 이하만 올릴 수 있습니다.");
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void 빈_파일은_거부() {
        assertThatThrownBy(() -> s3FileService.upload(file("empty.jpg", "image/jpeg", new byte[0]), "profile"))
                .isInstanceOf(FileException.class)
                .hasMessage("파일이 없습니다.");
    }

    @Test
    void 키가_없으면_URL은_null이고_삭제는_아무것도_안_한다() {
        assertThat(s3FileService.getUrl(null)).isNull();
        assertThat(s3FileService.getUrl("")).isNull();

        s3FileService.delete(null);
        verify(s3Client, never()).deleteObject(any(software.amazon.awssdk.services.s3.model.DeleteObjectRequest.class));
    }

    @Test
    void 사진_키_검사_빈_값은_null() {
        assertThat(s3FileService.validateImageKey("legacy/a.jpg", "", "place")).isNull();
        assertThat(s3FileService.validateImageKey(null, null, "place")).isNull();
    }

    @Test
    void 사진_키_검사_지금_값을_그대로_보내면_통과() {
        assertThat(s3FileService.validateImageKey("legacy/피크닉.jpg", "legacy/피크닉.jpg", "place"))
                .isEqualTo("legacy/피크닉.jpg");
    }

    @Test
    void 사진_키_검사_업로드로_만든_키로_바꾸면_통과() {
        String uploaded = s3FileService.upload(file("a.png", "image/png", PNG), "place");

        assertThat(s3FileService.validateImageKey("legacy/피크닉.jpg", uploaded, "place")).isEqualTo(uploaded);
    }

    @Test
    void 사진_키_검사_임의_URL_다른_폴더_다른_legacy_사진은_거부() {
        String profileKey = s3FileService.upload(file("a.jpg", "image/jpeg", JPEG), "profile");

        for (String bad : new String[]{
                "https://evil.example.com/a.jpg",       // 임의 URL
                "/images/피크닉.jpg",                    // 예전 로컬 경로
                "legacy/다른사람.jpg",                    // 다른 legacy 사진
                profileKey,                              // 다른 폴더(profile)의 키를 장소에 사용
                "place/../profile/x.jpg",                // 경로 조작
                "place/not-a-uuid.jpg"}) {
            assertThatThrownBy(() -> s3FileService.validateImageKey("legacy/피크닉.jpg", bad, "place"))
                    .as(bad)
                    .isInstanceOf(FileException.class)
                    .hasMessage("업로드한 사진만 등록할 수 있습니다.");
        }
    }
}
