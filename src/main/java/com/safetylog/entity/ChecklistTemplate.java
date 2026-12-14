package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 점검표: 대상(구역/장비 종류)과 주기(반입/일일/주간/월간)별 점검 항목 묶음
// 항목을 고칠 때는 이전 점검표를 사용 중지하고 새로 만듦 → 이미 끝난 점검 기록의 항목이 바뀌지 않음
@Entity
@Table(name = "checklist_templates")
public class ChecklistTemplate {

    // 점검표 ID
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 점검표 이름
    @Column(nullable = false, length = 100)
    private String name;

    // 점검 대상
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InspectionTarget target;

    // 장비 점검표일 때 장비 종류 (구역 점검표는 null)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_type_id")
    private EquipmentType equipmentType;

    // 주기
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InspectionCycle cycle;

    // 사용 중 여부
    @Column(nullable = false)
    private boolean active;

    // 등록 시각
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // 점검 항목 (점검표와 함께 저장·삭제, 순서대로)
    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq ASC")
    private List<ChecklistItem> items = new ArrayList<>();

    // JPA 기본 생성자
    protected ChecklistTemplate() {
    }

    // 생성자는 숨기고 create()로만 만들게 해서 규칙 검사를 빠뜨리지 않게 함
    private ChecklistTemplate(String name, InspectionTarget target, EquipmentType equipmentType, InspectionCycle cycle) {
        this.name = name;
        this.target = target;
        this.equipmentType = equipmentType;
        this.cycle = cycle;
        this.active = true;
    }

    // 점검표 생성 + 규칙 검사
    // - 장비 점검표는 장비 종류가 꼭 있어야 함
    // - 구역 점검표는 장비 종류가 없어야 하고, 반입 점검은 장비에만 있음
    // - 항목이 하나 이상 있어야 함
    public static ChecklistTemplate create(String name, InspectionTarget target, EquipmentType equipmentType,
                                           InspectionCycle cycle, List<String> itemContents) {
        // 대상별 규칙 검사 (DB의 CHECK 제약과 같은 규칙을 먼저 확인해 400으로 안내)
        boolean valid = (target == InspectionTarget.EQUIPMENT && equipmentType != null)
                || (target == InspectionTarget.ZONE && equipmentType == null && cycle != InspectionCycle.ENTRY);
        if (!valid || itemContents == null || itemContents.isEmpty()) {
            throw new CustomException(ErrorCode.INVALID_TEMPLATE);
        }
        // 점검표 만들기
        ChecklistTemplate template = new ChecklistTemplate(name, target, equipmentType, cycle);
        // 항목은 입력 순서대로 1번부터 번호를 붙임
        for (int i = 0; i < itemContents.size(); i++) {
            template.items.add(new ChecklistItem(template, i + 1, itemContents.get(i)));
        }
        return template;
    }

    // 사용 중지 (항목을 바꿀 때 새 점검표를 만들기 전에 이전 것에 호출)
    public void deactivate() {
        this.active = false;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public InspectionTarget getTarget() {
        return target;
    }

    public EquipmentType getEquipmentType() {
        return equipmentType;
    }

    public InspectionCycle getCycle() {
        return cycle;
    }

    public boolean isActive() {
        return active;
    }

    public List<ChecklistItem> getItems() {
        return items;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    // 처음 저장되기 직전에 등록 시각 기록
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
