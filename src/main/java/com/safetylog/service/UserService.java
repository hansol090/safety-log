package com.safetylog.service;

import com.safetylog.dto.LoginRequest;
import com.safetylog.dto.LoginResponse;
import com.safetylog.entity.User;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

// 로그인 처리 (계정 생성은 관리자 기능에서 따로 만듦)
@Service
public class UserService {

    // 사용자 조회
    private final UserRepository userRepository;
    // BCrypt 비밀번호 비교
    private final PasswordEncoder passwordEncoder;
    // 액세스 토큰 발급
    private final JwtService jwtService;
    // 로그인 연속 실패 시 잠시 막는 장치
    private final LoginAttemptLimiter loginAttemptLimiter;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            LoginAttemptLimiter loginAttemptLimiter) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginAttemptLimiter = loginAttemptLimiter;
    }

    // 로그인: 이메일·비밀번호 확인 후 액세스 토큰과 사용자 정보 반환
    // readOnly 트랜잭션 안이라 지연 로딩인 소속 회사 이름도 꺼낼 수 있음
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {

        // 이메일 정규화 (Test@a.com 과 test@a.com 을 같은 계정·같은 실패 횟수로 취급)
        String email = normalizeEmail(request.email());

        // 연속 실패로 잠긴 이메일이면 비밀번호를 확인하기 전에 429(LOGIN_LOCKED)로 막음
        loginAttemptLimiter.checkAllowed(email);

        // 회원 조회 (없으면 null)
        User user = userRepository.findByEmail(email).orElse(null);

        // 회원이 없거나 비밀번호가 틀려도 같은 401 에러 → 어느 쪽이 틀렸는지 알려주지 않아 계정 존재 여부를 숨김
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            // 없는 이메일도 똑같이 실패로 셈
            loginAttemptLimiter.recordFailure(email);
            throw new CustomException(ErrorCode.INVALID_CREDENTIALS);
        }

        // 로그인 성공: 그동안의 실패 횟수 초기화
        loginAttemptLimiter.recordSuccess(email);

        // 역할·회사가 담긴 액세스 토큰 발급
        String token = jwtService.generateToken(user);

        // 화면에 보여줄 정보와 토큰 반환
        return new LoginResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getCompany().getId(),
                user.getCompany().getName(),
                token
        );
    }

    // 이메일 정규화: 앞뒤 공백 제거 + 소문자 변환 (Locale.ROOT로 OS 언어 설정에 따라 결과가 달라지는 것을 방지)
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
