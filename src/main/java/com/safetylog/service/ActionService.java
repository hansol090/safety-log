package com.safetylog.service;

import com.safetylog.dto.ActionAssignRequest;
import com.safetylog.dto.ActionCommentRequest;
import com.safetylog.dto.ActionCompleteRequest;
import com.safetylog.dto.ActionResponse;
import com.safetylog.entity.*;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.ActionHistoryRepository;
import com.safetylog.repository.CompanyRepository;
import com.safetylog.repository.CorrectiveActionRepository;
import com.safetylog.repository.StoredFileRepository;
import com.safetylog.repository.UserRepository;
import com.safetylog.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 부적합 조치 처리: 할당(원청), 착수·조치완료(담당 회사), 확인·반려(원청), 모두 이력으로 남김
@Service
@Transactional(readOnly = true)
public class ActionService {

    // 조치 저장소
    private final CorrectiveActionRepository actionRepository;
    // 이력 저장소 (추가만)
    private final ActionHistoryRepository historyRepository;
    // 사진 파일 저장소
    private final StoredFileRepository fileRepository;
    // 사용자 저장소 (처리한 사람 연결)
    private final UserRepository userRepository;
    // 회사 저장소 (할당할 담당 회사)
    private final CompanyRepository companyRepository;
    // 서버 시계
    private final Clock clock;

    public ActionService(CorrectiveActionRepository actionRepository, ActionHistoryRepository historyRepository,
                         StoredFileRepository fileRepository, UserRepository userRepository,
                         CompanyRepository companyRepository, Clock clock) {
        this.actionRepository = actionRepository;
        this.historyRepository = historyRepository;
        this.fileRepository = fileRepository;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.clock = clock;
    }

    // 조치 목록: 협력사는 자기 회사에 할당된 조치만 (미할당 조치는 원청만 봄)
    public List<ActionResponse> search(LoginUser loginUser, ActionStatus status, Long equipmentId) {
        // 협력사면 회사 조건을 토큰의 회사 ID로 강제
        Long companyId = loginUser.role() == Role.CONTRACTOR ? loginUser.companyId() : null;
        LocalDate today = LocalDate.now(clock);
        return actionRepository.search(companyId, status, equipmentId).stream()
                .map(a -> ActionResponse.summary(a, today)).toList();
    }

    // 조치 상세 (이력 포함)
    public ActionResponse get(LoginUser loginUser, Long id) {
        return toDetail(findVisible(loginUser, id));
    }

    // 할당 (원청만: 컨트롤러에서 역할 검사): 미할당 → 요청, 담당 회사·기한·지시사항 저장
    @Transactional
    public ActionResponse assign(LoginUser loginUser, Long id, ActionAssignRequest request) {
        CorrectiveAction action = findVisible(loginUser, id);
        Company company = companyRepository.findById(request.companyId())
                .orElseThrow(() -> new CustomException(ErrorCode.COMPANY_NOT_FOUND));
        historyRepository.save(action.assign(company, request.dueDate(), request.instruction(),
                currentUser(loginUser), LocalDate.now(clock), now()));
        return toDetail(action);
    }

    // 착수 (담당 회사 또는 관리자)
    @Transactional
    public ActionResponse start(LoginUser loginUser, Long id) {
        CorrectiveAction action = findVisible(loginUser, id);
        checkAssignee(loginUser, action);
        historyRepository.save(action.start(currentUser(loginUser), now()));
        return toDetail(action);
    }

    // 조치완료 (담당 회사 또는 관리자, 조치 내용 필수)
    @Transactional
    public ActionResponse complete(LoginUser loginUser, Long id, ActionCompleteRequest request) {
        CorrectiveAction action = findVisible(loginUser, id);
        checkAssignee(loginUser, action);
        // 사진이 있으면 본인이 올린 것인지 확인
        StoredFile photo = request.photoFileId() == null ? null
                : fileRepository.findByIdAndUserId(request.photoFileId(), loginUser.id())
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_PHOTO));
        historyRepository.save(action.complete(request.note(), photo, currentUser(loginUser), now()));
        return toDetail(action);
    }

    // 확인완료 (원청만): 장비의 조치가 모두 확인되면 장비를 다시 사용 가능으로
    @Transactional
    public ActionResponse verify(LoginUser loginUser, Long id, ActionCommentRequest request) {
        checkPrime(loginUser);
        CorrectiveAction action = findVisible(loginUser, id);
        historyRepository.save(action.verify(request == null ? null : request.comment(), currentUser(loginUser), now()));
        // 구역 조치는 장비 상태와 상관없음
        if (action.getEquipment() != null) {
            restoreEquipmentIfDone(action.getEquipment());
        }
        return toDetail(action);
    }

    // 반려 (원청만, 사유 필수): 조치완료 → 조치중
    @Transactional
    public ActionResponse reject(LoginUser loginUser, Long id, ActionCommentRequest request) {
        checkPrime(loginUser);
        CorrectiveAction action = findVisible(loginUser, id);
        historyRepository.save(action.reject(request == null ? null : request.comment(), currentUser(loginUser), now()));
        return toDetail(action);
    }

    // 남은 조치가 없고 장비가 사용 중지 상태면 사용 가능으로 복구
    private void restoreEquipmentIfDone(Equipment equipment) {
        // 방금 바꾼 상태가 집계에 들어가도록 이 쿼리 전에 자동으로 DB에 반영됨 (JPA 기본 동작)
        long remaining = actionRepository.countByEquipmentIdAndStatusNot(equipment.getId(), ActionStatus.VERIFIED);
        if (remaining == 0 && equipment.getStatus() == EquipmentStatus.SUSPENDED) {
            equipment.changeStatus(EquipmentStatus.AVAILABLE);
        }
    }

    // 볼 수 있는 조치만 찾기 (없거나 협력사가 다른 회사·미할당 조치면 404)
    private CorrectiveAction findVisible(LoginUser loginUser, Long id) {
        CorrectiveAction action = actionRepository.findDetail(id)
                .orElseThrow(() -> new CustomException(ErrorCode.ACTION_NOT_FOUND));
        if (!action.isVisibleTo(loginUser.role(), loginUser.companyId())) {
            throw new CustomException(ErrorCode.ACTION_NOT_FOUND);
        }
        return action;
    }

    // 착수·조치완료는 담당 회사 사람 또는 관리자만 (원청 점검자는 협력사 조치를 대신할 수 없음)
    private void checkAssignee(LoginUser loginUser, CorrectiveAction action) {
        if (!action.isAssignedTo(loginUser.companyId()) && loginUser.role() != Role.ADMIN) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
    }

    // 확인·반려는 원청(관리자·점검자)만
    private void checkPrime(LoginUser loginUser) {
        if (loginUser.role() == Role.CONTRACTOR) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
    }

    // 상세 응답 (이력 포함)
    private ActionResponse toDetail(CorrectiveAction action) {
        return ActionResponse.detail(action, LocalDate.now(clock), historyRepository.findByActionId(action.getId()));
    }

    // 로그인 사용자 엔티티 참조 (조회 없이 ID만)
    private User currentUser(LoginUser loginUser) {
        return userRepository.getReferenceById(loginUser.id());
    }

    // 현재 시각 (서버 시계)
    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
