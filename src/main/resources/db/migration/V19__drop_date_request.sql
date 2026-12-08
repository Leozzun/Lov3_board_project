-- V19: 개인 데이트 신청 삭제 (UNIV3 U1, 2026-12-09)
-- LOV3의 "장소별 게시글에 데이트 신청" 기능 전체 삭제. 운영 데이터는 배포 전 백업(DEPLOY_ENV 23장)
-- board·member를 참조하는 표라 board 글 삭제(V21)보다 먼저
DROP TABLE IF EXISTS `date_request`;
