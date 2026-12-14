package library.ui;

import java.sql.SQLException;
import java.util.Optional;

import library.repository.Repositories;
import library.repository.file.FileRepositories;
import library.repository.jdbc.JdbcRepositories;
import library.service.MigrationService;
import library.service.SampleData;

// Chọn nguồn dữ liệu lúc khởi động (FR-13): File hoặc SQL Server.
// Có thêm mục chuyển dữ liệu từ File sang SQL Server (FR-14).
public class SourceMenu {
    private SourceMenu() {
    }

    public static Repositories choose() {
        while (true) {
            System.out.println("=== CHỌN NGUỒN DỮ LIỆU ===");
            System.out.println("0. Thoát");
            System.out.println("1. File (thư mục data)");
            System.out.println("2. SQL Server");
            System.out.println("3. Chuyển dữ liệu từ File sang SQL Server (FR-14)");
            int choice = Input.integer("Chọn: ", 0, 3);
            if (choice == 0) {
                System.out.println("Tạm biệt!");
                System.exit(0);
            }
            if (choice == 1) {
                return openFile();
            }
            if (choice == 3) {
                migrateFileToSqlServer();
                continue; // chuyển xong quay lại màn hình chọn nguồn
            }
            Optional<Repositories> repos = openSqlServer();
            if (repos.isPresent()) {
                return repos.get();
            }
            // SQL Server lỗi: quay lại menu để chọn lại, không thoát chương trình
        }
    }

    private static Repositories openFile() {
        FileRepositories repos = new FileRepositories("data");
        SampleData.seed(repos); // chỉ nạp khi dữ liệu còn rỗng
        return repos;
    }

    private static Optional<Repositories> openSqlServer() {
        try {
            JdbcRepositories.checkConnection();
            return Optional.of(new JdbcRepositories());
        } catch (SQLException e) {
            System.out.println("Không kết nối được SQL Server: " + e.getMessage());
            System.out.println("Kiểm tra SQL Server đã bật và file db.properties, hoặc chọn nguồn File.");
            return Optional.empty();
        }
    }

    // FR-14: chuyển file sang CSDL, bỏ qua mã trùng, in số bản ghi đã chuyển / bỏ
    // qua.
    private static void migrateFileToSqlServer() {
        try {
            JdbcRepositories.checkConnection();
            FileRepositories from = new FileRepositories("data");
            if (from.books().findAll().isEmpty() && from.readers().findAll().isEmpty()) {
                System.out.println("Thư mục data chưa có dữ liệu. Hãy chạy chế độ File trước.");
                return;
            }
            MigrationService.Summary s = new MigrationService().migrateAll(from, new JdbcRepositories());
            printResult("Sách (kèm bản sao)", s.books());
            printResult("Độc giả", s.readers());
            printResult("Phiếu mượn", s.loans());
        } catch (SQLException e) {
            System.out.println("Không kết nối được SQL Server: " + e.getMessage());
        } catch (RuntimeException e) {
            // NFR-01: lỗi báo bằng tiếng Việt rồi quay lại menu, chương trình không dừng
            System.out.println("Chuyển dữ liệu bị lỗi: " + e.getMessage());
        }
    }

    private static void printResult(String name, MigrationService.Result r) {
        System.out.println(name + ": đã chuyển " + r.added() + ", bỏ qua " + r.skipped());
    }
}