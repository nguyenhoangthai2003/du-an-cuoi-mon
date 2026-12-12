package library.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import library.model.Book;
import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.Reader;
import library.model.ReaderType;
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

        // Nạp toàn bộ dữ liệu mẫu; mỗi loại chỉ nạp khi repository còn rỗng
    public static void seed(Repositories repos) {
        seedReaders(repos.readers());
        if (repos.books().findAll().isEmpty()) {
            books().forEach(repos.books()::insert);   // sách mang theo bản sao bên trong
        }
        // TODO: 15 phiếu mượn, chờ LoanDetail của D
    }
}