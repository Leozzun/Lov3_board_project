package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "board")
@Getter @Setter @NoArgsConstructor
public class Board {

    // 게시판 종류 (U3). 전체 게시판은 자유만
    public static final String TYPE_FREE = "FREE";
    public static final String TYPE_SECRET = "SECRET";                 // 비밀: 항상 익명
    public static final String TYPE_INFO = "INFO";
    public static final String TYPE_MEETING_REVIEW = "MEETING_REVIEW"; // 과팅 후기
    public static final List<String> SCHOOL_TYPES = List.of(TYPE_FREE, TYPE_SECRET, TYPE_INFO, TYPE_MEETING_REVIEW);

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_HIDDEN = "HIDDEN";     // 신고 자동 숨김 (U3-4)
    public static final String STATUS_DELETED = "DELETED";   // 본인·관리자 삭제, 30일 뒤 완전 삭제

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "board_id")
    private Long boardId;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Column(name = "content", nullable = false, length = 2000)
    private String content;

    @Column(name = "view_count", nullable = false)
    private int viewCount = 0;

    // 게시글 작성자
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no", nullable = false)
    private Member member;

    @Column(name = "board_type", nullable = false, length = 20)
    private String boardType = TYPE_FREE;

    // 우리 학교 게시판이면 학교, null이면 전체 게시판. 작성자가 학교를 바꿔도 글은 원래 학교에 남음
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "school_id")
    private School school;

    @Column(name = "anonymous", nullable = false)
    private boolean anonymous;

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    @Column(name = "delete_date")
    private LocalDateTime deleteDate;

    // 보이는 댓글 수 (댓글을 달고 지울 때 같이 바꿈)
    @Column(name = "comment_count", nullable = false)
    private int commentCount;

    // 공감 수 (공감·취소 때 쿼리로 바로 올리고 내림, U3-3)
    @Column(name = "like_count", nullable = false)
    private int likeCount;

    @CreationTimestamp
    @Column(name = "reg_date", updatable = false)
    private LocalDateTime regDate;

    @UpdateTimestamp
    @Column(name = "update_date")
    private LocalDateTime updateDate;
}
