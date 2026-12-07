package com.smartlivestock.ranch.domain.service;

import com.smartlivestock.ranch.domain.model.FenceState;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FenceStateClassifierTest {

    private final FenceStateClassifier classifier = new FenceStateClassifier();

    @Test
    void classifiesTheBandBoundaries() {
        assertThat(classifier.classify(-50, 50)).isEqualTo(FenceState.SAFE);
        assertThat(classifier.classify(-49.9, 50)).isEqualTo(FenceState.APPROACHING);
        assertThat(classifier.classify(0, 50)).isEqualTo(FenceState.APPROACHING);
        assertThat(classifier.classify(0.1, 50)).isEqualTo(FenceState.JUST_LEFT);
        assertThat(classifier.classify(49.9, 50)).isEqualTo(FenceState.JUST_LEFT);
        assertThat(classifier.classify(50, 50)).isEqualTo(FenceState.FAR);
        assertThat(classifier.classify(80, 50)).isEqualTo(FenceState.FAR);
    }
}
