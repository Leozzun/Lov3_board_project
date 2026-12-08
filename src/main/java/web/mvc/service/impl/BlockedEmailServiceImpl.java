package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.BlockedEmail;
import web.mvc.repository.BlockedEmailRepository;
import web.mvc.service.BlockedEmailService;
import web.mvc.crypto.EmailHasher;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class BlockedEmailServiceImpl implements BlockedEmailService {

    private final BlockedEmailRepository blockedEmailRepository;
    private final Clock clock;
    private final EmailHasher emailHasher;

    @Override
    public boolean isBlocked(String email) {
        return email != null && blockedEmailRepository.existsByEmailHash(emailHasher.hash(EmailHasher.BLOCKED_EMAIL, email));
    }

    @Override
    public void block(String email, String reason) {
        save(emailHasher.hash(EmailHasher.BLOCKED_EMAIL, email), reason);
    }

    @Override
    public boolean isSchoolEmailBlocked(String schoolEmailHash) {
        return schoolEmailHash != null && blockedEmailRepository.existsByEmailHash(schoolEmailHash);
    }

    @Override
    public void blockSchoolEmail(String schoolEmailHash, String reason) {
        if (schoolEmailHash != null) {
            save(schoolEmailHash, reason);
        }
    }

    // 이미 있으면 그대로 (용도 이름이 해시에 들어가 있어서 가입 이메일·학교 메일 해시가 겹치지 않음)
    private void save(String hash, String reason) {
        if (blockedEmailRepository.existsByEmailHash(hash)) {
            return;
        }
        BlockedEmail blocked = new BlockedEmail();
        blocked.setEmailHash(hash);
        blocked.setBlockReason(reason == null ? "SUSPENDED" : reason);
        blocked.setRegDate(LocalDateTime.now(clock));
        blockedEmailRepository.save(blocked);
    }
}
