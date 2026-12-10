package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Meeting;
import web.mvc.domain.MeetingApplication;
import web.mvc.domain.MeetingMatch;
import web.mvc.domain.MeetingMatchMember;
import web.mvc.domain.MeetingWarning;
import web.mvc.dto.meeting.CafeHitResDto;
import web.mvc.dto.meeting.CafePhotoResDto;
import web.mvc.dto.meeting.CafeResDto;
import web.mvc.exception.MeetingException;
import web.mvc.place.google.GoogleMapsLinks;
import web.mvc.repository.MeetingApplicationRepository;
import web.mvc.repository.MeetingMatchRepository;
import web.mvc.repository.MeetingRepository;
import web.mvc.repository.MeetingWarningRepository;
import web.mvc.service.MeetingMatchService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 매칭 뒤 (U5-3, SPEC 9-5·9-7)
 * - 대표: 대표 안내 확인(leader_ack_date) → 오픈채팅 링크(마감 전, open.kakao.com만, 올리면 CONFIRMED) → 카페 고르기(모임 전까지)
 * - 링크 마감 처리: 모임 행 잠금 + 조건부 UPDATE(PENDING_LINK이고 마감 지남)로 한 번만.
 *   대표 신청은 취소 + 경고 1회, 나머지는 모임 이틀 전(모집 마감) 전이면 처음 신청 시각 그대로 풀로 → 바로 다시 매칭, 지났으면 신청 취소
 * - 링크 등록과 마감 처리가 겹치면 모임 잠금으로 차례로, 조건부 UPDATE로 둘 중 하나만
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class MeetingMatchServiceImpl implements MeetingMatchService {

    // 카카오 오픈채팅 주소만 (예: https://open.kakao.com/o/gAbC123)
    static final Pattern OPEN_CHAT = Pattern.compile("^https://open\\.kakao\\.com/[A-Za-z0-9/_\\-]{2,200}$");
    static final Pattern PLACE_ID = Pattern.compile("^[A-Za-z0-9_\\-]{10,255}$");

    private final MeetingRepository meetingRepository;
    private final MeetingMatchRepository matchRepository;
    private final MeetingApplicationRepository applicationRepository;
    private final MeetingWarningRepository warningRepository;
    private final MeetingMatchingService matchingService;
    private final MeetingCafeService cafeService;
    private final MeetingNotifier notifier;
    private final Clock clock;

    @Override
    public void ackLeader(Long memberNo, Long matchId) {
        MeetingMatch match = participant(memberNo, matchId);
        if (!memberNo.equals(match.getLeaderMemberNo())) throw new MeetingException("대표만 확인할 수 있어요.", HttpStatus.FORBIDDEN);
        match.getMembers().stream().filter(mm -> mm.getMember().getMemberNo().equals(memberNo)).findFirst()
                .filter(mm -> mm.getLeaderAckDate() == null)
                .ifPresent(mm -> mm.setLeaderAckDate(LocalDateTime.now(clock)));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void postOpenChat(Long memberNo, Long matchId, String url) {
        String u = url == null ? "" : url.strip();
        if (!OPEN_CHAT.matcher(u).matches()) {
            throw new MeetingException("카카오 오픈채팅 링크(https://open.kakao.com/...)만 올릴 수 있어요.");
        }
        Long meetingId = meetingIdOf(matchId);
        meetingRepository.findForUpdate(meetingId);                     // 마감 처리와 차례로
        MeetingMatch match = participant(memberNo, matchId);
        if (!memberNo.equals(match.getLeaderMemberNo())) throw new MeetingException("대표만 링크를 올릴 수 있어요.", HttpStatus.FORBIDDEN);
        LocalDateTime now = LocalDateTime.now(clock);
        switch (match.getStatus()) {
            case MeetingMatch.STATUS_PENDING_LINK -> {
                if (matchRepository.confirmLink(matchId, u, now) != 1) {
                    throw new MeetingException("링크 마감 시각이 지났어요.", HttpStatus.CONFLICT);
                }
                List<String> others = match.getMembers().stream().filter(mm -> !mm.getMember().getMemberNo().equals(memberNo))
                        .map(mm -> mm.getMember().getEmail()).toList();
                notifier.linkPosted(others, match.getMeeting().getMeetAt());
            }
            case MeetingMatch.STATUS_CONFIRMED -> {
                // 잘못 올린 링크 고치기 (안내 메일은 다시 보내지 않음)
                if (!now.isBefore(match.getMeeting().getMeetAt())) throw new MeetingException("모임 시각이 지났어요.", HttpStatus.CONFLICT);
                match.setOpenChatUrl(u);
                match.setModDate(now);
            }
            default -> throw new MeetingException("취소된 매칭이에요.", HttpStatus.CONFLICT);
        }
    }

    @Override
    public void chooseCafe(Long memberNo, Long matchId, String placeId) {
        if (placeId == null || !PLACE_ID.matcher(placeId).matches()) throw new MeetingException("카페를 골라 주세요.");
        MeetingMatch match = participant(memberNo, matchId);
        if (!memberNo.equals(match.getLeaderMemberNo())) throw new MeetingException("대표만 카페를 고를 수 있어요.", HttpStatus.FORBIDDEN);
        if (MeetingMatch.STATUS_CANCELED.equals(match.getStatus())) throw new MeetingException("취소된 매칭이에요.", HttpStatus.CONFLICT);
        LocalDateTime now = LocalDateTime.now(clock);
        if (!now.isBefore(match.getMeeting().getMeetAt())) throw new MeetingException("모임 시각이 지났어요.", HttpStatus.CONFLICT);
        match.setCafePlaceId(placeId);
        match.setModDate(now);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<List<CafeHitResDto>> searchCafes(Long memberNo, Long matchId, String query) {
        String q = query == null ? "" : query.strip();
        if (q.isEmpty() || q.length() > 50) throw new MeetingException("검색어를 1~50자로 넣어 주세요.");
        MeetingMatch match = participant(memberNo, matchId);
        if (!memberNo.equals(match.getLeaderMemberNo())) throw new MeetingException("대표만 카페를 찾을 수 있어요.", HttpStatus.FORBIDDEN);
        return cafeService.searchCafes(memberNo, match.getMeeting(), q)
                .map(hits -> hits.stream().map(h -> new CafeHitResDto(h.placeId(), h.name(), h.address())).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CafeResDto cafeInfo(Long memberNo, Long matchId, String placeId) {
        allowedCafe(memberNo, matchId, placeId);
        return cafeService.info(memberNo, placeId)
                .map(i -> new CafeResDto(placeId, i.name(), i.address(), i.mapsUri() != null ? i.mapsUri() : GoogleMapsLinks.place(i.name(), placeId), true))
                .orElseGet(() -> new CafeResDto(placeId, null, null, GoogleMapsLinks.place("카페", placeId), false));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CafePhotoResDto> cafePhoto(Long memberNo, Long matchId, String placeId) {
        allowedCafe(memberNo, matchId, placeId);
        return cafeService.photo(memberNo, placeId).map(p -> new CafePhotoResDto(p.photoUri(),
                p.attributions().stream().map(a -> new CafePhotoResDto.Author(a.displayName(), a.uri())).toList()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findLinkExpired() {
        return matchRepository.findLinkExpired(LocalDateTime.now(clock));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean expireLink(Long matchId) {
        LocalDateTime now = LocalDateTime.now(clock);
        Long meetingId = meetingIdOf(matchId);
        meetingRepository.findForUpdate(meetingId);
        if (matchRepository.cancelLinkExpired(matchId, MeetingMatch.CANCEL_LINK_MISSED, now) != 1) return false;   // 이미 처리됐거나 링크가 올라옴

        MeetingMatch match = matchRepository.findWithMembers(matchId).orElseThrow();
        Meeting meeting = meetingRepository.findById(meetingId).orElseThrow();
        Long leaderNo = match.getLeaderMemberNo();
        List<Long> others = new ArrayList<>();
        List<MeetingNotifier.CancelRecipient> mails = new ArrayList<>();
        boolean repool = Meeting.STATUS_OPEN.equals(meeting.getStatus()) && now.isBefore(meeting.getApplyEnd());
        for (MeetingMatchMember mm : match.getMembers()) {
            Long no = mm.getMember().getMemberNo();
            if (no.equals(leaderNo)) {
                mails.add(new MeetingNotifier.CancelRecipient(mm.getMember().getEmail(), MeetingNotifier.CancelOutcome.LEADER_WARNED));
            } else {
                others.add(no);
                mails.add(new MeetingNotifier.CancelRecipient(mm.getMember().getEmail(),
                        repool ? MeetingNotifier.CancelOutcome.BACK_TO_POOL : MeetingNotifier.CancelOutcome.APPLICATION_CANCELED));
            }
        }
        applicationRepository.cancelMatched(matchId, List.of(leaderNo), MeetingApplication.REASON_LINK_MISSED, now);
        if (!others.isEmpty()) {
            if (repool) applicationRepository.repool(matchId, others, now);
            else applicationRepository.cancelMatched(matchId, others, MeetingApplication.REASON_MATCH_CANCELED, now);
        }
        if (!warningRepository.existsByMemberNoAndMeetingMatchIdAndReason(leaderNo, matchId, MeetingWarning.REASON_LINK_MISSED)) {
            warningRepository.save(new MeetingWarning(leaderNo, MeetingWarning.REASON_LINK_MISSED, 1, matchId, now));
        }
        notifier.linkMissed(mails, meeting.getMeetAt());
        log.info("링크 마감 매칭 취소 match={} meeting={} 풀로={}명", matchId, meetingId, repool ? others.size() : 0);
        if (repool) matchingService.run(meeting, now);          // 돌아간 사람으로 바로 다시 매칭 (이번 상대와는 다시 안 묶임)
        return true;
    }

    private Long meetingIdOf(Long matchId) {
        return matchRepository.findById(matchId).map(m -> m.getMeeting().getMeetingId())
                .orElseThrow(() -> new MeetingException("없는 매칭이에요.", HttpStatus.NOT_FOUND));
    }

    // 같은 매칭의 2×N명만
    private MeetingMatch participant(Long memberNo, Long matchId) {
        MeetingMatch match = matchRepository.findWithMembers(matchId).orElseThrow(() -> new MeetingException("없는 매칭이에요.", HttpStatus.NOT_FOUND));
        boolean in = match.getMembers().stream().anyMatch(mm -> mm.getMember().getMemberNo().equals(memberNo));
        if (!in) throw new MeetingException("이 매칭에 들어간 사람만 볼 수 있어요.", HttpStatus.FORBIDDEN);
        return match;
    }

    // 카페 카드·사진은 그 매칭의 고른 카페 또는 추천 카페만 (아무 장소나 Google 호출하지 못하게)
    private void allowedCafe(Long memberNo, Long matchId, String placeId) {
        MeetingMatch match = participant(memberNo, matchId);
        boolean ok = placeId != null && (placeId.equals(match.getCafePlaceId()) || cafeService.recommended(match.getMeeting().getMeetingId()).contains(placeId));
        if (!ok) throw new MeetingException("이 매칭의 카페가 아니에요.", HttpStatus.FORBIDDEN);
    }
}
