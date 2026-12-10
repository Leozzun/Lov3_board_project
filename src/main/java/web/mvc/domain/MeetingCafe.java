package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.Objects;

// 모임별 추천 카페 (U5-3, SPEC 9-7). place_id만 저장, 이름·주소·사진은 볼 때 조회
@Entity
@Table(name = "meeting_cafe")
@IdClass(MeetingCafe.Key.class)
@Getter @Setter @NoArgsConstructor
public class MeetingCafe {

    @Id
    @Column(name = "meeting_id")
    private Long meetingId;

    @Id
    @Column(name = "sort_order")
    private Integer sortOrder;

    @Column(name = "google_place_id", nullable = false, length = 255)
    private String googlePlaceId;

    public MeetingCafe(Long meetingId, int sortOrder, String googlePlaceId) {
        this.meetingId = meetingId;
        this.sortOrder = sortOrder;
        this.googlePlaceId = googlePlaceId;
    }

    @Getter @Setter @NoArgsConstructor
    public static class Key implements Serializable {
        private Long meetingId;
        private Integer sortOrder;

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(meetingId, k.meetingId) && Objects.equals(sortOrder, k.sortOrder);
        }

        @Override
        public int hashCode() {
            return Objects.hash(meetingId, sortOrder);
        }
    }
}
