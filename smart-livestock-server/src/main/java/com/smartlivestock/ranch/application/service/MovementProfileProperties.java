package com.smartlivestock.ranch.application.service;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Per-animal movement profile learning (issue #23, rulings D1 / D2 / D3).
 * Defaults are the ruled values; every knob is a platform constant, never
 * a per-farm setting (ruling R2).
 */
@Component
@ConfigurationProperties(prefix = "smartlivestock.movement-profile")
@Getter
@Setter
public class MovementProfileProperties {

    private boolean enabled = true;

    /** Rolling window, counted in farm-local days (D3: days follow the farm's timezone). */
    private int windowDays = 10;

    /** A day qualifies with at least this many trusted fix pairs. */
    private int minSamplesPerDay = 2;

    /** Qualified days in the window needed before a profile is LEARNED (D1: b, same as the temperature baseline). */
    private int minQualifiedDays = 7;

    /** Multiplier of the animal's own P95 (D2). */
    private double k = 3.0;

    /** Lower bound of a learned threshold in m/s (D2). */
    private double floorMps = 2.0;

    /** Event-triggered recalculation of one animal at most this often. */
    private int recalcThrottleMinutes = 30;

    /** Scheduler poll period; also the granularity of the farm-local night batch. */
    private long pollMs = 900_000;

    /** Farm-local hour at which every animal of the farm is recomputed once (D3). */
    private int nightHour = 3;

    /** Upper bound of event-triggered recalculations per poll. */
    private int maxPerPoll = 200;

    private String algorithmVersion = "V1";
}
