package web.mvc.domain;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

// 매칭에 들어간 사람과 팀(A/B). 이전 매칭 상대 제외에도 씀
@Entity
@Table(name = "meeting_match_member")
@IdClass(MeetingMatchMember.Key.class)
@Getter @Setter @NoArgsConstructor
public class MeetingMatchMember {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_match_id")
    private MeetingMatch match;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no")
    private Member member;

    @Column(name = "team", nullable = false, length = 1)
    private String team;                    // "A" / "B"

    @Column(name = "leader_ack_date")
    private LocalDateTime leaderAckDate;    // 대표가 대표 안내 창에서 확인한 시각 (U5-3)

    public MeetingMatchMember(MeetingMatch match, Member member, String team) {
        this.match = match;
        this.member = member;
        this.team = team;
    }

    @Getter @Setter @NoArgsConstructor
    public static class Key implements Serializable {
        private Long match;
        private Long member;

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && java.util.Objects.equals(match, k.match) && java.util.Objects.equals(member, k.member);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(match, member);
        }
    }
}
