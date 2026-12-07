package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.MemberContact;
import web.mvc.dto.contact.ContactReqDto;
import web.mvc.dto.contact.ContactResDto;
import web.mvc.exception.MemberException;
import web.mvc.repository.MemberContactRepository;
import web.mvc.service.MemberContactService;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 내 연락처 (4-3)
 * - 연락처 칸이라 ContactPatternChecker는 적용하지 않음
 * - 오류 메시지·로그에 입력값을 넣지 않음
 * - 카카오톡·인스타그램 ID 모두 대소문자 구분이 없어 소문자로 저장
 */
@Service
@RequiredArgsConstructor
@Transactional
public class MemberContactServiceImpl implements MemberContactService {

    private static final Pattern KAKAO_ID = Pattern.compile("[a-z0-9._\\-]{4,20}");
    private static final Pattern INSTAGRAM_ID = Pattern.compile("[a-z0-9._]{1,30}");

    private final MemberContactRepository memberContactRepository;

    @Override
    @Transactional(readOnly = true)
    public ContactResDto getMyContact(Long memberNo) {
        return new ContactResDto(memberContactRepository.findById(memberNo).orElse(null));
    }

    @Override
    public ContactResDto updateMyContact(Long memberNo, ContactReqDto dto) {
        MemberContact contact = memberContactRepository.findById(memberNo).orElse(null);
        String kakaoId = contact == null ? null : contact.getKakaoId();
        String instagramId = contact == null ? null : contact.getInstagramId();
        String revealType = contact == null ? null : contact.getRevealType();

        if (dto.getKakaoId() != null) {
            kakaoId = normalizeKakaoId(dto.getKakaoId());
        }
        if (dto.getInstagramId() != null) {
            instagramId = normalizeInstagramId(dto.getInstagramId());
        }

        // 모두 지움 → 행 삭제
        if (kakaoId == null && instagramId == null) {
            if (contact != null) {
                memberContactRepository.delete(contact);
            }
            return new ContactResDto(null);
        }

        revealType = decideRevealType(dto.getRevealType(), revealType, kakaoId, instagramId);

        if (contact == null) {
            contact = new MemberContact();
            contact.setMemberNo(memberNo);
        }
        contact.setKakaoId(kakaoId);
        contact.setInstagramId(instagramId);
        contact.setRevealType(revealType);
        return new ContactResDto(memberContactRepository.save(contact));
    }

    // 하나만 있으면 그쪽, 둘 다 있으면 보낸 값 → 없으면 기존 값 → 없으면 골라 달라고 안내
    private String decideRevealType(String requested, String current, String kakaoId, String instagramId) {
        if (requested != null && !requested.isBlank()) {
            if (!MemberContact.REVEAL_KAKAO.equals(requested) && !MemberContact.REVEAL_INSTAGRAM.equals(requested)) {
                throw new MemberException("공개할 연락처 값이 올바르지 않아요.");
            }
            boolean missing = MemberContact.REVEAL_KAKAO.equals(requested) ? kakaoId == null : instagramId == null;
            if (missing) {
                throw new MemberException("입력하지 않은 연락처는 공개할 연락처로 고를 수 없어요.");
            }
            return requested;
        }
        if (kakaoId == null) return MemberContact.REVEAL_INSTAGRAM;
        if (instagramId == null) return MemberContact.REVEAL_KAKAO;
        if (current != null) return current;
        throw new MemberException("카카오톡과 인스타그램 중 공개할 연락처를 골라 주세요.");
    }

    // ""(공백만)이면 지움(null)
    private String normalizeKakaoId(String value) {
        String id = value.strip().toLowerCase(Locale.ROOT);
        if (id.isEmpty()) return null;
        if (!KAKAO_ID.matcher(id).matches()) {
            throw new MemberException("카카오톡 ID는 영문, 숫자, . _ - 로 4~20자여야 해요.");
        }
        return id;
    }

    private String normalizeInstagramId(String value) {
        String id = value.strip();
        if (id.startsWith("@")) id = id.substring(1);
        id = id.toLowerCase(Locale.ROOT);
        if (id.isEmpty()) return null;
        if (!INSTAGRAM_ID.matcher(id).matches() || id.startsWith(".") || id.endsWith(".") || id.contains("..")) {
            throw new MemberException("인스타그램 ID는 영문, 숫자, . _ 로 1~30자여야 하고, 마침표로 시작·끝나거나 연속될 수 없어요.");
        }
        return id;
    }
}
