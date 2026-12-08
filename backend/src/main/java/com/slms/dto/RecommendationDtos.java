package com.slms.dto;

import java.util.List;

public final class RecommendationDtos {

    private RecommendationDtos() {
    }

    public record Recommendation(Long bookId, String title, String authors, String coverUrl, String category,
                                 double score, double contentScore, double collaborativeScore,
                                 String reason, long availableCopies, double avgRating) {
    }

    public record RecommendationResponse(List<Recommendation> items, String strategy, String note) {
    }
}
