package web.mvc.jwt;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import web.mvc.domain.Member;
import web.mvc.dto.common.ErrorResDto;
import web.mvc.repository.MemberRepository;
import web.mvc.security.CustomMemberDetails;

import java.io.IOException;
import java.util.Set;

/**
 * JWT 검증 필터
 * 모든 요청마다 한 번 실행되어 Authorization 헤더의 JWT 토큰을 검증
 *
 * 동작 흐름:
 * 1. 요청 헤더에서 "Authorization: Bearer {token}" 추출
 * 2. 토큰 유효성 검사 (서명, 만료 여부) - 실패하면 401 JSON 응답
 * 3. 토큰의 회원번호로 DB에서 회원 조회 → 없거나 정지·탈퇴면 401 (토큰이 만료 전이어도 바로 막음)
 * 4. 닉네임을 아직 정하지 않은 회원(가입 직후)은 조회(GET)만 허용, 나머지는 403 (닉네임·성별 입력·탈퇴 API는 예외)
 *    학교 인증 전 일반 회원(학교 메일 가입 전 계정)은 학교 인증·내 정보·온보딩 필수 단계·탈퇴만 허용, 나머지는 403 (2026-12-09)
 * 5. DB의 회원 정보로 SecurityContext에 저장 (권한도 DB 기준)
 * 6. 이후 컨트롤러에서 @AuthenticationPrincipal로 회원 정보 사용 가능
 */
@RequiredArgsConstructor
public class JWTFilter extends OncePerRequestFilter {

    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");
    private static final String NAME_ENTRY_URI = "/members/my/name";
    private static final String GENDER_ENTRY_URI = "/members/my/gender";
    private static final String WITHDRAW_URI = "/members/my/withdraw";
    // 학교 인증 전에 쓸 수 있는 API (로그아웃은 화면에서 토큰만 지움). 누구나 쓰는 공개 API도 토큰을 붙여 보낼 수 있어서 포함
    private static final Set<String> BEFORE_SCHOOL_URIS = Set.of(
            NAME_ENTRY_URI, GENDER_ENTRY_URI, WITHDRAW_URI,
            "/features", "/schools/lookup", "/schools/requests", "/regions", "/tags", "/error");
    private static final String MY_INFO_URI = "/members/my";
    private static final String SCHOOL_URI_PREFIX = "/members/my/school";

    private final JWTUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final MemberRepository memberRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        // 1. Authorization 헤더 추출
        String authorization = request.getHeader("Authorization");

        // 헤더가 없거나 "Bearer "로 시작하지 않으면 다음 필터로 통과
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        // 2. "Bearer " 제거 → 순수 토큰 추출
        String token = authorization.substring("Bearer ".length());

        Long memberNo;
        try {
            // 토큰 만료 확인 (서명이 틀리거나 만료·손상된 토큰은 파싱 단계에서 JwtException 발생)
            if (jwtUtil.isExpired(token)) {
                writeError(request, response, HttpStatus.UNAUTHORIZED, "로그인이 만료되었거나 올바르지 않습니다. 다시 로그인해 주세요.");
                return;
            }
            memberNo = jwtUtil.getMemberNo(token);
        } catch (JwtException | IllegalArgumentException e) {
            writeError(request, response, HttpStatus.UNAUTHORIZED, "로그인이 만료되었거나 올바르지 않습니다. 다시 로그인해 주세요.");
            return;
        }

        // 3. DB에서 회원 상태 확인
        Member member = memberNo == null ? null : memberRepository.findById(memberNo).orElse(null);
        if (member == null) {
            writeError(request, response, HttpStatus.UNAUTHORIZED, "로그인 정보를 찾을 수 없어요. 다시 로그인해 주세요.");
            return;
        }
        if (Member.STATUS_SUSPENDED.equals(member.getStatus())) {
            writeError(request, response, HttpStatus.UNAUTHORIZED, "이용이 정지된 계정이에요. 관리자에게 문의해 주세요.");
            return;
        }
        if (Member.STATUS_WITHDRAWN.equals(member.getStatus())) {
            writeError(request, response, HttpStatus.UNAUTHORIZED, "탈퇴한 계정이에요.");
            return;
        }

        // 4. 닉네임 미입력 회원은 조회만 가능 (닉네임·성별 입력, 탈퇴는 허용)
        if (member.isNameRequired()
                && !READ_METHODS.contains(request.getMethod())
                && !isOnboardingEntry(request)
                && !isWithdraw(request)) {
            writeError(request, response, HttpStatus.FORBIDDEN, "닉네임을 먼저 정해 주세요.");
            return;
        }

        // 학교 인증 전 일반 회원은 학교 인증부터 (관리자 예외)
        if (!"ROLE_ADMIN".equals(member.getRole()) && !member.isSchoolVerified() && !isAllowedBeforeSchool(request)) {
            writeError(request, response, HttpStatus.FORBIDDEN, "학교 인증을 먼저 해 주세요.");
            return;
        }

        // 5. SecurityContext에 인증 정보 저장
        CustomMemberDetails memberDetails = new CustomMemberDetails(member);
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(memberDetails, null, memberDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authToken);

        // 6. 다음 필터로 진행
        filterChain.doFilter(request, response);
    }

    private boolean isOnboardingEntry(HttpServletRequest request) {
        return "PUT".equals(request.getMethod())
                && (NAME_ENTRY_URI.equals(request.getRequestURI()) || GENDER_ENTRY_URI.equals(request.getRequestURI()));
    }

    private boolean isAllowedBeforeSchool(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (MY_INFO_URI.equals(uri)) return "GET".equals(request.getMethod());     // 내 정보는 보기만
        return BEFORE_SCHOOL_URIS.contains(uri) || uri.equals(SCHOOL_URI_PREFIX) || uri.startsWith(SCHOOL_URI_PREFIX + "/");
    }

    private boolean isWithdraw(HttpServletRequest request) {
        return "POST".equals(request.getMethod()) && WITHDRAW_URI.equals(request.getRequestURI());
    }

    // 401(토큰 문제·정지): 프론트는 401이면 토큰을 지우고 로그인 화면으로 이동 / 403(닉네임 미입력·학교 인증 전)
    private void writeError(HttpServletRequest request, HttpServletResponse response,
                            HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(new ErrorResDto(status, message, request)));
    }
}
