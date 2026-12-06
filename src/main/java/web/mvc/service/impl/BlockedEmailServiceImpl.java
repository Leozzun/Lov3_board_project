package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.BlockedEmail;
import web.mvc.repository.BlockedEmailRepository;
import web.mvc.service.BlockedEmailService;
import web.mvc.util.HashUtil;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class BlockedEmailServiceImpl implements BlockedEmailService {

    private final BlockedEmailRepository blockedEmailRepository;
    private final Clock clock;

    @Override
    public boolean isBlocked(String email) {
        return email != null && blockedEmailRepository.existsByEmailHash(HashUtil.emailHash(email));
    }

    @Override
    public void block(String email, String reason) {
        String hash = HashUtil.emailHash(email);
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
