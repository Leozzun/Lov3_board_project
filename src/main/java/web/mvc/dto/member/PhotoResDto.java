package web.mvc.dto.member;

import lombok.Getter;

// 내 사진 (본인 응답: 순서 변경·삭제 요청에 key를 그대로 보냄)
@Getter
public class PhotoResDto {

    private String key;     // S3 키
    private String url;     // 서명 URL (1시간 유효)
    private boolean verified;   // 본인확인 승인 때 있던 사진 (대표로 바꿔도 배지 유지)

    public PhotoResDto(String key, String url, boolean verified) {
        this.key = key;
        this.url = url;
        this.verified = verified;
    }
}
