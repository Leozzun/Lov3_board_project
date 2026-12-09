package web.mvc.dto.like;

// 공감 / 공감 취소 결과
public record LikeResDto(boolean liked, int likeCount) {
}
