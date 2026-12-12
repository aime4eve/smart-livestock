package com.smartlivestock.ranch.application.dto;

/** P4 management list quota line: used rows plus the tenant cap (null = no cap). */
public record SiteQuotaDto(long used, Integer limit) {
}
