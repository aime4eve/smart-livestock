package com.smartlivestock.ranch.domain.model;

/** Three-level fence state (issue #78). */
public enum FenceState {
    SAFE,
    APPROACHING,
    JUST_LEFT,
    FAR
}
