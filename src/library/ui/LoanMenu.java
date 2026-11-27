package library.ui;

/**
 * Khung menu mượn trả (Bước 2). Các chức năng sẽ được nối vào ở Bước 3-4.
 * Mọi hành động chạy qua run(...) để chương trình không dừng vì lỗi (NFR-01);
 * khi D xong ConsoleUI.run(Action) thì đổi sang dùng hàm của D.
 */
public class LoanMenu {
    private final Input input;

    public LoanMenu(Input input) {
        this.input = input;
    }

    public void show() {
        boolean back = false;
        while (!back) {
            System.out.println("""

                    ===== MƯỢN SÁCH =====
                    1. Lập phiếu mượn
                    2. Gia hạn phiếu
                    3. Tra cứu phiếu mượn
                    0. Quay lại""");
            switch (input.readInt("Chọn: ")) {
                case 1 -> run(this::borrow);
                case 2 -> run(this::extend);
                case 3 -> run(this::search);
                case 0 -> back = true;
                default -> System.out.println("Lựa chọn không hợp lệ, vui lòng chọn lại.");
            }
        }
    }

    private void borrow() {
        System.out.println("(Chức năng mượn sách sẽ nối vào LoanService.borrow ở Bước 4)");
    }

    private void extend() {
        System.out.println("(Chức năng gia hạn sẽ nối vào LoanService.extend ở Bước 4)");
    }

    private void search() {
        System.out.println("(Chức năng tra cứu sẽ nối vào LoanRepository.search ở Bước 3)");
    }

    private void run(Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            System.out.println("Lỗi: " + e.getMessage());
        }
    }
}
