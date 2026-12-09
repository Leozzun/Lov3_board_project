package web.mvc.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import web.mvc.dto.common.ErrorResDto;
import web.mvc.jwt.JWTFilter;
import web.mvc.jwt.JWTUtil;
import web.mvc.jwt.LoginFilter;
import web.mvc.repository.MemberRepository;

import java.util.List;

/**
 * Spring Security 설정
 * - 어떤 URL에 누가 접근 가능한지 설정
 * - JWT 필터 등록
 * - 비밀번호 암호화 Bean 등록
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final AuthenticationConfiguration authenticationConfiguration;
    private final JWTUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final MemberRepository memberRepository;

    // CORS 설정 Bean - HandlerMappingIntrospector 의존 제거
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Authorization"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    // BCrypt 비밀번호 암호화 Bean 등록 (MemberServiceImpl에서 주입받아 사용)
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // AuthenticationManager Bean 등록 (LoginFilter에서 사용)
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        // CORS 설정 (WebMvcConfig의 addCorsMappings를 참조)
        http.cors(Customizer.withDefaults());

        // CSRF 비활성화 (REST API + JWT 방식에서는 불필요)
        http.csrf(csrf -> csrf.disable());

        // 폼 로그인, 기본 로그인 비활성화 (JWT 사용)
        http.formLogin(form -> form.disable());
        http.httpBasic(basic -> basic.disable());

        // ===== URL별 접근 권한 설정 =====
        http.authorizeHttpRequests(auth -> auth
                // Spring Boot 기본 에러 핸들러 - error dispatch 시 anonymous 접근 허용
                .requestMatchers("/error").permitAll()

                // 회원가입, ID중복확인 - 누구나 가능
                .requestMatchers(HttpMethod.POST, "/members").permitAll()
                .requestMatchers(HttpMethod.GET, "/members/check").permitAll()

                // 활동 지역 목록 - 누구나 가능 (가입 화면)
                .requestMatchers(HttpMethod.GET, "/regions").permitAll()
                .requestMatchers(HttpMethod.GET, "/tags").permitAll()
                // 켜고 꺼진 기능 목록 (FeatureController)
                .requestMatchers(HttpMethod.GET, "/features").permitAll()
                // 가입 화면: 메일 도메인 → 학교 이름 (SchoolLookupController, IP당 분당 제한)
                .requestMatchers(HttpMethod.GET, "/schools/lookup").permitAll()
                // 가입 화면: 우리 학교 추가 요청 (IP당 하루 제한)
                .requestMatchers(HttpMethod.POST, "/schools/requests").permitAll()

                // 이메일 인증 코드 발송·확인 - 누구나 가능 (가입 전 단계)
                .requestMatchers(HttpMethod.POST, "/members/email-verifications", "/members/email-verifications/verify").permitAll()

                // 게시글 조회·검색·내 게시글 - 로그인 필요 (UNIV3: 비로그인은 시작 페이지만, 2026-12-09). 아래 anyRequest().authenticated()가 처리
                .requestMatchers(HttpMethod.GET, "/boards", "/boards/**").authenticated()

                // 장소 조회 - 누구나 가능
                // 장소 상세 Google 정보는 로그인 회원만 (아래 /places/** permitAll보다 먼저)
                .requestMatchers(HttpMethod.GET, "/places/*/google").authenticated()
                // 장소 목록·검색은 관리자 전용 (UNIV3 U1: 사용자 장소 탭 삭제. 장소 하나 조회는 과팅 모임 장소 표시에 쓰려고 공개 유지)
                .requestMatchers(HttpMethod.GET, "/places").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/places/search").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/places/**").permitAll()

                // 장소 관리 (추가/수정/삭제) - ADMIN만 가능
                .requestMatchers(HttpMethod.POST, "/places").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/places/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/places/**").hasRole("ADMIN")

                // 관리자 기능 - ADMIN만 가능 (HttpMethod 명시: Spring Security 6 MvcRequestMatcher 버그 우회)
                .requestMatchers(HttpMethod.GET, "/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/admin/**").hasRole("ADMIN")

                // 나머지 모든 요청 - 로그인 필요
                .anyRequest().authenticated()
        );

        // 세션 사용 안 함 (JWT는 Stateless)
        http.sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        // 401 vs 403 명확히 구분: 토큰 없음 → 401, 권한 부족 → 403
        http.exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, e) -> {
                    response.setStatus(401);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write(objectMapper.writeValueAsString(
                            new ErrorResDto(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.", request)));
                })
                .accessDeniedHandler((request, response, e) -> {
                    response.setStatus(403);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write(objectMapper.writeValueAsString(
                            new ErrorResDto(HttpStatus.FORBIDDEN, "권한이 없습니다.", request)));
                })
        );

        // LoginFilter: POST /login 처리 (JWT 발급)
        LoginFilter loginFilter = new LoginFilter(
                authenticationManager(authenticationConfiguration), jwtUtil);
        loginFilter.setFilterProcessesUrl("/login");

        // 필터 순서: JWTFilter → LoginFilter
        http.addFilterBefore(new JWTFilter(jwtUtil, objectMapper, memberRepository), LoginFilter.class);
        http.addFilterAt(loginFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
