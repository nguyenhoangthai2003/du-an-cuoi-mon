package library.ui;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import library.annotation.Author;
import library.model.Loan;
import library.model.LoanDetail;
import library.model.Page;
import library.model.ReturnCondition;
import library.model.ReturnLine;
import library.service.BookService;
import library.service.LoanService;
import library.service.LoanStats;
import library.service.MigrationService;
import library.service.ReaderService;
import library.service.ReportService;

/**
 * Menu chính của chương trình (Bước 2: khung).
 * Chỉ gọi các menu / service, không chứa SQL và không đọc ghi file.
 * Mọi thao tác chạy trong run(Action) để bắt mọi exception: báo lỗi tiếng Việt rồi quay lại menu (NFR-01).
 * Người phụ trách: D
 */
public class ConsoleUI {

    /** Một thao tác có thể ném exception. */
    @FunctionalInterface
    public interface Action {
        void run() throws Exception;
    }

    /** Lấy một trang dữ liệu: page đếm từ 1. */
    @FunctionalInterface
    public interface PageFetcher<T> {
        Page<T> fetch(int page, int size) throws Exception;
    }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM/yyyy");

    private final BookMenu bookMenu;
    private final ReaderMenu readerMenu;
    private final LoanMenu loanMenu;
    private final ReportService reports;
    private final LoanService loanService;   // mục Trả sách (FR-05)

    public ConsoleUI(BookMenu bookMenu, ReaderMenu readerMenu, LoanMenu loanMenu,
                     ReportService reports, LoanService loanService) {
        this.bookMenu = bookMenu;
        this.readerMenu = readerMenu;
        this.loanMenu = loanMenu;
        this.reports = reports;
        this.loanService = loanService;
    }

    /** Vòng lặp menu chính. */
    public void start() {
        int choice;
        do {
            System.out.println("""

                    ===== THƯ VIỆN MƯỢN - TRẢ =====
                    1. Quản lý sách
                    2. Quản lý độc giả
                    3. Mượn sách
                    4. Trả sách
                    5. Báo cáo, thống kê
                    6. Người phụ trách (@Author)
                    0. Thoát""");
            choice = Input.integer("Chọn: ", 0, 6);
            switch (choice) {
                case 1 -> run(bookMenu::run);
                case 2 -> run(readerMenu::run);
                case 3 -> run(loanMenu::show);
                case 4 -> run(this::returnMenu);
                case 5 -> reportMenu();
                case 6 -> printAuthors();
                default -> { }   // 0: thoát vòng lặp
            }
        } while (choice != 0);
        System.out.println("Tạm biệt!");
    }

    /** Các lớp service có gắn @Author, đọc lúc chạy bằng Reflection. */
    private static final List<Class<?>> SERVICES = List.of(BookService.class, ReaderService.class,
            LoanService.class, LoanStats.class, ReportService.class, MigrationService.class);

    /** In người phụ trách của từng service; getAnnotationsByType cho ra cả khi một lớp có nhiều @Author. */
    void printAuthors() {
        System.out.println("===== NGƯỜI PHỤ TRÁCH =====");
        for (Class<?> service : SERVICES) {
            System.out.println(service.getSimpleName() + ":");
            Author[] authors = service.getAnnotationsByType(Author.class);
            if (authors.length == 0) {
                System.out.println("  (chưa ghi @Author)");
            }
            for (Author a : authors) {
                System.out.printf("  - %s: %s%n", a.name(), a.task());
            }
        }
    }

    /** FR-05: trả cả phiếu hoặc từng cuốn, chọn tình trạng, in biên lai. */
    private void returnMenu() throws Exception {
        String loanId = Input.required("Mã phiếu mượn: ");
        Loan loan = loanService.getLoan(loanId);
        List<LoanDetail> open = loan.getDetails().stream().filter(d -> !d.isReturned()).toList();
        if (open.isEmpty()) {
            System.out.println("Phiếu " + loanId + " đã trả hết.");
            return;
        }
        System.out.println("Các bản sao chưa trả:");
        open.forEach(d -> System.out.println("  - " + d.getCopyId()));

        System.out.println("1. Trả cả phiếu (mọi cuốn bình thường)\n2. Trả từng cuốn\n0. Hủy");
        int mode = Input.integer("Chọn: ", 0, 2);
        if (mode == 0) return;
        LocalDate date = Input.optionalDate("Ngày trả");
        if (date == null) date = LocalDate.now();

        List<ReturnLine> lines = new ArrayList<>();
        if (mode == 1) {
            lines.addAll(loanService.returnBooks(loanId, List.of(), ReturnCondition.NORMAL, date));
        } else {
            final LocalDate returnDate = date;
            while (true) {
                List<String> left = loanService.getLoan(loanId).getDetails().stream()
                        .filter(d -> !d.isReturned()).map(LoanDetail::getCopyId).toList();
                if (left.isEmpty()) break;
                System.out.println("Còn chưa trả: " + String.join(", ", left));
                String copyId = Input.line("Mã bản sao cần trả (Enter để dừng): ");
                if (copyId.isEmpty()) break;
                ReturnCondition cond = Input.choose("Tình trạng: ", ReturnCondition.class);
                run(() -> lines.addAll(loanService.returnBooks(loanId, List.of(copyId), cond, returnDate)));
            }
        }
        if (lines.isEmpty()) {
            System.out.println("Chưa trả cuốn nào.");
            return;
        }
        System.out.println();
        System.out.print(loanService.receipt(loanId, lines));
    }

