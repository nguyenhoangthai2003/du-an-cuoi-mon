package library.ui;

import library.model.LoanCriteria;
import library.model.LoanStatus;
import library.model.LoanSummary;
import library.model.Loan;
import library.model.Page;
import library.service.LoanService;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

/**
 * Menu mượn trả (phần của C). Mọi hành động chạy qua run(...) để chương trình không dừng vì lỗi (NFR-01);
 * khi D xong ConsoleUI.run(Action) thì đổi sang dùng hàm của D.
 */
public class LoanMenu {
    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    private static final DateTimeFormatter VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int PAGE_SIZE = 5;

    private final Input input;
    private final LoanService service;

    public LoanMenu(Input input, LoanService service) {
        this.input = input;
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
            switch (input.readInt("Chọn: ")) {
                case 1 -> run(this::borrow);
                case 2 -> run(this::extend);
                case 3 -> run(this::search);
                case 4 -> run(this::markOverdue);
                case 0 -> back = true;
                default -> System.out.println("Lựa chọn không hợp lệ, vui lòng chọn lại.");
            }
        }
    }

    private void borrow() throws Exception {
        String readerId = input.readLine("Mã độc giả (ví dụ DG001): ").trim();
        String raw = input.readLine("Mã các bản sao, cách nhau bằng dấu phẩy (ví dụ S001-01, S002-03): ");
        List<String> copyIds = Arrays.stream(raw.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        Loan loan = service.borrow(readerId, copyIds, LocalDate.now());
        System.out.println("Đã lập phiếu " + loan.getId() + ", mượn " + loan.getDetails().size()
                + " cuốn, hạn trả " + loan.getDueDate().format(VN));
    }

    private void extend() throws Exception {
        String loanId = input.readLine("Mã phiếu cần gia hạn: ").trim();
        Loan loan = service.extend(loanId, LocalDate.now());
        System.out.println("Đã gia hạn phiếu " + loan.getId() + ", hạn trả mới "
                + loan.getDueDate().format(VN));
    }

    private void markOverdue() {
        int n = service.markOverdue(LocalDate.now());
        System.out.println(n == 0 ? "Không có phiếu nào mới quá hạn." : "Đã đánh dấu quá hạn " + n + " phiếu.");
    }

    private void search() throws Exception {
        String readerId = input.readLine("Mã độc giả (Enter = tất cả): ");
        int s = input.readInt("Trạng thái (0 = tất cả, 1 = Đang mượn, 2 = Quá hạn, 3 = Đã trả): ");
        LoanStatus status = switch (s) {
            case 0 -> null;
            case 1 -> LoanStatus.BORROWING;
            case 2 -> LoanStatus.OVERDUE;
            case 3 -> LoanStatus.RETURNED;
            default -> throw new IllegalArgumentException("Trạng thái không hợp lệ");
        };
        LoanCriteria criteria = new LoanCriteria(readerId, status, null, null);
        int page = 1;
        while (true) {
            Page<LoanSummary> p = service.search(criteria, page, PAGE_SIZE);
            if (p.totalItems() == 0) {
                System.out.println("Không có phiếu mượn nào phù hợp.");
                return;
            }
            System.out.printf("%-15s %-6s %-18s %-10s %-10s %-10s %s%n",
                    "Mã phiếu", "ĐG", "Tên độc giả", "Ngày mượn", "Hạn trả", "Trạng thái", "Chưa trả");
            for (LoanSummary r : p.items()) {
                System.out.printf("%-15s %-6s %-18s %-10s %-10s %-10s %d/%d%n",
                        r.loanId(), r.readerId(), r.readerName(), r.borrowDate().format(VN),
                        r.dueDate().format(VN), r.status(), r.notReturned(), r.copyCount());
            }
            System.out.println("Trang " + p.page() + "/" + p.totalPages() + " (" + p.totalItems() + " phiếu)");
            String cmd = input.readLine("[n] trang sau  [p] trang trước  [0] thoát: ").trim().toLowerCase();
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
