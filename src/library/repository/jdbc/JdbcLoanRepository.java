package library.repository.jdbc;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary;
import library.model.Loan;
import library.model.LoanStatus;
import library.model.Page;
import library.model.ReturnCondition;
import library.repository.LoanRepository;

/**
 * Bước 6 (JDBC): phần ĐỌC của kho phiếu mượn trên SQL Server. Phần ghi (create, markOverdue, returnCopy,
 * insert, update, deleteById) làm ở Bước 7 bằng transaction.
 *
 * Quy tắc: mọi giá trị người dùng nhập chỉ đi qua dấu ? của PreparedStatement, không nối vào chuỗi SQL.
 * Chỉ ghép vào SQL những đoạn cố định do code này viết (điều kiện WHERE và tên cột lấy từ enum/hằng số).
 * Tên bảng, cột: xem sql/schema-gia-dinh-phan-C.sql, đối chiếu sql/01_schema.sql của B.
 */
public class JdbcLoanRepository implements LoanRepository {

    /** Nguồn kết nối, ví dụ DBConnect::getConnection. Mỗi lần gọi trả một Connection, repository tự đóng. */
    @FunctionalInterface
    public interface ConnectionSource {
        Connection get() throws SQLException;
    }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final ConnectionSource connections;

    public JdbcLoanRepository(ConnectionSource connections) {
        this.connections = connections;
    }

    // =====================================================================
    // GenericRepository (đọc)
    // =====================================================================

    @Override
    public List<Loan> findAll() {
        return loadLoans("", List.of());
    }

