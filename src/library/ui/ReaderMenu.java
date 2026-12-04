package library.ui;

import java.util.List;

import library.model.ReaderType;
import library.service.ReaderService;
import library.model.Reader;

public class ReaderMenu {
    private final ReaderService service;

    public ReaderMenu(ReaderService service) {
        this.service = service;
    }

    // Một thao tác có thể ném exception
    @FunctionalInterface
    private interface Action {
        void run() throws Exception;
    }

    public void run() {
        int choice;
        do {
            System.out.println("\n===== ĐỘC GIẢ =====");
            System.out.println("1. Xem danh sách");
            System.out.println("2. Thêm độc giả");
            System.out.println("3. Sửa độc giả");
            System.out.println("4. Xóa độc giả");
            System.out.println("5. Khóa / mở khóa thẻ");
            System.out.println("0. Quay lại");
            choice = Input.integer("Chọn: ", 0, 5);

            switch (choice) {
                case 1 -> execute(this::list);
                case 2 -> execute(this::add);
                case 3 -> execute(this::update);
                case 4 -> execute(this::delete);
                case 5 -> execute(this::toggleActive);
                default -> { }   // 0: thoát vòng lặp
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

    private void list() {
        List<Reader> all = service.allReaders();
        if (all.isEmpty()) {
            System.out.println("Chưa có độc giả nào.");
            return;
        }
        // Mỗi đoạn gạch bằng độ rộng cột + 2: 6, 22, 12, 12, 12
        String line = "+" + "-".repeat(8) + "+" + "-".repeat(24) + "+" + "-".repeat(14)
                + "+" + "-".repeat(14) + "+" + "-".repeat(14) + "+";
        System.out.println(line);
        System.out.printf("| %-6s | %-22s | %-12s | %-12s | %-12s |%n",
                "Mã", "Tên", "SĐT", "Loại", "Trạng thái");
        System.out.println(line);
        for (Reader r : all) {
            System.out.printf("| %-6s | %-22s | %-12s | %-12s | %-12s |%n",
                    r.getId(), cut(r.getName(), 22),
                    r.getPhone() == null ? "(chưa có)" : r.getPhone(),
                    r.getType().getLabel(),
                    r.isActive() ? "Còn hiệu lực" : "Đã khóa");
        }
        System.out.println(line);
    }

    private void add() throws Exception {
        String id = Input.required("Mã độc giả (dạng DG001): ");
        String name = Input.required("Tên: ");
        String phone = Input.optional("Số điện thoại");
        ReaderType type = Input.choose("Chọn loại độc giả: ", ReaderType.class);
        // Constructor kiểm tra dữ liệu, service kiểm tra trùng mã
        service.addReader(new Reader(id, name, phone, type, true));
        System.out.println("Thêm độc giả thành công.");
    }

    private void update() throws Exception {
        Reader old = service.getReader(Input.required("Mã độc giả cần sửa: "));
        System.out.println("Hiện tại: " + old);

        String name = Input.optional("Tên mới");
        String phone = Input.optional("SĐT mới");
        ReaderType type = Input.chooseOptional("Loại mới: ", ReaderType.class);

        // Dựng đối tượng mới: dữ liệu sai thì ném lỗi trước khi sửa gì,
        // nên không bao giờ bị sửa dở một nửa
        Reader updated = new Reader(old.getId(),
                name != null ? name : old.getName(),
                phone != null ? phone : old.getPhone(),
                type != null ? type : old.getType(),
                old.isActive());
        service.updateReader(updated);
        System.out.println("Sửa độc giả thành công.");
    }

    private void delete() throws Exception {
        String id = Input.required("Mã độc giả cần xóa: ");
        Reader r = service.getReader(id);
        if (!Input.confirm("Xóa " + r.getName() + "?")) {
            System.out.println("Đã hủy.");
            return;
        }
        service.deleteReader(id);
        System.out.println("Xóa độc giả thành công.");
    }

    private void toggleActive() throws Exception {
        Reader r = service.getReader(Input.required("Mã độc giả: "));
        boolean newState = !r.isActive();
        if (!Input.confirm((newState ? "Mở khóa" : "Khóa") + " thẻ của " + r.getName() + "?")) {
            System.out.println("Đã hủy.");
            return;
        }
        service.updateReader(new Reader(r.getId(), r.getName(), r.getPhone(),
                r.getType(), newState));
        System.out.println(newState ? "Đã mở khóa." : "Đã khóa thẻ.");
    }

    // Cắt chuỗi quá dài để bảng không lệch
    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
