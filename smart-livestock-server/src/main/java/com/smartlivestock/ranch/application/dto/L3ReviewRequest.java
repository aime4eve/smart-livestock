package com.smartlivestock.ranch.application.dto;

/**
 * Body for the manual L3 verdict correction (spec §5.2 / §6.5). The verdict
 * is a string so an unknown value yields a localised VALIDATION_ERROR
 * instead of a Jackson enum failure.
 */
public record L3ReviewRequest(String l3Verdict, String l3Note) {
}
