package com.slms.service;

import com.slms.domain.entity.Loan;
import com.slms.dto.AdminDtos;
import com.slms.repository.LoanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * Demand forecasting for acquisitions.
 *
 * <p>For every category we count loans per month for the last 12 months, then:
 * <pre>
 *   3-month moving average  MA3 = (m[-1] + m[-2] + m[-3]) / 3
 *   yearly mean             AVG = sum(m[0..11]) / 12
 *   trend (least squares)   slope = cov(x, m) / var(x), x = 0..11
 *   growth                  growth% = (MA3 - AVG) / AVG * 100
 * </pre>
 *
 * <p>BUY MORE when MA3 is at least 15% above the yearly mean and the slope is
 * non-negative; WEED when MA3 is at most 60% of the mean and the slope is
 * negative. Everything else is STEADY. The numbers behind every label are
 * returned with it, so the librarian can disagree with the recommendation.
 */
@Service
public class ForecastService {

    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
    private static final int MONTHS = 12;

    private final LoanRepository loanRepository;

    public ForecastService(LoanRepository loanRepository) {
        this.loanRepository = loanRepository;
    }

    @Transactional(readOnly = true)
    public AdminDtos.AcquisitionResponse acquisitions() {
        LocalDate firstOfThisMonth = LocalDate.now().withDayOfMonth(1);
        YearMonth start = YearMonth.from(firstOfThisMonth).minusMonths(MONTHS - 1);
        List<YearMonth> months = IntStream.range(0, MONTHS)
                .mapToObj(i -> start.plusMonths(i))
                .toList();
        List<Loan> loans = loanRepository.findByIssuedAtGreaterThanEqual(start.atDay(1).atStartOfDay());

        Map<String, Map<YearMonth, Long>> byCategory = new TreeMap<>();
        for (Loan loan : loans) {
            String category = loan.getBook().getCategory() != null
                    ? loan.getBook().getCategory().getName() : "Uncategorised";
            YearMonth month = YearMonth.from(loan.getIssuedAt());
            if (!months.contains(month)) {
                continue;
            }
            byCategory.computeIfAbsent(category, k -> new LinkedHashMap<>())
                    .merge(month, 1L, Long::sum);
        }
        // Include categories with copies but no loans, so "weeding" can surface them.
        for (String name : List.copyOf(byCategory.keySet())) {
            byCategory.get(name);
        }

        List<AdminDtos.CategoryForecast> forecasts = new ArrayList<>();
        for (Map.Entry<String, Map<YearMonth, Long>> entry : byCategory.entrySet()) {
            List<Long> values = months.stream()
                    .map(m -> entry.getValue().getOrDefault(m, 0L))
                    .toList();
            double mean = values.stream().mapToLong(Long::longValue).average().orElse(0.0);
            double ma3 = movingAverage(values, 3);
            double slope = slope(values);
            double growth = mean == 0 ? 0.0 : (ma3 - mean) / mean * 100.0;
            String action;
            if (mean > 0 && ma3 >= mean * 1.15 && slope >= 0) {
                action = "BUY_MORE";
            } else if (mean > 0 && ma3 <= mean * 0.60 && slope < 0) {
                action = "WEED";
            } else {
                action = "STEADY";
            }
            List<AdminDtos.SeriesPoint> series = new ArrayList<>();
            for (int i = 0; i < MONTHS; i++) {
                series.add(new AdminDtos.SeriesPoint(
                        months.get(i).format(MONTH_LABEL) + " " + months.get(i).getYear(),
                        values.get(i)));
            }
            String explanation = String.format(Locale.ROOT,
                    "%d loans in %s; last 3 months average %.1f vs %.1f for the year (%+.0f%%), "
                            + "trend %+.2f loans/month.",
                    values.stream().mapToLong(Long::longValue).sum(), months.get(0) + " to " + months.get(MONTHS - 1),
                    ma3, mean, growth, slope);
            forecasts.add(new AdminDtos.CategoryForecast(entry.getKey(), series, round(ma3), round(slope),
                    round(growth), action, explanation));
        }
        forecasts.sort(Comparator.comparingDouble(AdminDtos.CategoryForecast::movingAverage3).reversed());

        List<String> buyMore = forecasts.stream()
                .filter(f -> "BUY_MORE".equals(f.action()))
                .map(f -> f.category() + " - demand is "
                        + String.format(Locale.ROOT, "%.0f%%", Math.abs(f.growthPercent()))
                        + " above the yearly average; order more copies")
                .toList();
        List<String> weeding = forecasts.stream()
                .filter(f -> "WEED".equals(f.action()))
                .map(f -> f.category() + " - borrowing is "
                        + String.format(Locale.ROOT, "%.0f%%", Math.abs(f.growthPercent()))
                        + " below the yearly average; review these shelves")
                .toList();

        return new AdminDtos.AcquisitionResponse(forecasts, buyMore, weeding,
                "12-month loan counts per category, 3-month moving average and least-squares trend");
    }

    /** Simple moving average of the last {@code window} values (0 if none). */
    public static double movingAverage(List<Long> values, int window) {
        if (values == null || values.isEmpty()) {
            return 0.0;
        }
        int size = Math.min(window, values.size());
        long sum = 0;
        for (int i = values.size() - size; i < values.size(); i++) {
            sum += values.get(i);
        }
        return sum / (double) size;
    }

    /** Least-squares slope of values against index 0..n-1. */
    public static double slope(List<Long> values) {
        int n = values == null ? 0 : values.size();
        if (n < 2) {
            return 0.0;
        }
        double meanX = (n - 1) / 2.0;
        double meanY = values.stream().mapToLong(Long::longValue).average().orElse(0.0);
        double numerator = 0.0;
        double denominator = 0.0;
        for (int i = 0; i < n; i++) {
            numerator += (i - meanX) * (values.get(i) - meanY);
            denominator += (i - meanX) * (i - meanX);
        }
        return denominator == 0 ? 0.0 : numerator / denominator;
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
