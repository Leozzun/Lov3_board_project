package web.mvc.image;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import web.mvc.exception.FileException;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 업로드 사진 처리: 크기 확인 → 줄여서 읽기 → 회전 반영 → 긴 변 1080px → JPEG 재저장(메타데이터 없음)
 *
 * 서버 메모리가 작아서(EC2 약 1.9GB, MySQL·백엔드·Nginx 같이 실행) 아래처럼 아껴 씀
 * - 디코딩 전에 헤더만 읽어 가로·세로 확인 → 10000px 넘으면 거부 (용량은 작고 크기만 큰 이미지 방지)
 * - 큰 사진은 픽셀을 건너뛰며 읽음(subsampling) → 메모리에 올라가는 크기를 긴 변 2160px 이하로 제한 (1장 약 19MB 이하)
 * - 동시에 처리하는 사진은 최대 2장 (나머지는 최대 10초 대기 후 503)
 *
 * 다시 저장하면서 EXIF(GPS 위치, 촬영 기기 등) 메타데이터가 모두 빠짐
 */
@Slf4j
@Component
public class ImageProcessor {

    public static final int MAX_DIMENSION = 10000;     // 원본 가로·세로 한도
    public static final int OUTPUT_MAX_SIDE = 1080;    // 저장 크기 (긴 변)
    private static final float JPEG_QUALITY = 0.85f;

    private final Semaphore permits;
    private final long waitSeconds;

    public ImageProcessor(@Value("${image.max-concurrent:2}") int maxConcurrent,
                          @Value("${image.wait-seconds:10}") long waitSeconds) {
        this.permits = new Semaphore(maxConcurrent);
        this.waitSeconds = waitSeconds;
    }

    // 원본 바이트 → 처리된 JPEG 바이트 (긴 변 1080px, 프로필 사진 등)
    public byte[] toJpeg(byte[] original) {
        return toJpeg(original, OUTPUT_MAX_SIDE);
    }

    // 긴 변을 정해서 처리 (U4-5 시간표 사진은 1600px로 AI에 보냄, 저장 안 함)
    public byte[] toJpeg(byte[] original, int maxSide) {
        try {
            if (!permits.tryAcquire(waitSeconds, TimeUnit.SECONDS)) {
                throw new FileException("사진 처리 요청이 많아요. 잠시 후 다시 시도해 주세요.", HttpStatus.SERVICE_UNAVAILABLE);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FileException("사진 처리 요청이 많아요. 잠시 후 다시 시도해 주세요.", HttpStatus.SERVICE_UNAVAILABLE);
        }
        try {
            BufferedImage decoded = decodeSmall(original, maxSide * 2);
            BufferedImage oriented = applyOrientation(decoded, readOrientation(original));
            BufferedImage resized = resize(oriented, maxSide);
            return writeJpeg(resized);
        } catch (IOException e) {
            throw new FileException("이미지를 읽을 수 없어요. 다른 사진으로 올려주세요.");
        } finally {
            permits.release();
        }
    }

    // 헤더로 크기 확인 후, 긴 변이 decodeMaxSide(출력의 2배) 이하가 되도록 건너뛰며 읽기
    private BufferedImage decodeSmall(byte[] original, int decodeMaxSide) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(original))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (input == null || !readers.hasNext()) {
                throw new FileException("이미지를 읽을 수 없어요. 다른 사진으로 올려주세요.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_DIMENSION || height > MAX_DIMENSION) {
                    throw new FileException("이미지가 너무 커요. 가로·세로 " + MAX_DIMENSION + "px 이하로 올려주세요.");
                }
                int longSide = Math.max(width, height);
                int step = Math.max(1, (longSide + decodeMaxSide - 1) / decodeMaxSide);   // 올림 나눗셈
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
    }

    // EXIF 회전값 (없거나 읽을 수 없으면 1 = 그대로)
    private int readOrientation(byte[] original) {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(original), original.length);
            ExifIFD0Directory exif = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (exif != null && exif.containsTag(ExifIFD0Directory.TAG_ORIENTATION)) {
                return exif.getInt(ExifIFD0Directory.TAG_ORIENTATION);
            }
        } catch (Exception e) {
            log.debug("회전 정보를 읽지 못함 (그대로 사용)", e);
        }
        return 1;
    }

    // EXIF 회전값대로 돌려서 그린 RGB 이미지 (투명 배경은 흰색)
    // AffineTransform(m00, m10, m01, m11, m02, m12): x' = m00*x + m01*y + m02, y' = m10*x + m11*y + m12
    static BufferedImage applyOrientation(BufferedImage image, int orientation) {
        int w = image.getWidth();
        int h = image.getHeight();
        AffineTransform t = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);     // 좌우 반전
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);    // 180도
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);     // 상하 반전
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);      // 대각선 뒤집기
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);     // 시계 방향 90도
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);    // 반대 대각선 뒤집기
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);     // 반시계 방향 90도
            default -> new AffineTransform();
        };
        boolean swap = orientation >= 5 && orientation <= 8;
        BufferedImage out = new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, out.getWidth(), out.getHeight());
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, t, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    // 긴 변이 maxSide보다 크면 줄임 (작은 사진은 키우지 않음)
    private BufferedImage resize(BufferedImage image, int maxSide) throws IOException {
        if (Math.max(image.getWidth(), image.getHeight()) <= maxSide) {
            return image;
        }
        return Thumbnails.of(image).size(maxSide, maxSide).keepAspectRatio(true).asBufferedImage();
    }

    // 메타데이터 없이 JPEG로 저장
    private byte[] writeJpeg(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(output);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }
}
