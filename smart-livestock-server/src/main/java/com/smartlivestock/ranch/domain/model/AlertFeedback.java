package com.smartlivestock.ranch.domain.model;

import java.time.Instant;

/** Customer verdict on one alert: TRUE / FALSE / UNSURE (issue #78). */
public class AlertFeedback {

    private Long id;
    private Long alertId;
    private Long userId;
    private String verdict;
    private String note;
    private Instant createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAlertId() { return alertId; }
    public void setAlertId(Long alertId) { this.alertId = alertId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getVerdict() { return verdict; }
    public void setVerdict(String verdict) { this.verdict = verdict; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
