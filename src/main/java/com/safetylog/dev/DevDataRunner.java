package com.safetylog.dev;

import com.safetylog.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

// dev 프로필(내 컴퓨터)에서만 서버가 뜬 직후 한 번 실행: DB에 사용자가 하나도 없을 때만 샘플 데이터를 넣음
// prod(운영 서버)에서는 이 클래스가 아예 빈으로 만들어지지 않음
@Component
@Profile("dev")
public class DevDataRunner implements ApplicationRunner {

    // 실행 결과 로그
    private static final Logger log = LoggerFactory.getLogger(DevDataRunner.class);

    // 샘플 데이터
    private final DevData devData;
    // 사용자 수 확인용
    private final UserRepository userRepository;

    public DevDataRunner(DevData devData, UserRepository userRepository) {
        this.devData = devData;
        this.userRepository = userRepository;
    }

    // 이미 데이터가 있으면 건드리지 않음 (서버를 다시 켜도 중복으로 들어가지 않게)
    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            log.info("이미 데이터가 있어서 샘플 데이터를 넣지 않았어요.");
            return;
        }
        devData.seed();
        log.info("샘플 데이터를 넣었어요. 로그인: {} 외 3개 계정 (비밀번호는 README 참고)", DevData.ADMIN_EMAIL);
    }
}
