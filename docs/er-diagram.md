# Data model (ER diagram)

```mermaid
erDiagram
    USER ||--o| MEMBER_PROFILE : "has membership"
    USER ||--o{ NOTIFICATION : receives
    USER ||--o{ LOAN : "issues (staff)"
    USER ||--o{ FINE : "settles"
    USER ||--o{ AUDIT_LOG : performs

    MEMBER_PROFILE ||--o{ LOAN : borrows
    MEMBER_PROFILE ||--o{ RESERVATION : requests
    MEMBER_PROFILE ||--o{ FINE : owes
    MEMBER_PROFILE ||--o{ REVIEW : writes

    CATEGORY ||--o{ BOOK : classifies
    CATEGORY ||--o| CATEGORY : "parent of"

    BOOK ||--o{ BOOK_COPY : "has physical copies"
    BOOK ||--o{ RESERVATION : "is reserved"
    BOOK ||--o{ REVIEW : "is reviewed"
    BOOK ||--o{ LOAN : "is borrowed as"

    BOOK_COPY ||--o{ LOAN : "is issued as"

    LOAN ||--o| FINE : "can raise"
    LOAN ||--o{ AUDIT_LOG : "changes"

    SYSTEM_SETTING {
        bigint id PK
        varchar setting_key UK
        varchar setting_value
        varchar description
    }

    USER {
        bigint id PK
        varchar name
        varchar email UK
        varchar password_hash
        varchar role "STUDENT | LIBRARIAN | ADMIN"
        varchar status "PENDING | ACTIVE | SUSPENDED"
        datetime created_at
    }

    MEMBER_PROFILE {
        bigint id PK
        bigint user_id FK,UK
        varchar roll_number UK
        varchar department
        int study_year
        varchar tier "UG | PG | FACULTY"
        date membership_expiry
        boolean blocked
        int late_returns
    }

    BOOK {
        bigint id PK
        varchar isbn13 UK
        varchar title
        varchar subtitle
        varchar authors
        varchar publisher
        int publish_year
        varchar language
        int pages
        bigint category_id FK
        text description
        varchar cover_url
        varchar tags
        decimal avg_rating
        int rating_count
    }

    BOOK_COPY {
        bigint id PK
        varchar accession_no UK
        bigint book_id FK
        varchar shelf
        varchar item_condition
        varchar status "AVAILABLE | ON_LOAN | RESERVED | LOST | DAMAGED | WITHDRAWN"
    }

    LOAN {
        bigint id PK
        bigint copy_id FK
        bigint book_id FK
        bigint member_id FK
        bigint issued_by_id FK
        datetime issued_at
        datetime due_at
        datetime returned_at
        int renew_count
        varchar status "ACTIVE | RETURNED | OVERDUE"
        double risk_score
        varchar risk_band "LOW | MEDIUM | HIGH"
    }

    RESERVATION {
        bigint id PK
        bigint book_id FK
        bigint member_id FK
        datetime requested_at
        int queue_position
        datetime ready_at
        datetime hold_expires_at
        varchar status "PENDING | READY | FULFILLED | CANCELLED | EXPIRED"
    }

    FINE {
        bigint id PK
        bigint loan_id FK
        bigint member_id FK
        decimal amount
        varchar reason
        varchar status "UNPAID | PAID | WAIVED"
        datetime settled_at
        bigint settled_by_id FK
        varchar waiver_note
    }

    REVIEW {
        bigint id PK
        bigint book_id FK
        bigint member_id FK
        int rating
        varchar comment
        datetime created_at
    }

    NOTIFICATION {
        bigint id PK
        bigint user_id FK
        varchar type
        varchar message
        datetime read_at
        datetime created_at
    }

    AUDIT_LOG {
        bigint id PK
        bigint actor_id
        varchar action
        varchar entity
        varchar entity_id
        text before_json
        text after_json
        datetime occurred_at
    }
```

## Design notes

- **Title vs copy.** `BOOK` is the bibliographic record; `BOOK_COPY` is the physical item with its own accession number, shelf and condition. Loans always target a copy, so two students can borrow the same title simultaneously.
- **Member id.** Loans, reservations, fines and reviews reference `MEMBER_PROFILE`, not `USER`, so staff accounts never accidentally appear as borrowers.
- **Money.** Fines are `DECIMAL(10,2)`, never floating point.
- **Soft state.** Copy status and loan status are explicit enums; nothing is deleted, so history stays auditable.
- **Settings.** Every rule lives in `SYSTEM_SETTING` and is read through `SettingsService` (cached, refreshed on write).
- **Indexes.** Unique keys on email, roll number, ISBN, accession number and `(book_id, member_id)` for reviews. Search/filter indexes on title, category, language, publish year and loan due dates. MySQL `FULLTEXT` index on title/subtitle/description/tags is created for a future database-side relevance upgrade.
- **Audit.** `AUDIT_LOG` is append-only: the service only inserts.
