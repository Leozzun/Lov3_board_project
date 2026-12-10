package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Meeting;
import web.mvc.domain.School;
import web.mvc.domain.MeetingApplication;
import web.mvc.dto.meeting.MeetingAdminResDto;
import web.mvc.dto.meeting.MeetingAdminStatsResDto;
import web.mvc.dto.meeting.MeetingStatsResDto;
import web.mvc.repository.MeetingApplicationRepository;
import web.mvc.repository.MeetingMatchRepository;
import web.mvc.dto.meeting.MeetingReqDto;
import web.mvc.exception.MeetingException;
import web.mvc.repository.MeetingRepository;
import web.mvc.repository.SchoolRepository;
import web.mvc.service.MeetingAdminService;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.TreeMap;
import java.util.List;
import java.util.Set;

/**
 * 관리자 미팅 모임 (U5-1, SPEC 9-2)
 * - 과팅 초안: 매주(월 09:00) 미팅을 켠 학교마다 다음 주 금 18:00, 형태 3개. auto_key로 학교·형태·주마다 하나만
 * - 초안은 시각·정원·소개글을 고칠 수 있고, 승인하면 모집 중(그때부터 시각은 못 바꿈, 정원·소개글만)
 * - 상태 전환은 조건부 UPDATE라서 스케줄러가 여러 번 돌아도 한 번만 바뀜
 */
@Service
@Transactional
@RequiredArgsConstructor
public class MeetingAdminServiceImpl implements MeetingAdminService {

    private static final int INTRO_MAX = 500;
    private static final int GENDER_CAP_MAX = 500;

    private final MeetingRepository meetingRepository;
    private final SchoolRepository schoolRepository;
    private final MeetingApplicationRepository applicationRepository;
    private final MeetingMatchRepository matchRepository;
    private final MeetingSettings settings;
    private final MeetingCafeService cafeService;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<MeetingAdminResDto> getMeetings(String status, boolean hidden) {
        List<Meeting> meetings;
        if (hidden) {
            meetings = meetingRepository.findHiddenForAdmin();
        } else if (status == null || status.isBlank()) {
            meetings = meetingRepository.findFromWeekForAdmin(weekStartOf(LocalDate.now(clock)).minusWeeks(1));
        } else {
            if (!Meeting.STATUSES.contains(status)) throw new MeetingException("상태 값이 올바르지 않아요.");
            meetings = meetingRepository.findByStatusForAdmin(status);
        }
        if (meetings.isEmpty()) return List.of();
        java.util.Map<Long, Long> counts = new java.util.HashMap<>();
        for (Object[] r : matchRepository.countByMeetingIds(meetings.stream().map(Meeting::getMeetingId).toList())) {
            counts.put((Long) r[0], (Long) r[1]);
        }
        return meetings.stream().map(m -> new MeetingAdminResDto(m, counts.getOrDefault(m.getMeetingId(), 0L))).toList();
    }

    @Override
    public MeetingAdminResDto create(Long adminNo, MeetingReqDto dto) {
        if (dto.getKind() == null || !Meeting.KINDS.contains(dto.getKind())) throw new MeetingException("종류는 과팅(DEPT) 또는 학팅(SCHOOL)이에요.");
        if (dto.getTeamSize() == null || !Meeting.TEAM_SIZES.contains(dto.getTeamSize())) throw new MeetingException("형태는 2:2, 3:3, 4:4 중에서 골라 주세요.");
        Set<School> schools = schools(dto.getKind(), dto.getSchoolIds());
        if (dto.getMeetAt() == null) throw new MeetingException("만나는 날짜·시각을 넣어 주세요.");

        LocalDateTime now = LocalDateTime.now(clock);
        Meeting m = new Meeting();
        m.setKind(dto.getKind());
        m.setTeamSize(dto.getTeamSize());
        m.setSchools(schools);
        setTimes(m, dto.getMeetAt(), dto.getApplyEnd(), now);
        m.setGenderCap(genderCap(dto.getGenderCap() == null ? settings.genderCap(dto.getTeamSize()) : dto.getGenderCap(), dto.getTeamSize()));
        m.setIntro(intro(dto.getIntro()));
        m.setRegMemberNo(adminNo);
        m.setRegDate(now);
        m.setModDate(now);
        return new MeetingAdminResDto(meetingRepository.save(m));
    }

