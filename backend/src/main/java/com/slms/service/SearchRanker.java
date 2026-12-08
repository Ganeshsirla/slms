package com.slms.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The "smart" half of smart search.
 *
 * <p>SQL only narrows the candidate pool (a token must appear in title, authors
 * or tags). This class then scores every candidate in plain Java so the ranking
 * can be explained line by line:
 *
 * <pre>
 *   score = 0.70 * relevance + 0.15 * availability + 0.15 * rating
 *   relevance = matchedWeight / (queryTokens * 3.0)      (capped at 1)
 * </pre>
 *
 * <p>Match weight by field: title 3.0 (prefix 2.2, fuzzy 1.4), tags 2.0,
 * authors 1.8, category 1.2, description 0.7. A synonym match counts 75% of an
 * exact match. Typo tolerance is Levenshtein distance 1 for words of 4+ letters
 * and 2 for words of 7+ letters.
 */
@Component
public class SearchRanker {

    public record RankInput(Long id, String title, String authors, String category, String description,
                            String tags, double avgRating, long availableCopies) {
    }

    public record Ranked(Long id, double score, List<String> matchedTerms) {
    }

    private static final Set<String> STOPWORDS = Set.of("a", "an", "the", "of", "for", "on", "in", "to",
            "and", "or", "with", "book", "books", "about", "me", "my", "i", "some", "any", "that", "this",
            "is", "are", "please", "find", "give", "want", "need");

    private static final Map<String, String[]> SYNONYMS = Map.ofEntries(
            Map.entry("os", new String[]{"operating", "system", "kernel", "unix", "linux"}),
            Map.entry("operating", new String[]{"os", "kernel", "system"}),
            Map.entry("beginner", new String[]{"basic", "basics", "introduction", "introductory", "primer",
                    "fundamentals", "easy", "simple", "start"}),
            Map.entry("easy", new String[]{"basic", "simple", "introduction", "primer", "beginner"}),
            Map.entry("database", new String[]{"sql", "dbms", "relational", "mysql"}),
            Map.entry("sql", new String[]{"database", "dbms", "relational"}),
            Map.entry("ai", new String[]{"artificial", "intelligence", "learning", "neural"}),
            Map.entry("maths", new String[]{"mathematics", "calculus", "algebra", "statistics"}),
            Map.entry("math", new String[]{"mathematics", "calculus", "algebra"}),
            Map.entry("network", new String[]{"networking", "protocol", "tcp", "internet"}),
            Map.entry("programming", new String[]{"coding", "software", "java", "python", "development"}),
            Map.entry("management", new String[]{"business", "administration", "organisational"}),
            Map.entry("physics", new String[]{"mechanics", "quantum", "relativity"}),
            Map.entry("history", new String[]{"historical", "civilisation", "modern"}),
            Map.entry("novel", new String[]{"fiction", "literature", "story"}),
            Map.entry("algorithm", new String[]{"algorithms", "structures", "complexity"}),
            Map.entry("security", new String[]{"cryptography", "secure", "authentication"}));

    public List<String> tokenize(String query) {
        if (query == null) {
            return List.of();
        }
        String[] raw = query.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        List<String> tokens = new ArrayList<>();
        for (String word : raw) {
            if (word.length() >= 2 && !STOPWORDS.contains(word) && !tokens.contains(word)) {
                tokens.add(word);
            }
        }
        return tokens;
    }

    public List<String> expand(List<String> tokens) {
        Set<String> expanded = new LinkedHashSet<>();
        for (String token : tokens) {
            expanded.add(token);
            for (String synonym : synonymsOf(token)) {
                expanded.add(synonym);
            }
            if (token.length() > 3 && token.endsWith("s")) {
                String singular = token.substring(0, token.length() - 1);
                expanded.add(singular);
                for (String synonym : synonymsOf(singular)) {
                    expanded.add(synonym);
                }
            }
        }
        return List.copyOf(expanded);
    }

    public List<Ranked> rank(List<RankInput> candidates, String query, int limit) {
        List<String> tokens = tokenize(query);
        if (tokens.isEmpty()) {
            return List.of();
        }
        List<String> expanded = expand(tokens);
        List<Ranked> scored = new ArrayList<>();
        for (RankInput candidate : candidates) {
            Ranked ranked = score(candidate, tokens, expanded);
            if (ranked.score() > 0.0) {
                scored.add(ranked);
            }
        }
        scored.sort(Comparator.comparingDouble(Ranked::score).reversed()
                .thenComparing(r -> candidates.stream()
                        .filter(c -> c.id().equals(r.id())).findFirst()
                        .map(RankInput::avgRating).orElse(0.0), Comparator.reverseOrder())
                .thenComparing(r -> candidates.stream()
                        .filter(c -> c.id().equals(r.id())).findFirst()
                        .map(RankInput::title).orElse("")));
        return limit > 0 && scored.size() > limit ? scored.subList(0, limit) : scored;
    }

    public Ranked score(RankInput doc, List<String> queryTokens, List<String> expandedTerms) {
        double total = 0.0;
        List<String> matched = new ArrayList<>();
        for (String token : queryTokens) {
            double best = bestMatch(token, doc);
            for (String synonym : synonymsOf(token)) {
                if (!expandedTerms.contains(synonym)) {
                    continue;
                }
                best = Math.max(best, 0.75 * bestMatch(synonym, doc));
            }
            if (best > 0.0) {
                total += best;
                matched.add(token);
            }
        }
        if (matched.isEmpty()) {
            return new Ranked(doc.id(), 0.0, List.of());
        }
        double relevance = Math.min(1.0, total / (queryTokens.size() * 3.0));
        double availability = doc.availableCopies() > 0 ? 1.0 : 0.0;
        double rating = Math.max(0.0, Math.min(1.0, doc.avgRating() / 5.0));
        double score = 0.70 * relevance + 0.15 * availability + 0.15 * rating;
        return new Ranked(doc.id(), round(score), List.copyOf(matched));
    }

    private double bestMatch(String term, RankInput doc) {
        double best = 0.0;
        List<String> titleWords = words(doc.title());
        if (titleWords.contains(term)) {
            best = 3.0;
        } else if (titleWords.stream().anyMatch(w -> w.startsWith(term))) {
            best = 2.2;
        } else if (titleWords.stream().anyMatch(w -> fuzzy(w, term))) {
            best = 1.4;
        } else if (normalise(doc.title()).contains(term)) {
            best = 1.6;
        }
        List<String> tagWords = words(doc.tags());
        if (tagWords.contains(term)) {
            best = Math.max(best, 2.0);
        } else if (tagWords.stream().anyMatch(w -> fuzzy(w, term))) {
            best = Math.max(best, 1.0);
        }
        if (words(doc.authors()).contains(term)) {
            best = Math.max(best, 1.8);
        }
        if (words(doc.category()).contains(term)) {
            best = Math.max(best, 1.2);
        }
        if (words(doc.description()).contains(term)) {
            best = Math.max(best, 0.7);
        }
        return best;
    }

    private String[] synonymsOf(String token) {
        String[] direct = SYNONYMS.get(token);
        return direct == null ? new String[0] : direct;
    }

    static boolean fuzzy(String word, String term) {
        if (word.equals(term)) {
            return false;
        }
        int allowed = term.length() >= 7 ? 2 : term.length() >= 4 ? 1 : 0;
        if (allowed == 0 || Math.abs(word.length() - term.length()) > allowed) {
            return false;
        }
        return levenshtein(word, term) <= allowed;
    }

    static int levenshtein(String a, String b) {
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }

    private List<String> words(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return List.of(normalise(text).split(" "));
    }

    private String normalise(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
