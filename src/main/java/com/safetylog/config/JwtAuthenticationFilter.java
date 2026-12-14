package com.safetylog.config;

import com.safetylog.security.LoginUser;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.util.List;
import com.safetylog.exception.ErrorCode;
import com.safetylog.service.JwtService;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    // 토큰 검증 실패 이유를 SecurityConfig(인증 실패 처리기)에 전달할 때 쓰는 요청 속성 이름
    public static final String JWT_ERROR_ATTRIBUTE = "jwtError";

    // System.out.println 대신 사용하는 로거 (레벨별로 켜고 끌 수 있고, 시간·클래스 정보가 함께 찍힘)
    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        // 요청 헤더에서 Authorization 값 꺼내기 (예: "Bearer eyJ...")
        String header = request.getHeader("Authorization");

        // 모든 요청마다 찍히는 개발용 로그라 debug 레벨로 기록 (기본 설정에서는 보이지 않음)
        log.debug("[JWT] 요청 경로: {}, Authorization 헤더 존재: {}", request.getRequestURI(), header != null);

        // "Bearer "로 시작하는 헤더가 있을 때만 토큰 검증
        if (header != null && header.startsWith("Bearer ")) {
            // "Bearer " 7글자를 잘라내고 토큰 부분만 남김
            String token = header.substring(7);

            try {
                // 토큰의 서명·만료를 검증하고 로그인 사용자 정보(ID·역할·회사) 꺼내기 (문제가 있으면 예외 발생)
                LoginUser loginUser = jwtService.parse(token);
                log.debug("[JWT] 토큰 검증 성공, userId: {}, role: {}", loginUser.id(), loginUser.role());

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                // 컨트롤러에서 @AuthenticationPrincipal LoginUser 로 받을 수 있게 principal에 담음
                                loginUser,
                                null,
                                // 역할을 스프링 시큐리티 권한으로 등록 (ROLE_ADMIN 등 → hasRole("ADMIN")으로 검사)
                                List.of(new SimpleGrantedAuthority("ROLE_" + loginUser.role().name()))
                        );

                authentication.setDetails(
                        new WebAuthenticationDetailsSource()
                                .buildDetails(request)
                );

                SecurityContextHolder.getContext()
                        .setAuthentication(authentication);

            } catch (ExpiredJwtException e) {
                // 유효 시간이 지난 토큰: 만료라는 표시를 요청에 남겨 401 응답에서 "로그인 만료" 메시지를 보낼 수 있게 함
                log.debug("[JWT] 만료된 토큰: {}", e.getMessage());
                request.setAttribute(JWT_ERROR_ATTRIBUTE, ErrorCode.TOKEN_EXPIRED);
                // 인증 정보 비우기 → 보호된 API라면 401로 처리됨
                SecurityContextHolder.clearContext();

            } catch (JwtException | IllegalArgumentException e) {
                // 위조·손상된 토큰: 원인만 로그로 남기고 인증 정보 비우기 (응답은 기본 UNAUTHORIZED)
                log.debug("[JWT] 토큰 검증 실패: {} - {}", e.getClass().getSimpleName(), e.getMessage());
                SecurityContextHolder.clearContext();
            }
        }

        // 다음 필터(또는 컨트롤러)로 요청을 넘김
        filterChain.doFilter(request, response);
    }
}
