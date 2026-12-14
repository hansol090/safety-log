package com.safetylog.service;

import com.safetylog.dto.NameRequest;
import com.safetylog.dto.SiteRequest;
import com.safetylog.dto.SiteResponse;
import com.safetylog.dto.ZoneResponse;
import com.safetylog.entity.Site;
import com.safetylog.entity.Zone;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.CompanyRepository;
import com.safetylog.repository.SiteRepository;
import com.safetylog.repository.ZoneRepository;
import com.safetylog.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// 사업장·구역 관리
@Service
@Transactional(readOnly = true)
public class SiteService {

    // 사업장 저장소
    private final SiteRepository siteRepository;
    // 구역 저장소
    private final ZoneRepository zoneRepository;
    // 회사 저장소 (사업장을 운영하는 원청 연결)
    private final CompanyRepository companyRepository;

    public SiteService(SiteRepository siteRepository, ZoneRepository zoneRepository,
                       CompanyRepository companyRepository) {
        this.siteRepository = siteRepository;
        this.zoneRepository = zoneRepository;
        this.companyRepository = companyRepository;
    }

    // 사업장 등록: 등록한 관리자의 회사(원청)가 운영 회사가 됨
    @Transactional
    public SiteResponse createSite(LoginUser loginUser, SiteRequest request) {
        // 회사는 조회 없이 ID만 가진 참조로 연결 (외래키만 필요)
        Site site = new Site(companyRepository.getReferenceById(loginUser.companyId()),
                request.name().trim(), request.address());
        return SiteResponse.from(siteRepository.save(site));
    }

    // 사업장 목록
    public List<SiteResponse> listSites() {
        return siteRepository.findAllByOrderByIdAsc().stream().map(SiteResponse::from).toList();
    }

    // 구역 등록: 같은 사업장에 같은 이름이 있으면 409
    @Transactional
    public ZoneResponse createZone(Long siteId, NameRequest request) {
        // 사업장이 없으면 404
        Site site = findSite(siteId);
        // 앞뒤 공백 제거한 이름
        String name = request.name().trim();
        // 이름 중복 확인 (DB 유니크 제약으로도 한 번 더 막힘)
        if (zoneRepository.existsBySiteIdAndName(siteId, name)) {
            throw new CustomException(ErrorCode.DUPLICATE_NAME);
        }
        return ZoneResponse.from(zoneRepository.save(new Zone(site, name)));
    }

    // 사업장의 구역 목록
    public List<ZoneResponse> listZones(Long siteId) {
        // 없는 사업장이면 빈 목록 대신 404로 알려 줌
        findSite(siteId);
        return zoneRepository.findBySiteIdOrderByNameAsc(siteId).stream().map(ZoneResponse::from).toList();
    }

    // 사업장 조회 (없으면 404)
    private Site findSite(Long siteId) {
        return siteRepository.findById(siteId)
                .orElseThrow(() -> new CustomException(ErrorCode.SITE_NOT_FOUND));
    }
}
