package com.safetylog.dev;

import com.safetylog.entity.*;
import com.safetylog.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 개발용 샘플 데이터: 내 컴퓨터에서 서버를 켜자마자 로그인해 보고 화면을 눌러 볼 수 있게 만듦
// (실제로 넣는 것은 dev 프로필에서만 도는 DevDataRunner가 DB가 비어 있을 때 한 번 실행)
@Component
public class DevData {

    // 샘플 계정 이메일 (README에 적어 둠)
    public static final String ADMIN_EMAIL = "admin@safetylog.dev";
    public static final String INSPECTOR_EMAIL = "inspector@safetylog.dev";
    public static final String PARTNER_EMAIL = "partner@safetylog.dev";
    public static final String CRANE_EMAIL = "crane@safetylog.dev";

    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final SiteRepository siteRepository;
    private final ZoneRepository zoneRepository;
    private final EquipmentTypeRepository typeRepository;
    private final EquipmentRepository equipmentRepository;
    private final ChecklistTemplateRepository templateRepository;
    private final InspectionRepository inspectionRepository;
    private final CorrectiveActionRepository actionRepository;
    private final ActionHistoryRepository historyRepository;
    // 비밀번호 암호화 (로그인과 같은 BCrypt)
    private final PasswordEncoder passwordEncoder;
    // 서버 시계
    private final Clock clock;
    // 샘플 계정 공통 비밀번호 (개발용, 환경변수 DEV_SEED_PASSWORD로 바꿀 수 있음)
    private final String password;

    public DevData(CompanyRepository companyRepository, UserRepository userRepository, SiteRepository siteRepository,
                   ZoneRepository zoneRepository, EquipmentTypeRepository typeRepository,
                   EquipmentRepository equipmentRepository, ChecklistTemplateRepository templateRepository,
                   InspectionRepository inspectionRepository, CorrectiveActionRepository actionRepository,
                   ActionHistoryRepository historyRepository, PasswordEncoder passwordEncoder, Clock clock,
                   @Value("${app.dev-seed.password:dev1234!}") String password) {
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.siteRepository = siteRepository;
        this.zoneRepository = zoneRepository;
        this.typeRepository = typeRepository;
        this.equipmentRepository = equipmentRepository;
        this.templateRepository = templateRepository;
        this.inspectionRepository = inspectionRepository;
        this.actionRepository = actionRepository;
        this.historyRepository = historyRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.password = password;
    }

    // 샘플 데이터 넣기 (중간에 실패하면 전부 되돌림)
    @Transactional
    public void seed() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        // 비밀번호는 한 번만 암호화해서 네 계정에 같이 씀
        String encoded = passwordEncoder.encode(password);

        // 회사: 원청 1곳, 협력사 2곳
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company rental = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        Company crane = companyRepository.save(new Company("가상 고소장비", CompanyType.CONTRACTOR));

        // 계정: 역할마다 하나씩
        userRepository.save(new User("김관리", ADMIN_EMAIL, encoded, Role.ADMIN, prime));
        User inspector = userRepository.save(new User("이점검", INSPECTOR_EMAIL, encoded, Role.INSPECTOR, prime));
        userRepository.save(new User("박임대", PARTNER_EMAIL, encoded, Role.CONTRACTOR, rental));
        userRepository.save(new User("최고소", CRANE_EMAIL, encoded, Role.CONTRACTOR, crane));

        // 사업장과 구역
        Site site = siteRepository.save(new Site(prime, "인천 1공장", "인천광역시 가상구 샘플로 1"));
        zoneRepository.save(new Zone(site, "자재 창고"));
        zoneRepository.save(new Zone(site, "출하장"));
        zoneRepository.save(new Zone(site, "생산 라인 A"));

