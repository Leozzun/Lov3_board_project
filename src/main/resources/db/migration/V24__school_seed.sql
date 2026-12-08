-- V24: 초기 학교 (UNIV3 U2, 2026-12-09). 출처는 docs/LOV3_SPEC.md 2-4
-- 신구대학교 g.shingu.ac.kr (사용자 확인), 서울대학교 snu.ac.kr, 고려대학교 korea.ac.kr (공식 안내로 확인)
-- 연세대학교는 학생 메일 도메인 확인 전이라 넣지 않음 (확인되면 관리자 "학교 관리"에서 추가)
-- 모두 정확히 일치(include_subdomains = 0)

INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '신구대학교', region_id, 1, NOW(6) FROM `region` WHERE `sido` = '경기도' AND `sigungu` = '성남시';
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '서울대학교', region_id, 1, NOW(6) FROM `region` WHERE `sido` = '서울특별시' AND `sigungu` = '관악구';
INSERT INTO `school` (`school_name`, `region_id`, `active`, `reg_date`)
SELECT '고려대학교', region_id, 1, NOW(6) FROM `region` WHERE `sido` = '서울특별시' AND `sigungu` = '성북구';

INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT school_id, 'g.shingu.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '신구대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT school_id, 'snu.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '서울대학교';
INSERT INTO `school_domain` (`school_id`, `domain`, `include_subdomains`, `reg_date`)
SELECT school_id, 'korea.ac.kr', 0, NOW(6) FROM `school` WHERE `school_name` = '고려대학교';
