package library.ui;

import java.time.Year;
import java.util.List;
import library.model.Book;
import library.model.BookCopy;
import library.model.CopyStatus;

import library.model.Criteria.BookCriteria;
import library.model.Criteria.BookSort;
import library.model.Criteria.BookView;
import library.model.Page;
import library.service.BookService;

/**
 * Menu sách và bản sao (FR-01, FR-02, FR-08). Chỉ gọi service, không đụng repository.
 * Người phụ trách: A
 */
public class BookMenu {
    private static final int PAGE_SIZE = 5;

    private final BookService service;

    public BookMenu(BookService service) {
        this.service = service;
    }

    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    public void run() {
        int choice;
        do {
            System.out.println("\n===== SÁCH =====");
            System.out.println("1. Xem danh sách sách");
            System.out.println("2. Tìm sách (nhiều tiêu chí, sắp xếp, phân trang)");
            System.out.println("3. Thêm đầu sách");
            System.out.println("4. Sửa đầu sách");
            System.out.println("5. Xóa đầu sách");
            System.out.println("6. Thêm bản sao");
            System.out.println("7. Xem bản sao của một đầu sách");
            System.out.println("8. Đổi trạng thái bản sao");
            System.out.println("0. Quay lại");
            choice = Input.integer("Chọn: ", 0, 8);

            switch (choice) {
                case 1 -> execute(() -> showPages(BookCriteria.none()));
                case 2 -> execute(this::search);
                case 3 -> execute(this::add);
                case 4 -> execute(this::update);
                case 5 -> execute(this::delete);
                case 6 -> execute(this::addCopies);
                case 7 -> execute(this::listCopies);
                case 8 -> execute(this::changeStatus);
                default -> { }
            }
        } while (choice != 0);
    }

    // Bắt mọi lỗi và in thông báo, không bao giờ để chương trình dừng
    private void execute(Action action) { 
        try {
            action.run();
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            System.out.println("Lỗi: " + msg);
        }
    }

    // FR-08: nhập tiêu chí rồi hiện kết quả từng trang
    private void search() {
        System.out.println("Nhập tiêu chí (Enter để bỏ qua tiêu chí đó):");
        String title = Input.optional("Tên sách chứa");
        String author = Input.optional("Tác giả chứa");
        String category = Input.optional("Thể loại chứa");
        Integer yearFrom = Input.optionalInt("Năm xuất bản từ", 1900, Year.now().getValue());
        Integer yearTo = Input.optionalInt("Năm xuất bản đến", 1900, Year.now().getValue());
        boolean availableOnly = Input.confirm("Chỉ hiện sách còn bản rảnh?");
        System.out.println("Sắp xếp theo:");
        BookSort sort = Input.choose("Chọn: ", BookSort.class);
        showPages(new BookCriteria(title, author, category, yearFrom, yearTo, sort, availableOnly));
    }

    // Hiện từng trang: n = trang sau, p = trang trước, số = nhảy tới trang, 0 = thoát
    private void showPages(BookCriteria criteria) {
        int page = 1;
        while (true) {
            Page<BookView> p = service.search(criteria, page, PAGE_SIZE);
            if (p.totalItems() == 0) {
                System.out.println("Không tìm thấy sách nào.");
                return;
            }
            if (page > p.totalPages()) {      // trang vượt quá thì lùi về trang cuối
                page = p.totalPages();
                continue;
            }
            printTable(p.items());
            System.out.printf("Trang %d/%d - tổng %d đầu sách%n", p.page(), p.totalPages(), p.totalItems());
            if (p.totalPages() == 1) {
                return;
            }
            String cmd = Input.line("[n] sau, [p] trước, [số] tới trang, [0] thoát: ").toLowerCase();
            if (cmd.equals("0")) {
                return;
            } else if (cmd.equals("n")) {
                page = Math.min(page + 1, p.totalPages());
            } else if (cmd.equals("p")) {
                page = Math.max(page - 1, 1);
            } else {
                try {
                    page = Math.max(1, Math.min(Integer.parseInt(cmd), p.totalPages()));
                } catch (NumberFormatException e) {
                    System.out.println("Lệnh không hợp lệ!");
                }
            }
        }
    }

