package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 장비 상태 변경 규칙 단위 테스트 (DB 없이 엔티티만)
class EquipmentStatusTest {

    // 테스트용 장비 (연관 객체는 규칙 검사에 필요 없어서 null)
    private Equipment newEquipment() {
        return new Equipment(null, null, "FL-001", null, null, null);
    }

    @Test
    @DisplayName("새로 등록한 장비는 반입 대기 상태")
    void startsPendingEntry() {
        assertThat(newEquipment().getStatus()).isEqualTo(EquipmentStatus.PENDING_ENTRY);
    }

    @Test
    @DisplayName("반입 대기 → 사용 가능 → 사용 중지 → 사용 가능 → 반출 순서로 바뀔 수 있다")
    void allowedFlow() {
        Equipment equipment = newEquipment();
        equipment.changeStatus(EquipmentStatus.AVAILABLE);
        equipment.changeStatus(EquipmentStatus.SUSPENDED);
        equipment.changeStatus(EquipmentStatus.AVAILABLE);
        equipment.changeStatus(EquipmentStatus.REMOVED);
        assertThat(equipment.getStatus()).isEqualTo(EquipmentStatus.REMOVED);
    }

    @Test
    @DisplayName("반출된 장비는 어떤 상태로도 바꿀 수 없다 (409)")
    void removedIsFinal() {
        Equipment equipment = newEquipment();
        equipment.changeStatus(EquipmentStatus.REMOVED);
        assertThatThrownBy(() -> equipment.changeStatus(EquipmentStatus.AVAILABLE))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_STATUS_CHANGE);
    }

    @Test
    @DisplayName("사용 가능 상태에서 반입 대기로 되돌릴 수 없다")
    void cannotGoBackToPending() {
        Equipment equipment = newEquipment();
        equipment.changeStatus(EquipmentStatus.AVAILABLE);
        assertThatThrownBy(() -> equipment.changeStatus(EquipmentStatus.PENDING_ENTRY))
                .isInstanceOf(CustomException.class);
    }

    @Test
    @DisplayName("같은 상태로 다시 바꾸는 것도 허용하지 않는다 (중복 처리 방지)")
    void sameStatusIsRejected() {
        Equipment equipment = newEquipment();
        equipment.changeStatus(EquipmentStatus.AVAILABLE);
        assertThatThrownBy(() -> equipment.changeStatus(EquipmentStatus.AVAILABLE))
                .isInstanceOf(CustomException.class);
    }

    @Test
    @DisplayName("협력사 신청은 승인 대기로 시작하고 QR 토큰이 없다")
    void requestedStartsApprovalPending() {
        Equipment equipment = Equipment.requested(null, null, "FL-002", null, null, null);
        assertThat(equipment.getStatus()).isEqualTo(EquipmentStatus.APPROVAL_PENDING);
        assertThat(equipment.getQrToken()).isNull();
    }

    @Test
    @DisplayName("승인 대기 → 반려 → 승인 대기 → 반입 대기로 갈 수 있지만, 반려에서 바로 반입 대기로는 못 간다")
    void approvalFlow() {
        Equipment equipment = Equipment.requested(null, null, "FL-002", null, null, null);
        equipment.changeStatus(EquipmentStatus.REJECTED);
        assertThatThrownBy(() -> equipment.changeStatus(EquipmentStatus.PENDING_ENTRY))
                .isInstanceOf(CustomException.class);
        equipment.changeStatus(EquipmentStatus.APPROVAL_PENDING);
        equipment.changeStatus(EquipmentStatus.PENDING_ENTRY);
        assertThat(equipment.getStatus().isApproved()).isTrue();
    }

    @Test
    @DisplayName("승인 전 장비는 점검할 수 없다")
    void pendingCannotBeInspected() {
        Equipment equipment = Equipment.requested(null, null, "FL-002", null, null, null);
        assertThat(equipment.canBeInspected(InspectionCycle.ENTRY)).isFalse();
        assertThat(equipment.canBeInspected(InspectionCycle.DAILY)).isFalse();
    }
}