    @Override
    public MeetingAdminResDto update(Long meetingId, MeetingReqDto dto) {
        Meeting m = meeting(meetingId);
        LocalDateTime now = LocalDateTime.now(clock);
        boolean timeChange = dto.getMeetAt() != null || dto.getApplyEnd() != null;
        if (Meeting.STATUS_DRAFT.equals(m.getStatus())) {
            if (timeChange) {
                LocalDateTime meetAt = dto.getMeetAt() != null ? dto.getMeetAt() : m.getMeetAt();
                // 만나는 시각만 바꾸면 마감도 기본값(이틀 전)으로 다시 계산
                LocalDateTime applyEnd = dto.getApplyEnd() != null ? dto.getApplyEnd() : (dto.getMeetAt() != null ? null : m.getApplyEnd());
                setTimes(m, meetAt, applyEnd, now);
            }
        } else if (Meeting.STATUS_OPEN.equals(m.getStatus())) {
            if (timeChange) throw new MeetingException("모집 중에는 시각을 바꿀 수 없어요. 정원과 소개글만 고칠 수 있어요.", HttpStatus.CONFLICT);
        } else {
            throw new MeetingException("마감·끝·취소된 모임은 고칠 수 없어요.", HttpStatus.CONFLICT);
        }
        if (dto.getGenderCap() != null) m.setGenderCap(genderCap(dto.getGenderCap(), m.getTeamSize()));
        if (dto.getIntro() != null) m.setIntro(intro(dto.getIntro()));
        m.setModDate(now);
        return new MeetingAdminResDto(m);
    }

    @Override
    public MeetingAdminResDto open(Long meetingId) {
        Meeting m = meeting(meetingId);
        if (!Meeting.STATUS_DRAFT.equals(m.getStatus())) throw new MeetingException("초안만 승인할 수 있어요.", HttpStatus.CONFLICT);
        LocalDateTime now = LocalDateTime.now(clock);
        if (!m.getApplyEnd().isAfter(now)) throw new MeetingException("모집 마감 시각이 지났어요. 시각을 고친 뒤 승인해 주세요.");
        m.setStatus(Meeting.STATUS_OPEN);
        m.setApplyStart(now);
        m.setModDate(now);
        // 추천 카페 3곳 (U5-3): 같은 학교·같은 주 모임이 받아 둔 게 있으면 그대로, 없으면 Google 1회. 실패해도 승인은 그대로
        cafeService.recommend(m, false);
        return new MeetingAdminResDto(m);
    }