    private void printTable(List<BookView> rows) {
        String line = "+" + "-".repeat(7) + "+" + "-".repeat(30) + "+" + "-".repeat(20) + "+"
                + "-".repeat(14) + "+" + "-".repeat(6) + "+" + "-".repeat(7) + "+" + "-".repeat(7) + "+"
                + "-".repeat(8) + "+";
        System.out.println(line);
        System.out.printf("| %-5s | %-28s | %-18s | %-12s | %-4s | %-5s | %-5s | %-6s |%n",
                "Mã", "Tên sách", "Tác giả", "Thể loại", "Năm", "Tổng", "Rảnh", "Lượt");
        System.out.println(line);
        for (BookView v : rows) {
            System.out.printf("| %-5s | %-28s | %-18s | %-12s | %-4d | %-5d | %-5d | %-6d |%n",
                    v.id(), cut(v.title(), 28), cut(v.author(), 18), cut(v.category(), 12),
                    v.year(), v.totalCopies(), v.available(), v.loanCount());
        }
        System.out.println(line);
    }

    private void add() throws Exception {
        String id = Input.required("Mã đầu sách (dạng S001): ");
        String title = Input.required("Tên sách: ");
        String author = Input.required("Tác giả: ");
        String category = Input.required("Thể loại: ");
        int year = Input.integer("Năm xuất bản: ", 1, 9999);
        double price = Input.decimal("Giá sách (đ): ", 0);
        int copies = Input.integer("Số bản sao ban đầu (0-50): ", 0, 50);
        // Constructor kiểm tra dữ liệu (BR-08), service kiểm tra trùng mã
        service.addBook(new Book(id, title, author, category, year, price), copies);
        System.out.println("Thêm đầu sách thành công.");
    }

    private void update() throws Exception {
        Book old = service.getBook(Input.required("Mã đầu sách cần sửa: "));
        System.out.println("Hiện tại: " + old);

        String title = Input.optional("Tên mới");
        String author = Input.optional("Tác giả mới");
        String category = Input.optional("Thể loại mới");
        Integer year = Input.optionalInt("Năm xuất bản mới", 1, 9999);
        Double price = Input.optionalDecimal("Giá mới", 0);

        // Dựng đối tượng mới: sai dữ liệu thì ném lỗi trước khi sửa gì (không bị sửa dở)
        Book updated = new Book(old.getId(),
                title != null ? title : old.getTitle(),
                author != null ? author : old.getAuthor(),
                category != null ? category : old.getCategory(),
                year != null ? year : old.getPublishYear(),
                price != null ? price : old.getPrice());
        service.updateBook(updated);
        System.out.println("Sửa đầu sách thành công.");
    }

    private void delete() throws Exception {
        String id = Input.required("Mã đầu sách cần xóa: ");
        Book b = service.getBook(id);
        if (!Input.confirm("Xóa \"" + b.getTitle() + "\" cùng " + b.getCopies().size() + " bản sao?")) {
            System.out.println("Đã hủy.");
            return;
        }
        service.deleteBook(id);
        System.out.println("Xóa đầu sách thành công.");
    }

    private void addCopies() throws Exception {
        String id = Input.required("Mã đầu sách: ");
        service.getBook(id);   // không có thì báo lỗi ngay, khỏi hỏi số lượng
        int n = Input.integer("Số bản sao muốn thêm (1-50): ", 1, 50);
        List<String> ids = service.addCopies(id, n);
        System.out.println("Đã thêm " + ids.size() + " bản sao: " + String.join(", ", ids));
    }

    private void listCopies() throws Exception {
        Book b = service.getBook(Input.required("Mã đầu sách: "));
        System.out.println(b);
        if (b.getCopies().isEmpty()) {
            System.out.println("Đầu sách này chưa có bản sao nào.");
            return;
        }
        for (BookCopy c : b.getCopies()) {
            System.out.println("  " + c);
        }
    }

    private void changeStatus() throws Exception {
        String copyId = Input.required("Mã bản sao (dạng S001-01): ");
        System.out.println("Chọn trạng thái mới:");
        CopyStatus status = Input.choose("Chọn: ", CopyStatus.class);
        service.changeCopyStatus(copyId, status);
        System.out.println("Đã đổi trạng thái bản sao " + copyId + " thành \"" + status + "\".");
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
