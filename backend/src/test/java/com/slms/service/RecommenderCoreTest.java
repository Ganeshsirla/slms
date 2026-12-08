package com.slms.service;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RecommenderCoreTest {

    private final RecommenderCore core = new RecommenderCore();

    private final RecommenderCore.Doc history = new RecommenderCore.Doc(1L,
            "Operating Systems: Three Easy Pieces",
            "operating systems kernel processes memory persistence virtual machine");

    private final List<RecommenderCore.Candidate> candidates = List.of(
            new RecommenderCore.Candidate(2L, "Linux Kernel Development",
                    "linux kernel operating systems memory drivers", 4.5),
            new RecommenderCore.Candidate(3L, "Marketing Management",
                    "branding segmentation marketing strategy customers", 4.2));

    @Test
    void contentSimilarityWinsWithNoCollaborativeSignal() {
        List<RecommenderCore.Scored> scored = core.recommend(List.of(history), candidates, Map.of(), 5);

        assertThat(scored).hasSize(2);
        assertThat(scored.get(0).id()).isEqualTo(2L);
        assertThat(scored.get(0).content()).isGreaterThan(scored.get(1).content());
        assertThat(scored.get(0).total()).isCloseTo(0.65 * scored.get(0).content(),
                org.assertj.core.data.Offset.offset(0.0001));
    }

    @Test
    void coBorrowingCanPromoteAnUnrelatedTitle() {
        Map<Long, Long> coBorrow = new HashMap<>();
        coBorrow.put(3L, 6L);
        coBorrow.put(2L, 0L);

        List<RecommenderCore.Scored> scored = core.recommend(List.of(history), candidates, coBorrow, 5);

        RecommenderCore.Scored marketing = scored.stream().filter(s -> s.id() == 3L).findFirst()
                .orElseThrow();
        assertThat(marketing.collaborative()).isEqualTo(1.0);
        assertThat(marketing.total()).isCloseTo(0.35, org.assertj.core.data.Offset.offset(0.0001));
    }

    @Test
    void identicalTextHasCosineOfOne() {
        Map<String, Double> idf = RecommenderCore.idf(List.of(history), List.of());
        Map<String, Double> a = RecommenderCore.vector(history.text(), idf);
        Map<String, Double> b = RecommenderCore.vector(history.text(), idf);

        assertThat(RecommenderCore.cosine(a, b)).isCloseTo(1.0,
                org.assertj.core.data.Offset.offset(0.0001));
    }

    @Test
    void limitIsHonoured() {
        List<RecommenderCore.Scored> scored = core.recommend(List.of(history), candidates, Map.of(), 1);

        assertThat(scored).hasSize(1);
    }

    @Test
    void emptyHistoryReturnsNothing() {
        assertThat(core.recommend(List.of(), candidates, Map.of(), 5)).isEmpty();
    }

    @Test
    void tokenizerAppliesSimpleStemmingAndStopsShortWords() {
        assertThat(RecommenderCore.tokenize("Operating systems, algorithms and AI"))
                .contains("operating", "system", "algorithm")
                .doesNotContain("and", "ai");
    }
}