    @Override
    public int refreshCafes(Long meetingId) {
        Meeting m = meeting(meetingId);
        if (Meeting.STATUS_CANCELED.equals(m.getStatus()) || Meeting.STATUS_DONE.equals(m.getStatus())) {
            throw new MeetingException("끝났거나 취소된 모임이에요.", HttpStatus.CONFLICT);
        }
        if (MeetingCafeService.baseSchool(m).map(s -> s.getGooglePlaceId() == null).orElse(true)) {
            throw new MeetingException("학교 관리에서 학교 위치(Google 장소)를 먼저 정해 주세요.", HttpStatus.CONFLICT);
        }
        return cafeService.recommend(m, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getCafes(Long meetingId) {
        return cafeService.recommended(meetingId);
    }

    @Override
    public java.util.Optional<List<web.mvc.dto.meeting.CafeHitResDto>> searchSchoolPlaces(String query) {
        String q = query == null ? "" : query.strip();
        if (q.isEmpty() || q.length() > 50) throw new MeetingException("검색어를 1~50자로 넣어 주세요.");
        return cafeService.searchSchools(q).map(hits -> hits.stream().map(h -> new web.mvc.dto.meeting.CafeHitResDto(h.placeId(), h.name(), h.address())).toList());
    }

    @Override
    public MeetingAdminResDto setHidden(Long meetingId, boolean hidden) {
        // 끝난 상태(취소)라 신청·매칭과 겹치지 않음 → 잠금 없이
        Meeting m = meeting(meetingId);
        if (!Meeting.STATUS_CANCELED.equals(m.getStatus())) {
            throw new MeetingException("취소된 모임만 숨길 수 있어요.", HttpStatus.CONFLICT);
        }
        m.setHiddenDate(hidden ? (m.getHiddenDate() != null ? m.getHiddenDate() : LocalDateTime.now(clock)) : null);
        long matches = matchRepository.countByStatus(meetingId).stream().mapToLong(r -> (Long) r[1]).sum();
        return new MeetingAdminResDto(m, matches);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long meetingId) {
        // 신청·매칭과 겹치지 않게 모임 행을 잠그고 확인 → 조건부 DELETE (취소 상태 + 매칭 0개일 때만 지워짐)
        Meeting m = meetingRepository.findForUpdate(meetingId).orElseThrow(() -> new MeetingException("없는 모임이에요.", HttpStatus.NOT_FOUND));
        if (!Meeting.STATUS_CANCELED.equals(m.getStatus())) {
            throw new MeetingException("취소된 모임만 지울 수 있어요.", HttpStatus.CONFLICT);
        }
        if (!matchRepository.countByStatus(meetingId).isEmpty()) {
            throw new MeetingException("매칭이 있었던 모임은 경고 기록의 근거라 지울 수 없어요. 목록에서 숨겨 주세요.", HttpStatus.CONFLICT);
        }
        if (meetingRepository.deleteCanceledWithoutMatch(meetingId) != 1) {
            throw new MeetingException("지우지 못했어요. 다시 시도해 주세요.", HttpStatus.CONFLICT);
        }
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MeetingAdminResDto cancel(Long meetingId) {
        // 신청·매칭과 겹치지 않게 모임 행을 잠그고
        Meeting m = meetingRepository.findForUpdate(meetingId).orElseThrow(() -> new MeetingException("없는 모임이에요.", HttpStatus.NOT_FOUND));
        if (!Meeting.STATUS_DRAFT.equals(m.getStatus()) && !Meeting.STATUS_OPEN.equals(m.getStatus())) {
            throw new MeetingException("초안이나 모집 중인 모임만 취소할 수 있어요.", HttpStatus.CONFLICT);
        }
        // 이미 매칭된 사람이 있으면 취소하지 않음 (매칭 취소·안내는 U5-4)
        if (matchRepository.countByStatus(meetingId).stream().anyMatch(r -> !"CANCELED".equals(r[0]))) {
            throw new MeetingException("이미 매칭된 팀이 있는 모임은 취소할 수 없어요.", HttpStatus.CONFLICT);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        applicationRepository.cancelWaitingByMeeting(meetingId, MeetingApplication.REASON_MEETING_CANCELED, now);
        m = meeting(meetingId);
        m.setStatus(Meeting.STATUS_CANCELED);
        m.setModDate(now);
        return new MeetingAdminResDto(m);
    }

    @Override
    public int createWeeklyDrafts() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate nextWeek = weekStartOf(now.toLocalDate()).plusWeeks(1);
        LocalDateTime meetAt = nextWeek.plusDays(settings.getMeetDay().getValue() - 1L).atTime(settings.getMeetTime());
        int created = 0;
        for (School school : schoolRepository.findByActiveTrueAndMeetingEnabledTrueOrderBySchoolId()) {
            for (int size : Meeting.TEAM_SIZES) {
                String key = Meeting.autoKey(school.getSchoolId(), size, weekStartOf(meetAt.toLocalDate()));
                if (meetingRepository.existsByAutoKey(key)) continue;
                Meeting m = new Meeting();
                m.setKind(Meeting.KIND_DEPT);
                m.setTeamSize(size);
                m.getSchools().add(school);
                m.setMeetAt(meetAt);
                m.setEndAt(meetAt.plusMinutes(settings.getDurationMinutes()));
                m.setApplyEnd(meetAt.minusHours(settings.getApplyCloseHours()));
                m.setWeekStart(weekStartOf(meetAt.toLocalDate()));
                m.setGenderCap(settings.genderCap(size));
                m.setIntro(size + ":" + size + " 과팅이에요. 우리 학교 다른 학과 사람들과 카페에서 만나요.");
                m.setAutoKey(key);
                m.setRegDate(now);
                m.setModDate(now);
                meetingRepository.save(m);
                created++;
            }
        }
        return created;
    }

    @Override
    public int[] updateStatuses() {
        LocalDateTime now = LocalDateTime.now(clock);
        return new int[]{meetingRepository.closeExpired(now), meetingRepository.finishEnded(now), meetingRepository.cancelUnapprovedDrafts(now),
                applicationRepository.expireUnmatched(now)};
    }

    @Override
    @Transactional(readOnly = true)
    public MeetingAdminStatsResDto getStats(Long meetingId) {
        Meeting m = meeting(meetingId);
        boolean dept = Meeting.KIND_DEPT.equals(m.getKind());
        Map<Long, String> schoolNames = new HashMap<>();
        m.getSchools().forEach(s -> schoolNames.put(s.getSchoolId(), s.getSchoolName()));
        long male = 0, female = 0;
        Map<String, Long> groups = new TreeMap<>();
        for (Object[] r : applicationRepository.countWaitingGroups(meetingId)) {
            long n = ((Number) r[3]).longValue();
            if ("MALE".equals(r[0])) male += n; else if ("FEMALE".equals(r[0])) female += n;
            String label = dept ? (r[1] == null ? "(학과 없음)" : (String) r[1]) : schoolNames.getOrDefault(((Number) r[2]).longValue(), "?");
            groups.merge(label, n, Long::sum);
        }
        List<MeetingStatsResDto.Group> list = new ArrayList<>();
        groups.forEach((k, v) -> list.add(new MeetingStatsResDto.Group(k, v)));
        return new MeetingAdminStatsResDto(male, female, list, toMap(applicationRepository.countByStatus(meetingId)), toMap(matchRepository.countByStatus(meetingId)));
    }

    private static Map<String, Long> toMap(List<Object[]> rows) {
        Map<String, Long> map = new TreeMap<>();
        rows.forEach(r -> map.put((String) r[0], ((Number) r[1]).longValue()));
        return map;
    }

    static LocalDate weekStartOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // 만나는 시각·마감·끝·주 (마감을 비우면 만나는 시각 - 48시간)
    private void setTimes(Meeting m, LocalDateTime meetAt, LocalDateTime applyEnd, LocalDateTime now) {
        if (!meetAt.isAfter(now)) throw new MeetingException("만나는 시각은 지금보다 뒤여야 해요.");
        LocalDateTime end = applyEnd != null ? applyEnd : meetAt.minusHours(settings.getApplyCloseHours());
        if (!end.isBefore(meetAt)) throw new MeetingException("모집 마감은 만나는 시각보다 앞이어야 해요.");
        if (!end.isAfter(now)) throw new MeetingException("모집 마감 시각이 이미 지났어요.");
        m.setMeetAt(meetAt);
        m.setApplyEnd(end);
        m.setEndAt(meetAt.plusMinutes(settings.getDurationMinutes()));
        m.setWeekStart(weekStartOf(meetAt.toLocalDate()));
    }

    private Set<School> schools(String kind, List<Long> ids) {
        Set<Long> unique = ids == null ? Set.of() : new LinkedHashSet<>(ids.stream().filter(java.util.Objects::nonNull).toList());
        if (Meeting.KIND_DEPT.equals(kind) && unique.size() != 1) throw new MeetingException("과팅은 학교 1곳을 골라 주세요.");
        if (Meeting.KIND_SCHOOL.equals(kind) && unique.size() < 2) throw new MeetingException("학팅은 학교 2곳 이상을 골라 주세요.");
        Set<School> schools = new LinkedHashSet<>();
        for (Long id : unique) {
            School s = schoolRepository.findById(id).orElseThrow(() -> new MeetingException("없는 학교예요.", HttpStatus.NOT_FOUND));
            if (!s.isActive()) throw new MeetingException(s.getSchoolName() + "은(는) 사용 안 함 상태예요.");
            schools.add(s);
        }
        return schools;
    }

    private int genderCap(int cap, int teamSize) {
        if (cap < teamSize || cap > GENDER_CAP_MAX) throw new MeetingException("성별 정원은 " + teamSize + "명 이상 " + GENDER_CAP_MAX + "명 이하로 넣어 주세요.");
        return cap;
    }

    private String intro(String intro) {
        if (intro == null) return null;
        String s = intro.strip();
        if (s.codePointCount(0, s.length()) > INTRO_MAX) throw new MeetingException("소개글은 " + INTRO_MAX + "자까지예요.");
        return s.isEmpty() ? null : s;
    }

    private Meeting meeting(Long id) {
        return meetingRepository.findById(id).orElseThrow(() -> new MeetingException("없는 모임이에요.", HttpStatus.NOT_FOUND));
    }
}
