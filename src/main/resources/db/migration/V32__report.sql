-- V32: 신고 + 익명 작성자 확인 기록 (UNIV3 U3-4, 2026-12-09, SPEC 8-4·13)
-- report: 신고 한 건. target_type BOARD(글) / COMMENT(댓글) / MEMBER(사용자), target_id는 그 번호 (대상이 여러 종류라 FK 없음, 지워진 대상의 신고는 매일 04:30 정리)
--   같은 사람이 같은 대상을 신고하면 1번 (유니크 키). counted = 신고할 때 학교 인증 회원이었는지 (자동 숨김 숫자에는 이것만 셈)
--   status: PENDING(처리 전) / HANDLED(관리자 처리). handled_action: HIDE / RESTORE / DELETE
-- anonymous_reveal_log: 관리자가 신고된 익명 글·댓글의 작성자를 확인한 기록. 삭제 기능 없음, 글·회원이 지워져도 남도록 FK 없음
CREATE TABLE `report` (
  `report_id` bigint NOT NULL AUTO_INCREMENT,
  `target_type` varchar(20) NOT NULL,
  `target_id` bigint NOT NULL,
  `member_no` bigint NOT NULL,
  `reason` varchar(30) NOT NULL,
  `detail` varchar(500) DEFAULT NULL,
  `counted` tinyint(1) NOT NULL DEFAULT 0,
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',
  `handled_action` varchar(20) DEFAULT NULL,
  `handler_member_no` bigint DEFAULT NULL,
  `reg_date` datetime(6) NOT NULL,
  `handled_date` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`report_id`),
  UNIQUE KEY `uk_report` (`target_type`, `target_id`, `member_no`),
  KEY `idx_report_status` (`status`, `report_id`),
  KEY `idx_report_member` (`member_no`),
  CONSTRAINT `fk_report_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `anonymous_reveal_log` (
  `anonymous_reveal_log_id` bigint NOT NULL AUTO_INCREMENT,
  `admin_member_no` bigint NOT NULL,
  `target_type` varchar(20) NOT NULL,
  `target_id` bigint NOT NULL,
  `writer_member_no` bigint NOT NULL,
  `reason` varchar(500) NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`anonymous_reveal_log_id`),
  KEY `idx_anonymous_reveal_log_target` (`target_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
