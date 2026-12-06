package web.mvc.dto.member;

import lombok.Getter;

// 내 사진 (본인 응답: 순서 변경·삭제 요청에 key를 그대로 보냄)
@Getter
public class PhotoResDto {

    private String key;     // S3 키
    private String url;     // 서명 URL (1시간 유효)

    public PhotoResDto(String key, String url) {
        this.key = key;
        this.url = url;
    }
}