        // 장비 종류와 점검표 (지게차: 반입·일일·주간, 고소작업대: 일일, 구역: 일일)
        EquipmentType forklift = typeRepository.save(new EquipmentType("지게차"));
        EquipmentType lift = typeRepository.save(new EquipmentType("고소작업대"));
        templateRepository.save(ChecklistTemplate.create("지게차 반입 점검", InspectionTarget.EQUIPMENT, forklift,
                InspectionCycle.ENTRY, List.of("등록증·보험 확인", "정기검사 유효", "전조등·후진 경보음")));
        ChecklistTemplate forkliftDaily = templateRepository.save(ChecklistTemplate.create("지게차 일일 점검",
                InspectionTarget.EQUIPMENT, forklift, InspectionCycle.DAILY,
                List.of("브레이크 작동", "경음기 작동", "포크 균열·변형", "타이어 상태")));
        templateRepository.save(ChecklistTemplate.create("지게차 주간 점검", InspectionTarget.EQUIPMENT, forklift,
                InspectionCycle.WEEKLY, List.of("유압유 누유", "체인 장력", "헤드가드 고정")));
        templateRepository.save(ChecklistTemplate.create("고소작업대 일일 점검", InspectionTarget.EQUIPMENT, lift,
                InspectionCycle.DAILY, List.of("과상승 방지장치", "비상 정지 버튼", "작업대 난간")));
        templateRepository.save(ChecklistTemplate.create("구역 일일 점검", InspectionTarget.ZONE, null,
                InspectionCycle.DAILY, List.of("통로 확보", "소화기 위치·압력", "적재물 붕괴 위험")));

        // 장비: 사용 가능 3대, 반입 대기 1대(반입 점검 해 보기용), 고소작업대 1대
        Equipment fl1 = available(new Equipment(site, forklift, "FL-001", "가상 2.5톤", rental, today.plusMonths(6)));
        Equipment fl2 = available(new Equipment(site, forklift, "FL-002", "가상 2.5톤", rental, today.plusDays(20)));
        available(new Equipment(site, forklift, "FL-003", "가상 3톤", rental, today.plusMonths(10)));
        equipmentRepository.save(new Equipment(site, forklift, "FL-004", "가상 3톤", rental, today.plusYears(1)));
        available(new Equipment(site, lift, "AWP-001", "가상 시저형", crane, today.plusMonths(3)));
        // 협력사가 올린 등록 신청 1건 (원청 계정으로 승인·반려를 눌러 볼 수 있게)
        equipmentRepository.save(Equipment.requested(site, forklift, "FL-005", "가상 2.5톤", rental, today.plusMonths(8)));

        // 어제 FL-002 일일 점검에서 브레이크·경음기 불량 → 사용 중지
        // 브레이크는 이미 반입 회사에 할당된 조치(요청), 경음기는 미할당 (원청이 할당해 볼 수 있게)
        LocalDateTime yesterday = now.minusDays(1);
        Inspection failed = inspectionRepository.save(Inspection.ofEquipment(fl2, forkliftDaily, inspector, yesterday,
                List.of(new Inspection.AnswerInput(1, false, "브레이크 밀림", null),
                        new Inspection.AnswerInput(2, false, "경음기 소리 작음", null),
                        new Inspection.AnswerInput(3, true, null, null),
                        new Inspection.AnswerInput(4, true, null, null)), "운전자에게 사용 중지 안내"));
        fl2.changeStatus(EquipmentStatus.SUSPENDED);
        CorrectiveAction action = actionRepository.save(CorrectiveAction.request(failed.getAnswers().get(0), fl2,
                today.plusDays(2), yesterday));
        historyRepository.save(action.createdHistory(inspector, yesterday));
        CorrectiveAction unassigned = actionRepository.save(
                CorrectiveAction.unassigned(failed.getAnswers().get(1), fl2, yesterday));
        historyRepository.save(unassigned.createdHistory(inspector, yesterday));

        // 어제 FL-001은 모두 양호 (오늘 것은 비워 둬서 직접 점검해 보기)
        inspectionRepository.save(Inspection.ofEquipment(fl1, forkliftDaily, inspector, yesterday,
                List.of(new Inspection.AnswerInput(1, true, null, null),
                        new Inspection.AnswerInput(2, true, null, null),
                        new Inspection.AnswerInput(3, true, null, null),
                        new Inspection.AnswerInput(4, true, null, null)), null));
    }

    // 반입 점검을 통과한 것으로 보고 사용 가능 상태로 저장
    private Equipment available(Equipment equipment) {
        equipment.changeStatus(EquipmentStatus.AVAILABLE);
        return equipmentRepository.save(equipment);
    }
}
