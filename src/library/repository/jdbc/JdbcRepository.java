package library.repository.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import library.exception.DataAccessException;
import library.repository.GenericRepository;

// Phần JDBC dùng chung cho bảng có khóa chính MỘT cột (đặc tả mục 9.6).
// Lớp con chỉ cần viết mapRow, insert, update và các truy vấn riêng.
// Mọi câu SQL chạy bằng PreparedStatement; mỗi thao tác tự mở và tự đóng kết nối.
public abstract class JdbcRepository<T, ID> implements GenericRepository<T, ID> {
    // Tên bảng và tên cột là HẰNG do code truyền vào, không phải dữ liệu người dùng nhập,
    // nên nối chuỗi ở đây an toàn. Giá trị người dùng nhập luôn đi qua dấu ?.
    private final String table;
    private final String idColumn;

    protected JdbcRepository(String table, String idColumn) {
        this.table = table;
        this.idColumn = idColumn;
    }

    // Một dòng ResultSet thành một đối tượng. Chỉ đọc dữ liệu, không gọi rs.next().
    protected abstract T mapRow(ResultSet rs) throws SQLException;

    @Override
    public List<T> findAll() {
        return query("SELECT * FROM " + table + " ORDER BY " + idColumn);
    }

    @Override
    public Optional<T> findById(ID id) {
        return query("SELECT * FROM " + table + " WHERE " + idColumn + " = ?", id)
                .stream().findFirst();
    }

    @Override
    public boolean existsById(ID id) {
        return count("SELECT COUNT(*) FROM " + table + " WHERE " + idColumn + " = ?", id) > 0;
    }

    @Override
    public boolean deleteById(ID id) {
        return execute("DELETE FROM " + table + " WHERE " + idColumn + " = ?", id) > 0;
    }

    // ===== Tiện ích cho lớp con =====

    // SELECT nhiều dòng, mỗi dòng đi qua mapRow
    protected List<T> query(String sql, Object... params) {
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Lỗi truy vấn CSDL: " + e.getMessage(), e);
        }
    }

    // SELECT COUNT(*) ...: trả về một số
    protected long count(String sql, Object... params) {
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Lỗi đếm dữ liệu: " + e.getMessage(), e);
        }
    }

    // INSERT / UPDATE / DELETE: trả về số dòng bị ảnh hưởng (0 nghĩa là không có dòng nào đổi)
    protected int execute(String sql, Object... params) {
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Lỗi ghi CSDL: " + e.getMessage(), e);
        }
    }

    // Gán tham số vào các dấu ? theo thứ tự (đánh số từ 1)
    protected static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p == null) {
                // NULL không mang kiểu: SQL Server tự chuyển sang kiểu của cột
                ps.setNull(i + 1, Types.VARCHAR);
            } else if (p instanceof Enum<?> e) {
                ps.setString(i + 1, e.name());   // enum lưu bằng TÊN, khớp cột CHECK trong schema
            } else {
                ps.setObject(i + 1, p);          // String, số, boolean, LocalDate...
            }
        }
    }
}