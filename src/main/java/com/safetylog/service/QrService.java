package com.safetylog.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.safetylog.dto.DoneInspection;
import com.safetylog.dto.QrInfoResponse;
import com.safetylog.dto.QrScanResponse;
import com.safetylog.entity.*;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.ChecklistTemplateRepository;
import com.safetylog.repository.CorrectiveActionRepository;
import com.safetylog.repository.EquipmentRepository;
import com.safetylog.repository.InspectionRepository;
import com.safetylog.security.LoginUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

// 장비 QR: QR 이미지 만들기(관리자), 재발급(관리자), QR 찍었을 때 장비·점검 상태 보여 주기(로그인 사용자)
@Service
@Transactional(readOnly = true)
public class QrService {

    // QR 이미지 한 변의 픽셀 수 (라벨에 인쇄해도 찍힐 만한 크기)
    private static final int QR_SIZE = 300;
    // 정기검사 만료 '임박'으로 볼 남은 일수
    private static final int DUE_SOON_DAYS = 30;
    // QR 화면에 보여 줄 주기 순서
    private static final List<InspectionCycle> CYCLES = List.of(InspectionCycle.values());

    // 장비 저장소
    private final EquipmentRepository equipmentRepository;
    // 점검표 저장소
    private final ChecklistTemplateRepository templateRepository;
    // 점검 기록 저장소
    private final InspectionRepository inspectionRepository;
    // 조치 저장소
    private final CorrectiveActionRepository actionRepository;
    // 서버 시계
    private final Clock clock;
    // QR이 가리킬 화면 주소 앞부분
    private final String qrBaseUrl;

    public QrService(EquipmentRepository equipmentRepository, ChecklistTemplateRepository templateRepository,
                     InspectionRepository inspectionRepository, CorrectiveActionRepository actionRepository,
                     Clock clock, @Value("${app.qr-base-url:http://localhost:5173}") String qrBaseUrl) {
        this.equipmentRepository = equipmentRepository;
        this.templateRepository = templateRepository;
        this.inspectionRepository = inspectionRepository;
        this.actionRepository = actionRepository;
        this.clock = clock;
        // 끝의 '/'는 떼어 두고 이어 붙일 때 하나만 넣음
        this.qrBaseUrl = qrBaseUrl.endsWith("/") ? qrBaseUrl.substring(0, qrBaseUrl.length() - 1) : qrBaseUrl;
    }

    // QR 이미지(PNG) 만들기: 토큰이 없던 장비면 이때 발급해서 저장
    @Transactional
    public byte[] qrImage(Long equipmentId) {
        Equipment equipment = findEquipment(equipmentId);
        return toPng(scanUrl(equipment.ensureQrToken()));
    }

    // QR 재발급: 이전 QR은 더 이상 열리지 않음
    @Transactional
    public QrInfoResponse reissue(Long equipmentId) {
        Equipment equipment = findEquipment(equipmentId);
        String token = equipment.reissueQrToken();
        return new QrInfoResponse(equipment.getId(), equipment.getManageNo(), scanUrl(token));
    }

    // QR을 찍었을 때: 장비 정보와 주기별 점검 상태
    public QrScanResponse scan(LoginUser loginUser, String token) {
        // 없는 토큰, 재발급으로 무효가 된 토큰, 다른 회사 장비는 모두 같은 404 (어느 경우인지 알려 주지 않음)
        Equipment equipment = equipmentRepository.findByQrToken(token)
                .filter(e -> e.isVisibleTo(loginUser.role(), loginUser.companyId()))
                .orElseThrow(() -> new CustomException(ErrorCode.QR_NOT_FOUND));
        LocalDate today = LocalDate.now(clock);

        // 이 장비 종류의 사용 중 점검표 (주기별 하나)
        Map<InspectionCycle, ChecklistTemplate> templates = new EnumMap<>(InspectionCycle.class);
        templateRepository.findByEquipmentTypeIdAndActiveTrue(equipment.getType().getId())
                .forEach(t -> templates.put(t.getCycle(), t));
        // 이번 기간에 이미 한 점검 (쿼리 한 번)
        List<String> periodKeys = CYCLES.stream().map(c -> PeriodKey.of(c, today)).distinct().toList();
        Set<DoneInspection> done = new HashSet<>(
                inspectionRepository.findDoneForEquipment(equipment.getId(), CYCLES, periodKeys));

        // 점검표가 있는 주기만 상태 계산
        List<QrScanResponse.CycleStatus> cycles = new ArrayList<>();
        for (InspectionCycle cycle : CYCLES) {
            ChecklistTemplate template = templates.get(cycle);
            if (template == null) {
                continue;
            }
            boolean already = done.contains(new DoneInspection(equipment.getId(), cycle));
            // 반입 점검은 원청만 (협력사가 찍으면 할 수 없다고 표시)
            boolean roleAllowed = cycle != InspectionCycle.ENTRY || loginUser.role() != Role.CONTRACTOR;
            cycles.add(new QrScanResponse.CycleStatus(cycle, template.getId(), template.getName(),
                    PeriodKey.of(cycle, today), already,
                    !already && roleAllowed && equipment.canBeInspected(cycle)));
        }

        LocalDate due = equipment.getLegalInspectionDue();
        boolean dueSoon = due != null && !due.isAfter(today.plusDays(DUE_SOON_DAYS));
        long openActions = actionRepository.countByEquipmentIdAndStatusNot(equipment.getId(), ActionStatus.VERIFIED);
        return new QrScanResponse(equipment.getId(), equipment.getManageNo(), equipment.getModel(),
                equipment.getType().getName(), equipment.getSite().getName(), equipment.getOwnerCompany().getName(),
                equipment.getStatus(), due, dueSoon, openActions, cycles);
    }

    // QR 내용 = 화면 주소 + /qr/토큰
    private String scanUrl(String token) {
        return qrBaseUrl + "/qr/" + token;
    }

    // 문자열을 QR PNG로 변환
    private byte[] toPng(String content) {
        try {
            // 오류 정정 M: 라벨이 조금 더러워지거나 긁혀도 읽히는 수준, 여백 2칸
            Map<EncodeHintType, Object> hints = Map.of(
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN, 2);
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, QR_SIZE, QR_SIZE, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            // 주소 길이가 정해져 있어 실제로는 일어나지 않는 오류 → 서버 오류(500)로
            throw new IllegalStateException("QR 이미지 생성 실패", e);
        }
    }

    // 장비 찾기 (관리자 기능이라 회사 조건 없음, 없으면 404)
    private Equipment findEquipment(Long equipmentId) {
        return equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new CustomException(ErrorCode.EQUIPMENT_NOT_FOUND));
    }
}
