package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.FenceState;
import org.springframework.stereotype.Component;

/**
 * Issue #78 D1/D2 classification:
 * <pre>
 *   s &lt;= -D  SAFE
 *   -D &lt; s &lt;= 0  APPROACHING   (s = 0 counts as inside)
 *   0 &lt; s &lt; D   JUST_LEFT
 *   s &gt;= D    FAR
 * </pre>
 */
@Component
public class FenceStateClassifier {

    public FenceState classify(double signedDistance, int bufferDistance) {
        if (bufferDistance <= 0) {
            throw new IllegalArgumentException("bufferDistance must be positive");
        }
        if (signedDistance <= -bufferDistance) {
            return FenceState.SAFE;
        }
        if (signedDistance <= 0) {
            return FenceState.APPROACHING;
        }
        if (signedDistance < bufferDistance) {
            return FenceState.JUST_LEFT;
        }
        return FenceState.FAR;
    }
}
