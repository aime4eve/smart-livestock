package com.smartlivestock.ranch.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * One fence-livestock initialization association (issue #53): written when a
 * fence is created around animals already inside it so the anti fan-out
 * association rule (#78 §4.8) does not permanently silence its exit alerts.
 */
@Entity
@Table(name = "fence_livestock_associations")
public class FenceLivestockAssociationJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "fence_id", nullable = false)
    private Long fenceId;

    @Column(name = "livestock_id", nullable = false)
    private Long livestockId;

    // Migration CHECK chk_fla_source: FENCE_CREATE_INIT, EXIT_HELD
    // (widened by V20261217100000 for held zone-exit associations).
    @Column(name = "source", nullable = false, length = 32)
    private String source;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public Long getId() { return id; }
    public Long getFarmId() { return farmId; }
    public Long getFenceId() { return fenceId; }
    public Long getLivestockId() { return livestockId; }
    public String getSource() { return source; }
    public Instant getCreatedAt() { return createdAt; }

    public void setFarmId(Long farmId) { this.farmId = farmId; }
    public void setFenceId(Long fenceId) { this.fenceId = fenceId; }
    public void setLivestockId(Long livestockId) { this.livestockId = livestockId; }
    public void setSource(String source) { this.source = source; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
