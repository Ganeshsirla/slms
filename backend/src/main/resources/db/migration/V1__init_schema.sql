-- Smart Library Management System - initial schema (MySQL 8)
-- All timestamps are UTC. Business rules live in system_settings, never in code constants.

CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    name          VARCHAR(120) NOT NULL,
    email         VARCHAR(190) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    KEY idx_users_role (role)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE member_profiles (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    user_id           BIGINT      NOT NULL,
    roll_number       VARCHAR(40) NOT NULL,
    department        VARCHAR(80) NOT NULL,
    study_year        INT         NULL,
    tier              VARCHAR(20) NOT NULL,
    membership_expiry DATE        NOT NULL,
    blocked           BIT(1)      NOT NULL DEFAULT 0,
    late_returns      INT         NOT NULL DEFAULT 0,
    created_at        DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_members_roll (roll_number),
    UNIQUE KEY uk_members_user (user_id),
    CONSTRAINT fk_members_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE categories (
    id        BIGINT      NOT NULL AUTO_INCREMENT,
    name      VARCHAR(80) NOT NULL,
    parent_id BIGINT      NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_categories_name (name),
    CONSTRAINT fk_categories_parent FOREIGN KEY (parent_id) REFERENCES categories (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE books (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    isbn13       VARCHAR(13)  NULL,
    title        VARCHAR(255) NOT NULL,
    subtitle     VARCHAR(255) NULL,
    authors      VARCHAR(500) NOT NULL,
    publisher    VARCHAR(160) NULL,
    publish_year INT          NULL,
    language     VARCHAR(40)  NOT NULL DEFAULT 'English',
    pages        INT          NULL,
    category_id  BIGINT       NOT NULL,
    description  TEXT         NULL,
    cover_url    VARCHAR(500) NULL,
    tags         VARCHAR(500) NULL,
    avg_rating   DECIMAL(3, 2) NOT NULL DEFAULT 0,
    rating_count INT          NOT NULL DEFAULT 0,
    created_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_books_isbn (isbn13),
    KEY idx_books_title (title),
    KEY idx_books_category (category_id),
    KEY idx_books_language (language),
    KEY idx_books_year (publish_year),
    FULLTEXT KEY ft_books_search (title, subtitle, description, tags),
    CONSTRAINT fk_books_category FOREIGN KEY (category_id) REFERENCES categories (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE book_copies (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    accession_no VARCHAR(40) NOT NULL,
    book_id      BIGINT      NOT NULL,
    shelf        VARCHAR(40) NULL,
    item_condition VARCHAR(40) NOT NULL DEFAULT 'GOOD',
    status       VARCHAR(20) NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_copies_accession (accession_no),
    KEY idx_copies_book_status (book_id, status),
    CONSTRAINT fk_copies_book FOREIGN KEY (book_id) REFERENCES books (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE loans (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    copy_id       BIGINT      NOT NULL,
    book_id       BIGINT      NOT NULL,
    member_id     BIGINT      NOT NULL,
    issued_by_id  BIGINT      NULL,
    issued_at     DATETIME(6) NOT NULL,
    due_at        DATETIME(6) NOT NULL,
    returned_at   DATETIME(6) NULL,
    renew_count   INT         NOT NULL DEFAULT 0,
    status        VARCHAR(20) NOT NULL,
    risk_score    DOUBLE      NULL,
    risk_band     VARCHAR(10) NULL,
    created_at    DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_loans_member_status (member_id, status),
    KEY idx_loans_book_status (book_id, status),
    KEY idx_loans_due (due_at, status),
    KEY idx_loans_issued (issued_at),
    CONSTRAINT fk_loans_copy FOREIGN KEY (copy_id) REFERENCES book_copies (id),
    CONSTRAINT fk_loans_book FOREIGN KEY (book_id) REFERENCES books (id),
    CONSTRAINT fk_loans_member FOREIGN KEY (member_id) REFERENCES member_profiles (id),
    CONSTRAINT fk_loans_issuer FOREIGN KEY (issued_by_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE reservations (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    book_id        BIGINT      NOT NULL,
    member_id      BIGINT      NOT NULL,
    requested_at   DATETIME(6) NOT NULL,
    queue_position INT         NOT NULL,
    ready_at       DATETIME(6) NULL,
    hold_expires_at DATETIME(6) NULL,
    status         VARCHAR(20) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_reservations_book_status (book_id, status),
    KEY idx_reservations_member (member_id),
    KEY idx_reservations_hold (status, hold_expires_at),
    CONSTRAINT fk_res_book FOREIGN KEY (book_id) REFERENCES books (id),
    CONSTRAINT fk_res_member FOREIGN KEY (member_id) REFERENCES member_profiles (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE fines (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    loan_id       BIGINT        NOT NULL,
    member_id     BIGINT        NOT NULL,
    amount        DECIMAL(10, 2) NOT NULL,
    reason        VARCHAR(255)  NOT NULL,
    status        VARCHAR(20)   NOT NULL,
    created_at    DATETIME(6)   NOT NULL,
    settled_at    DATETIME(6)   NULL,
    settled_by_id BIGINT        NULL,
    waiver_note   VARCHAR(500)  NULL,
    PRIMARY KEY (id),
    KEY idx_fines_member_status (member_id, status),
    KEY idx_fines_loan (loan_id),
    CONSTRAINT fk_fines_loan FOREIGN KEY (loan_id) REFERENCES loans (id),
    CONSTRAINT fk_fines_member FOREIGN KEY (member_id) REFERENCES member_profiles (id),
    CONSTRAINT fk_fines_settler FOREIGN KEY (settled_by_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE reviews (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    book_id    BIGINT      NOT NULL,
    member_id  BIGINT      NOT NULL,
    rating     INT         NOT NULL,
    comment    VARCHAR(1000) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reviews_book_member (book_id, member_id),
    KEY idx_reviews_book (book_id),
    CONSTRAINT fk_reviews_book FOREIGN KEY (book_id) REFERENCES books (id),
    CONSTRAINT fk_reviews_member FOREIGN KEY (member_id) REFERENCES member_profiles (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE notifications (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT       NOT NULL,
    type       VARCHAR(40)  NOT NULL,
    message    VARCHAR(500) NOT NULL,
    read_at    DATETIME(6)  NULL,
    created_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_notifications_user (user_id, read_at),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE audit_logs (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    actor_id    BIGINT       NULL,
    action      VARCHAR(80)  NOT NULL,
    entity      VARCHAR(80)  NOT NULL,
    entity_id   VARCHAR(64)  NULL,
    before_json TEXT         NULL,
    after_json  TEXT         NULL,
    occurred_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_audit_at (occurred_at),
    KEY idx_audit_entity (entity, entity_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE system_settings (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    setting_key  VARCHAR(80)  NOT NULL,
    setting_value VARCHAR(190) NOT NULL,
    description  VARCHAR(255) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_settings_key (setting_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
