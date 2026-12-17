package com.safetylog.service;

import com.safetylog.entity.Site;
import com.safetylog.entity.Zone;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.SiteRepository;
import com.safetylog.repository.ZoneRepository;
import org.springframework.stereotype.Component;

// 사업장과 구역을 찾고, 구역이 그 사업장 소속인지 확인 (TBM·위험성평가에서 함께 사용)
@Component
public class SiteZoneFinder {

    // 사업장 저장소
    private final SiteRepository siteRepository;
    // 구역 저장소
    private final ZoneRepository zoneRepository;

    public SiteZoneFinder(SiteRepository siteRepository, ZoneRepository zoneRepository) {
        this.siteRepository = siteRepository;
        this.zoneRepository = zoneRepository;
    }

    // 사업장 찾기 (없으면 404)
    public Site site(Long siteId) {
        return siteRepository.findById(siteId)
                .orElseThrow(() -> new CustomException(ErrorCode.SITE_NOT_FOUND));
    }

    // 구역 찾기 (선택 값: null이면 null, 없으면 404, 다른 사업장 구역이면 400)
    public Zone zoneInSite(Long zoneId, Site site) {
        if (zoneId == null) {
            return null;
        }
        Zone zone = zoneRepository.findById(zoneId)
                .orElseThrow(() -> new CustomException(ErrorCode.ZONE_NOT_FOUND));
        if (!zone.getSite().getId().equals(site.getId())) {
            throw new CustomException(ErrorCode.ZONE_NOT_IN_SITE);
        }
        return zone;
    }
}
