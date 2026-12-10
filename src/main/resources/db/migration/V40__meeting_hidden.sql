-- V40: 관리자 미팅 모임 목록에서 숨기기 (UNIV3 U5-3 보완, 2026-12-10)
-- meeting.hidden_date: 관리자가 목록에서 숨긴 시각 (NULL = 보임)
--   매칭이 있었던 취소 모임은 경고 기록(meeting_warning → meeting_match)의 근거라 지우지 않고 숨김
--   매칭이 없던 취소 모임은 숨기지 않고 삭제 (DELETE /admin/meetings/{id})
--   관리자 기본 목록은 숨긴 모임을 빼고, "숨긴 모임 보기"에서만 보여 줌. 사용자 화면과는 상관없음 (취소 모임은 원래 안 보임)
ALTER TABLE `meeting`
  ADD COLUMN `hidden_date` datetime(6) DEFAULT NULL AFTER `mod_date`;
