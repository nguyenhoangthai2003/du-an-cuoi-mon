package library.ui;

import java.time.format.DateTimeFormatter;
import java.util.List;

import library.model.Loan;
import library.repository.LoanRepository;

/**
 * Khung loanMenu (Bước 2). Mọi thao tác chạy qua run(...) để chương trình không dừng vì lỗi.
 * Mục 2 và 3 sẽ nối vào LoanService ở Bước 4; khi D có ConsoleUI thì gọi show() từ menu chính.
 */
public class LoanMenu {
    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    private static final DateTimeFormatter VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final LoanRepository loans;

    public LoanMenu(LoanRepository loans) { this.loans = loans; }

    public void show() {
        boolean back = false;
        while (!back) {
            System.out.println("""

                    ===== MƯỢN SÁCH =====
                    1. Xem tất cả phiếu mượn
                    2. Lập phiếu mượn (nối ở Bước 4)
                    3. Gia hạn phiếu (nối ở Bước 4)
                    0. Quay lại""");
            switch (Input.integer("Chọn: ", 0, 3)) {
                case 1 -> run(this::listAll);
                case 2, 3 -> System.out.println("Chức năng này sẽ nối vào LoanService ở Bước 4.");
                default -> back = true;
            }
        }
    }

    private void listAll() {
        List<Loan> all = loans.findAll();
        if (all.isEmpty()) {
            System.out.println("Chưa có phiếu mượn nào.");
            return;
        }
        System.out.printf("%-15s %-8s %-11s %-11s %-10s %s%n",
                "Mã phiếu", "Độc giả", "Ngày mượn", "Hạn trả", "Trạng thái", "Chưa trả");
        for (Loan l : all) {
            System.out.printf("%-15s %-8s %-11s %-11s %-10s %d%n", l.getId(), l.getReaderId(),
                    l.getBorrowDate().format(VN), l.getDueDate().format(VN), l.getStatus().getLabel(),
                    l.notReturnedCount());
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
