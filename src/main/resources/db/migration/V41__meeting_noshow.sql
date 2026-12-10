-- V41: 미팅 노쇼 신고·관리자 매칭 열람 기록 (UNIV3 U5-4, 2026-12-10, SPEC 9-10·9-5-2)
-- meeting_noshow_report: 같은 매칭 참가자가 다른 참가자를 노쇼로 신고 (미팅 시각부터 24시간 안)
--   UNIQUE(매칭, 신고자, 대상): 같은 사람이 같은 대상을 두 번 신고해도 1명으로 셈
--   서로 다른 신고자 2명 이상 → 대상에게 NO_SHOW 경고 2회 (meeting_warning의 UNIQUE(회원, 매칭, 이유)로 한 번만)
--   24시간 안에 확정되지 않은 신고는 효력 없이 기록만 남음 (관리자가 신고 들어온 매칭을 열어 볼 근거)
--   신고자는 상대에게 알리지 않음
-- meeting_match_access_log: 운영 관리자가 노쇼 신고가 들어온 매칭 하나를 열어 본 기록 (누가·언제·어떤 매칭). 지우는 기능 없음,
--   매칭·회원이 지워져도 남도록 FK 없음 (anonymous_reveal_log와 같은 방식)
CREATE TABLE `meeting_noshow_report` (
  `meeting_noshow_report_id` bigint NOT NULL AUTO_INCREMENT,
  `meeting_match_id` bigint NOT NULL,
  `reporter_member_no` bigint NOT NULL,
  `target_member_no` bigint NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`meeting_noshow_report_id`),
  UNIQUE KEY `uk_meeting_noshow_report` (`meeting_match_id`, `reporter_member_no`, `target_member_no`),
  KEY `idx_meeting_noshow_report_target` (`target_member_no`),
  KEY `idx_meeting_noshow_report_reporter` (`reporter_member_no`),
  CONSTRAINT `fk_meeting_noshow_report_match` FOREIGN KEY (`meeting_match_id`) REFERENCES `meeting_match` (`meeting_match_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_meeting_noshow_report_reporter` FOREIGN KEY (`reporter_member_no`) REFERENCES `member` (`member_no`),
  CONSTRAINT `fk_meeting_noshow_report_target` FOREIGN KEY (`target_member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `meeting_match_access_log` (
  `meeting_match_access_log_id` bigint NOT NULL AUTO_INCREMENT,
  `admin_member_no` bigint NOT NULL,
  `meeting_match_id` bigint NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`meeting_match_access_log_id`),
  KEY `idx_meeting_match_access_log_match` (`meeting_match_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
