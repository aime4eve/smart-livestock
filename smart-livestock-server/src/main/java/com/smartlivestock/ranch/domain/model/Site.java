package com.smartlivestock.ranch.domain.model;

import java.time.Instant;

/**
 * A site (paddock / independent boundary area) inside a farm. Sites own one
 * ACTIVE boundary fence and any number of zone fences (issue #78).
 */
public class Site {

    private Long id;
    private Long farmId;
    private String name;
    private String status = "ACTIVE";
    private Instant createdAt;
    private Instant updatedAt;

    public Site() {
    }

    public Site(Long farmId, String name) {
        this.farmId = farmId;
        this.name = name;
    }

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getFarmId() {
        return farmId;
    }

    public void setFarmId(Long farmId) {
        this.farmId = farmId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
