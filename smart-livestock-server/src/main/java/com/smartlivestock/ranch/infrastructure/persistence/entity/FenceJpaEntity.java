package com.smartlivestock.ranch.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;

@Entity
@Table(name = "fences")
public class FenceJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "farm_id", nullable = false)
    private Long farmId;

    @Column(name = "site_id")
    private Long siteId;

    @Column(name = "alert_on_exit", nullable = false)
    private boolean alertOnExit = false;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "vertices", nullable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String vertices;

    @Column(name = "color", length = 7)
    private String color;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @jakarta.persistence.Version
    @Column(name = "version", nullable = false)
    private int version = 1;

    @Column(name = "fence_type", nullable = false, length = 20)
    private String fenceType = "sub";

    /**
     * Persisted form shape (NIX-410): polygon | circle | rectangle. Legacy
     * rows default to 'polygon' — their template vertices were saved as-is
     * and are indistinguishable from drawn polygons.
     */
    @Column(name = "shape", nullable = false, length = 16)
    private String shape = "polygon";

    @Column(name = "buffer_distance")
    private Integer bufferDistance;

    @Column(name = "buffer_polygon", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String bufferPolygon;

    // Generation metadata follows the same jsonb pattern as vertices
    // (CI guard §5b.4: columnDefinition must stay "jsonb").
    @Column(name = "generation_metadata", columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String generationMetadata;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFarmId() { return farmId; }
    public void setFarmId(Long farmId) { this.farmId = farmId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getVertices() { return vertices; }
    public void setVertices(String vertices) { this.vertices = vertices; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public String getFenceType() { return fenceType; }
    public void setFenceType(String fenceType) { this.fenceType = fenceType; }

    public String getShape() { return shape; }
    public void setShape(String shape) { this.shape = shape; }

    public Integer getBufferDistance() { return bufferDistance; }
    public void setBufferDistance(Integer bufferDistance) { this.bufferDistance = bufferDistance; }

    public String getBufferPolygon() { return bufferPolygon; }
    public void setBufferPolygon(String bufferPolygon) { this.bufferPolygon = bufferPolygon; }

    public String getGenerationMetadata() { return generationMetadata; }
    public void setGenerationMetadata(String generationMetadata) { this.generationMetadata = generationMetadata; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public boolean isAlertOnExit() { return alertOnExit; }
    public void setAlertOnExit(boolean alertOnExit) { this.alertOnExit = alertOnExit; }
}
