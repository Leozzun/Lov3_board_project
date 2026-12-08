-- V26: 우리 학교 추가 요청 (UNIV3 U2, 2026-12-09)
-- 지원 안 하는 학교 메일 도메인으로 인증하려던 회원이 "추가 요청"을 누르면 도메인(@ 뒷부분)만 기록. 메일 원문은 저장하지 않음
-- 같은 회원이 같은 도메인을 여러 번 요청해도 1줄. 관리자가 처리하면 status만 바뀜 (알림 기능 U7에서 요청한 회원에게 알릴 수 있게 남김)
CREATE TABLE `school_domain_request` (
  `school_domain_request_id` bigint NOT NULL AUTO_INCREMENT,
  `domain` varchar(100) NOT NULL,
  `member_no` bigint NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',     -- PENDING / LINKED(기존 학교에 연결) / CREATED(새 학교) / IGNORED
  `reg_date` datetime(6) NOT NULL,
  `handled_date` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`school_domain_request_id`),
  UNIQUE KEY `uk_school_domain_request_domain_member` (`domain`, `member_no`),
  KEY `idx_school_domain_request_status` (`status`, `domain`),
  KEY `idx_school_domain_request_member` (`member_no`, `reg_date`),
  CONSTRAINT `fk_school_domain_request_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
