package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// 내 사진 저장 (최대 6개, 보낸 순서 = 표시 순서, 첫 번째 = 대표 사진)
// 각 키는 내가 올린 임시 키(tmp/{내 회원번호}/...) 또는 지금 내 사진 목록에 있는 키만 허용
@Getter @Setter @NoArgsConstructor
public class PhotosReqDto {

    private List<String> keys;
}
