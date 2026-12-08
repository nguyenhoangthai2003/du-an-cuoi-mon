/* ======================================================================
   02_sample_data.sql - Du lieu mau cho library_loan
   Chay SAU 01_schema.sql. Cung kich ban voi SampleData.java (che do File).
   Ngay thang tinh theo HOM NAY (GETDATE) nen chay luc nao cung co phieu
   dang muon, qua han, da tra. Chay lai 01 roi 02 de dat lai du lieu.
   Luu y: luu file dang UTF-8 co BOM de SSMS doc dung tieng Viet.
   ====================================================================== */

USE library_loan;
GO

/* ---------- 10 doc gia: 6 sinh vien, 4 giang vien ---------- */
INSERT INTO reader (id, name, phone, reader_type, active) VALUES
('DG001', N'Nguyễn Văn An',   '0912345678', 'STUDENT',  1),
('DG002', N'Trần Thị Bình',   '0923456789', 'STUDENT',  1),
('DG003', N'Lê Minh Châu',    NULL,         'STUDENT',  1),
('DG004', N'Phạm Quốc Dũng',  '0934567890', 'STUDENT',  1),
('DG005', N'Hoàng Thị Em',    '0945678901', 'STUDENT',  0),   -- the bi khoa (thu BR-03)
('DG006', N'Vũ Đức Phát',     '0956789012', 'STUDENT',  1),
('DG007', N'Đặng Thu Hà',     '0967890123', 'LECTURER', 1),
('DG008', N'Bùi Văn Hùng',    NULL,         'LECTURER', 1),
('DG009', N'Ngô Thanh Lan',   '0978901234', 'LECTURER', 1),
('DG010', N'Đỗ Minh Khôi',    '0989012345', 'LECTURER', 1);
GO

/* ---------- 15 dau sach ---------- */
INSERT INTO book (id, title, author, category, publish_year, price) VALUES
('S001', N'Lập trình Java cơ bản',        N'Nguyễn Văn Hùng',  N'Lập trình',     2021, 120000),
('S002', N'Cấu trúc dữ liệu và giải thuật', N'Trần Minh Tuấn', N'Lập trình',     2019, 150000),
('S003', N'Cơ sở dữ liệu SQL Server',     N'Lê Thị Hoa',       N'Cơ sở dữ liệu', 2020, 135000),
('S004', N'Thiết kế web với HTML và CSS', N'Phạm Quốc Bảo',    N'Web',           2022, 110000),
('S005', N'Lập trình hướng đối tượng',    N'Đặng Thu Hà',      N'Lập trình',     2018, 125000),
('S006', N'Mạng máy tính',                N'Vũ Đức Anh',       N'Mạng',          2017, 140000),
('S007', N'Kỹ thuật phần mềm',            N'Ngô Thanh Lan',    N'Phần mềm',      2020, 160000),
('S008', N'Toán rời rạc',                 N'Bùi Văn Nam',      N'Toán',          2016,  90000),
('S009', N'Xác suất thống kê',            N'Hoàng Minh Khôi',  N'Toán',          2018,  95000),
('S010', N'Kinh tế vi mô',                N'Đỗ Thị Mai',       N'Kinh tế',       2019, 105000),
('S011', N'Marketing căn bản',            N'Lý Thanh Sơn',     N'Kinh tế',       2021, 115000),
('S012', N'Tiếng Anh chuyên ngành CNTT',  N'Trương Ngọc Ánh',  N'Ngoại ngữ',     2022,  85000),
('S013', N'Kỹ năng giao tiếp',            N'Phan Hoài Nam',    N'Kỹ năng',       2020,  70000),
('S014', N'Phát triển ứng dụng với Spring', N'Nguyễn Hải Đăng', N'Lập trình',    2023, 180000),
('S015', N'Trí tuệ nhân tạo cơ bản',      N'Lê Quang Vinh',    N'Công nghệ',     2024, 200000);
GO

/* ---------- 35 ban sao: sinh ma S001-01, S001-02... theo so ban cua tung sach ---------- */
INSERT INTO book_copy (id, book_id, status)
SELECT b.id + '-' + RIGHT('0' + CAST(nums.k AS VARCHAR(2)), 2), b.id, 'AVAILABLE'
FROM book b
JOIN (VALUES ('S001', 3), ('S002', 2), ('S003', 3), ('S004', 2), ('S005', 3),
             ('S006', 2), ('S007', 2), ('S008', 2), ('S009', 2), ('S010', 2),
             ('S011', 2), ('S012', 2), ('S013', 3), ('S014', 3), ('S015', 2)) AS c(book_id, cnt)
     ON c.book_id = b.id
JOIN (VALUES (1), (2), (3)) AS nums(k) ON nums.k <= c.cnt;
GO

/* Trang thai ban sao phai KHOP voi cac phieu muon ben duoi */
UPDATE book_copy SET status = 'BORROWED'
WHERE id IN ('S001-01', 'S001-02', 'S002-01', 'S003-01', 'S004-01', 'S005-01', 'S006-01',
             'S007-01', 'S010-01', 'S011-01', 'S012-01', 'S014-01', 'S015-01', 'S015-02');  -- 14 ban dang muon
UPDATE book_copy SET status = 'DAMAGED' WHERE id = 'S008-02';   -- tra bao hu hong
UPDATE book_copy SET status = 'LOST'    WHERE id = 'S013-03';   -- tra bao mat
GO

