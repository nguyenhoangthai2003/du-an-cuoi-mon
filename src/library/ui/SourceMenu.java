package library.ui;

import java.sql.SQLException;
import java.util.Optional;

import library.repository.Repositories;
import library.repository.file.FileRepositories;
import library.repository.jdbc.JdbcRepositories;
import library.service.SampleData;

// Chọn nguồn dữ liệu lúc khởi động (FR-13): File hoặc SQL Server.
public class SourceMenu {
    private SourceMenu() {
    }

    public static Repositories choose() {
        while (true) {
            System.out.println("=== CHỌN NGUỒN DỮ LIỆU ===");
            System.out.println("1. File (thư mục data)");
            System.out.println("2. SQL Server");
            int choice = Input.integer("Chọn: ", 1, 2);
            if (choice == 1) {
                return openFile();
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
        SampleData.seed(repos);   // chỉ nạp khi dữ liệu còn rỗng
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
}