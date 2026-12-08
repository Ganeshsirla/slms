package com.slms.service;

import com.slms.domain.enums.MembershipTier;
import com.slms.domain.enums.RiskBand;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RiskServiceTest {

    private final RiskService riskService = new RiskService(null, null, null);

    @Test
    void freshUndergraduateLoanScoresLowRisk() {
        // z = -2.20 + 0.25*1 active loan + 0.30 (UG) = -1.65  ->  p = 0.161
        RiskService.RiskFeatures features = new RiskService.RiskFeatures(0, 0, 1,
                MembershipTier.UG, false);

        double probability = riskService.probability(features);

        assertThat(probability).isCloseTo(0.161, within(0.005));
        assertThat(riskService.band(probability, 0.33, 0.66).band()).isEqualTo(RiskBand.LOW);
    }

    @Test
    void longLoanWithLateReturnsAndFinesScoresHighRisk() {
        // z = -2.20 + 0.05*45 + 0.60*3 + 0.25*3 + 0.30 + 0.80 = 3.70  ->  p = 0.976
        RiskService.RiskFeatures features = new RiskService.RiskFeatures(45, 3, 3,
                MembershipTier.UG, true);

        double probability = riskService.probability(features);

        assertThat(probability).isCloseTo(0.976, within(0.005));
        assertThat(riskService.band(probability, 0.33, 0.66).band()).isEqualTo(RiskBand.HIGH);
    }

    @Test
    void facultyWeightReducesRisk() {
        RiskService.RiskFeatures ug = new RiskService.RiskFeatures(10, 0, 2, MembershipTier.UG, false);
        RiskService.RiskFeatures faculty = new RiskService.RiskFeatures(10, 0, 2,
                MembershipTier.FACULTY, false);

        assertThat(riskService.probability(faculty)).isLessThan(riskService.probability(ug));
    }

    @Test
    void daysBorrowedIsCappedAtSixty() {
        RiskService.RiskFeatures sixty = new RiskService.RiskFeatures(60, 0, 1,
                MembershipTier.PG, false);
        RiskService.RiskFeatures twoHundred = new RiskService.RiskFeatures(200, 0, 1,
                MembershipTier.PG, false);

        assertThat(riskService.probability(twoHundred)).isEqualTo(riskService.probability(sixty));
    }

    @Test
    void bandThresholdsAreInclusive() {
        assertThat(riskService.band(0.33, 0.33, 0.66).band()).isEqualTo(RiskBand.MEDIUM);
        assertThat(riskService.band(0.66, 0.33, 0.66).band()).isEqualTo(RiskBand.HIGH);
        assertThat(riskService.band(0.3299, 0.33, 0.66).band()).isEqualTo(RiskBand.LOW);
    }
}
