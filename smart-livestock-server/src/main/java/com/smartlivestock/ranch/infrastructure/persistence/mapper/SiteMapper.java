package com.smartlivestock.ranch.infrastructure.persistence.mapper;

import com.smartlivestock.ranch.domain.model.Site;
import com.smartlivestock.ranch.infrastructure.persistence.entity.SiteJpaEntity;

public final class SiteMapper {

    private SiteMapper() {
    }

    public static SiteJpaEntity toJpaEntity(Site site) {
        SiteJpaEntity jpa = new SiteJpaEntity();
        jpa.setId(site.getId());
        jpa.setFarmId(site.getFarmId());
        jpa.setName(site.getName());
        jpa.setStatus(site.getStatus());
        return jpa;
    }

    public static void updateEntity(SiteJpaEntity existing, Site site) {
        existing.setName(site.getName());
        existing.setStatus(site.getStatus());
    }

    public static Site toDomain(SiteJpaEntity jpa) {
        Site site = new Site();
        site.setId(jpa.getId());
        site.setFarmId(jpa.getFarmId());
        site.setName(jpa.getName());
        site.setStatus(jpa.getStatus());
        site.setCreatedAt(jpa.getCreatedAt());
        site.setUpdatedAt(jpa.getUpdatedAt());
        return site;
    }
}
