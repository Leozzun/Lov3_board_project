package web.mvc.dto.meeting;

// 노쇼 신고 (U5-4): 같은 매칭의 다른 참가자 회원 번호
public record NoShowReqDto(Long targetMemberNo) {
}
