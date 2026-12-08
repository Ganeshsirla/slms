package com.slms.job;

import com.slms.service.LoanService;
import com.slms.service.ReservationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled housekeeping.
 * <ul>
 *   <li>Every 10 minutes: expire reservation holds whose 24h window passed.</li>
 *   <li>Daily at 08:00: flip overdue loans and send due-soon reminders.</li>
 * </ul>
 * Each unit of work is transactional inside the service that owns the rule.
 */
@Component
public class ScheduledJobs {

    private static final Logger log = LoggerFactory.getLogger(ScheduledJobs.class);

    private final ReservationService reservationService;
    private final LoanService loanService;

    public ScheduledJobs(ReservationService reservationService, LoanService loanService) {
        this.reservationService = reservationService;
        this.loanService = loanService;
    }

    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "PT10M")
    public void expireReservationHolds() {
        try {
            int expired = reservationService.expireStaleHolds();
            if (expired > 0) {
                log.info("Expired {} stale reservation hold(s)", expired);
            }
        } catch (RuntimeException ex) {
            log.error("Reservation hold expiry job failed", ex);
        }
    }

    @Scheduled(cron = "0 0 8 * * *")
    public void dailyLoanHousekeeping() {
        try {
            int overdue = loanService.refreshOverdueFlags();
            int reminders = loanService.sendDueSoonReminders();
            log.info("Daily housekeeping: {} loan(s) marked overdue, {} due-soon reminder(s) sent",
                    overdue, reminders);
        } catch (RuntimeException ex) {
            log.error("Daily loan housekeeping failed", ex);
        }
    }
}