/* ---------- 15 phieu muon + chi tiet (ngay tinh theo hom nay) ----------
   b   = muon cach day b ngay;  due = han tra tinh tu hom nay (am = da qua han)
   Moi phieu co ngay muon khac nhau nen ma phieu luon la PMyyyymmdd-001.
   Toan bo nam trong MOT batch (khong co GO) de dung duoc bien bang. */
DECLARE @today DATE = CAST(GETDATE() AS DATE);

DECLARE @l TABLE (b INT, due INT, reader_id VARCHAR(5), extended BIT, status VARCHAR(10), id VARCHAR(20));
INSERT INTO @l (b, due, reader_id, extended, status) VALUES
-- 8 phieu dang muon / qua han
(3,   11, 'DG001', 0, 'BORROWING'),   -- 1 cuon
(5,    9, 'DG002', 0, 'BORROWING'),   -- 2 cuon
(10,  20, 'DG007', 0, 'BORROWING'),   -- giang vien, 3 cuon
(25, -11, 'DG004', 0, 'OVERDUE'),     -- qua han 11 ngay (thu BR-02)
(20,  -6, 'DG006', 0, 'OVERDUE'),     -- qua han 6 ngay, 2 cuon
(22,  15, 'DG009', 1, 'BORROWING'),   -- da gia han 1 lan (30 + 7 ngay)
(2,   28, 'DG010', 0, 'BORROWING'),   -- 2 cuon, trong do S015-01
(1,   29, 'DG008', 0, 'BORROWING'),   -- S015-02 => S015 het ban ranh
-- 7 phieu da tra
(40, -26, 'DG001', 0, 'RETURNED'),    -- tra dung han
(35, -21, 'DG002', 0, 'RETURNED'),    -- tra tre 4 ngay, binh thuong => phat 20.000 (TC-04)
(45, -31, 'DG004', 0, 'RETURNED'),    -- 1 cuon tra dung han, 1 cuon tra tre 2 ngay va hu hong
(50, -36, 'DG005', 0, 'RETURNED'),    -- 1 cuon bao mat => phat bang gia sach (TC-05); sau do the bi khoa
(28,   2, 'DG007', 0, 'RETURNED'),
(8,   22, 'DG010', 0, 'RETURNED'),    -- S015 duoc muon them 1 luot (TK-07)
(60, -30, 'DG009', 0, 'RETURNED');

UPDATE @l SET id = 'PM' + CONVERT(CHAR(8), DATEADD(DAY, -b, @today), 112) + '-001';

INSERT INTO loan (id, reader_id, borrow_date, due_date, extended, status)
SELECT id, reader_id, DATEADD(DAY, -b, @today), DATEADD(DAY, due, @today), extended, status
FROM @l;

-- ret = tra cach day ret ngay (NULL = chua tra)
DECLARE @d TABLE (b INT, copy_id VARCHAR(7), ret INT NULL, cond VARCHAR(10) NULL, fine DECIMAL(12,2));
INSERT INTO @d (b, copy_id, ret, cond, fine) VALUES
(3,  'S001-01', NULL, NULL, 0),
(5,  'S002-01', NULL, NULL, 0), (5,  'S003-01', NULL, NULL, 0),
(10, 'S005-01', NULL, NULL, 0), (10, 'S007-01', NULL, NULL, 0), (10, 'S014-01', NULL, NULL, 0),
(25, 'S004-01', NULL, NULL, 0),
(20, 'S006-01', NULL, NULL, 0), (20, 'S010-01', NULL, NULL, 0),
(22, 'S011-01', NULL, NULL, 0), (22, 'S012-01', NULL, NULL, 0),
(2,  'S015-01', NULL, NULL, 0), (2,  'S001-02', NULL, NULL, 0),
(1,  'S015-02', NULL, NULL, 0),
(40, 'S002-02', 27, 'NORMAL', 0),
(35, 'S003-02', 17, 'NORMAL', 20000),                                    -- 5.000 x 4 ngay tre
(45, 'S008-01', 31, 'NORMAL', 0), (45, 'S008-02', 29, 'DAMAGED', 37000), -- 5.000 x 2 + 30% x 90.000
(50, 'S013-01', 38, 'NORMAL', 0), (50, 'S013-03', 36, 'LOST', 70000),    -- 100% x 70.000
(28, 'S009-01', 12, 'NORMAL', 0),
(8,  'S015-01', 3,  'NORMAL', 0),
(60, 'S014-02', 33, 'NORMAL', 0), (60, 'S005-02', 33, 'NORMAL', 0);

INSERT INTO loan_detail (loan_id, copy_id, return_date, return_condition, fine)
SELECT l.id, d.copy_id,
       CASE WHEN d.ret IS NULL THEN NULL ELSE DATEADD(DAY, -d.ret, @today) END,
       d.cond, d.fine
FROM @d d
JOIN @l l ON l.b = d.b;
GO

/* ---------- Kiem tra nhanh: ket qua mong doi ghi ben phai ---------- */
SELECT (SELECT COUNT(*) FROM reader)      AS so_doc_gia,     -- 10
       (SELECT COUNT(*) FROM book)        AS so_dau_sach,    -- 15
       (SELECT COUNT(*) FROM book_copy)   AS so_ban_sao,     -- 35
       (SELECT COUNT(*) FROM loan)        AS so_phieu,       -- 15
       (SELECT COUNT(*) FROM loan_detail) AS so_dong_phieu;  -- 24

SELECT status, COUNT(*) AS so_ban_sao FROM book_copy GROUP BY status;
-- AVAILABLE 19, BORROWED 14, DAMAGED 1, LOST 1

SELECT status, COUNT(*) AS so_phieu FROM loan GROUP BY status;
-- BORROWING 6, OVERDUE 2, RETURNED 7
GO
