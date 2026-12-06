package web.mvc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
import static org.mockito.BDDMockito.given;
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
        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void 업로드는_내_임시_경로에_저장되고_내_임시_키만_인정한다() {
        String key = s3FileService.upload(file("a.png", "image/png", PNG), s3FileService.tempDir(7L));

        assertThat(key).matches("tmp/7/[0-9a-f\\-]{36}\\.jpg");
        assertThat(s3FileService.isOwnTempKey(key, 7L)).isTrue();
        assertThat(s3FileService.isOwnTempKey(key, 8L)).isFalse();                       // 남의 임시 키
        for (String bad : new String[]{
                "profile/11111111-2222-3333-4444-555555555555.jpg",                          // 정식 경로
                "tmp/7/not-a-uuid.jpg",
                "tmp/7/../8/11111111-2222-3333-4444-555555555555.jpg",                      // 경로 조작
                "tmp/71/11111111-2222-3333-4444-555555555555.jpg",                          // 비슷한 번호
                "https://evil.example.com/a.jpg",
                ""}) {
            assertThat(s3FileService.isOwnTempKey(bad, 7L)).as(bad).isFalse();
        }
        assertThat(s3FileService.isOwnTempKey(null, 7L)).isFalse();
    }

    @Test
    void 임시_키를_정식_경로로_복사한다() {
        String finalKey = s3FileService.copyToFinal("tmp/7/11111111-2222-3333-4444-555555555555.jpg", "profile");

        assertThat(finalKey).matches("profile/[0-9a-f\\-]{36}\\.jpg");
        ArgumentCaptor<CopyObjectRequest> captor = ArgumentCaptor.forClass(CopyObjectRequest.class);
        verify(s3Client).copyObject(captor.capture());
        assertThat(captor.getValue().sourceKey()).isEqualTo("dev/tmp/7/11111111-2222-3333-4444-555555555555.jpg");
        assertThat(captor.getValue().destinationKey()).isEqualTo("dev/" + finalKey);
    }

    @Test
    void 없는_임시_키를_복사하면_다시_올려달라고_안내() {
        given(s3Client.copyObject(any(CopyObjectRequest.class)))
                .willThrow(S3Exception.builder().statusCode(403).message("denied").build());

        assertThatThrownBy(() -> s3FileService.copyToFinal("tmp/7/11111111-2222-3333-4444-555555555555.jpg", "profile"))
                .isInstanceOf(FileException.class)
                .hasMessage("업로드한 사진을 찾을 수 없어요. 사진을 다시 올려주세요.");
    }

    @Test
    void 커밋_후_삭제는_커밋될_때_실행되고_실패해도_예외를_던지지_않는다() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            s3FileService.deleteAfterCommit("profile/a.jpg");
            verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));   // 아직 커밋 전

            given(s3Client.deleteObject(any(DeleteObjectRequest.class))).willThrow(new RuntimeException("s3 down"));
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

            verify(s3Client).deleteObject(any(DeleteObjectRequest.class));             // 실패해도 예외 없이 로그만
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void 롤백되면_삭제하지_않는다() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            s3FileService.deleteAfterCommit("profile/a.jpg");
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void 복사_후_롤백되면_복사본을_지우고_커밋되면_남긴다() {
        // 롤백
        TransactionSynchronizationManager.initSynchronization();
        String rolledBack;
        try {
            rolledBack = s3FileService.copyToFinal("tmp/7/11111111-2222-3333-4444-555555555555.jpg", "profile");
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        ArgumentCaptor<DeleteObjectRequest> deleted = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(deleted.capture());
        assertThat(deleted.getValue().key()).isEqualTo("dev/" + rolledBack);

        // 커밋
        org.mockito.Mockito.clearInvocations(s3Client);
        TransactionSynchronizationManager.initSynchronization();
        try {
            s3FileService.copyToFinal("tmp/7/11111111-2222-3333-4444-555555555555.jpg", "profile");
            TransactionSynchronizationManager.getSynchronizations()
                    .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    }
}
