package library.repository.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;

import library.model.Reader;
import library.model.ReaderType;
import library.repository.ReaderRepository;

// Độc giả ↔ bảng reader. Chỉ viết mapRow, insert, update; các hàm còn lại đã có ở JdbcRepository.
public class JdbcReaderRepository extends JdbcRepository<Reader, String>
        implements ReaderRepository {

    public JdbcReaderRepository() {
        super("reader", "id");
    }

    @Override
    protected Reader mapRow(ResultSet rs) throws SQLException {
        // Cột phone cho phép NULL: getString trả về null, Reader chấp nhận null
        return new Reader(
                rs.getString("id"),
                rs.getString("name"),
                rs.getString("phone"),
                ReaderType.valueOf(rs.getString("reader_type")),
                rs.getBoolean("active"));
    }

    @Override
    public void insert(Reader r) {
        execute("INSERT INTO reader (id, name, phone, reader_type, active) VALUES (?, ?, ?, ?, ?)",
                r.getId(), r.getName(), r.getPhone(), r.getType(), r.isActive());
    }

    // Trả false nếu mã không tồn tại (không có dòng nào bị đổi)
    @Override
    public boolean update(Reader r) {
        return execute("UPDATE reader SET name = ?, phone = ?, reader_type = ?, active = ? WHERE id = ?",
                r.getName(), r.getPhone(), r.getType(), r.isActive(), r.getId()) > 0;
    }
}
