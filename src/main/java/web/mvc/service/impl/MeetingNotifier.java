package web.mvc.service.impl;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import web.mvc.service.EmailSender;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 미팅 안내 메일 (SPEC 9-5-1)
 * - 트랜잭션이 커밋된 뒤 따로 스레드에서 보냄 → 메일이 느리거나 실패해도 매칭 처리는 막지 않음. 실패는 재시도 없이 로그만
 * - 본문에 상대방 개인정보(이름·학과·사진)를 넣지 않음. "미팅 탭에서 확인하세요" 링크만
 * - U5-2: 매칭됐을 때. 링크 등록·매칭 취소 메일은 U5-3·U5-4에서 같은 방식으로 추가
 */
@Slf4j
@Component
public class MeetingNotifier {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("M월 d일(E) HH:mm", Locale.KOREAN);

    private final EmailSender emailSender;
    private final String baseUrl;
    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "meeting-mail");
        t.setDaemon(true);
        return t;
    });

    public MeetingNotifier(EmailSender emailSender, @Value("${app.base-url:http://localhost:5173}") String baseUrl) {
        this.emailSender = emailSender;
        this.baseUrl = baseUrl;
    }

    public record Recipient(String email, boolean leader) {
    }

    // 매칭됐을 때: 참가자 전원. 대표에게는 링크 마감 시각 안내를 더함
    public void matched(List<Recipient> recipients, LocalDateTime meetAt, LocalDateTime linkDeadline) {
        String link = baseUrl + "/meetings";
        for (Recipient r : recipients) {
            String text = "미팅이 매칭됐어요.\n만나는 시각: " + meetAt.format(TIME) + "\n"
                    + (r.leader() ? "\n회원님이 이번 미팅의 대표예요. " + linkDeadline.format(TIME) + "까지 카카오 오픈채팅 링크를 올려 주세요.\n"
                    + "시간 안에 올리지 않으면 매칭이 취소되고 경고 1회가 쌓여요.\n" : "\n대표가 오픈채팅 링크를 올리면 다시 알려 드릴게요.\n")
                    + "\n상대 팀은 미팅 탭에서 확인하세요: " + link;
            afterCommit(r.email(), "[UNIV3] 미팅이 매칭됐어요", text);
        }
    }

    private void afterCommit(String to, String subject, String text) {
        if (to == null || to.isBlank()) return;
        Runnable send = () -> executor.submit(() -> {
            try {
                emailSender.send(to, subject, text, "<p>" + escape(text).replace("\n", "<br>") + "</p>");
            } catch (RuntimeException e) {
                log.warn("미팅 안내 메일 실패 (재시도 없음): {}", e.getClass().getSimpleName());
            }
        });
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
