package com.slms.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Hybrid recommender core.
 *
 * <p>Content-based half: every book becomes a TF-IDF vector over its title,
 * authors, category, description and tags. The content score of a candidate is
 * the mean cosine similarity to the vectors of the titles the member has
 * borrowed:
 *
 * <pre>
 *   idf(t) = ln((1 + N) / (1 + df(t))) + 1
 *   w(t,d) = tf(t,d) * idf(t), vector L2-normalised
 *   content = mean(cosine(candidate, borrowed_i))
 * </pre>
 *
 * <p>Collaborative half: how many other members who borrowed one of your titles
 * also borrowed this one, normalised by the strongest such co-borrow count.
 *
 * <p>Final score = 0.65 * content + 0.35 * collaborative. Content dominates
 * because a small library has sparse co-borrow data (the cold-start problem),
 * while co-borrowing gives useful cross-genre discovery when it exists.
 */
@Component
public class RecommenderCore {

    private static final int MIN_TOKEN_LENGTH = 3;
    private static final Set<String> STOPWORDS = Set.of("the", "and", "for", "with", "that", "this",
            "from", "are", "was", "were", "his", "her", "its", "into", "about", "book", "books", "you",
            "your", "their", "them", "they", "have", "has", "had", "not", "but", "all", "can", "will",
            "one", "two", "more", "than", "when", "what", "which", "who", "how", "why", "new", "using",
            "edition", "volume", "series", "introduction");

    public record Doc(Long id, String title, String text) {
    }

    public record Candidate(Long id, String title, String text, double avgRating) {
    }

    public record Scored(Long id, double content, double collaborative, double total, double rating,
                         Long anchorId, String anchorTitle) {
    }

    public List<Scored> recommend(List<Doc> history, List<Candidate> candidates,
                                  Map<Long, Long> coBorrowCounts, int limit) {
        if (history.isEmpty() || candidates.isEmpty()) {
            return List.of();
        }
        Map<String, Double> idf = idf(history, candidates);
        List<Map<String, Double>> historyVectors = history.stream()
                .map(doc -> vector(doc.text(), idf)).toList();

        long maxCoBorrow = coBorrowCounts.values().stream().mapToLong(Long::longValue).max().orElse(0L);
        List<Scored> scored = new ArrayList<>();
        for (Candidate candidate : candidates) {
            Map<String, Double> candidateVector = vector(candidate.text(), idf);
            double sum = 0.0;
            double best = -1.0;
            Doc anchor = null;
            for (int i = 0; i < history.size(); i++) {
                double similarity = cosine(candidateVector, historyVectors.get(i));
                sum += similarity;
                if (similarity > best) {
                    best = similarity;
                    anchor = history.get(i);
                }
            }
            double content = sum / history.size();
            double collaborative = maxCoBorrow == 0 ? 0.0
                    : coBorrowCounts.getOrDefault(candidate.id(), 0L) / (double) maxCoBorrow;
            double total = 0.65 * content + 0.35 * collaborative;
            scored.add(new Scored(candidate.id(), round(content), round(collaborative), round(total),
                    candidate.avgRating(), anchor == null ? null : anchor.id(),
                    anchor == null ? null : anchor.title()));
        }
        scored.sort(Comparator.comparingDouble(Scored::total).reversed()
                .thenComparing(Comparator.comparingDouble(Scored::rating).reversed()));
        return limit > 0 && scored.size() > limit ? scored.subList(0, limit) : scored;
    }

    public static Set<String> tokenize(String text) {
        Set<String> tokens = new HashSet<>();
        if (text == null) {
            return tokens;
        }
        for (String raw : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            String token = singular(raw);
            if (token.length() >= MIN_TOKEN_LENGTH && !STOPWORDS.contains(token)) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private static String singular(String word) {
        if (word.length() > 4 && word.endsWith("ies")) {
            return word.substring(0, word.length() - 3) + "y";
        }
        if (word.length() > 3 && word.endsWith("s") && !word.endsWith("ss")) {
            return word.substring(0, word.length() - 1);
        }
        return word;
    }

    public static Map<String, Double> idf(List<Doc> history, List<Candidate> candidates) {
        Map<String, Integer> documentFrequency = new HashMap<>();
        int documents = 0;
        List<Set<String>> all = new ArrayList<>();
        for (Doc doc : history) {
            all.add(tokenize(doc.text()));
        }
        for (Candidate candidate : candidates) {
            all.add(tokenize(candidate.text()));
        }
        for (Set<String> tokens : all) {
            documents++;
            for (String token : tokens) {
                documentFrequency.merge(token, 1, Integer::sum);
            }
        }
        Map<String, Double> idf = new HashMap<>();
        int total = Math.max(documents, 1);
        documentFrequency.forEach((term, df) ->
                idf.put(term, Math.log((1.0 + total) / (1.0 + df)) + 1.0));
        return idf;
    }

    public static Map<String, Double> vector(String text, Map<String, Double> idf) {
        Set<String> tokens = tokenize(text);
        if (tokens.isEmpty()) {
            return Map.of();
        }
        Map<String, Double> weights = new HashMap<>();
        for (String token : tokens) {
            double weight = (1.0 / tokens.size()) * idf.getOrDefault(token, 1.0);
            weights.put(token, weight);
        }
        double norm = Math.sqrt(weights.values().stream().mapToDouble(w -> w * w).sum());
        if (norm == 0.0) {
            return weights;
        }
        weights.replaceAll((token, weight) -> weight / norm);
        return weights;
    }

    public static double cosine(Map<String, Double> a, Map<String, Double> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        Map<String, Double> smaller = a.size() <= b.size() ? a : b;
        Map<String, Double> larger = smaller == a ? b : a;
        double dot = 0.0;
        for (Map.Entry<String, Double> entry : smaller.entrySet()) {
            Double other = larger.get(entry.getKey());
            if (other != null) {
                dot += entry.getValue() * other;
            }
        }
        // Vectors are already L2-normalised, so the dot product is the cosine.
        return Math.max(0.0, Math.min(1.0, dot));
    }

    private static double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
