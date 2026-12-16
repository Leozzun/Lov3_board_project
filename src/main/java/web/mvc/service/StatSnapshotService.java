package web.mvc.service;

// 관리자 지표 날짜별 집계 (U8)
public interface StatSnapshotService {

    // 어제까지 집계. 처음이면 남아 있는 과거 전부, 빠진 날이 있으면 그날부터. 여러 번 돌려도 같은 값. 저장한 칸 수를 돌려줌
    int snapshot();

    // 어제 집계가 이미 있는지 (서버가 켜질 때 빠진 집계를 채울지 판단)
    boolean isUpToDate();
}