    /** Menu báo cáo, thống kê (FR-10). */
    private void reportMenu() {
        int choice;
        do {
            System.out.println("""

                    ===== BÁO CÁO, THỐNG KÊ =====
                    1. Độc giả đang quá hạn (TK-02)
                    2. Tiền phạt theo tháng (TK-03)
                    3. Số bản sao theo trạng thái (TK-04)
                    4. Top 5 sách được mượn nhiều (TK-01)
                    5. Lượt mượn theo thể loại (TK-05)
                    6. Xuất danh sách quá hạn ra HTML / CSV (FR-11)
                    0. Quay lại""");
            choice = Input.integer("Chọn: ", 0, 6);
            switch (choice) {
                case 1 -> run(this::showOverdue);
                case 2 -> run(this::showFineByMonth);
                case 3 -> run(this::showCopiesByStatus);
                case 4 -> run(this::showTopBooks);
                case 5 -> run(this::showLoansByCategory);
                case 6 -> run(this::exportOverdue);
                default -> { }
            }
        } while (choice != 0);
    }

    /** FR-11: ghi overdue.html và overdue.csv vào một thư mục. */
    private void exportOverdue() throws Exception {
        String dir = Input.optional("Thư mục lưu file");
        if (dir == null) dir = "report";
        var files = reports.exportOverdue(dir + "/overdue.html", dir + "/overdue.csv");
        System.out.println("Đã xuất:");
        files.forEach(f -> System.out.println("  " + f.toAbsolutePath()));
    }

    private void showOverdue() {
        List<ReportService.OverdueItem> items = reports.overdue();
        if (items.isEmpty()) {
            System.out.println("Không có độc giả nào quá hạn.");
            return;
        }
        System.out.printf("%-8s %-22s %-12s %-16s %-11s %-9s %s%n",
                "Mã ĐG", "Tên", "SĐT", "Mã phiếu", "Hạn trả", "Ngày trễ", "Phạt tạm tính");
        for (ReportService.OverdueItem i : items) {
            System.out.printf("%-8s %-22s %-12s %-16s %-11s %-9d %,.0f đ%n",
                    i.readerId(), i.readerName(), i.phone(), i.loanId(),
                    i.dueDate().format(DAY), i.daysLate(), i.fine());
        }
    }

    private void showFineByMonth() {
        var byMonth = reports.fineByMonth();
        if (byMonth.isEmpty()) {
            System.out.println("Chưa có khoản phạt nào.");
            return;
        }
        byMonth.forEach((month, total) ->
                System.out.printf("Tháng %s: %,.0f đ%n", month.format(MONTH), total));
        System.out.printf("Tổng cộng: %,.0f đ%n",
                byMonth.values().stream().mapToDouble(Double::doubleValue).sum());
    }

    private void showCopiesByStatus() {
        reports.copiesByStatus().forEach((status, count) ->
                System.out.printf("%-12s: %d%n", status.getLabel(), count));
    }

    private void showTopBooks() {
        var top = reports.topBooks(5);
        if (top.isEmpty()) {
            System.out.println("Chưa có lượt mượn nào.");
            return;
        }
        top.forEach(b -> System.out.printf("%-5s %-35s %d lượt%n", b.bookId(), b.title(), b.loans()));
    }

    private void showLoansByCategory() {
        var rows = reports.loansByCategory();
        if (rows.isEmpty()) {
            System.out.println("Chưa có lượt mượn nào.");
            return;
        }
        rows.forEach(c -> System.out.printf("%-20s %d lượt%n", c.category(), c.loans()));
    }

    /**
     * Chạy một thao tác và bắt mọi exception: in thông báo tiếng Việt rồi quay lại menu.
     * Chương trình không bao giờ dừng vì lỗi.
     */
    public static void run(Action action) {
        try {
            action.run();
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            System.out.println("Lỗi: " + msg);
        }
    }

    /**
     * Hiện kết quả từng trang. Gõ n = trang sau, p = trang trước, Enter hoặc 0 = thoát.
     *
     * @param size  số dòng mỗi trang
     * @param fetch lấy một trang theo (page, size)
     * @param print in danh sách của trang hiện tại
     */
    public static <T> void pager(int size, PageFetcher<T> fetch, Consumer<List<T>> print) throws Exception {
        int page = 1;
        while (true) {
            Page<T> p = fetch.fetch(page, size);
            if (p.items().isEmpty() && p.totalItems() == 0) {
                System.out.println("Không có dữ liệu.");
                return;
            }
            print.accept(p.items());
            System.out.printf("--- Trang %d/%d (%d kết quả) ---%n", p.page(), p.totalPages(), p.totalItems());
            String cmd = Input.line("[n] sau  [p] trước  [Enter] thoát: ").toLowerCase();
            if (cmd.equals("n") && p.page() < p.totalPages()) {
                page = p.page() + 1;
            } else if (cmd.equals("p") && p.page() > 1) {
                page = p.page() - 1;
            } else if (cmd.isEmpty() || cmd.equals("0")) {
                return;
            } else {
                System.out.println("Không có trang đó hoặc lệnh không hợp lệ.");
                page = p.page();
            }
        }
    }
}