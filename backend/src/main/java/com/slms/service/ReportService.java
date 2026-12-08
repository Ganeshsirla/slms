package com.slms.service;

import com.slms.domain.entity.BookCopy;
import com.slms.domain.entity.Fine;
import com.slms.domain.entity.Loan;
import com.slms.domain.entity.MemberProfile;
import com.slms.domain.enums.FineStatus;
import com.slms.domain.enums.LoanStatus;
import com.slms.repository.BookCopyRepository;
import com.slms.repository.FineRepository;
import com.slms.repository.LoanRepository;
import com.slms.repository.MemberProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReportService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private final LoanRepository loanRepository;
    private final BookCopyRepository copyRepository;
    private final MemberProfileRepository memberRepository;
    private final FineRepository fineRepository;
    private final LoanService loanService;

    public ReportService(LoanRepository loanRepository, BookCopyRepository copyRepository,
                         MemberProfileRepository memberRepository, FineRepository fineRepository,
                         LoanService loanService) {
        this.loanRepository = loanRepository;
        this.copyRepository = copyRepository;
        this.memberRepository = memberRepository;
        this.fineRepository = fineRepository;
        this.loanService = loanService;
    }

    @Transactional(readOnly = true)
    public String overdueLoansCsv() {
        StringBuilder csv = new StringBuilder("LoanId,AccessionNo,Title,Member,RollNumber,DueDate,DaysOverdue,"
                + "AccruingFine,RiskBand\n");
        loanRepository.findByStatusIn(List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE)).stream()
                .filter(loan -> loan.isOverdue(LocalDateTime.now()))
                .sorted((a, b) -> a.getDueAt().compareTo(b.getDueAt()))
                .forEach(loan -> csv.append(loan.getId()).append(',')
                        .append(cell(loan.getCopy().getAccessionNo())).append(',')
                        .append(cell(loan.getBook().getTitle())).append(',')
                        .append(cell(loan.getMember().getUser().getName())).append(',')
                        .append(cell(loan.getMember().getRollNumber())).append(',')
                        .append(loan.getDueAt().toLocalDate().format(DATE)).append(',')
                        .append(loanService.overdueDays(loan)).append(',')
                        .append(loanService.accruingFine(loan)).append(',')
                        .append(loan.getRiskBand() == null ? "" : loan.getRiskBand().name())
                        .append('\n'));
        return csv.toString();
    }

    @Transactional(readOnly = true)
    public String inventoryCsv() {
        StringBuilder csv = new StringBuilder("AccessionNo,Title,Authors,Category,Shelf,Condition,Status\n");
        for (BookCopy copy : copyRepository.findAll()) {
            csv.append(cell(copy.getAccessionNo())).append(',')
                    .append(cell(copy.getBook().getTitle())).append(',')
                    .append(cell(copy.getBook().getAuthors())).append(',')
                    .append(cell(copy.getBook().getCategory() != null
                            ? copy.getBook().getCategory().getName() : "")).append(',')
                    .append(cell(copy.getShelf())).append(',')
                    .append(cell(copy.getCondition())).append(',')
                    .append(copy.getStatus().name()).append('\n');
        }
        return csv.toString();
    }

    @Transactional(readOnly = true)
    public String membersCsv() {
        StringBuilder csv = new StringBuilder("MemberId,Name,Email,RollNumber,Department,Tier,Expiry,Blocked,"
                + "LateReturns,AccountStatus,ActiveLoans,UnpaidFines\n");
        for (MemberProfile member : memberRepository.findAll()) {
            long active = loanRepository.countByMember_IdAndStatusIn(member.getId(),
                    List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE));
            var unpaid = fineRepository.sumAmountByMemberAndStatus(member.getId(), FineStatus.UNPAID);
            csv.append(member.getId()).append(',')
                    .append(cell(member.getUser().getName())).append(',')
                    .append(cell(member.getUser().getEmail())).append(',')
                    .append(cell(member.getRollNumber())).append(',')
                    .append(cell(member.getDepartment())).append(',')
                    .append(member.getTier().name()).append(',')
                    .append(member.getMembershipExpiry().format(DATE)).append(',')
                    .append(member.isBlocked()).append(',')
                    .append(member.getLateReturns()).append(',')
                    .append(member.getUser().getStatus().name()).append(',')
                    .append(active).append(',')
                    .append(unpaid == null ? "0" : unpaid).append('\n');
        }
        return csv.toString();
    }

    @Transactional(readOnly = true)
    public String circulationCsv(String month) {
        YearMonth target = (month == null || month.isBlank())
                ? YearMonth.now() : YearMonth.parse(month);
        LocalDateTime from = target.atDay(1).atStartOfDay();
        LocalDateTime to = target.plusMonths(1).atDay(1).atStartOfDay();
        List<Loan> loans = loanRepository.findAll((root, query, cb) -> cb.and(
                cb.greaterThanOrEqualTo(root.get("issuedAt"), from),
                cb.lessThan(root.get("issuedAt"), to)));

        Map<String, long[]> byCategory = new LinkedHashMap<>();
        for (Loan loan : loans) {
            String category = loan.getBook().getCategory() != null
                    ? loan.getBook().getCategory().getName() : "Uncategorised";
            byCategory.computeIfAbsent(category, k -> new long[1])[0]++;
        }
        StringBuilder csv = new StringBuilder("Circulation report," + target + "\n");
        csv.append("Loans issued,").append(loans.size()).append('\n');
        csv.append("Returned,").append(loans.stream()
                .filter(l -> l.getStatus() == LoanStatus.RETURNED).count()).append('\n');
        csv.append("Still open,").append(loans.stream().filter(Loan::isActive).count()).append('\n');
        csv.append("Fines raised,").append(fineRepository.findByStatus(FineStatus.UNPAID).size()
                + fineRepository.findByStatus(FineStatus.PAID).size()
                + fineRepository.findByStatus(FineStatus.WAIVED).size()).append('\n');
        csv.append('\n').append("Category,Loans\n");
        byCategory.forEach((category, count) -> csv.append(cell(category)).append(',')
                .append(count[0]).append('\n'));
        return csv.toString();
    }

    @Transactional(readOnly = true)
    public String finesCsv() {
        StringBuilder csv = new StringBuilder("FineId,Member,Book,Amount,Status,CreatedAt,WaiverNote\n");
        for (Fine fine : fineRepository.findAll()) {
            csv.append(fine.getId()).append(',')
                    .append(cell(fine.getMember().getUser().getName())).append(',')
                    .append(cell(fine.getLoan().getBook().getTitle())).append(',')
                    .append(fine.getAmount()).append(',')
                    .append(fine.getStatus().name()).append(',')
                    .append(fine.getCreatedAt().toLocalDate().format(DATE)).append(',')
                    .append(cell(fine.getWaiverNote())).append('\n');
        }
        return csv.toString();
    }

    private String cell(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        return escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")
                ? "\"" + escaped + "\"" : escaped;
    }
}
