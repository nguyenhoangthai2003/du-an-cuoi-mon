/* ======================================================================
   01_schema.sql - Tao CSDL library_loan (SQL Server)
   Chay trong SSMS: mo file, bam Execute (F5). Chay lai nhieu lan duoc.
   CANH BAO: script XOA CSDL library_loan neu da ton tai roi tao lai.
   Luu y: luu file dang UTF-8 co BOM de SSMS doc dung tieng Viet.
   ====================================================================== */

IF DB_ID('library_loan') IS NOT NULL
BEGIN
    ALTER DATABASE library_loan SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE library_loan;
END
GO

CREATE DATABASE library_loan;
GO

USE library_loan;
GO

/* Enum luu bang TEN (STUDENT, AVAILABLE...) chu khong luu so thu tu,
   them hoac doi thu tu hang trong enum se khong lam hong du lieu cu. */

/* ---------- Doc gia ---------- */
CREATE TABLE reader (
    id          VARCHAR(5)    NOT NULL,
    name        NVARCHAR(100) NOT NULL,
    phone       VARCHAR(10)   NULL,                 -- khong bat buoc
    reader_type VARCHAR(10)   NOT NULL,
    active      BIT           NOT NULL DEFAULT 1,   -- the con hieu luc
    CONSTRAINT PK_reader PRIMARY KEY (id),
    CONSTRAINT CK_reader_id    CHECK (id LIKE 'DG[0-9][0-9][0-9]'),
    CONSTRAINT CK_reader_name  CHECK (LEN(LTRIM(RTRIM(name))) > 0),
    CONSTRAINT CK_reader_phone CHECK (phone IS NULL OR phone LIKE '0[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]'),
    CONSTRAINT CK_reader_type  CHECK (reader_type IN ('STUDENT', 'LECTURER'))
);
GO

/* ---------- Dau sach ---------- */
CREATE TABLE book (
    id           VARCHAR(4)    NOT NULL,
    title        NVARCHAR(200) NOT NULL,
    author       NVARCHAR(100) NOT NULL,
    category     NVARCHAR(50)  NOT NULL,
    publish_year INT           NOT NULL,
    price        DECIMAL(12,2) NOT NULL,
    CONSTRAINT PK_book PRIMARY KEY (id),
    CONSTRAINT CK_book_id    CHECK (id LIKE 'S[0-9][0-9][0-9]'),
    CONSTRAINT CK_book_year  CHECK (publish_year >= 1900),   -- can tren (nam hien tai) do tang ung dung kiem tra
    CONSTRAINT CK_book_price CHECK (price > 0)
);
GO

/* ---------- Ban sao (quan he 1-N voi book) ---------- */
CREATE TABLE book_copy (
    id      VARCHAR(7)  NOT NULL,                       -- S001-01
    book_id VARCHAR(4)  NOT NULL,
    status  VARCHAR(10) NOT NULL DEFAULT 'AVAILABLE',
    CONSTRAINT PK_book_copy PRIMARY KEY (id),
    CONSTRAINT CK_copy_id     CHECK (id LIKE 'S[0-9][0-9][0-9]-[0-9][0-9]'),
    CONSTRAINT CK_copy_status CHECK (status IN ('AVAILABLE', 'BORROWED', 'DAMAGED', 'LOST')),
    -- Xoa dau sach thi xoa luon cac ban sao cua no.
    -- Nhung ban sao da tung duoc muon (co trong loan_detail) thi FK ben duoi se CHAN viec xoa.
    CONSTRAINT FK_copy_book FOREIGN KEY (book_id) REFERENCES book (id) ON DELETE CASCADE
);
GO

/* ---------- Phieu muon ---------- */
CREATE TABLE loan (
    id          VARCHAR(20) NOT NULL,                   -- PM20261025-001
    reader_id   VARCHAR(5)  NOT NULL,
    borrow_date DATE        NOT NULL,
    due_date    DATE        NOT NULL,
    extended    BIT         NOT NULL DEFAULT 0,         -- da gia han chua (toi da 1 lan)
    status      VARCHAR(10) NOT NULL DEFAULT 'BORROWING',
    CONSTRAINT PK_loan PRIMARY KEY (id),
    CONSTRAINT CK_loan_status CHECK (status IN ('BORROWING', 'OVERDUE', 'RETURNED')),
    CONSTRAINT CK_loan_dates  CHECK (due_date > borrow_date),
    -- Doc gia da co phieu thi khong xoa duoc (khop BR-09 o tang ung dung)
    CONSTRAINT FK_loan_reader FOREIGN KEY (reader_id) REFERENCES reader (id)
);
GO

/* ---------- Dong phieu muon (quan he 1-N voi loan) ---------- */
CREATE TABLE loan_detail (
    loan_id          VARCHAR(20)   NOT NULL,
    copy_id          VARCHAR(7)    NOT NULL,
    return_date      DATE          NULL,                -- NULL = chua tra
    return_condition VARCHAR(10)   NULL,                -- NULL khi chua tra
    fine             DECIMAL(12,2) NOT NULL DEFAULT 0,
    CONSTRAINT PK_loan_detail PRIMARY KEY (loan_id, copy_id),
    CONSTRAINT CK_detail_condition CHECK (return_condition IS NULL OR return_condition IN ('NORMAL', 'DAMAGED', 'LOST')),
    CONSTRAINT CK_detail_fine      CHECK (fine >= 0),
    -- Chua tra thi chua co tinh trang khi tra
    CONSTRAINT CK_detail_returned  CHECK (return_date IS NOT NULL OR return_condition IS NULL),
    CONSTRAINT FK_detail_loan FOREIGN KEY (loan_id) REFERENCES loan (id) ON DELETE CASCADE,
    CONSTRAINT FK_detail_copy FOREIGN KEY (copy_id) REFERENCES book_copy (id)
);
GO

/* ---------- Chi muc cho cac truy van hay dung ---------- */
CREATE INDEX IX_copy_book_status ON book_copy (book_id, status);   -- FR-08: dem ban / ban ranh
CREATE INDEX IX_loan_reader      ON loan (reader_id, status);      -- FR-09 va BR-01, BR-02
CREATE INDEX IX_loan_status_due  ON loan (status, due_date);       -- FR-07: markOverdue
CREATE INDEX IX_detail_copy      ON loan_detail (copy_id);         -- thong ke theo sach
GO

PRINT N'Da tao xong CSDL library_loan.';
GO
