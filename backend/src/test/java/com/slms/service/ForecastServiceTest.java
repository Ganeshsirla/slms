package com.slms.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ForecastServiceTest {

    @Test
    void movingAverageUsesOnlyTheLastWindow() {
        assertThat(ForecastService.movingAverage(List.of(1L, 2L, 3L, 4L), 3)).isEqualTo(3.0);
    }

    @Test
    void movingAverageOfEmptySeriesIsZero() {
        assertThat(ForecastService.movingAverage(List.of(), 3)).isZero();
    }

    @Test
    void movingAverageHandlesSeriesShorterThanWindow() {
        assertThat(ForecastService.movingAverage(List.of(2L, 4L), 3)).isEqualTo(3.0);
    }

    @Test
    void slopeOfAnIncreasingLineIsPositive() {
        assertThat(ForecastService.slope(List.of(1L, 2L, 3L, 4L))).isCloseTo(1.0,
                org.assertj.core.data.Offset.offset(0.0001));
    }

    @Test
    void slopeOfADecliningSeriesIsNegative() {
        assertThat(ForecastService.slope(List.of(10L, 8L, 6L, 4L))).isCloseTo(-2.0,
                org.assertj.core.data.Offset.offset(0.0001));
    }

    @Test
    void flatSeriesHasNoTrend() {
        assertThat(ForecastService.slope(List.of(5L, 5L, 5L, 5L))).isZero();
        assertThat(ForecastService.slope(List.of(5L))).isZero();
    }
}
