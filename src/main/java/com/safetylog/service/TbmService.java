package com.safetylog.service;

import com.safetylog.dto.TbmAttendeeRequest;
import com.safetylog.dto.TbmRequest;
import com.safetylog.dto.TbmResponse;
import com.safetylog.entity.*;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.CompanyRepository;
import com.safetylog.repository.StoredFileRepository;
import com.safetylog.repository.TbmLogRepository;
import com.safetylog.repository.UserRepository;
import com.safetylog.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// TBM 일지: 작성(누구나, 오늘 날짜로), 조회(협력사는 자기 회사 것만), 늦은 참석자 추가(작성자, 당일만)
@Service
@Transactional(readOnly = true)
public class TbmService {

    // 조회 기간 최대 일수 (너무 긴 기간을 한 번에 불러오지 않게)
    private static final int MAX_RANGE_DAYS = 31;

    // TBM 저장소
    private final TbmLogRepository tbmRepository;
    // 사업장·구역 찾기
    private final SiteZoneFinder siteZoneFinder;
    // 회사 저장소 (작성자 회사 연결)
    private final CompanyRepository companyRepository;
    // 사용자 저장소 (작성자 연결)
    private final UserRepository userRepository;
    // 사진 파일 저장소
    private final StoredFileRepository fileRepository;
    // 서버 시계
    private final Clock clock;

    public TbmService(TbmLogRepository tbmRepository, SiteZoneFinder siteZoneFinder,
                      CompanyRepository companyRepository, UserRepository userRepository,
                      StoredFileRepository fileRepository, Clock clock) {
        this.tbmRepository = tbmRepository;
        this.siteZoneFinder = siteZoneFinder;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.fileRepository = fileRepository;
        this.clock = clock;
    }

    // TBM 작성 (작업팀 회사 = 작성자 회사, 작업일 = 오늘)
    @Transactional
    public TbmResponse write(LoginUser loginUser, TbmRequest request) {
        Site site = siteZoneFinder.site(request.siteId());
        Zone zone = siteZoneFinder.zoneInSite(request.zoneId(), site);
        // 사진이 있으면 본인이 올린 것인지 확인
        StoredFile photo = request.photoFileId() == null ? null
                : fileRepository.findByIdAndUserId(request.photoFileId(), loginUser.id())
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_PHOTO));
        TbmLog tbm = TbmLog.write(site, zone, companyRepository.getReferenceById(loginUser.companyId()),
                userRepository.getReferenceById(loginUser.id()), LocalDateTime.now(clock),
                request.workContent(), request.hazards(), photo, toInputs(request.attendees()));
        return TbmResponse.detail(tbmRepository.save(tbm));
    }

    // 기간별 목록 (기간을 안 주면 오늘, 최대 31일)
    public List<TbmResponse> search(LoginUser loginUser, Long siteId, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock);
        LocalDate start = from == null ? today : from;
        LocalDate end = to == null ? today : to;
        // 시작일이 끝일보다 늦거나 기간이 너무 길면 400
        if (start.isAfter(end) || start.plusDays(MAX_RANGE_DAYS).isBefore(end)) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
        // 협력사는 자기 회사 TBM만
        Long companyId = loginUser.role() == Role.CONTRACTOR ? loginUser.companyId() : null;
        return tbmRepository.search(siteId, companyId, start, end).stream().map(TbmResponse::summary).toList();
    }

    // 상세 (협력사가 다른 회사 TBM을 보면 404)
    public TbmResponse get(LoginUser loginUser, Long id) {
        return TbmResponse.detail(findVisible(loginUser, id));
    }

    // 늦게 온 참석자 추가 (작성자 본인만, 작업 당일만: 규칙 검사는 엔티티가 함)
    @Transactional
    public TbmResponse addAttendees(LoginUser loginUser, Long id, TbmAttendeeRequest request) {
        TbmLog tbm = findVisible(loginUser, id);
        tbm.addLateAttendees(loginUser.id(), LocalDateTime.now(clock), toInputs(request.attendees()));
        return TbmResponse.detail(tbm);
    }

    // 볼 수 있는 TBM만 찾기
    private TbmLog findVisible(LoginUser loginUser, Long id) {
        TbmLog tbm = tbmRepository.findDetail(id)
                .orElseThrow(() -> new CustomException(ErrorCode.TBM_NOT_FOUND));
        if (loginUser.role() == Role.CONTRACTOR && !tbm.getCompany().getId().equals(loginUser.companyId())) {
            throw new CustomException(ErrorCode.TBM_NOT_FOUND);
        }
        return tbm;
    }

    // 요청의 참석자를 엔티티 입력으로 변환
    private List<TbmLog.AttendeeInput> toInputs(List<TbmAttendeeRequest.Attendee> attendees) {
        return attendees.stream().map(a -> new TbmLog.AttendeeInput(a.name(), a.companyName())).toList();
    }
}
