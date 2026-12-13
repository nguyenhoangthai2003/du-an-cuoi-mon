package library.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import library.model.Book;
import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.Loan;
import library.model.LoanStatus;
import library.model.Reader;
import library.model.ReaderType;
import library.model.ReturnCondition;
import library.repository.LoanRepository;
import library.repository.ReaderRepository;
import library.repository.Repositories;

// Dữ liệu mẫu cho chế độ File, cùng kịch bản với sql/02_sample_data.sql (làm ở Bước 6).
// Danh sách dưới đây là nguồn: script SQL phải có đúng 15 sách và 10 độc giả như vậy.
public class SampleData {

    private SampleData() {
    }

    // ===== ĐỘC GIẢ =====

    // 10 độc giả: 6 sinh viên, 4 giảng viên. DG005 bị khóa (thử BR-03),
    // DG003 và DG008 không có số điện thoại (SĐT không bắt buộc)
    public static List<Reader> readers() {
        return List.of(
                new Reader("DG001", "Nguyễn Văn An", "0912345678", ReaderType.STUDENT, true),
                new Reader("DG002", "Trần Thị Bình", "0923456789", ReaderType.STUDENT, true),
                new Reader("DG003", "Lê Minh Châu", null, ReaderType.STUDENT, true),
                new Reader("DG004", "Phạm Quốc Dũng", "0934567890", ReaderType.STUDENT, true),
                new Reader("DG005", "Hoàng Thị Em", "0945678901", ReaderType.STUDENT, false),
                new Reader("DG006", "Vũ Đức Phát", "0956789012", ReaderType.STUDENT, true),
                new Reader("DG007", "Đặng Thu Hà", "0967890123", ReaderType.LECTURER, true),
                new Reader("DG008", "Bùi Văn Hùng", null, ReaderType.LECTURER, true),
                new Reader("DG009", "Ngô Thanh Lan", "0978901234", ReaderType.LECTURER, true),
                new Reader("DG010", "Đỗ Minh Khôi", "0989012345", ReaderType.LECTURER, true));
    }

    // Chỉ nạp khi chưa có dữ liệu (file còn rỗng)
    public static void seedReaders(ReaderRepository repo) {
        if (!repo.findAll().isEmpty()) {
            return;
        }
        readers().forEach(repo::insert);
    }

    // ===== SÁCH VÀ BẢN SAO =====

    // Một dòng dữ liệu sách + số bản sao cần tạo
    private record BookSeed(String id, String title, String author, String category,
            int year, double price, int copies) {
    }

    // 15 đầu sách, tổng 35 bản sao (>= 30). Tên tác giả là dữ liệu giả.
    private static final List<BookSeed> BOOK_SEEDS = List.of(
            new BookSeed("S001", "Lập trình Java cơ bản", "Nguyễn Văn Hùng", "Lập trình", 2021, 120_000, 3),
            new BookSeed("S002", "Cấu trúc dữ liệu và giải thuật", "Trần Minh Tuấn", "Lập trình", 2019, 150_000, 2),
            new BookSeed("S003", "Cơ sở dữ liệu SQL Server", "Lê Thị Hoa", "Cơ sở dữ liệu", 2020, 135_000, 3),
            new BookSeed("S004", "Thiết kế web với HTML và CSS", "Phạm Quốc Bảo", "Web", 2022, 110_000, 2),
            new BookSeed("S005", "Lập trình hướng đối tượng", "Đặng Thu Hà", "Lập trình", 2018, 125_000, 3),
            new BookSeed("S006", "Mạng máy tính", "Vũ Đức Anh", "Mạng", 2017, 140_000, 2),
            new BookSeed("S007", "Kỹ thuật phần mềm", "Ngô Thanh Lan", "Phần mềm", 2020, 160_000, 2),
            new BookSeed("S008", "Toán rời rạc", "Bùi Văn Nam", "Toán", 2016, 90_000, 2),
            new BookSeed("S009", "Xác suất thống kê", "Hoàng Minh Khôi", "Toán", 2018, 95_000, 2),
            new BookSeed("S010", "Kinh tế vi mô", "Đỗ Thị Mai", "Kinh tế", 2019, 105_000, 2),
            new BookSeed("S011", "Marketing căn bản", "Lý Thanh Sơn", "Kinh tế", 2021, 115_000, 2),
            new BookSeed("S012", "Tiếng Anh chuyên ngành CNTT", "Trương Ngọc Ánh", "Ngoại ngữ", 2022, 85_000, 2),
            new BookSeed("S013", "Kỹ năng giao tiếp", "Phan Hoài Nam", "Kỹ năng", 2020, 70_000, 3),
            new BookSeed("S014", "Phát triển ứng dụng với Spring", "Nguyễn Hải Đăng", "Lập trình", 2023, 180_000, 3),
            new BookSeed("S015", "Trí tuệ nhân tạo cơ bản", "Lê Quang Vinh", "Công nghệ", 2024, 200_000, 2));

