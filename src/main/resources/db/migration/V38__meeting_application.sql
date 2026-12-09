-- V38: 미팅 신청·매칭·차단 (UNIV3 U5-2, 2026-12-10, SPEC 9-3·9-4)
-- meeting_application: 혼자 신청. status = WAITING(짝 찾는 중) / MATCHED / CANCELED / EXPIRED(마감까지 짝 없음)
--   gender·department·school_id는 신청 당시 값 (매칭 규칙: 과팅은 학과, 학팅은 학교로 팀을 묶음)
--   apply_date = 처음 신청 시각. 매칭이 취소돼 풀로 돌아가도 그대로 (순서 유지, SPEC 9-4)
--   cancel_reason = USER(본인 취소) / NO_MATCH(마감까지 짝 없음) / MEETING_CANCELED(관리자가 모임 취소) / ...(U5-3·U5-4에서 추가)
--   active_member_no: 진행 중(WAITING·MATCHED)이면 member_no, 아니면 NULL인 생성 칼럼 → (week_start, active_member_no) UNIQUE로
--     "한 사람 한 주에 미팅 하나"를 DB가 막음 (MySQL에는 부분 인덱스가 없어서. NULL은 UNIQUE에서 여러 개 허용 → 취소한 뒤 다시 신청 가능)
-- meeting_match: 매칭 한 건. status = PENDING_LINK(대표가 오픈채팅 링크를 올리기 전) / CONFIRMED / CANCELED
--   leader_member_no = 두 팀 합쳐 가장 먼저 신청한 사람, link_deadline = min(매칭 + 12시간, 모임 24시간 전) (마감 처리는 U5-3)
--   team_a_key·team_b_key = 팀을 묶은 값 (과팅 학과 이름 / 학팅 school_id), 관리자 숫자 화면용
-- meeting_match_member: 매칭에 들어간 사람과 팀(A/B). 이전 매칭 상대 제외(다시 만나지 않게)에도 씀
-- member_block: 차단 (매칭에서 서로 제외). 회원 행은 탈퇴해도 남으므로 FK로 묶음
CREATE TABLE `meeting_match` (
  `meeting_match_id` bigint NOT NULL AUTO_INCREMENT,
  `meeting_id` bigint NOT NULL,
  `status` varchar(15) NOT NULL DEFAULT 'PENDING_LINK',
  `leader_member_no` bigint NOT NULL,
  `link_deadline` datetime(6) NOT NULL,
  `team_a_key` varchar(30) NOT NULL,
  `team_b_key` varchar(30) NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  `mod_date` datetime(6) NOT NULL,
  PRIMARY KEY (`meeting_match_id`),
  KEY `idx_meeting_match_meeting` (`meeting_id`),
  KEY `idx_meeting_match_status_deadline` (`status`, `link_deadline`),
  CONSTRAINT `fk_meeting_match_meeting` FOREIGN KEY (`meeting_id`) REFERENCES `meeting` (`meeting_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_meeting_match_leader` FOREIGN KEY (`leader_member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `meeting_match_member` (
  `meeting_match_id` bigint NOT NULL,
  `member_no` bigint NOT NULL,
  `team` char(1) NOT NULL,
  PRIMARY KEY (`meeting_match_id`, `member_no`),
  KEY `idx_meeting_match_member_member` (`member_no`),
  CONSTRAINT `fk_meeting_match_member_match` FOREIGN KEY (`meeting_match_id`) REFERENCES `meeting_match` (`meeting_match_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_meeting_match_member_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `meeting_application` (
  `meeting_application_id` bigint NOT NULL AUTO_INCREMENT,
  `meeting_id` bigint NOT NULL,
  `member_no` bigint NOT NULL,
  `week_start` date NOT NULL,
  `gender` varchar(10) NOT NULL,
  `department` varchar(30) DEFAULT NULL,
  `school_id` bigint NOT NULL,
  `status` varchar(10) NOT NULL DEFAULT 'WAITING',
  `cancel_reason` varchar(20) DEFAULT NULL,
  `meeting_match_id` bigint DEFAULT NULL,
  `apply_date` datetime(6) NOT NULL,
  `mod_date` datetime(6) NOT NULL,
  `active_member_no` bigint GENERATED ALWAYS AS (IF(`status` IN ('WAITING', 'MATCHED'), `member_no`, NULL)) STORED,
  PRIMARY KEY (`meeting_application_id`),
  UNIQUE KEY `uk_meeting_application_week_active` (`week_start`, `active_member_no`),
  KEY `idx_meeting_application_meeting_status` (`meeting_id`, `status`, `apply_date`),
  KEY `idx_meeting_application_member` (`member_no`, `apply_date`),
  CONSTRAINT `fk_meeting_application_meeting` FOREIGN KEY (`meeting_id`) REFERENCES `meeting` (`meeting_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_meeting_application_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`),
  CONSTRAINT `fk_meeting_application_match` FOREIGN KEY (`meeting_match_id`) REFERENCES `meeting_match` (`meeting_match_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE TABLE `member_block` (
  `member_block_id` bigint NOT NULL AUTO_INCREMENT,
  `member_no` bigint NOT NULL,
  `blocked_member_no` bigint NOT NULL,
  `reg_date` datetime(6) NOT NULL,
  PRIMARY KEY (`member_block_id`),
  UNIQUE KEY `uk_member_block` (`member_no`, `blocked_member_no`),
  KEY `idx_member_block_blocked` (`blocked_member_no`),
  CONSTRAINT `fk_member_block_member` FOREIGN KEY (`member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE,
  CONSTRAINT `fk_member_block_blocked` FOREIGN KEY (`blocked_member_no`) REFERENCES `member` (`member_no`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
