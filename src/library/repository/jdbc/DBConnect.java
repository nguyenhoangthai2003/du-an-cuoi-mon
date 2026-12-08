package library.repository.jdbc;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

// Kết nối SQL Server. Cấu hình lấy từ file db.properties ở thư mục gốc project (url, user, password).
// Có thể ghi đè bằng tham số JVM: -Ddb.url=... -Ddb.user=... -Ddb.password=...
// Mật khẩu KHÔNG viết trong code và db.properties KHÔNG commit (đã có trong .gitignore).
public class DBConnect {
    private static final String CONFIG_FILE = "db.properties";

    private DBConnect() { }

    // Mở một kết nối mới. Nơi gọi phải đóng bằng try-with-resources.
    public static Connection getConnection() throws SQLException {
        Properties props = loadConfig();
        return DriverManager.getConnection(
                require(props, "url"),
                require(props, "user"),
                require(props, "password"));
    }

    // Không có file db.properties vẫn chạy được nếu truyền đủ -Ddb.* (thiếu sẽ báo rõ ở require)
    private static Properties loadConfig() throws SQLException {
        Properties props = new Properties();
        File file = new File(CONFIG_FILE);
        if (file.exists()) {
            try (FileInputStream in = new FileInputStream(file)) {
                props.load(in);
            } catch (IOException e) {
                throw new SQLException("Không đọc được " + CONFIG_FILE + ": " + e.getMessage(), e);
            }
        }
        return props;
    }

    // Ưu tiên -Ddb.<key>, rồi tới giá trị trong file
    private static String require(Properties props, String key) throws SQLException {
        String value = System.getProperty("db." + key, props.getProperty(key));
        if (value == null || value.isBlank()) {
            throw new SQLException("Thiếu cấu hình '" + key + "'. Tạo file " + CONFIG_FILE
                    + " (xem db.properties.example) hoặc truyền -Ddb." + key + "=...");
        }
        return value.trim();
    }
}