    // Hai bản sao có trạng thái khác AVAILABLE (để thống kê TK-04 có số liệu đa
    // dạng).
    // Các bản sao BORROWED sẽ do phần phiếu mượn quyết định sau.
    private static final Map<String, CopyStatus> COPY_STATUS = Map.of(
            "S008-02", CopyStatus.DAMAGED,
            "S013-03", CopyStatus.LOST);

    // Tạo 15 đầu sách kèm bản sao
    public static List<Book> books() {
        List<Book> result = new ArrayList<>();
        for (BookSeed s : BOOK_SEEDS) {
            Book b = new Book(s.id(), s.title(), s.author(), s.category(), s.year(), s.price());
            for (int i = 0; i < s.copies(); i++) {
                String copyId = b.nextCopyId(); // S001-01, S001-02...
                CopyStatus status = COPY_STATUS.getOrDefault(copyId, CopyStatus.AVAILABLE);
                BookCopy copy = new BookCopy(copyId, b.getId(), status);
                b.addCopy(copy);
            }
            result.add(b);
        }
        return result;
    }

    public static void seed(Repositories repos) {
        seedReaders(repos.readers());
        if (repos.books().findAll().isEmpty()) {
            books().forEach(repos.books()::insert);
            seedLoans(repos.loans(), LocalDate.now());
        }
    }

    // 15 phiếu mẫu, cùng kịch bản sql/02_sample_data.sql. Ngày tính tương đối so
    // với today.
    public static void seedLoans(LoanRepository loans, LocalDate today) {
        try {
            // 7 phiếu đã trả: dùng insert, vì S008-02 (Hư hỏng) và S013-03 (Mất) sẽ bị
            // create từ chối
            for (Loan l : returnedLoans(today))
                loans.insert(l);
            // 8 phiếu đang mượn: create tự chuyển 14 bản sao sang Đang mượn
            for (Loan l : activeLoans(today))
                loans.create(l);
            loans.markOverdue(today); // DG004, DG006 -> Quá hạn
        } catch (Exception e) {
            throw new IllegalStateException("Dữ liệu mẫu phiếu mượn sai: " + e.getMessage(), e);
        }
    }

    private static final DateTimeFormatter ID_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    // b: số ngày trước hôm nay lúc mượn; due: hạn trả tính từ hôm nay
    private static Loan newLoan(LocalDate today, String readerId, int b, int due, List<String> copyIds) {
        LocalDate borrow = today.minusDays(b);
        return new Loan("PM" + borrow.format(ID_DATE) + "-001", readerId, borrow, today.plusDays(due), copyIds);
    }

    private record Back(String copyId, int daysAgo, ReturnCondition cond, double fine) {
    }

    private static Loan returned(LocalDate today, String readerId, int b, int due, Back... backs) {
        List<String> ids = Arrays.stream(backs).map(Back::copyId).toList();
        Loan loan = newLoan(today, readerId, b, due, ids);
        for (Back x : backs)
            loan.detail(x.copyId()).orElseThrow()
                    .markReturned(today.minusDays(x.daysAgo()), x.cond(), x.fine());
        loan.setStatus(LoanStatus.RETURNED);
        return loan;
    }

    private static List<Loan> returnedLoans(LocalDate t) {
        ReturnCondition ok = ReturnCondition.NORMAL;
        return List.of(
                returned(t, "DG001", 40, -26, new Back("S002-02", 27, ok, 0)),
                returned(t, "DG002", 35, -21, new Back("S003-02", 17, ok, 20_000)),
                returned(t, "DG004", 45, -31, new Back("S008-01", 31, ok, 0),
                        new Back("S008-02", 29, ReturnCondition.DAMAGED, 37_000)),
                returned(t, "DG005", 50, -36, new Back("S013-01", 38, ok, 0),
                        new Back("S013-03", 36, ReturnCondition.LOST, 70_000)),
                returned(t, "DG007", 28, 2, new Back("S009-01", 12, ok, 0)),
                returned(t, "DG010", 8, 22, new Back("S015-01", 3, ok, 0)),
                returned(t, "DG009", 60, -30, new Back("S014-02", 33, ok, 0),
                        new Back("S005-02", 33, ok, 0)));
    }

    private static List<Loan> activeLoans(LocalDate t) {
        Loan dg009 = newLoan(t, "DG009", 22, 15, List.of("S011-01", "S012-01"));
        dg009.setExtended(true); // đã gia hạn, đặt TRƯỚC khi create
        return List.of(
                newLoan(t, "DG001", 3, 11, List.of("S001-01")),
                newLoan(t, "DG002", 5, 9, List.of("S002-01", "S003-01")),
                newLoan(t, "DG007", 10, 20, List.of("S005-01", "S007-01", "S014-01")),
                newLoan(t, "DG004", 25, -11, List.of("S004-01")),
                newLoan(t, "DG006", 20, -6, List.of("S006-01", "S010-01")),
                dg009,
                newLoan(t, "DG010", 2, 28, List.of("S015-01", "S001-02")),
                newLoan(t, "DG008", 1, 29, List.of("S015-02")));
    }
}