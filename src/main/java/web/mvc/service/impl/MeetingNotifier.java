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
 * - U5-2: 매칭됐을 때. U5-3: 링크가 올라왔을 때, 링크 마감으로 매칭이 취소됐을 때. U5-4: 참가자가 취소했을 때(누가 취소했는지 안 씀), 경고를 받았을 때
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
                    + "시간 안에 올리지 않으면 매칭이 취소되고 경고 1회가 쌓여요. (90일 안에 경고 3회면 30일 동안 미팅을 신청할 수 없어요)\n"
                    : "\n대표가 오픈채팅 링크를 올리면 다시 알려 드릴게요.\n")
                    + "\n상대 팀은 미팅 탭에서 확인하세요: " + link;
            afterCommit(r.email(), "[UNIV3] 미팅이 매칭됐어요", text);
        }
    }

    // 링크가 올라왔을 때: 대표를 뺀 참가자
    public void linkPosted(List<String> emails, LocalDateTime meetAt) {
        String link = baseUrl + "/meetings";
        for (String email : emails) {
            afterCommit(email, "[UNIV3] 오픈채팅 링크가 올라왔어요",
                    "대표가 미팅 오픈채팅 링크를 올렸어요.\n만나는 시각: " + meetAt.format(TIME) + "\n\n링크와 카페는 미팅 탭에서 확인하세요: " + link);
        }
    }

    public enum CancelOutcome { LEADER_WARNED, BACK_TO_POOL, APPLICATION_CANCELED }

    public record CancelRecipient(String email, CancelOutcome outcome) {
    }

    // 링크 마감으로 매칭이 취소됐을 때: 대표(경고), 나머지(풀로 돌아감 또는 신청 취소)
    public void linkMissed(List<CancelRecipient> recipients, LocalDateTime meetAt) {
        String link = baseUrl + "/meetings";
        for (CancelRecipient r : recipients) {
            String body = switch (r.outcome()) {
                case LEADER_WARNED -> "정해진 시간까지 오픈채팅 링크가 올라오지 않아 미팅 매칭이 취소됐어요.\n대표였던 회원님께 경고 1회가 쌓였어요. (90일 안에 경고 3회면 30일 동안 미팅을 신청할 수 없어요)\n";
                case BACK_TO_POOL -> "대표가 정해진 시간까지 오픈채팅 링크를 올리지 않아 미팅 매칭이 취소됐어요.\n회원님의 신청은 다시 짝 찾는 중으로 돌아갔어요. 새 짝이 생기면 알려 드릴게요.\n";
                case APPLICATION_CANCELED -> "대표가 정해진 시간까지 오픈채팅 링크를 올리지 않아 미팅 매칭이 취소됐어요.\n모임까지 시간이 얼마 남지 않아 이번 신청은 취소됐어요. 경고는 없어요.\n";
            };
            afterCommit(r.email(), "[UNIV3] 미팅 매칭이 취소됐어요", body + "만나기로 했던 시각: " + meetAt.format(TIME) + "\n\n미팅 탭에서 확인하세요: " + link);
        }
    }

    // 참가자 한 명이 매칭을 취소했을 때: 남은 사람에게만. 누가 취소했는지는 쓰지 않음 (U5-4)
    public void memberLeft(List<CancelRecipient> recipients, LocalDateTime meetAt) {
        String link = baseUrl + "/meetings";
        for (CancelRecipient r : recipients) {
            String body = r.outcome() == CancelOutcome.BACK_TO_POOL
                    ? "참가자 한 명이 사정이 생겨 미팅 매칭이 취소됐어요.\n회원님의 신청은 다시 짝 찾는 중으로 돌아갔어요. 새 짝이 생기면 알려 드릴게요.\n"
                    : "참가자 한 명이 사정이 생겨 미팅 매칭이 취소됐어요.\n모임까지 시간이 얼마 남지 않아 이번 신청은 취소됐어요. 회원님께 경고는 없어요.\n";
            afterCommit(r.email(), "[UNIV3] 미팅 매칭이 취소됐어요", body + "만나기로 했던 시각: " + meetAt.format(TIME) + "\n\n미팅 탭에서 확인하세요: " + link);
        }
    }

    // 경고를 받았을 때: 이유와 지금 누적 횟수만 (매칭·상대·신고자 정보 없음, U5-4)
    public void warned(String email, String reason, int count, long total, int limit, LocalDateTime restrictedUntil) {
        String why = switch (reason) {
            case "LINK_MISSED" -> "대표로서 정해진 시간까지 오픈채팅 링크를 올리지 않았어요";
            case "LATE_CANCEL" -> "미팅 24시간 안에 매칭을 취소했어요";
            case "NO_SHOW" -> "미팅에 나오지 않았다는 신고가 확정됐어요";
            default -> "미팅 규칙을 지키지 않았어요";
        };
        String text = "미팅 경고 " + count + "회가 쌓였어요.\n이유: " + why + "\n최근 90일 경고: " + total + "회 (" + limit + "회가 되면 30일 동안 미팅을 신청할 수 없어요)\n"
                + (restrictedUntil != null ? "\n" + restrictedUntil.format(TIME) + "까지 미팅을 신청할 수 없어요.\n" : "")
                + "\n경고가 잘못됐다고 생각하면 고객 문의로 알려 주세요. 미팅 탭: " + baseUrl + "/meetings";
        afterCommit(email, "[UNIV3] 미팅 경고가 쌓였어요", text);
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
