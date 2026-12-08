package com.smartlivestock.ranch.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/** One explicit symmetric adjacency pair ({@code site_a_id < site_b_id}, same farm). */
@Entity
@Table(name = "site_adjacency")
public class SiteAdjacencyJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "site_a_id", nullable = false)
    private Long siteAId;

    @Column(name = "site_b_id", nullable = false)
    private Long siteBId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }
    public Long getSiteAId() { return siteAId; }
    public void setSiteAId(Long siteAId) { this.siteAId = siteAId; }
    public Long getSiteBId() { return siteBId; }
    public void setSiteBId(Long siteBId) { this.siteBId = siteBId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
