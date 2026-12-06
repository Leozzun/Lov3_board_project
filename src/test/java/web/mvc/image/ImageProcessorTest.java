package web.mvc.image;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.GpsDirectory;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import web.mvc.exception.FileException;
import web.mvc.support.TestImages;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Semaphore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 사진 처리: 메타데이터 제거, 회전 반영, 1080px 리사이즈, 큰 크기 거부, 동시 처리 제한
class ImageProcessorTest {

    private final ImageProcessor processor = new ImageProcessor(2, 1);

    private BufferedImage read(byte[] jpeg) throws Exception {
        return ImageIO.read(new ByteArrayInputStream(jpeg));
    }

    @Test
    void 결과는_JPEG이고_EXIF_GPS_촬영기기_정보가_모두_빠진다() throws Exception {
        byte[] original = TestImages.resource("exif-gps-orientation6.jpg");
        // 원본에는 GPS와 기기 정보가 있음
        Metadata before = ImageMetadataReader.readMetadata(new ByteArrayInputStream(original));
        assertThat(before.getFirstDirectoryOfType(GpsDirectory.class)).isNotNull();

        byte[] result = processor.toJpeg(original);

        assertThat(result[0] & 0xFF).isEqualTo(0xFF);
        assertThat(result[1] & 0xFF).isEqualTo(0xD8);
        Metadata after = ImageMetadataReader.readMetadata(new ByteArrayInputStream(result));
        assertThat(after.getFirstDirectoryOfType(GpsDirectory.class)).isNull();
        assertThat(after.getFirstDirectoryOfType(ExifIFD0Directory.class)).isNull();
        assertThat(new String(result, StandardCharsets.ISO_8859_1)).doesNotContain("Exif").doesNotContain("TestPhoneMaker");
    }

    @Test
    void 회전값_6이면_시계방향으로_90도_돌려서_저장한다() throws Exception {
        // 원본 픽셀: 가로 400 x 세로 200, 왼쪽 100px가 파란 띠
        BufferedImage result = read(processor.toJpeg(TestImages.resource("exif-gps-orientation6.jpg")));

        assertThat(result.getWidth()).isEqualTo(200);
        assertThat(result.getHeight()).isEqualTo(400);
        // 시계 방향 90도 → 왼쪽 띠가 위쪽으로
        assertThat(isBlue(result.getRGB(100, 30))).isTrue();
        assertThat(isBlue(result.getRGB(100, 370))).isFalse();
    }

    private boolean isBlue(int rgb) {
        Color c = new Color(rgb);
        return c.getBlue() > 150 && c.getRed() < 100;
    }

    @Test
    void 긴_변이_1080px보다_크면_비율을_유지해_줄인다() throws Exception {
        BufferedImage fromPng = read(processor.toJpeg(TestImages.png(3000, 1500)));
        assertThat(fromPng.getWidth()).isEqualTo(1080);
        assertThat(fromPng.getHeight()).isEqualTo(540);

        BufferedImage fromWebp = read(processor.toJpeg(TestImages.resource("sample-1600x800.webp")));
        assertThat(fromWebp.getWidth()).isEqualTo(1080);
        assertThat(fromWebp.getHeight()).isEqualTo(540);
    }

    @Test
    void 작은_사진은_키우지_않는다() throws Exception {
        BufferedImage result = read(processor.toJpeg(TestImages.jpeg(500, 300)));

        assertThat(result.getWidth()).isEqualTo(500);
        assertThat(result.getHeight()).isEqualTo(300);
    }

    @Test
    void 투명_배경은_흰색이_된다() throws Exception {
        BufferedImage result = read(processor.toJpeg(TestImages.transparentPng(50, 50)));

        Color c = new Color(result.getRGB(25, 25));
        assertThat(c.getRed()).isGreaterThan(240);
        assertThat(c.getGreen()).isGreaterThan(240);
        assertThat(c.getBlue()).isGreaterThan(240);
    }

    @Test
    void 가로나_세로가_10000px를_넘으면_디코딩_전에_거부한다() {
        // 헤더에만 20000 x 100이라고 적힌 작은 파일 (픽셀 데이터 없음)
        byte[] headerOnly = TestImages.pngHeaderOnly(20000, 100);
        assertThat(headerOnly.length).isLessThan(100);

        assertThatThrownBy(() -> processor.toJpeg(headerOnly))
                .isInstanceOf(FileException.class)
                .hasMessage("이미지가 너무 커요. 가로·세로 10000px 이하로 올려주세요.");
    }

    @Test
    void 깨진_이미지는_읽을_수_없다고_안내한다() {
        byte[] broken = TestImages.png(10, 10);
        byte[] truncated = java.util.Arrays.copyOf(broken, 40);   // 시그니처·헤더만 남기고 자름

        assertThatThrownBy(() -> processor.toJpeg(truncated))
                .isInstanceOf(FileException.class)
                .hasMessage("이미지를 읽을 수 없어요. 다른 사진으로 올려주세요.");
    }

    @Test
    void 동시에_처리할_수_있는_수를_넘으면_503() throws Exception {
        ImageProcessor single = new ImageProcessor(1, 0);
        Semaphore permits = (Semaphore) ReflectionTestUtils.getField(single, "permits");
        permits.acquire();   // 다른 요청이 처리 중인 상태
        try {
            assertThatThrownBy(() -> single.toJpeg(TestImages.png(10, 10)))
                    .isInstanceOf(FileException.class)
                    .satisfies(e -> assertThat(((FileException) e).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        } finally {
            permits.release();
        }
        // 자리가 나면 처리됨
        assertThat(single.toJpeg(TestImages.png(10, 10))).isNotEmpty();
    }
}
