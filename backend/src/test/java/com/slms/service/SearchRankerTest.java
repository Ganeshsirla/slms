package com.slms.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SearchRankerTest {

    private final SearchRanker ranker = new SearchRanker();

    private SearchRanker.RankInput os() {
        return new SearchRanker.RankInput(1L, "Operating Systems: Three Easy Pieces",
                "Remzi Arpaci-Dusseau", "Computer Science",
                "A friendly introduction to processes, memory and persistence.",
                "operating systems, os, kernel, beginners, easy", 4.6, 2);
    }

    private SearchRanker.RankInput networks() {
        return new SearchRanker.RankInput(2L, "Computer Networks", "Andrew Tanenbaum",
                "Computer Science", "Protocols and the internet.", "networking, tcp, protocols", 4.1, 0);
    }

    private SearchRanker.RankInput physics() {
        return new SearchRanker.RankInput(3L, "University Physics", "Hugh Young", "Physics",
                "Mechanics and waves.", "physics, mechanics", 4.4, 3);
    }

    @Test
    void tokenizeDropsStopwordsAndDuplicates() {
        assertThat(ranker.tokenize("books for beginners on OS and OS"))
                .containsExactly("beginners", "os");
    }

    @Test
    void naturalLanguageQueryRanksTheObviousTitleFirst() {
        List<SearchRanker.Ranked> ranked = ranker.rank(List.of(os(), networks(), physics()),
                "easy book on operating systems for beginners", 10);

        assertThat(ranked).isNotEmpty();
        assertThat(ranked.get(0).id()).isEqualTo(1L);
        assertThat(ranked.get(0).matchedTerms()).contains("operating", "systems", "beginners");
    }

    @Test
    void typoIsTolerated() {
        List<SearchRanker.Ranked> ranked = ranker.rank(List.of(os(), networks()),
                "operatng systems", 10);

        assertThat(ranked).isNotEmpty();
        assertThat(ranked.get(0).id()).isEqualTo(1L);
    }

    @Test
    void synonymLayerFindsBeginnerBooks() {
        List<SearchRanker.Ranked> ranked = ranker.rank(List.of(os(), physics()), "primer on kernel", 10);

        assertThat(ranked).hasSize(1);
        assertThat(ranked.get(0).id()).isEqualTo(1L);
    }

    @Test
    void availabilityAndRatingBreakTiesTowardsTheBorrowableCopy() {
        SearchRanker.RankInput unavailable = new SearchRanker.RankInput(4L, "Clean Code",
                "Robert Martin", "Computer Science", "Readable code.", "programming", 4.0, 0);
        SearchRanker.RankInput available = new SearchRanker.RankInput(5L, "Clean Code",
                "Robert Martin", "Computer Science", "Readable code.", "programming", 4.0, 2);

        List<SearchRanker.Ranked> ranked = ranker.rank(List.of(unavailable, available), "clean code", 10);

        assertThat(ranked).hasSize(2);
        assertThat(ranked.get(0).id()).isEqualTo(5L);
        assertThat(ranked.get(0).score()).isGreaterThan(ranked.get(1).score());
    }

    @Test
    void nonsenseQueryMatchesNothing() {
        assertThat(ranker.rank(List.of(os(), networks(), physics()), "zzqqxvv", 10)).isEmpty();
    }

    @Test
    void levenshteinDistanceIsCorrect() {
        assertThat(SearchRanker.levenshtein("kitten", "sitting")).isEqualTo(3);
        assertThat(SearchRanker.levenshtein("os", "os")).isZero();
    }
}
