# Use cases and sequence diagrams

## Actors and use cases

```mermaid
flowchart LR
    Guest((Guest)) --> Browse[Browse catalogue]
    Guest --> SmartSearch[Smart natural-language search]
    Guest --> Register[Request membership]

    Student((Student)) --> Browse
    Student --> SmartSearch
    Student --> Register
    Student --> Borrow[Borrow a copy]
    Student --> Reserve[Join waitlist]
    Student --> Renew[Renew a loan]
    Student --> Review[Review a returned title]
    Student --> MyHistory[View loans, fines, reservations]
    Student --> Recs[Get recommendations]

    Librarian((Librarian)) --> Catalogue[Manage titles and copies]
    Librarian --> Approve[Approve or block members]
    Librarian --> Issue[Issue a copy]
    Librarian --> Return[Process return]
    Librarian --> Settle[Settle or waive fines]
    Librarian --> Risk[Review at-risk loans]
    Librarian --> Reports[Download CSV reports]

    Admin((Admin)) --> Catalogue
    Admin --> Approve
    Admin --> Issue
    Admin --> Return
    Admin --> Risk
    Admin --> Reports
    Admin --> Settings[Change loan and fine rules]
    Admin --> Roles[Manage users and roles]
    Admin --> Audit[Read audit log]
    Admin --> Analytics[Analytics and forecasting]
```

## Issue a copy

```mermaid
sequenceDiagram
    autonumber
    actor L as Librarian
    participant UI as React console
    participant API as LoanController
    participant S as LoanService
    participant DB as MySQL
    participant N as NotificationService
    participant A as AuditService

    L->>UI: Select member, title and copy (or scan accession)
    UI->>API: POST /api/v1/loans {memberId, copyId}
    API->>S: issue(request)
    S->>DB: load member, copy, tier and settings
    alt membership expired / blocked
        S-->>API: 403 with a human-readable reason
    else loan limit or unpaid-fine cap exceeded
        S-->>API: 400/403
    else copy not AVAILABLE or held for someone else
        S-->>API: 409
    else all checks pass
        S->>DB: copy.status = ON_LOAN
        S->>S: dueAt = now + tier loan days
        S->>S: riskScore = logistic(features)
        S->>DB: insert Loan ACTIVE
        S->>DB: fulfil the member's READY reservation (if any)
        S->>N: in-app + email notification
        S->>A: audit LOAN_ISSUED (who, copy, member, due date)
        S-->>API: LoanResponse
        API-->>UI: 201 Created
    end
```

## Return a copy (with queue hand-off and fine)

```mermaid
sequenceDiagram
    autonumber
    actor L as Librarian
    participant UI as React console
    participant API as LoanController
    participant S as LoanService
    participant F as FineService
    participant R as ReservationService
    participant DB as MySQL

    L->>UI: Return, choose physical condition
    UI->>API: PUT /api/v1/loans/{id}/return {condition}
    API->>S: returnLoan(id, condition)
    S->>DB: load open loan
    S->>S: overdueDays = today - dueDate
    S->>DB: loan.status = RETURNED, returnedAt = now
    S->>DB: copy condition/status updated
    alt overdue beyond grace
        S->>F: assessOverdueFine(loan, overdueDays)
        F->>DB: insert Fine UNPAID (days - grace) * rate
        F->>DB: notification "fine added"
    end
    S->>R: offerNextAvailable(book)
    alt someone is waiting
        R->>DB: first PENDING reservation -> READY, hold 24h
        R->>DB: one AVAILABLE copy -> RESERVED
        R->>DB: notification "your book is ready"
    else nobody waiting
        R-->>S: null, copy stays AVAILABLE
    end
    S->>DB: audit LOAN_RETURNED
    S-->>API: ReturnResponse {loan, fine, offeredReservationId, message}
```

## Reserve a title (waitlist and hold expiry)

```mermaid
sequenceDiagram
    autonumber
    actor S as Student
    participant UI as React app
    participant API as ReservationController
    participant R as ReservationService
    participant J as ScheduledJobs
    participant DB as MySQL

    S->>UI: Join waitlist on a fully-borrowed title
    UI->>API: POST /api/v1/reservations {bookId}
    API->>R: create(bookId)
    R->>DB: count AVAILABLE copies
    alt a copy is free
        R-->>API: 400 "borrow it instead"
    else already queued
        R-->>API: 409
    else membership expired
        R-->>API: 403
    else ok
        R->>DB: insert PENDING with queuePosition = openCount + 1
        R-->>API: ReservationResponse
    end

    Note over J,DB: Every 10 minutes
    J->>R: expireStaleHolds()
    R->>DB: READY reservations with holdExpiresAt < now
    R->>DB: mark EXPIRED, release the copy
    R->>DB: resequence the queue
    R->>R: offer the copy to the next member
    R->>S: notification "hold expired"
```