    @Override
    public Optional<Loan> findById(String id) {
        List<Loan> found = loadLoans("WHERE l.id = ?", List.of(id));
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    @Override
    public boolean existsById(String id) {
        return exists("SELECT 1 FROM loan WHERE id = ?", List.of(id));
    }

    // =====================================================================
    // LoanRepository (đọc)
    // =====================================================================

    @Override
    public List<Loan> findByReader(String readerId) {
        return loadLoans("WHERE l.reader_id = ?", List.of(readerId));
    }

    /** Phiếu của độc giả đang chứa bản sao đó mà chưa trả (return_date IS NULL). */
    @Override
    public Optional<Loan> findByReaderAndCopy(String readerId, String copyId) {
        String sql = "SELECT l.id FROM loan l JOIN loan_detail d ON d.loan_id = l.id "
                + "WHERE l.reader_id = ? AND d.copy_id = ? AND d.return_date IS NULL";
        List<String> ids = queryIds(sql, List.of(readerId, copyId));
        return ids.isEmpty() ? Optional.empty() : findById(ids.get(0));
    }

    @Override
    public boolean existsByReader(String readerId) {
        return exists("SELECT 1 FROM loan WHERE reader_id = ?", List.of(readerId));
    }

    /** Đầu sách (S001) từng xuất hiện trong phiếu nào chưa: nối loan_detail với book_copy. */
    @Override
    public boolean existsByBook(String bookId) {
        return exists("SELECT 1 FROM loan_detail d JOIN book_copy c ON c.id = d.copy_id WHERE c.book_id = ?",
                List.of(bookId));
    }

    /** Mã phiếu kế tiếp trong ngày, dạng PM20261025-001: số lớn nhất trong ngày cộng 1. */
    @Override
    public String nextId(LocalDate date) {
        String prefix = "PM" + DAY.format(date) + "-";
        int max = 0;
        for (String id : queryIds("SELECT id FROM loan WHERE id LIKE ?", List.of(prefix + "%"))) {
            String tail = id.substring(prefix.length());
            if (tail.matches("\\d+")) max = Math.max(max, Integer.parseInt(tail));
        }
        if (max >= 999) throw new IllegalStateException("Đã hết số thứ tự phiếu trong ngày " + date);
        return prefix + String.format("%03d", max + 1);
    }

    /**
     * FR-09: JOIN loan với reader để lấy tên độc giả, gộp loan_detail để đếm sách; lọc theo LoanCriteria,
     * mới nhất trước, phân trang bằng OFFSET ... FETCH và đếm tổng bằng COUNT(*).
     */
    @Override
    public Page<LoanSummary> search(LoanCriteria criteria, int page, int size) {
        List<Object> params = new ArrayList<>();
        String where = buildWhere(criteria, params);

        long total = count("SELECT COUNT(*) FROM loan l " + where, params);

        String sql = "SELECT l.id, r.name AS reader_name, l.borrow_date, l.due_date, l.status, "
                + "COUNT(d.copy_id) AS books, "
                + "SUM(CASE WHEN d.return_date IS NULL THEN 1 ELSE 0 END) AS not_returned, "
                + "COALESCE(SUM(d.fine), 0) AS fine "
                + "FROM loan l JOIN reader r ON r.id = l.reader_id "
                + "LEFT JOIN loan_detail d ON d.loan_id = l.id "
                + where
                + " GROUP BY l.id, r.name, l.borrow_date, l.due_date, l.status "
                + "ORDER BY l.borrow_date DESC, l.id DESC "
                + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        List<Object> pageParams = new ArrayList<>(params);
        pageParams.add(Math.max(0, (page - 1) * size));
        pageParams.add(size);

        List<LoanSummary> items = new ArrayList<>();
        try (Connection c = connections.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, pageParams);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new LoanSummary(rs.getString("id"), rs.getString("reader_name"),
                            rs.getDate("borrow_date").toLocalDate(), rs.getDate("due_date").toLocalDate(),
                            LoanStatus.valueOf(rs.getString("status")), rs.getInt("books"),
                            rs.getInt("not_returned"), rs.getDouble("fine")));
                }
            }
        } catch (SQLException e) {
            throw dataError("Không tra cứu được phiếu mượn", e);
        }
        return toPage(items, page, size, total);
    }

    /** Điều kiện WHERE chỉ chứa dấu ?, giá trị đưa vào params theo đúng thứ tự. */
    private static String buildWhere(LoanCriteria c, List<Object> params) {
        List<String> parts = new ArrayList<>();
        if (c.readerId() != null) {
            parts.add("UPPER(l.reader_id) = UPPER(?)");
            params.add(c.readerId());
        }
        if (c.status() != null) {
            parts.add("l.status = ?");
            params.add(c.status().name());
        }
        if (c.from() != null) {
            parts.add("l.borrow_date >= ?");
            params.add(c.from());
        }
        if (c.to() != null) {
            parts.add("l.borrow_date <= ?");
            params.add(c.to());
        }
        return parts.isEmpty() ? "" : "WHERE " + String.join(" AND ", parts);
    }

    /** Tách riêng để nếu Page của A có hàm khởi tạo khác thì chỉ sửa một dòng ở đây. */
    private static Page<LoanSummary> toPage(List<LoanSummary> items, int page, int size, long total) {
        return new Page<>(items, page, size, total);
    }

    // =====================================================================
    // Phần ghi: Bước 7 (transaction, rollback)
    // =====================================================================

    @Override
    public void create(Loan loan) throws BusinessException, NotFoundException, DuplicateIdException {
        throw new UnsupportedOperationException("create: làm ở Bước 7 (transaction)");
    }

    @Override
    public int markOverdue(LocalDate today) {
        throw new UnsupportedOperationException("markOverdue: làm ở Bước 7 (một câu UPDATE có điều kiện)");
    }

    @Override
    public void returnCopy(String loanId, String copyId, LocalDate date, ReturnCondition cond, double fine)
            throws BusinessException, NotFoundException {
        throw new UnsupportedOperationException("returnCopy: D làm ở Bước 7");
    }

    @Override
    public void insert(Loan entity) {
        throw new UnsupportedOperationException("insert: làm ở Bước 7");
    }

    @Override
    public boolean update(Loan entity) {
        throw new UnsupportedOperationException("update: làm ở Bước 7");
    }

    @Override
    public boolean deleteById(String id) {
        throw new UnsupportedOperationException("deleteById: làm ở Bước 7");
    }

    // =====================================================================
    // Tiện ích truy vấn
    // =====================================================================

    /** Đọc các phiếu thỏa điều kiện kèm đầy đủ chi tiết; chi tiết lấy bằng MỘT câu IN, không truy vấn lặp từng phiếu. */
    private List<Loan> loadLoans(String where, List<Object> params) {
        String sql = "SELECT l.id, l.reader_id, l.borrow_date, l.due_date, l.status, l.extended "
                + "FROM loan l " + where + " ORDER BY l.borrow_date, l.id";
        List<Object[]> heads = new ArrayList<>();
        try (Connection c = connections.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    heads.add(new Object[]{rs.getString("id"), rs.getString("reader_id"),
                            rs.getDate("borrow_date").toLocalDate(), rs.getDate("due_date").toLocalDate(),
                            LoanStatus.valueOf(rs.getString("status")), rs.getBoolean("extended")});
                }
            }
        } catch (SQLException e) {
            throw dataError("Không đọc được phiếu mượn", e);
        }
        if (heads.isEmpty()) return new ArrayList<>();

        Map<String, List<Object[]>> details = loadDetails(heads);
        List<Loan> loans = new ArrayList<>();
        for (Object[] h : heads) {
            String id = (String) h[0];
            List<Object[]> rows = details.getOrDefault(id, List.of());
            if (rows.isEmpty()) throw new IllegalStateException("Phiếu " + id + " không có dòng chi tiết nào");
            List<String> copyIds = rows.stream().map(r -> (String) r[0]).toList();
            Loan loan = new Loan(id, (String) h[1], (LocalDate) h[2], (LocalDate) h[3], copyIds);
            loan.setStatus((LoanStatus) h[4]);
            loan.setExtended((Boolean) h[5]);
            for (Object[] r : rows) {
                LocalDate returnDate = (LocalDate) r[1];     // NULL trong CSDL nghĩa là chưa trả
                if (returnDate != null) {
                    ReturnCondition cond = r[2] == null ? ReturnCondition.NORMAL : ReturnCondition.valueOf((String) r[2]);
                    loan.detail((String) r[0]).orElseThrow().markReturned(returnDate, cond, (int) (double) r[3]);
                }
            }
            loans.add(loan);
        }
        return loans;
    }

    /** loan_id -> các dòng {copy_id, return_date (có thể null), return_condition (có thể null), fine}. */
    private Map<String, List<Object[]>> loadDetails(List<Object[]> heads) {
        String marks = String.join(", ", heads.stream().map(h -> "?").toList());
        String sql = "SELECT loan_id, copy_id, return_date, return_condition, fine FROM loan_detail "
                + "WHERE loan_id IN (" + marks + ") ORDER BY loan_id, copy_id";
        Map<String, List<Object[]>> map = new LinkedHashMap<>();
        try (Connection c = connections.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            for (Object[] h : heads) ps.setString(i++, (String) h[0]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date rd = rs.getDate("return_date");        // getDate trả null khi cột NULL
                    map.computeIfAbsent(rs.getString("loan_id"), k -> new ArrayList<>())
                            .add(new Object[]{rs.getString("copy_id"), rd == null ? null : rd.toLocalDate(),
                                    rs.getString("return_condition"), rs.getDouble("fine")});
                }
            }
        } catch (SQLException e) {
            throw dataError("Không đọc được chi tiết phiếu mượn", e);
        }
        return map;
    }

    private boolean exists(String sql, List<Object> params) {
        try (Connection c = connections.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw dataError("Không kiểm tra được dữ liệu phiếu mượn", e);
        }
    }

    private long count(String sql, List<Object> params) {
        try (Connection c = connections.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            throw dataError("Không đếm được phiếu mượn", e);
        }
    }

    private List<String> queryIds(String sql, List<Object> params) {
        List<String> ids = new ArrayList<>();
        try (Connection c = connections.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getString(1));
            }
        } catch (SQLException e) {
            throw dataError("Không đọc được mã phiếu mượn", e);
        }
        return ids;
    }

    private static void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            if (p instanceof LocalDate d) ps.setDate(i++, Date.valueOf(d));
            else if (p instanceof Integer n) ps.setInt(i++, n);
            else ps.setString(i++, (String) p);
        }
    }

    /** Đổi sang DataAccessException của B khi biết chữ ký constructor (hiện dùng IllegalStateException cho chắc biên dịch). */
    private static RuntimeException dataError(String message, SQLException e) {
        return new IllegalStateException(message + ": " + e.getMessage(), e);
    }
}
