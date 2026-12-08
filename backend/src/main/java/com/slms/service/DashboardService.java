package com.slms.service;

import com.slms.domain.entity.Book;
import com.slms.domain.entity.BookCopy;
import com.slms.domain.entity.Loan;
import com.slms.domain.enums.BookStatus;
import com.slms.domain.enums.FineStatus;
import com.slms.domain.enums.LoanStatus;
import com.slms.domain.enums.ReservationStatus;
import com.slms.domain.enums.RiskBand;
import com.slms.domain.enums.UserStatus;
import com.slms.dto.AdminDtos;
import com.slms.dto.LoanDtos;
import com.slms.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

@Service
public class DashboardService {

    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH);
    private static final List<LoanStatus> OPEN = List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);

    private final LoanRepository loanRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final MemberProfileRepository memberRepository;
    private final UserRepository userRepository;
    private final FineRepository fineRepository;
    private final ReservationRepository reservationRepository;
    private final LoanService loanService;
    private final ForecastService forecastService;

    public DashboardService(LoanRepository loanRepository, BookRepository bookRepository,
                            BookCopyRepository copyRepository, MemberProfileRepository memberRepository,
                            UserRepository userRepository, FineRepository fineRepository,
                            ReservationRepository reservationRepository, LoanService loanService,
                            ForecastService forecastService) {
        this.loanRepository = loanRepository;
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.fineRepository = fineRepository;
        this.reservationRepository = reservationRepository;
        this.loanService = loanService;
        this.forecastService = forecastService;
    }

    @Transactional
    public AdminDtos.DashboardResponse dashboard() {
        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        LocalDateTime twelveMonthsAgo = LocalDate.now().withDayOfMonth(1).minusMonths(11).atStartOfDay();

        long loansToday = loanRepository.countByIssuedAtBetween(startOfToday, startOfToday.plusDays(1));
        long overdue = loanRepository.countByStatusInAndDueAtBefore(OPEN, LocalDateTime.now());
        long activeMembers = memberRepository.countByUser_Status(UserStatus.ACTIVE);
        BigDecimal collected = nz(fineRepository.sumCollectedSince(FineStatus.PAID, startOfMonth));

        List<LoanDtos.LoanResponse> atRisk = loanService.atRisk(20);
        long highRisk = atRisk.stream().filter(r -> RiskBand.HIGH.name().equals(r.riskBand())).count();

        AdminDtos.DashboardStats stats = new AdminDtos.DashboardStats(loansToday, overdue, activeMembers,
                collected, bookRepository.count(), copyRepository.count(),
                copyRepository.countByStatus(BookStatus.AVAILABLE), userRepository.countByStatus(UserStatus.PENDING),
                reservationRepository.countByStatus(ReservationStatus.PENDING), highRisk);

        List<Loan> recentLoans = loanRepository.findByIssuedAtGreaterThanEqual(twelveMonthsAgo);
        AdminDtos.DashboardResponse response = new AdminDtos.DashboardResponse(stats,
                monthlySeries(recentLoans), topBooks(recentLoans), categoryDistribution(recentLoans),
                atRisk.isEmpty() ? null : atRisk.get(0), atRisk.stream().limit(10).toList(),
                forecastService.acquisitions());
        return response;
    }

    private List<AdminDtos.SeriesPoint> monthlySeries(List<Loan> loans) {
        Map<YearMonth, Long> counts = new LinkedHashMap<>();
        YearMonth start = YearMonth.now().minusMonths(11);
        IntStream.range(0, 12).mapToObj(start::plusMonths).forEach(m -> counts.put(m, 0L));
        for (Loan loan : loans) {
            YearMonth month = YearMonth.from(loan.getIssuedAt());
            if (counts.containsKey(month)) {
                counts.merge(month, 1L, Long::sum);
            }
        }
        return counts.entrySet().stream()
                .map(e -> new AdminDtos.SeriesPoint(e.getKey().format(MONTH_LABEL), e.getValue()))
                .toList();
    }

    private List<AdminDtos.TopBook> topBooks(List<Loan> loans) {
        Map<Long, Long> counts = new LinkedHashMap<>();
        Map<Long, Book> books = new LinkedHashMap<>();
        for (Loan loan : loans) {
            counts.merge(loan.getBook().getId(), 1L, Long::sum);
            books.putIfAbsent(loan.getBook().getId(), loan.getBook());
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> {
                    Book book = books.get(e.getKey());
                    return new AdminDtos.TopBook(book.getId(), book.getTitle(), book.getAuthors(), e.getValue());
                })
                .toList();
    }

    private List<AdminDtos.CategorySlice> categoryDistribution(List<Loan> loans) {
        List<BookCopy> copies = copyRepository.findAll();
        Map<String, long[]> aggregates = new LinkedHashMap<>();
        for (BookCopy copy : copies) {
            String category = copy.getBook().getCategory() != null
                    ? copy.getBook().getCategory().getName() : "Uncategorised";
            aggregates.computeIfAbsent(category, k -> new long[2])[0]++;
        }
        for (Loan loan : loans) {
            String category = loan.getBook().getCategory() != null
                    ? loan.getBook().getCategory().getName() : "Uncategorised";
            aggregates.computeIfAbsent(category, k -> new long[2])[1]++;
        }
        List<AdminDtos.CategorySlice> slices = new ArrayList<>();
        aggregates.forEach((category, values) ->
                slices.add(new AdminDtos.CategorySlice(category, values[0], values[1])));
        slices.sort(Comparator.comparingLong(AdminDtos.CategorySlice::copies).reversed());
        return slices;
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
