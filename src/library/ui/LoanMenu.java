package library.ui;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary;
import library.model.Loan;
import library.model.LoanStatus;
import library.model.Page;
import library.service.LoanService;

/**
 * Menu mượn sách (phần của C, nối vào LoanService ở Bước 4).
 * Mọi thao tác chạy qua run(...) nên lỗi nghiệp vụ chỉ in thông báo, chương trình không dừng và không có catch rỗng.
 * Khi D có ConsoleUI.run(Action) thì thay hàm run bên dưới bằng hàm của D.
 * Phần trả sách (returnBooks) do D thêm mục 5 vào đây.
 */
public class LoanMenu {
    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    private static final DateTimeFormatter VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int PAGE_SIZE = 5;

    private final LoanService service;

    public LoanMenu(LoanService service) {
        this.service = service;
    }

    public void show() {
        boolean back = false;
        while (!back) {
            System.out.println("""

                    ===== MƯỢN SÁCH =====
                    1. Lập phiếu mượn
                    2. Gia hạn phiếu
                    3. Tra cứu phiếu mượn
                    4. Cập nhật phiếu quá hạn
                    0. Quay lại""");
            switch (Input.integer("Chọn: ", 0, 4)) {
                case 1 -> run(this::borrow);
                case 2 -> run(this::extend);
                case 3 -> run(this::search);
                case 4 -> run(this::markOverdue);
                case 0 -> back = true;
                default -> System.out.println("Lựa chọn không hợp lệ, vui lòng chọn lại.");
            }
        }
    }

    /** FR-04: một phiếu, nhiều bản sao. */
    private void borrow() throws Exception {
        String readerId = Input.required("Mã độc giả (ví dụ DG001): ");
        String raw = Input.required("Mã các bản sao, cách nhau bằng dấu phẩy (ví dụ S001-01, S002-03): ");
        List<String> copyIds = Arrays.stream(raw.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        Loan loan = service.borrow(readerId, copyIds, LocalDate.now());
        System.out.println("Đã lập phiếu " + loan.getId() + ", mượn " + loan.getDetails().size()
                + " cuốn, hạn trả " + loan.getDueDate().format(VN));
    }

    /** FR-06. */
    private void extend() throws Exception {
        String loanId = Input.required("Mã phiếu cần gia hạn: ");
        Loan loan = service.extend(loanId, LocalDate.now());
        System.out.println("Đã gia hạn phiếu " + loan.getId() + ", hạn trả mới " + loan.getDueDate().format(VN));
    }

    /** FR-07 chạy khi khởi động; mục này cho phép chạy lại thủ công. */
    private void markOverdue() {
        int n = service.markOverdue(LocalDate.now());
        System.out.println(n == 0 ? "Không có phiếu nào mới quá hạn." : "Đã đánh dấu quá hạn " + n + " phiếu.");
    }

    /** FR-09: tra cứu có lọc và phân trang. */
    private void search() throws Exception {
        String readerId = Input.optional("Mã độc giả (Enter = tất cả): ");
        LoanStatus status = Input.chooseOptional("Trạng thái", LoanStatus.class);
        LocalDate from = Input.optionalDate("Mượn từ ngày dd/MM/yyyy (Enter = bỏ qua): ");
        LocalDate to = Input.optionalDate("Đến ngày dd/MM/yyyy (Enter = bỏ qua): ");
        LoanCriteria criteria = new LoanCriteria(readerId, status, from, to);
        int page = 1;
        while (true) {
            Page<LoanSummary> p = service.search(criteria, page, PAGE_SIZE);
            if (p.items().isEmpty()) {
                System.out.println("Không có phiếu mượn nào phù hợp.");
                return;
            }
            System.out.printf("%-15s %-18s %-11s %-11s %-10s %-9s %s%n",
                    "Mã phiếu", "Tên độc giả", "Ngày mượn", "Hạn trả", "Trạng thái", "Chưa trả", "Tổng cuốn");
            for (LoanSummary r : p.items()) {
                System.out.printf("%-15s %-18s %-11s %-11s %-10s %-9d %d%n", r.id(), r.readerName(),
                        r.borrowDate().format(VN), r.dueDate().format(VN), r.status().getLabel(),
                        r.notReturned(), r.books());
            }
            System.out.println("Trang " + p.page() + "/" + p.totalPages());
            String cmd = Input.line("[n] trang sau  [p] trang trước  [0] thoát: ").toLowerCase();
            switch (cmd) {
                case "n" -> {
                    if (page < p.totalPages()) page++;
                    else System.out.println("Đang ở trang cuối.");
                }
                case "p" -> {
                    if (page > 1) page--;
                    else System.out.println("Đang ở trang đầu.");
                }
                case "0" -> {
                    return;
                }
                default -> System.out.println("Lệnh không hợp lệ.");
            }
        }
    }

    private void run(Action action) {
        try {
            action.run();
        } catch (Exception e) {
            System.out.println("Lỗi: " + e.getMessage());
        }
    }
}
