package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Member;
import web.mvc.domain.SchoolDepartment;
import web.mvc.domain.MemberAgreement;
import web.mvc.domain.MemberPhoto;
import web.mvc.domain.MemberTasteTag;
import web.mvc.domain.TasteTag;
import web.mvc.dto.member.MemberAdminUpdateReqDto;
import web.mvc.dto.member.PhotoResDto;
import web.mvc.dto.member.MemberReqDto;
import web.mvc.dto.home.HomeProfileResDto;
import web.mvc.dto.member.MemberResDto;
import web.mvc.dto.member.MemberSignUpReqDto;
import web.mvc.exception.MemberException;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.MemberBlockRepository;
import web.mvc.repository.MemberDailyUsageRepository;
import web.mvc.repository.EmailVerificationRepository;
import web.mvc.repository.SchoolDomainRequestRepository;
import web.mvc.repository.MemberAgreementRepository;
import web.mvc.repository.MemberPhotoRepository;
import web.mvc.repository.MemberTasteTagRepository;
import web.mvc.repository.TasteTagRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.service.BlockedEmailService;
import web.mvc.service.EmailVerificationService;
import web.mvc.service.IdentityVerificationService;
import web.mvc.service.SchoolVerificationService;
import web.mvc.service.BoardCommentService;
import web.mvc.service.BoardLikeService;
import web.mvc.service.ReportService;
import web.mvc.service.TimetableService;
import web.mvc.service.TimetableCatalogService;
import web.mvc.service.GradeService;
import web.mvc.config.FeatureFlags;
import web.mvc.service.MemberService;
import web.mvc.service.SchoolDepartmentService;
import web.mvc.service.S3FileService;
import web.mvc.text.ContactPatternChecker;
import web.mvc.util.AgeUtil;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Set;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class MemberServiceImpl implements MemberService {

    // 새 아이디 형식 (2026-12-09): 영문 소문자·숫자·밑줄 4~20자. 기존 아이디는 그대로 로그인 가능
    private static final Pattern ID_RULE = Pattern.compile("^[a-z0-9_]{4,20}$");
    private static final int NAME_MIN_LENGTH = 2;
    private static final int NAME_MAX_LENGTH = 10;
    // 만 14세 미만은 이용 불가. 가입은 "만 14세 이상입니다" 본인 확인 체크로 받고, 이 값은 관리자가 생년월일을 고칠 때만 씀
    // (과팅·학팅 만 19세는 첫 참여 때 생년월일을 받아 확인, U5)
    private static final int MIN_SIGNUP_AGE = 14;
    private static final Set<String> SIGNUP_GENDERS = Set.of("MALE", "FEMALE");
    private static final Set<String> ADMIN_GENDERS = Set.of("MALE", "FEMALE", "OTHER");   // 기존 회원의 OTHER 유지
    private static final Set<String> ADMIN_STATUSES = Set.of(Member.STATUS_ACTIVE, Member.STATUS_SUSPENDED);
    private static final int STATUS_REASON_MAX_LENGTH = 50;
    private static final int MAX_PHOTOS = 6;
    private static final int INTRODUCE_MAX_LENGTH = 500;
    private static final int HEADLINE_MAX_LENGTH = 40;
    private static final int DEPARTMENT_MAX_LENGTH = 50;   // member.department (V47, 공식 학과명 최대 46자)
    private static final int MAX_TAGS = 5;

    // 8~64자, 영문·숫자 각각 1개 이상, 공백·한글 제외(ASCII 출력 문자만)
    // 상한 64자: BCrypt는 72바이트까지만 사용하므로, ASCII로 제한해 1자 = 1바이트가 되게 함
    private static final Pattern PASSWORD_RULE = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d)[\\x21-\\x7E]{8,64}$");

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final BoardRepository boardRepository;
    private final MemberAgreementRepository memberAgreementRepository;
    private final S3FileService s3FileService;
    private final EmailVerificationService emailVerificationService;
    private final EmailVerificationRepository emailVerificationRepository;
    private final BlockedEmailService blockedEmailService;
    private final MemberPhotoRepository memberPhotoRepository;
    private final MemberTasteTagRepository memberTasteTagRepository;
    private final IdentityVerificationService identityVerificationService;
    private final FeatureFlags featureFlags;
    private final SchoolDomainRequestRepository schoolDomainRequestRepository;
    private final SchoolVerificationService schoolVerificationService;
    private final BoardCommentService boardCommentService;
    private final BoardLikeService boardLikeService;
    private final ReportService reportService;
    private final TimetableService timetableService;
    private final TimetableCatalogService timetableCatalogService;
    private final SchoolDepartmentService schoolDepartmentService;
    private final GradeService gradeService;
    private final TasteTagRepository tasteTagRepository;
    private final ContactPatternChecker contactPatternChecker;
    private final ImageReferenceChecker imageReferenceChecker;
    private final Clock clock;
    private final MemberBlockRepository memberBlockRepository;
    private final MemberDailyUsageRepository memberDailyUsageRepository;

    @Value("${agreement.version.terms-of-service}")
    private String termsOfServiceVersion;

    @Value("${agreement.version.privacy-collection}")
    private String privacyCollectionVersion;

    @Value("${agreement.version.overseas-transfer}")
    private String overseasTransferVersion;

    @Value("${agreement.version.age-14}")
    private String age14Version;

    /**
     * 회원가입
     * 1. 입력값 검사 (아이디, 비밀번호, 약관 + 만 14세 이상 확인). 닉네임·성별은 가입 후 온보딩, 생년월일은 과팅 첫 참여 때
     * 2. 이메일 인증 토큰 사용 처리 (이 이메일의 토큰, 인증 후 30분 안, 미사용)
     * 3. 이미 가입된 이메일인지 (이 단계에서만 알려줌)
     * 4. 회원 + 약관 동의 기록 저장
     * 중간에 실패하면 트랜잭션 전체가 롤백되어 토큰도 사용 처리되지 않음 → 입력을 고쳐서 다시 가입 가능
     */
    @Override
    public MemberResDto signUp(MemberSignUpReqDto dto) {

        String id = dto.getId() == null ? "" : dto.getId().trim();
        if (!ID_RULE.matcher(id).matches()) {
            throw new MemberException("아이디는 영문 소문자·숫자·밑줄(_)로 4~20자예요.");
        }
        if (isReserved(id)) {
            throw new MemberException("사용할 수 없는 아이디예요.");
        }
        if (memberRepository.existsById(id)) {
            throw new MemberException("이미 사용중인 아이디입니다.");
        }

        checkPasswordRule(dto.getPwd());

        if (!Boolean.TRUE.equals(dto.getAgreeAge14())) {
            throw new MemberException("만 14세 이상만 가입할 수 있어요.");
        }
        if (!Boolean.TRUE.equals(dto.getAgreeTermsOfService())
                || !Boolean.TRUE.equals(dto.getAgreePrivacyCollection())
                || !Boolean.TRUE.equals(dto.getAgreeOverseasTransfer())) {
            throw new MemberException("필수 약관에 모두 동의해 주세요.");
        }

        String email = emailVerificationService.consumeSignupToken(dto.getEmail(), dto.getSignupToken());
        if (blockedEmailService.isBlocked(email)) {
            throw new MemberException("가입할 수 없는 이메일이에요.");
        }
        if (memberRepository.existsByEmail(email)) {
            throw new MemberException("이미 가입된 이메일이에요. 로그인하거나 다른 이메일을 사용해 주세요.");
        }

        Member member = new Member();
        member.setId(id);
        member.setPwd(passwordEncoder.encode(dto.getPwd()));
        member.setEmail(email);
        member.setRole("ROLE_USER");

        Member saved;
        try {
            // 동시에 같은 아이디·닉네임·이메일로 가입하면 위 검사를 통과해도 DB unique 제약에 걸림
            saved = memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            throw new MemberException("이미 사용 중인 아이디·닉네임·이메일이 있어요. 다시 확인해 주세요.");
        }
        // 가입 = 학교 인증 (학교 메일로만 가입, 가입 코드로 메일 주인임을 이미 확인함). 차단·중복이면 예외로 가입도 취소
        schoolVerificationService.verifyOnSignup(saved);

        LocalDateTime now = LocalDateTime.now(clock);
        saveAgreement(saved, MemberAgreement.TERMS_OF_SERVICE, termsOfServiceVersion, now);
        saveAgreement(saved, MemberAgreement.PRIVACY_COLLECTION, privacyCollectionVersion, now);
        saveAgreement(saved, MemberAgreement.OVERSEAS_TRANSFER, overseasTransferVersion, now);
        saveAgreement(saved, MemberAgreement.AGE_14, age14Version, now);       // "만 14세 이상입니다" 본인 확인

        return toResDto(saved);
    }

    // 코드를 보내기 전에 거절 (가입하기에서야 알려주지 않게). 발송 횟수 제한은 EmailVerificationService 그대로
    @Override
    public void sendSignupCode(String email, String requestIp) {
        String normalized = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (memberRepository.existsByEmail(normalized)) {
            throw new MemberException("이미 가입된 이메일이에요. 로그인해 주세요.", HttpStatus.CONFLICT);
        }
        schoolVerificationService.requireSignupSchoolEmail(normalized);
        emailVerificationService.sendCode(normalized, requestIp);
    }

    @Override
    public boolean checkDuplicateId(String id) {

        // 탈퇴 회원용 예약 아이디는 사용 불가로 응답
        // 형식에 안 맞는 아이디도 "사용 불가"로 (화면이 형식을 먼저 안내)
        boolean exists = id == null || !ID_RULE.matcher(id.trim()).matches() || isReserved(id) || memberRepository.existsById(id.trim());

        return !exists;
    }

    @Override
    public MemberResDto getMyInfo(Long memberNo) {

        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));

        return toResDto(member);
    }

    @Override
    @Transactional(readOnly = true)
    public HomeProfileResDto getHomeProfile(Long memberNo) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));
        String photoUrl = member.getPhotos().isEmpty() ? null : s3FileService.getUrl(member.getPhotos().get(0).getImageKey());
        return new HomeProfileResDto(member.getName(), member.getDepartment(),
                member.getSchool() == null ? null : member.getSchool().getSchoolName(), member.isSchoolVerified(), photoUrl);
    }

    // 내 정보 수정: 보낸 항목만 바꿈 (null = 그대로, 선택 항목은 "" = 비움). 화면의 카드마다 자기 항목만 보냄
    // 성별·생년월일은 수정 불가(관리자만), 이메일은 읽기 전용
    // READ COMMITTED: 학과를 바꾸면 회원 행을 잠근 뒤 시간표를 읽어 과목 목록 표시를 다시 계산 (SPEC 7-6)
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MemberResDto updateMyInfo(Long memberNo, MemberReqDto dto) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("수정할 정보가 없음"));

        // 닉네임: 보냈을 때만 검사·변경 (필수 항목이라 비울 수 없음)
        if (dto.getName() != null) {
            member.setName(checkName(dto.getName(), memberNo));
        }

        // 선택 항목: 보냈을 때만 변경, ""(공백만)이면 비움
        if (dto.getIntroduce() != null) {
            member.setIntroduce(checkOptionalText(dto.getIntroduce(), INTRODUCE_MAX_LENGTH, "자기소개"));
        }
        if (dto.getHeadline() != null) {
            member.setHeadline(checkOptionalText(dto.getHeadline(), HEADLINE_MAX_LENGTH, "한 줄 메시지"));
        }
        boolean departmentChanged = false;
        if (dto.getDepartment() != null) {
            // 목록에서 골랐으면 내 학교의 그 학과인지 확인하고 공식 이름으로, 아니면 직접 입력(이름만)
            SchoolDepartment picked = dto.getDepartmentId() == null ? null : schoolDepartmentService.pickable(member, dto.getDepartmentId());
            String department = picked != null ? picked.getDepartmentName() : checkOptionalText(dto.getDepartment(), DEPARTMENT_MAX_LENGTH, "학과");
            Long departmentId = picked != null ? picked.getSchoolDepartmentId() : null;
            departmentChanged = !Objects.equals(department, member.getDepartment()) || !Objects.equals(departmentId, member.getDepartmentId());
            member.setDepartment(department);
            member.setDepartmentId(departmentId);
        }

        // 비밀번호는 새 비밀번호를 보냈을 때만 변경, 현재 비밀번호 확인 필수
        if (dto.getPwd() != null && !dto.getPwd().isEmpty()) {
            if (dto.getCurrentPwd() == null || !passwordEncoder.matches(dto.getCurrentPwd(), member.getPwd())) {
                throw new MemberException("현재 비밀번호가 올바르지 않아요.");
            }
            checkPasswordRule(dto.getPwd());
            member.setPwd(passwordEncoder.encode(dto.getPwd()));
        }
        if (departmentChanged) timetableCatalogService.onDepartmentChanged(memberNo);

        return toResDto(member);
    }

    // 온보딩 닉네임 (한 번만. 이후 수정은 내 정보 수정). 검사는 내 정보 수정과 같음 (길이·중복·연락처 엄격 모드)
    @Override
    public MemberResDto enterName(Long memberNo, String name) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));

        if (member.getName() != null) {
            throw new MemberException("닉네임은 이미 정했어요. 프로필에서 바꿀 수 있어요.");
        }
        member.setName(checkName(name, memberNo));
        try {
            memberRepository.flush();
        } catch (DataIntegrityViolationException e) {      // 동시에 같은 닉네임
            throw new MemberException("이미 사용 중인 닉네임이에요.");
        }

        return toResDto(member);
    }

    // 온보딩 성별 (한 번만. 이미 있으면 관리자만 수정)
    @Override
    public MemberResDto enterGender(Long memberNo, String gender) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));

        if (member.getGender() != null) {
            throw new MemberException("성별은 이미 입력했어요. 바꾸려면 관리자에게 문의해 주세요.");
        }
        if (gender == null || !SIGNUP_GENDERS.contains(gender)) {
            throw new MemberException("성별을 선택해 주세요.");
        }
        member.setGender(gender);

        return toResDto(member);
    }

    // 미팅 첫 신청 때 생년월일 (한 번만, U5-2, SPEC 9-3). 만 14세 미만은 이용 정지(관리자 규칙과 같음) → 컨트롤러가 403으로 알림
    @Override
    public MemberResDto enterBirthDate(Long memberNo, LocalDate birthDate) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));
        if (member.getBirthDate() != null) {
            throw new MemberException("생년월일은 이미 입력했어요. 바꾸려면 관리자에게 문의해 주세요.");
        }
        checkBirthDate(birthDate);
        member.setBirthDate(birthDate);
        if (isUnderAge(birthDate) && !"ROLE_ADMIN".equals(member.getRole())) {
            member.setStatus(Member.STATUS_SUSPENDED);
            member.setStatusReason(Member.REASON_UNDER_AGE);
        }
        return toResDto(member);
    }

    // 내 취향 태그: 보낸 목록으로 교체 (최대 5개, 보이는 태그만 고를 수 있음, 숨긴 태그는 그대로 둠)
    @Override
    public MemberResDto updateMyTags(Long memberNo, List<Long> tagIds) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));

        if (tagIds == null || tagIds.size() > MAX_TAGS) {
            throw new MemberException("취향 태그는 최대 " + MAX_TAGS + "개까지 고를 수 있어요.");
        }
        if (tagIds.contains(null) || new HashSet<>(tagIds).size() != tagIds.size()) {
            throw new MemberException("같은 태그가 두 번 들어 있어요.");
        }
        List<TasteTag> tags = tasteTagRepository.findAllById(tagIds);
        if (tags.size() != tagIds.size() || tags.stream().anyMatch(t -> !t.isActive())) {
            throw new MemberException("고를 수 없는 태그가 있어요.");
        }

        memberTasteTagRepository.deleteActiveByMemberNo(memberNo);
        member.getMemberTasteTags().removeIf(mt -> mt.getTag().isActive());
        for (TasteTag tag : tags) {
            MemberTasteTag memberTag = new MemberTasteTag();
            memberTag.setMember(member);
            memberTag.setTag(tag);
            member.getMemberTasteTags().add(memberTasteTagRepository.save(memberTag));
        }

        return toResDto(member);
    }

    /**
     * 내 사진 저장 (최대 6장, 보낸 순서 = 표시 순서, 첫 번째 = 대표 사진)
     * 1. 모든 키를 먼저 검사 (내 임시 키 tmp/{내 회원번호}/... 또는 지금 내 사진 목록에 있는 키만) → 하나라도 틀리면 아무것도 바꾸지 않음
     * 2. 임시 키는 profile/{UUID}.jpg로 복사
     * 3. 사진 목록 교체, 빠진 사진과 복사 끝난 임시 원본은 커밋 후 S3에서 삭제 (legacy/는 다른 곳에서 안 쓸 때만)
     */
    @Override
    public MemberResDto updateMyPhotos(Long memberNo, List<String> keys) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));

        if (keys == null || keys.size() > MAX_PHOTOS) {
            throw new MemberException("사진은 최대 6장까지 올릴 수 있어요.");
        }
        if (new HashSet<>(keys).size() != keys.size()) {
            throw new MemberException("같은 사진이 두 번 들어 있어요.");
        }
        List<String> currentKeys = member.getPhotos().stream().map(MemberPhoto::getImageKey).toList();
        for (String key : keys) {
            if (!currentKeys.contains(key) && !s3FileService.isOwnTempKey(key, memberNo)) {
                throw new MemberException("올릴 수 없는 사진이에요.");
            }
        }

        // 임시 키 → 정식 경로
        List<String> finalKeys = new ArrayList<>();
        List<String> usedTempKeys = new ArrayList<>();
        for (String key : keys) {
            if (currentKeys.contains(key)) {
                finalKeys.add(key);
            } else {
                finalKeys.add(s3FileService.copyToFinal(key, "profile"));
                usedTempKeys.add(key);
            }
        }

        // 목록 교체 (즉시 삭제 후 추가)
        memberPhotoRepository.deleteByMemberNo(memberNo);
        member.getPhotos().clear();
        LocalDateTime now = LocalDateTime.now(clock);
        for (int i = 0; i < finalKeys.size(); i++) {
            MemberPhoto photo = new MemberPhoto();
            photo.setMember(member);
            photo.setImageKey(finalKeys.get(i));
            photo.setSortOrder(i);
            photo.setRegDate(now);
            member.getPhotos().add(memberPhotoRepository.save(photo));
        }

        // 대표 사진이 바뀌면 본인확인 처리 (검수 중 신청 취소, 승인 때 없던 사진이 대표면 관리자 확인 대기열, 배지는 유지)
        String oldMain = currentKeys.isEmpty() ? null : currentKeys.get(0);
        String newMain = finalKeys.isEmpty() ? null : finalKeys.get(0);
        // 본인확인이 꺼져 있으면(FeatureFlags) 아무것도 안 함
        if (!Objects.equals(oldMain, newMain) && featureFlags.identityVerification()) {
            identityVerificationService.onMainPhotoChanged(member, newMain);
        }

        // 빠진 사진, 복사 끝난 임시 원본은 커밋 후 삭제
        Set<String> kept = new HashSet<>(finalKeys);
        for (String removed : currentKeys) {
            if (!kept.contains(removed) && imageReferenceChecker.canDeleteMemberPhoto(removed, memberNo)) {
                s3FileService.deleteAfterCommit(removed);
            }
        }
        usedTempKeys.forEach(s3FileService::deleteAfterCommit);

        return toResDto(member);
    }

    @Override
    public void withdrawMyAccount(Long memberNo, String pwd) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));

        if (pwd == null || !passwordEncoder.matches(pwd, member.getPwd())) {
            throw new MemberException("비밀번호가 올바르지 않아요.");
        }

        withdraw(member);
    }

    @Override
    public List<MemberResDto> getAllMembers() {

        return memberRepository.findAll().stream().map(this::toResDto).toList();
    }

    @Override
    public void withdrawMemberByAdmin(Long adminNo, Long memberNo) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));

        if (memberNo.equals(adminNo)) {
            throw new MemberException("본인 계정은 강제 탈퇴할 수 없어요.");
        }

        withdraw(member);
    }

    /**
     * 탈퇴 = 익명화 (본인 탈퇴, 관리자 강제 탈퇴 공통)
     * - 회원 행은 남기고 개인정보를 지움: 아이디·닉네임은 withdrawn_<회원번호>, 이메일 NULL(재가입 가능),
     *   비밀번호는 아무도 모르는 값, 자기소개·성별·나이·생년월일·사진 NULL
     * - 게시글 삭제 (UNIV3 결정: 내 글·댓글 모두 삭제. 댓글 처리는 U3에서 댓글을 만들 때), 시간표 삭제 (U4-1)
     * - 약관 동의 기록은 남김(동의 증거), 탈퇴 1년 뒤 매일 정리 작업이 삭제 (U8 RetentionService)
     * - 차단(한 것·당한 것), 하루 사용 횟수 삭제 (U8). 남의 글에서 받은 익명 번호는 남김(번호 재사용 방지, 회원 행은 익명화됨)
     * - 그 이메일의 인증 기록 삭제
     * - 정지 상태에서 탈퇴하면 이메일 해시를 가입 차단 목록에 보관 (생년월일만 바꿔 재가입 방지)
     * - 사진(최대 6장)은 DB 커밋이 성공한 뒤 S3에서 삭제 (삭제 실패는 로그만 남기고 탈퇴는 완료)
     */
    private void withdraw(Member member) {
        if (Member.STATUS_WITHDRAWN.equals(member.getStatus())) {
            throw new MemberException("이미 탈퇴한 회원이에요.");
        }

        Long memberNo = member.getMemberNo();
        String email = member.getEmail();
        List<String> photoKeys = member.getPhotos().stream().map(MemberPhoto::getImageKey).toList();

        boardLikeService.onWithdraw(memberNo);             // 내 공감·조회 기록 (공감 수 다시 계산, U3-3)
        boardCommentService.onWithdraw(memberNo);          // 내 댓글 (답글 달린 건 "삭제된 댓글" 자리만, U3-2)
        boardRepository.deleteByMemberMemberNo(memberNo);  // 내 글 (그 글의 댓글은 DB에서 같이 삭제)
        memberBlockRepository.deleteInvolving(memberNo);         // 내가 한 차단·나를 차단한 기록 (U8)
        memberDailyUsageRepository.deleteOfMember(memberNo);     // 하루 사용 횟수 (U8)
        reportService.onWithdraw(memberNo);                // 내가 한 신고, 나에 대한 신고, 지워진 내 글·댓글의 신고 (U3-4)
        timetableService.onWithdraw(memberNo);             // 내 시간표 전부 (U4-1)
        gradeService.onWithdraw(memberNo);                 // 학점 계산기 설정 (U4-3, 성적은 시간표와 같이 삭제)
        memberPhotoRepository.deleteByMemberNo(memberNo);
        memberTasteTagRepository.deleteByMemberNo(memberNo);
        identityVerificationService.onWithdraw(member);

        if (email != null) {
            emailVerificationRepository.deleteByEmail(email.trim().toLowerCase(Locale.ROOT));
            if (Member.STATUS_SUSPENDED.equals(member.getStatus())) {
                blockedEmailService.block(email, member.getStatusReason());
            }
        }
        // 학교: 정지 상태로 탈퇴하면 학교 메일 해시도 차단 목록에 (같은 학교 메일로 다시 인증 불가), 학교 정보·학교 인증 코드 기록 삭제
        if (Member.STATUS_SUSPENDED.equals(member.getStatus())) {
            blockedEmailService.blockSchoolEmail(member.getSchoolEmailHash(), member.getStatusReason());
        }
        emailVerificationRepository.deleteByMemberNo(memberNo);
        schoolDomainRequestRepository.deleteByMemberNo(memberNo);
        member.setSchool(null);
        member.setSchoolVerifiedDate(null);
        member.setSchoolEmailHash(null);
        member.setDepartment(null);
        member.setDepartmentId(null);

        member.setId(Member.WITHDRAWN_PREFIX + memberNo);
        member.setName(Member.WITHDRAWN_PREFIX + memberNo);
        member.setEmail(null);
        member.setPwd(passwordEncoder.encode(UUID.randomUUID().toString()));
        member.setIntroduce(null);
        member.setHeadline(null);
        member.setGender(null);
        member.setBirthDate(null);
        member.setStatus(Member.STATUS_WITHDRAWN);
        member.setWithdrawDate(LocalDateTime.now(clock));

        // 사진은 커밋 후 S3에서 삭제 (legacy/는 다른 곳에서 안 쓸 때만, 삭제 실패는 로그만)
        for (String key : photoKeys) {
            if (imageReferenceChecker.canDeleteMemberPhoto(key, memberNo)) {
                s3FileService.deleteAfterCommit(key);
            }
        }
    }

    // 선택 글 항목 검사: 앞뒤 공백 제거, 글자 수, 연락처 형태. 비면 null
    private String checkOptionalText(String value, int maxLength, String label) {
        String text = value.strip();
        if (text.codePointCount(0, text.length()) > maxLength) {
            throw new MemberException(label + "는 " + maxLength + "자 이하로 입력해 주세요.");
        }
        checkNoContact(text);
        return text.isEmpty() ? null : text;
    }

    // 연락처 형태가 있으면 걸린 부분을 보여주며 거부
    private void checkNoContact(String text) {
        contactPatternChecker.findContact(text).ifPresent(found -> {
            throw new MemberException(ContactPatternChecker.rejectMessage(found));
        });
    }

    // 탈퇴 회원용 예약 접두어 (대소문자 무시)
    private boolean isReserved(String value) {
        return value.trim().toLowerCase(Locale.ROOT).startsWith(Member.WITHDRAWN_PREFIX);
    }

    @Override
    public MemberResDto updateMemberByAdmin(Long adminNo, Long memberNo, MemberAdminUpdateReqDto dto) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원을 찾을 수 없습니다."));

        if (Member.STATUS_WITHDRAWN.equals(member.getStatus())) {
            throw new MemberException("탈퇴한 회원은 수정할 수 없어요.");
        }

        if (dto.getGender() != null) {
            if (!ADMIN_GENDERS.contains(dto.getGender())) {
                throw new MemberException("성별은 MALE, FEMALE, OTHER 중 하나예요.");
            }
            member.setGender(dto.getGender());
        }

        if (dto.getBirthDate() != null) {
            checkBirthDate(dto.getBirthDate());
            member.setBirthDate(dto.getBirthDate());
        }

        if (dto.getStatus() != null) {
            if (!ADMIN_STATUSES.contains(dto.getStatus())) {
                throw new MemberException("상태는 ACTIVE 또는 SUSPENDED로만 바꿀 수 있어요.");
            }
            if (memberNo.equals(adminNo) && Member.STATUS_SUSPENDED.equals(dto.getStatus())) {
                throw new MemberException("본인 계정은 정지할 수 없어요.");
            }
            String reason = dto.getStatusReason() == null || dto.getStatusReason().isBlank()
                    ? Member.REASON_ADMIN : dto.getStatusReason().trim();
            if (reason.length() > STATUS_REASON_MAX_LENGTH) {
                throw new MemberException("정지 이유는 50자 이하로 입력해 주세요.");
            }
            member.setStatus(dto.getStatus());
            member.setStatusReason(Member.STATUS_ACTIVE.equals(dto.getStatus()) ? null : reason);
        }

        // 만 14세 미만은 항상 정지 (관리자도 해제 불가)
        if (isUnderAge(member.getBirthDate())) {
            if (Member.STATUS_ACTIVE.equals(dto.getStatus())) {
                throw new MemberException("만 14세 미만 회원은 정지를 해제할 수 없어요.");
            }
            member.setStatus(Member.STATUS_SUSPENDED);
            member.setStatusReason(Member.REASON_UNDER_AGE);
        }

        return toResDto(member);
    }

    // 비밀번호 규칙 (가입, 비밀번호 변경 공통)
    private void checkPasswordRule(String pwd) {
        if (pwd == null || !PASSWORD_RULE.matcher(pwd).matches()) {
            throw new MemberException("비밀번호는 8~64자로, 영문과 숫자를 모두 포함해 주세요. (공백·한글 제외)");
        }
    }

    // 닉네임 규칙: 앞뒤 공백 제거 후 2~10자, 중복 불가. memberNo가 있으면 본인은 중복에서 제외 (내 정보 수정)
    private String checkName(String name, Long memberNo) {
        String trimmed = name == null ? "" : name.trim();
        int length = trimmed.codePointCount(0, trimmed.length());
        if (length < NAME_MIN_LENGTH || length > NAME_MAX_LENGTH) {
            throw new MemberException("닉네임은 2~10자로 입력해 주세요.");
        }
        if (isReserved(trimmed)) {
            throw new MemberException("사용할 수 없는 닉네임이에요.");
        }
        checkNoContact(trimmed);
        boolean duplicated = memberNo == null
                ? memberRepository.existsByName(trimmed)
                : memberRepository.existsByNameAndMemberNoNot(trimmed, memberNo);
        if (duplicated) {
            throw new MemberException("이미 사용 중인 닉네임이에요.");
        }
        return trimmed;
    }

    // 생년월일 값 검사: 필수, 미래 날짜·1900년 이전 불가 (나이 제한은 isUnderAge로 따로)
    private void checkBirthDate(LocalDate birthDate) {
        if (birthDate == null) {
            throw new MemberException("생년월일을 입력해 주세요.");
        }
        if (birthDate.isAfter(LocalDate.now(clock)) || birthDate.getYear() < 1900) {
            throw new MemberException("생년월일이 올바르지 않아요.");
        }
    }

    // 만 14세 미만인지 (생년월일이 없으면 false)
    private boolean isUnderAge(LocalDate birthDate) {
        return birthDate != null && AgeUtil.age(birthDate, LocalDate.now(clock)) < MIN_SIGNUP_AGE;
    }

    private void saveAgreement(Member member, String type, String version, LocalDateTime now) {
        MemberAgreement agreement = new MemberAgreement();
        agreement.setMember(member);
        agreement.setAgreementType(type);
        agreement.setAgreementVersion(version);
        agreement.setAgreeDate(now);
        memberAgreementRepository.save(agreement);
    }

    // 회원 응답 DTO 생성 (사진 키 → 서명 URL)
    private MemberResDto toResDto(Member member) {
        List<String> verifiedKeys = member.getVerifiedPhotoKeyList();
        List<PhotoResDto> photos = member.getPhotos().stream()
                .map(p -> new PhotoResDto(p.getImageKey(), s3FileService.getUrl(p.getImageKey()), verifiedKeys.contains(p.getImageKey())))
                .toList();
        return new MemberResDto(member, photos);
    }
}
