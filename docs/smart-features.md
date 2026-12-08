# The four smart features

Every feature is a plain Java class with no external AI service, no ML framework and no hidden model. Each has
method-level Javadoc, a pure function that unit tests pin down, and a visible effect in the UI.

---

## 1. Smart search — `SmartSearchService` + `SearchRanker`

**Problem.** A student types "easy book on operating systems for beginners" and an exact-title match finds nothing.

**How it works.**

1. The query is tokenised, lower-cased, stop-worded (`book`, `on`, `for`, `the`, …) and stemmed for plurals.
2. Each token is expanded with a small, hand-written synonym map (`os → operating, kernel, unix, linux`;
   `easy → basic, simple, introduction, primer, beginner`; `sql → database, dbms, relational`; …). This is a
   *domain* thesaurus for a campus library, not a general dictionary.
3. SQL narrows the candidate pool: a title must match at least one token in title, authors or tags. The database
   does no ranking.
4. Java scores every candidate:

```
relevance  = min(1, Σ bestMatch(token) / (queryTokens × 3))
score      = 0.70 × relevance + 0.15 × availability + 0.15 × (avgRating / 5)
```

`bestMatch` weights fields: title 3.0 (prefix 2.2, fuzzy 1.4), tags 2.0, authors 1.8, category 1.2,
description 0.7. A synonym hit counts 75% of an exact hit. Typo tolerance is Levenshtein distance ≤ 1 for words of
4+ letters and ≤ 2 for words of 7+ letters (`operatng` still finds *Operating Systems*).

**Why these weights.** Availability and rating matter, but not enough to outrank relevance: a perfect title match
that is currently on loan should still appear above an unrelated book on the shelf. 70/15/15 keeps the ranking
monotone in relevance while breaking ties sensibly.

**Demo path.** Search the exact sentence above: *Operating Systems: Three Easy Pieces* ranks first (score 0.6417) with
a match chip and highlighted matched terms, ahead of *Modern Operating Systems* (0.6050) because `easy` and the tag
`beginners` only match the former.

**A useful failure to explain.** Search `operatng systems` and *Modern Operating Systems* comes first (0.7683 vs
0.5133). Both titles have identical relevance for those two tokens (the typo still matches `operating` with weight 1.4);
the difference is entirely the 0.15 availability and 0.15 rating terms — the flagship title had both copies on loan and
no reviews yet. That is the blend working as specified, not a ranking bug, and it is worth showing deliberately.

**Validation.** `SearchRankerTest` covers tokenisation, natural-language ranking order, typo tolerance, synonym
expansion, availability tie-breaks and a nonsense query returning nothing.

---

## 2. Recommendations — `RecommendationService` + `RecommenderCore`

**Problem.** "Students who borrowed this also borrowed…" is useful but sparse; descriptions are rich but ignore
what people actually read. The system blends both.

**Content-based half.**

```
idf(t)    = ln((1 + N) / (1 + df(t))) + 1
w(t,d)    = (tf(t,d) / |tokens(d)|) × idf(t)     then L2-normalised
content   = mean over borrowed titles i of cosine(candidate, i)
```

Vectors are built from title, subtitle, authors, category, description (capped at 1500 chars) and tags.

**Collaborative half.** For every other member who borrowed at least one of your titles, count their *other*
titles. Normalise by the largest co-borrow count seen:

```
collaborative = coBorrowCount(candidate) / maxCoBorrowCount
total         = 0.65 × content + 0.35 × collaborative
```

**Why 65/35.** Co-borrow data in a small library is sparse and noisy — a handful of students can dominate it.
Content similarity is stable and always available. The heavier content weight keeps the list honest; the
collaborative signal adds cross-genre serendipity when evidence exists.

**Rules.** Already-borrowed titles are excluded, results are capped at 5, and each item carries a "why":
*Similar to "Operating Systems" which you borrowed (content match 42%)* or
*Students who borrowed your titles also borrowed this (co-borrow signal 80%)*.

**Cold start.** A member with no history gets popular titles with the strategy label `POPULARITY (cold start)` and
an explicit note. This is deliberate: pretending to personalise with no data would be dishonest and is a viva
talking point.

**Validation.** `RecommenderCoreTest` pins cosine similarity of identical documents to 1.0, checks that content
alone orders candidates by similarity, that a co-borrow signal of 1.0 produces exactly 0.35 baseline score, and
that the result cap is honoured.

---

## 3. Overdue risk — `RiskService`

A logistic regression with fixed, documented coefficients (not trained, not a black box):

```
z = -2.20
  + 0.050 × min(daysBorrowed, 60)
  + 0.600 × pastLateReturns
  + 0.250 × activeLoans
  + tierWeight            (+0.30 UG, +0.05 PG, -0.40 FACULTY)
  + 0.800 × hasUnpaidFines

p = 1 / (1 + e^-z)

LOW    p < 0.33
MEDIUM 0.33 ≤ p < 0.66
HIGH   p ≥ 0.66
```

Every input already exists in the database: issue date, `member_profiles.late_returns`, active loan count,
membership tier and whether the member has unpaid fines. Bands are read from `system_settings`
(`risk.mediumThreshold`, `risk.highThreshold`) so a librarian can tune sensitivity without a deployment.

**Worked examples (unit tested).**

| Days | Late returns | Active loans | Tier | Unpaid fine | z | p | Band |
|-----:|-------------:|-------------:|------|-------------|---:|---:|---|
| 0 | 0 | 1 | UG | no | -1.65 | 0.161 | LOW |
| 45 | 3 | 3 | UG | yes | 3.70 | 0.976 | HIGH |

**Use.** The librarian dashboard and circulation console sort open loans worst-first; each row has a one-click
nudge that sends an in-app notification and an email. Scores are recomputed whenever the list is requested and at
issue time.

**Honest caveat.** The coefficients are a documented prior, not fitted values. `docs/report-notes.md` explains how
they would be refitted (logistic regression on realised overdue outcomes) and why that was out of scope.

---

## 4. Demand forecasting — `ForecastService`

**Problem.** Librarians order on instinct. The system aggregates twelve months of loans per category.

```
MA3    = mean of the last 3 monthly loan counts
AVG    = mean of all 12 monthly counts
slope  = Σ (x - x̄)(y - ȳ) / Σ (x - x̄)²        x = 0..11 (least squares)
growth = (MA3 - AVG) / AVG × 100%

BUY_MORE  if MA3 ≥ 1.15 × AVG and slope ≥ 0
WEED      if MA3 ≤ 0.60 × AVG and slope < 0
STEADY    otherwise
```

Every recommendation ships with the numbers behind it: the twelve monthly counts, `MA3`, `AVG`, the slope and the
growth percentage. The UI renders the sentence, e.g.
*"Computer Science — demand is 51% above the yearly average; order more copies"* and
*"Physics — borrowing is 43% below the yearly average; review these shelves"*.

**Why a moving average?** It is robust to a single freak month, explainable in one sentence, and computable in
SQL/Java without a forecasting library. A seasonal model (e.g. Holt-Winters) would be the natural next step but
needs more history than a campus library typically has.

**Demo path.** Admin dashboard → Acquisition advice. The seeded data deliberately grows Computer Science demand in
the last quarter, so the panel shows a real BUY_MORE line on day one.

**Validation.** `ForecastServiceTest` covers the moving-average window, series shorter than the window, increasing
and declining slopes, and a flat series producing zero trend.
