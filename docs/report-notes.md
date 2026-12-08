# Report notes and viva preparation

Short, honest notes on what was chosen, what was rejected, how each claim was checked, and what remains weak.

## 1. Search: why not Hibernate Search / Lucene?

**Chosen:** SQL pre-filtering plus a Java ranker with a domain synonym map and Levenshtein typo tolerance.

**Alternatives considered.**

- *MySQL `MATCH … AGAINST`.* The index exists in `V1__init_schema.sql`, but relevance depends on `ft_min_word_len`,
  MySQL's stop-word list and the storage engine. Synonyms would still need a second layer, and the ranking would be
  invisible in code review.
- *Apache Lucene via Hibernate Search.* Better relevance and real highlighting, but adds an index directory, a
  second source of truth and a reindexing concern. For a 50-title demo it would hide the algorithm rather than
  demonstrate it.

**Why the choice is defensible.** The SQL layer only decides *which* rows are candidates; every point of the final
ordering is a line of Java you can read out loud. At ~500 candidates the in-memory ranking is fast. The documented
upgrade path is: keep the token overlap filter, replace the Java scorer with `MATCH … AGAINST` relevance plus the
same synonym expansion.

**Limitation to state honestly.** The candidate pool is capped at 500 matching titles and ranking happens in the
application, so this does not scale to a million-record catalogue without moving scoring into the database.

## 2. Recommendation: why 65/35, and what about cold start?

**Chosen:** mean TF-IDF cosine over borrowed titles (0.65) plus normalised co-borrow counts (0.35).

**Alternatives considered.** Pure collaborative filtering (too sparse: most pairs of titles are never co-borrowed);
pure content (accurate but never surprises the reader); matrix factorisation or embeddings (black boxes, extra
dependencies, and no way to justify a single number in a viva).

**Why co-borrowing is a good signal.** Two students choosing the same two books is evidence that the books serve the
same need — a course, a project, an interest. It is behavioural data, not a self-reported preference, and it needs
no ratings to exist.

**Cold start.** With no history the service returns popular titles and labels the strategy `POPULARITY (cold start)`.
This is stated in the UI and in the API response rather than hidden.

**Validation.** `RecommenderCoreTest` fixes the maths: identical text gives cosine 1.0; with no co-borrow data the
content term alone orders candidates; a maximal co-borrow signal contributes exactly 0.35; the five-item cap holds.
The UI shows the reason string and both component scores so the blend is inspectable.

## 3. Risk: where did the coefficients come from?

They are a **documented prior**, chosen so the sign and rough magnitude of each factor match library intuition:
longer loans, previous lateness, more concurrent loans, undergraduate tier and unpaid fines all raise risk; faculty
status lowers it because of longer entitlements and more borrowing experience.

**Not done:** fitting on real data. The system stores `risk_score` and `risk_band` on every loan, so a future
iteration could label completed loans (overdue: yes/no) and fit a logistic regression or a shallow decision tree
offline, then paste the fitted coefficients into the same class. That is the honest answer if an examiner asks
"how do you know these weights are right?" — *"I don't yet; here is how I would find out, and here is the data the
system already records to do it."*

**Validation.** `RiskServiceTest` checks two worked examples against hand-computed sigmoid values, tier ordering,
the 60-day cap and inclusive band thresholds.

## 4. Forecasting: why a moving average?

Twelve monthly points is far too little for ARIMA or a seasonal model, and a library's demand is dominated by
course cycles that a three-month average captures adequately. Least-squares slope adds direction; the growth
percentage compares the recent quarter with the year.

**Limitation.** A category with one or two titles can swing wildly, and the advice does not account for copies
already on order. The response includes the raw monthly series precisely so a librarian can overrule the label.

## 5. Business rules that were easy to get wrong

| Rule | Decision | Where |
|---|---|---|
| Issue targets a copy, never a title | `Loan.copy` is mandatory | `LoanService.issue` |
| Loan limit and period per tier | Read from `system_settings`, not constants | `SettingsService` |
| Unpaid fines block borrowing | Blocked only when total **exceeds** the threshold | `LoanService.issue` |
| Renewal blocked when someone waits | Any `PENDING` or `READY` reservation blocks it | `LoanService.renew` |
| Two renewals maximum | `loan.maxRenewals` setting | `LoanService.renew` |
| Return offers the copy to the queue | `ReservationService.offerNextAvailable` in the same transaction | `LoanService.returnLoan` |
| 24-hour hold | `reservation.holdHours`; scheduled job expires stale holds | `ScheduledJobs` |
| Fine has a grace period | `fine.graceDays` free days, then `fine.perDay` | `FineService` |
| One fine per loan | `existsByLoan_Id` guard prevents double charging | `FineService` |
| One review per member per title | Unique key + upsert; only after a returned loan | `ReviewService` |
| Audit trail | Insert-only rows with before/after JSON | `AuditService` |
| Students cannot read others' data | Member id derived from the JWT, never from a request parameter | `CurrentUserService` |

## 6. Things that are deliberately not built

- **Payments.** Fines are settled at the desk with a method label; no gateway, as the brief forbids it.
- **PDF export.** CSV covers the requirement ("PDF if easy"); adding a PDF library would be an unrequested
  dependency.
- **Real-time pushes.** Notifications are stored and polled; WebSockets would be the next step, not a requirement.
- **Email delivery in dev.** `app.mail.enabled=false` logs messages to the console so the demo survives without SMTP.
- **Refresh-token rotation/revocation.** Refresh tokens are stateless JWTs with a 7-day expiry. A production system
  would store a token id and support revocation; this is stated as a limitation rather than hidden.

## 7. What was actually verified

- `mvn test`: 42 tests, 0 failures — search ranking, recommender maths, risk bands, fine grace/amounts, loan limits
  and renewals, reservation holds and expiry, forecasting maths, and an H2-backed specification test for the
  availability filter.
- End-to-end on the in-memory profile: seeded 50 titles / 146 copies / 122 loans; natural-language search returns
  *Operating Systems: Three Easy Pieces* first; librarian issued a copy and returned it (copy became `AVAILABLE`
  again); student was refused the librarian dashboard (403); a fully borrowed title accepted a waitlist join;
  acquisitions recommended Computer Science at +51% and flagged Physics/History for review.
- Frontend `npm run build` succeeds.

**Not verified:** the Docker images were not built in this environment (no Docker available), and the UI was not
clicked through end to end in a browser. Both are listed in the README's limitations.

## 8. One-sentence answers to likely questions

- *Why separate copies from titles?* Because two students can borrow the same title, and one copy can be damaged
  while another is fine.
- *Why is co-borrowing a good signal?* Two students choosing the same pair of books is behavioural evidence that the
  books serve the same need.
- *What happens when a hold expires?* A scheduled job expires it, releases the copy, resequences the queue and offers
  it to the next member.
- *Why can't a student renew when someone is waiting?* Fairness: the queue exists so a copy circulates, and renewals
  must not starve it.
- *Where does the fine rate come from?* `system_settings.fine.perDay`, editable by an admin, cached in memory.
- *What if Open Library is offline?* The lookup returns `found=false` and the librarian types the metadata; the
  catalogue never depends on the network.
