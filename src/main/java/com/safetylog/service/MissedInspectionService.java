package com.safetylog.service;

import com.safetylog.dto.ActiveTemplateKey;
import com.safetylog.dto.DoneInspection;
import com.safetylog.entity.*;
import com.safetylog.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

// 미점검 알림: 오늘 일일 점검을 안 한 장비·구역을 사업장별로 모아 원청과 해당 협력사에 알림을 만듦
@Service
public class MissedInspectionService {

    // 알림 내용에 이름을 나열할 최대 개수 (넘으면 "외 N개")
    private static final int MAX_NAMES = 20;

    // 장비 저장소
    private final EquipmentRepository equipmentRepository;
    // 구역 저장소
    private final ZoneRepository zoneRepository;
    // 점검표 저장소
    private final ChecklistTemplateRepository templateRepository;
    // 점검 기록 저장소
    private final InspectionRepository inspectionRepository;
    // 사용자 저장소 (받는 사람)
    private final UserRepository userRepository;
    // 알림 저장소
    private final NotificationRepository notificationRepository;
    // 서버 시계
    private final Clock clock;

    public MissedInspectionService(EquipmentRepository equipmentRepository, ZoneRepository zoneRepository,
                                   ChecklistTemplateRepository templateRepository,
                                   InspectionRepository inspectionRepository, UserRepository userRepository,
                                   NotificationRepository notificationRepository, Clock clock) {
        this.equipmentRepository = equipmentRepository;
        this.zoneRepository = zoneRepository;
        this.templateRepository = templateRepository;
        this.inspectionRepository = inspectionRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    // 오늘 일일 점검 미실시 알림 만들기 (이미 보낸 사람에게는 다시 안 만듦), 만든 알림 수를 돌려줌
    @Transactional
    public int notifyDailyMissed() {
        LocalDateTime now = LocalDateTime.now(clock);
        String periodKey = PeriodKey.of(InspectionCycle.DAILY, now.toLocalDate());

        // 1) 사업장별 미점검 장비 (대시보드와 같은 계산: 사용 가능 + 일일 점검표가 있는 종류 + 오늘 기록 없음)
        Map<Long, List<Equipment>> missingEquipment = missingEquipmentBySite(periodKey);
        // 2) 사업장별 미점검 구역 (사용 중인 구역 일일 점검표가 있을 때만)
        Map<Long, List<Zone>> missingZones = missingZonesBySite(periodKey);

        // 미점검이 하나라도 있는 사업장
        Map<Long, Site> sites = new LinkedHashMap<>();
        missingEquipment.values().forEach(list -> list.forEach(e -> sites.putIfAbsent(e.getSite().getId(), e.getSite())));
        missingZones.values().forEach(list -> list.forEach(z -> sites.putIfAbsent(z.getSite().getId(), z.getSite())));
        if (sites.isEmpty()) {
            return 0;
        }

        // 받는 사람 후보: 사업장 원청 회사 + 미점검 장비를 반입한 협력사 (쿼리 한 번)
        Set<Long> companyIds = new HashSet<>();
        sites.values().forEach(s -> companyIds.add(s.getCompany().getId()));
        missingEquipment.values().forEach(list -> list.forEach(e -> companyIds.add(e.getOwnerCompany().getId())));
        Map<Long, List<User>> usersByCompany = userRepository.findByCompanyIdIn(companyIds).stream()
                .collect(Collectors.groupingBy(u -> u.getCompany().getId()));

        int created = 0;
        for (Site site : sites.values()) {
            List<Equipment> equipment = missingEquipment.getOrDefault(site.getId(), List.of());
            List<Zone> zones = missingZones.getOrDefault(site.getId(), List.of());

            // 원청(관리자·점검자): 사업장 전체 미점검 장비와 구역
            String primeTitle = "[" + site.getName() + "] 오늘 일일 점검 미실시: " + countText(equipment.size(), zones.size());
            String primeMessage = primeMessage(equipment, zones);
            for (User user : usersByCompany.getOrDefault(site.getCompany().getId(), List.of())) {
                if (user.getRole() != Role.CONTRACTOR) {
                    created += save(user, site, periodKey, primeTitle, primeMessage, now);
                }
            }

            // 협력사: 자기 회사 장비만
            Map<Long, List<Equipment>> byOwner = equipment.stream()
                    .collect(Collectors.groupingBy(e -> e.getOwnerCompany().getId(), LinkedHashMap::new,
                            Collectors.toList()));
            for (Map.Entry<Long, List<Equipment>> entry : byOwner.entrySet()) {
                List<Equipment> own = entry.getValue();
                String title = "[" + site.getName() + "] 오늘 일일 점검 미실시: 우리 회사 장비 " + own.size() + "대";
                String message = "장비: " + names(own.stream().map(Equipment::getManageNo).toList());
                for (User user : usersByCompany.getOrDefault(entry.getKey(), List.of())) {
                    if (user.getRole() == Role.CONTRACTOR) {
                        created += save(user, site, periodKey, title, message, now);
                    }
                }
            }
        }
        return created;
    }

    // 사업장 ID → 오늘 일일 점검을 안 한 장비
    private Map<Long, List<Equipment>> missingEquipmentBySite(String periodKey) {
        List<Equipment> all = equipmentRepository.findForDashboard(null, null, EquipmentStatus.REMOVED);
        Set<ActiveTemplateKey> activeTemplates = new HashSet<>(templateRepository.findActiveEquipmentKeys());
        Set<DoneInspection> done = new HashSet<>(inspectionRepository.findDone(
                List.of(InspectionCycle.DAILY), List.of(periodKey)));
        // 대시보드 계산(InspectionProgress)을 그대로 써서 두 화면의 숫자가 다르지 않게
        List<InspectionProgress.Target> targets = all.stream()
                .map(e -> new InspectionProgress.Target(e.getId(), e.getType().getId(), e.getManageNo(),
                        e.getType().getName(), e.getOwnerCompany().getName(), e.getStatus()))
                .toList();
        Set<Long> missingIds = InspectionProgress.of(InspectionCycle.DAILY, periodKey, targets, activeTemplates, done)
                .missing().stream().map(InspectionProgress.Missing::equipmentId).collect(Collectors.toSet());
        return all.stream()
                .filter(e -> missingIds.contains(e.getId()))
                .sorted(Comparator.comparing(Equipment::getManageNo))
                .collect(Collectors.groupingBy(e -> e.getSite().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    // 사업장 ID → 오늘 일일 점검을 안 한 구역 (구역 일일 점검표가 없으면 비어 있음)
    private Map<Long, List<Zone>> missingZonesBySite(String periodKey) {
        if (!templateRepository.existsByTargetAndCycleAndActiveTrue(InspectionTarget.ZONE, InspectionCycle.DAILY)) {
            return Map.of();
        }
        Set<Long> done = new HashSet<>(inspectionRepository.findDoneZoneIds(InspectionCycle.DAILY, periodKey));
        return zoneRepository.findAllWithSite().stream()
                .filter(z -> !done.contains(z.getId()))
                .collect(Collectors.groupingBy(z -> z.getSite().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    // 알림 저장 (이미 있으면 건너뜀), 만들었으면 1
    private int save(User user, Site site, String periodKey, String title, String message, LocalDateTime now) {
        if (notificationRepository.existsByUserIdAndTypeAndSiteIdAndPeriodKey(user.getId(),
                NotificationType.MISSED_INSPECTION, site.getId(), periodKey)) {
            return 0;
        }
        notificationRepository.save(new Notification(user, NotificationType.MISSED_INSPECTION, site, periodKey,
                title, message, now));
        return 1;
    }

    // "장비 2대, 구역 1곳" (0인 쪽은 뺌)
    private static String countText(int equipment, int zones) {
        List<String> parts = new ArrayList<>();
        if (equipment > 0) {
            parts.add("장비 " + equipment + "대");
        }
        if (zones > 0) {
            parts.add("구역 " + zones + "곳");
        }
        return String.join(", ", parts);
    }

    // 원청용 내용: 장비(반입 회사)와 구역 목록
    private static String primeMessage(List<Equipment> equipment, List<Zone> zones) {
        List<String> lines = new ArrayList<>();
        if (!equipment.isEmpty()) {
            lines.add("장비: " + names(equipment.stream()
                    .map(e -> e.getManageNo() + "(" + e.getOwnerCompany().getName() + ")").toList()));
        }
        if (!zones.isEmpty()) {
            lines.add("구역: " + names(zones.stream().map(Zone::getName).toList()));
        }
        return String.join("\n", lines);
    }

    // 이름 나열 (너무 많으면 앞 20개 + "외 N개")
    static String names(List<String> names) {
        if (names.size() <= MAX_NAMES) {
            return String.join(", ", names);
        }
        return String.join(", ", names.subList(0, MAX_NAMES)) + " 외 " + (names.size() - MAX_NAMES) + "개";
    }
}
