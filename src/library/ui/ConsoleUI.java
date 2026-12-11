package library.ui;

import java.util.List;
import java.util.function.Consumer;

import library.model.Page;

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

    private final BookMenu bookMenu;
    private final ReaderMenu readerMenu;
    private final LoanMenu loanMenu;

    public ConsoleUI(BookMenu bookMenu, ReaderMenu readerMenu, LoanMenu loanMenu) {
        this.bookMenu = bookMenu;
        this.readerMenu = readerMenu;
        this.loanMenu = loanMenu;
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
                    4. Trả sách (nối ở Bước 4)
                    5. Báo cáo, thống kê (nối ở Bước 3)
                    0. Thoát""");
            choice = Input.integer("Chọn: ", 0, 5);
            switch (choice) {
                case 1 -> run(bookMenu::run);
                case 2 -> run(readerMenu::run);
                case 3 -> run(loanMenu::show);
                case 4, 5 -> System.out.println("Chức năng này sẽ được nối ở bước sau.");
                default -> { }   // 0: thoát vòng lặp
            }
        } while (choice != 0);
        System.out.println("Tạm biệt!");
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
