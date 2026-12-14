
package library.repository.jdbc;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import library.exception.BusinessException;
import library.exception.DataAccessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.CopyStatus;
import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary;
import library.model.Loan;
import library.model.LoanDetail;
import library.model.LoanStatus;
import library.model.Page;
import library.model.ReturnCondition;
import library.repository.LoanRepository;

/**
 * Bước 6 (JDBC): phần ĐỌC của kho phiếu mượn trên SQL Server. Bước 7: create bằng transaction (rollback khi lỗi)
 * và markOverdue bằng một câu UPDATE có điều kiện. returnCopy (D) cũng bằng transaction; insert, update đã làm; deleteById chưa làm.
 *
 * Quy tắc: mọi giá trị người dùng nhập chỉ đi qua dấu ? của PreparedStatement,
 * không nối vào chuỗi SQL. Chỉ ghép vào SQL những đoạn cố định do code này viết
 * (điều kiện WHERE và tên cột lấy từ enum/hằng số). Tên bảng, cột: xem
 * sql/schema-gia-dinh-phan-C.sql, đối chiếu sql/01_schema.sql của B.
 */
public class JdbcLoanRepository implements LoanRepository {

    /**
     * Nguồn kết nối, ví dụ DBConnect::getConnection. Mỗi lần gọi trả một
     * Connection, repository tự đóng.
     */
    @FunctionalInterface
    public interface ConnectionSource {

        Connection get() throws SQLException;
    }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    // ---- SQL tạo phiếu (Bước 8: Text Block, không nối chuỗi bằng dấu +) ----
    private static final String INSERT_LOAN = """
            INSERT INTO loan (id, reader_id, borrow_date, due_date, status, extended)
            VALUES (?, ?, ?, ?, ?, ?)
            """;

    /** UPDATE có điều kiện: 0 dòng nghĩa là không có bản sao đó hoặc nó không còn sẵn sàng. */
    private static final String BORROW_COPY = """
            UPDATE book_copy SET status = ?
            WHERE id = ? AND status = ?
            """;

    /** Lập phiếu mới: return_date để NULL (chưa trả), tiền phạt 0. */
    private static final String INSERT_DETAIL_NEW = """
            INSERT INTO loan_detail (loan_id, copy_id, fine)
            VALUES (?, ?, 0)
            """;

    /** Chép nguyên dòng chi tiết (FR-14): đủ return_date, return_condition, fine. */
    private static final String INSERT_DETAIL_FULL = """
            INSERT INTO loan_detail (loan_id, copy_id, return_date, return_condition, fine)
            VALUES (?, ?, ?, ?, ?)
            """;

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

    /**
     * Phiếu của độc giả đang chứa bản sao đó mà chưa trả (return_date IS NULL).
     */
    @Override
    public Optional<Loan> findByReaderAndCopy(String readerId, String copyId) {
        String sql = """
                SELECT l.id
                FROM loan l JOIN loan_detail d ON d.loan_id = l.id
                WHERE l.reader_id = ? AND d.copy_id = ? AND d.return_date IS NULL
                """;
        List<String> ids = queryIds(sql, List.of(readerId, copyId));
        return ids.isEmpty() ? Optional.empty() : findById(ids.get(0));
    }

    @Override
    public boolean existsByReader(String readerId) {
        return exists("SELECT 1 FROM loan WHERE reader_id = ?", List.of(readerId));
    }

    /**
     * Đầu sách (S001) từng xuất hiện trong phiếu nào chưa: nối loan_detail với
     * book_copy.
     */
    @Override
    public boolean existsByBook(String bookId) {
        return exists("SELECT 1 FROM loan_detail d JOIN book_copy c ON c.id = d.copy_id WHERE c.book_id = ?",
                List.of(bookId));
    }

    /**
     * Mã phiếu kế tiếp trong ngày, dạng PM20261025-001: số lớn nhất trong ngày
     * cộng 1.
     */
    @Override
    public String nextId(LocalDate date) {
        String prefix = "PM" + DAY.format(date) + "-";
        int max = 0;
        for (String id : queryIds("SELECT id FROM loan WHERE id LIKE ?", List.of(prefix + "%"))) {
            String tail = id.substring(prefix.length());
            if (tail.matches("\\d+")) {
                max = Math.max(max, Integer.parseInt(tail));
            }
        }
        if (max >= 999) {
            throw new IllegalStateException("Đã hết số thứ tự phiếu trong ngày " + date);
        }
        return prefix + String.format("%03d", max + 1);
    }

    /**
     * FR-09: JOIN loan với reader để lấy tên độc giả, gộp loan_detail để đếm
     * sách; lọc theo LoanCriteria, mới nhất trước, phân trang bằng OFFSET ...
     * FETCH và đếm tổng bằng COUNT(*).
     */
    @Override
    public Page<LoanSummary> search(LoanCriteria criteria, int page, int size) {
        List<Object> params = new ArrayList<>();
        String where = buildWhere(criteria, params);

        long total = count("SELECT COUNT(*) FROM loan l " + where, params);

        // where chỉ là đoạn điều kiện cố định do buildWhere viết, giá trị đi qua dấu ?
        String sql = """
                SELECT l.id, r.name AS reader_name, l.borrow_date, l.due_date, l.status,
                       COUNT(d.copy_id) AS books,
                       SUM(CASE WHEN d.return_date IS NULL THEN 1 ELSE 0 END) AS not_returned,
                       COALESCE(SUM(d.fine), 0) AS fine
                FROM loan l JOIN reader r ON r.id = l.reader_id
                LEFT JOIN loan_detail d ON d.loan_id = l.id
                %s
                GROUP BY l.id, r.name, l.borrow_date, l.due_date, l.status
                ORDER BY l.borrow_date DESC, l.id DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
                """.formatted(where);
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

    /**
     * Điều kiện WHERE chỉ chứa dấu ?, giá trị đưa vào params theo đúng thứ tự.
     */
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

    /**
     * Tách riêng để nếu Page của A có hàm khởi tạo khác thì chỉ sửa một dòng ở
     * đây.
     */
    private static Page<LoanSummary> toPage(List<LoanSummary> items, int page, int size, long total) {
        return new Page<>(items, page, size, total);
    }

    // =====================================================================
    // Phần ghi của C (Bước 7): transaction và UPDATE có điều kiện
    // =====================================================================
    /**
     * Lập phiếu trong MỘT transaction (mọi lệnh dùng cùng một Connection): kiểm
     * tra trùng mã và độc giả, INSERT phiếu, UPDATE từng bản sao CÓ ĐIỀU KIỆN
     * (chỉ khi đang AVAILABLE), batch INSERT chi tiết. Có bản sao không cập
     * nhật được (0 dòng) thì ROLLBACK toàn bộ: không phiếu, không bản sao nào
     * bị đổi (BR-04). UPDATE có điều kiện còn chặn trường hợp hai người cùng
     * mượn một bản sao cùng lúc: chỉ một người cập nhật được.
     */
    @Override
    public void create(Loan loan) throws BusinessException, NotFoundException, DuplicateIdException {
        try (Connection c = connections.get()) {
            c.setAutoCommit(false);
            try {
                createInTransaction(c, loan);
                c.commit();
            } catch (BusinessException | NotFoundException | DuplicateIdException | RuntimeException e) {
                rollback(c);
                throw e;
            } catch (SQLException e) {
                rollback(c);
                throw dataError("Không lập được phiếu mượn " + loan.getId(), e);
            }
        } catch (SQLException e) {
            throw dataError("Không mở hoặc đóng được kết nối khi lập phiếu mượn", e);
        }
    }

    private void createInTransaction(Connection c, Loan loan)
            throws SQLException, BusinessException, NotFoundException, DuplicateIdException {
        if (existsIn(c, "SELECT 1 FROM loan WHERE id = ?", loan.getId())) {
            throw new DuplicateIdException("Phiếu mượn", loan.getId());
        }
        if (!existsIn(c, "SELECT 1 FROM reader WHERE id = ?", loan.getReaderId())) {
            throw new NotFoundException("Độc giả", loan.getReaderId());
        }

        // 1) INSERT phiếu
        try (PreparedStatement ps = c.prepareStatement(INSERT_LOAN)) {
            ps.setString(1, loan.getId());
            ps.setString(2, loan.getReaderId());
            ps.setDate(3, Date.valueOf(loan.getBorrowDate()));
            ps.setDate(4, Date.valueOf(loan.getDueDate()));
            ps.setString(5, loan.getStatus().name());
            ps.setBoolean(6, loan.isExtended());
            ps.executeUpdate();
        }

        // 2) UPDATE bản sao có điều kiện: 0 dòng nghĩa là không có bản sao đó hoặc nó không còn sẵn sàng
        try (PreparedStatement ps = c.prepareStatement(BORROW_COPY)) {
            for (var d : loan.getDetails()) {
                ps.setString(1, CopyStatus.BORROWED.name());
                ps.setString(2, d.getCopyId());
                ps.setString(3, CopyStatus.AVAILABLE.name());
                if (ps.executeUpdate() == 0) {
                    Exception why = copyNotBorrowable(c, d.getCopyId());
                    if (why instanceof NotFoundException nf) {
                        throw nf;
                    }
                    throw (BusinessException) why;
                }
            }
        }

        // 3) batch INSERT chi tiết (return_date để NULL = chưa trả)
        try (PreparedStatement ps = c.prepareStatement(INSERT_DETAIL_NEW)) {
            for (var d : loan.getDetails()) {
                ps.setString(1, loan.getId());
                ps.setString(2, d.getCopyId());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * UPDATE ra 0 dòng: phân biệt "không tồn tại" (NotFound) với "không sẵn
     * sàng" (Business), kiểm tra trong cùng transaction.
     */
    private Exception copyNotBorrowable(Connection c, String copyId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT status FROM book_copy WHERE id = ?")) {
            ps.setString(1, copyId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new NotFoundException("Bản sao", copyId);
                }
                String status = rs.getString(1);
                String label;
                try {
                    label = CopyStatus.valueOf(status).getLabel();
                } catch (IllegalArgumentException e) {
                    label = status;   // giá trị lạ trong CSDL thì hiển thị nguyên văn
                }
                return new BusinessException("Bản sao " + copyId + " không sẵn sàng (" + label + ")");
            }
        }
    }

    private static void rollback(Connection c) {
        try {
            c.rollback();
        } catch (SQLException e) {
            System.err.println("Không rollback được: " + e.getMessage());
        }
    }

    private static boolean existsIn(Connection c, String sql, String value) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, value);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * FR-07 bằng MỘT câu UPDATE có điều kiện (không đọc rồi sửa từng phiếu):
     * đang mượn, hạn trả đã qua và còn ít nhất một dòng chi tiết chưa trả. Một
     * câu lệnh nên tự nó nguyên tử. Trả về số phiếu vừa đổi.
     */
    @Override
    public int markOverdue(LocalDate today) {
        String sql = """
                UPDATE loan SET status = ?
                WHERE status = ? AND due_date < ?
                  AND EXISTS (SELECT 1 FROM loan_detail d
                              WHERE d.loan_id = loan.id AND d.return_date IS NULL)
                """;
        try (Connection c = connections.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, LoanStatus.OVERDUE.name());
            ps.setString(2, LoanStatus.BORROWING.name());
            ps.setDate(3, Date.valueOf(today));
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw dataError("Không đánh dấu quá hạn được", e);
        }
    }

    /**
     * FR-05 bằng MỘT transaction (phần của D): 3 câu lệnh cùng một Connection, lỗi thì rollback hết.
     * 1) UPDATE dòng chi tiết CÓ ĐIỀU KIỆN return_date IS NULL: 0 dòng nghĩa là không có dòng đó hoặc đã trả rồi,
     *    nên không bao giờ trả hai lần (kể cả khi hai máy cùng trả một bản sao).
     * 2) UPDATE trạng thái bản sao theo tình trạng khi trả.
     * 3) Đóng phiếu bằng NOT EXISTS: chỉ thành "Đã trả" khi không còn dòng nào chưa trả.
     * Tiền phạt do tầng service tính (FinePolicy, BR-06), ở đây chỉ ghi lại.
     */
    @Override
    public void returnCopy(String loanId, String copyId, LocalDate date, ReturnCondition cond, double fine)
            throws BusinessException, NotFoundException {
        if (date == null) throw new BusinessException("Thiếu ngày trả");
        if (cond == null) throw new BusinessException("Thiếu tình trạng sách khi trả");
        if (fine < 0) throw new BusinessException("Tiền phạt không âm");

        try (Connection c = connections.get()) {
            c.setAutoCommit(false);
            try {
                returnCopyInTransaction(c, loanId, copyId, date, cond, fine);
                c.commit();
            } catch (BusinessException | NotFoundException | RuntimeException e) {
                rollback(c);
                throw e;
            } catch (SQLException e) {
                rollback(c);
                throw dataError("Không trả được bản sao " + copyId + " của phiếu " + loanId, e);
            }
        } catch (SQLException e) {
            throw dataError("Không mở hoặc đóng được kết nối khi trả sách", e);
        }
    }

    private void returnCopyInTransaction(Connection c, String loanId, String copyId, LocalDate date,
                                         ReturnCondition cond, double fine)
            throws SQLException, BusinessException, NotFoundException {
        if (!existsIn(c, "SELECT 1 FROM loan WHERE id = ?", loanId))
            throw new NotFoundException("Phiếu mượn", loanId);

        // 1) Đánh dấu đã trả: chỉ khi dòng này CHƯA trả
        String markDetail = """
                UPDATE loan_detail
                   SET return_date = ?, return_condition = ?, fine = ?
                 WHERE loan_id = ? AND copy_id = ? AND return_date IS NULL
                """;
        try (PreparedStatement ps = c.prepareStatement(markDetail)) {
            ps.setDate(1, Date.valueOf(date));
            ps.setString(2, cond.name());
            ps.setBigDecimal(3, BigDecimal.valueOf(fine));
            ps.setString(4, loanId);
            ps.setString(5, copyId);
            if (ps.executeUpdate() == 0) {
                Exception why = detailNotReturnable(c, loanId, copyId);
                if (why instanceof NotFoundException nf) throw nf;
                throw (BusinessException) why;
            }
        }

        // 2) Bản sao đổi trạng thái theo tình trạng khi trả
        try (PreparedStatement ps = c.prepareStatement("UPDATE book_copy SET status = ? WHERE id = ?")) {
            ps.setString(1, statusAfterReturn(cond).name());
            ps.setString(2, copyId);
            if (ps.executeUpdate() == 0) {
                throw new NotFoundException("Bản sao", copyId);
            }
        }

        // 3) Đóng phiếu khi không còn dòng nào chưa trả
        String closeLoan = """
                UPDATE loan
                   SET status = ?
                 WHERE id = ? AND status <> ?
                   AND NOT EXISTS (SELECT 1 FROM loan_detail d
                                    WHERE d.loan_id = loan.id AND d.return_date IS NULL)
                """;
        try (PreparedStatement ps = c.prepareStatement(closeLoan)) {
            ps.setString(1, LoanStatus.RETURNED.name());
            ps.setString(2, loanId);
            ps.setString(3, LoanStatus.RETURNED.name());
            ps.executeUpdate();
        }
    }

    /** UPDATE chi tiết ra 0 dòng: không có dòng đó (NotFound) hay đã trả rồi (Business). Kiểm tra trong cùng transaction. */
    private static Exception detailNotReturnable(Connection c, String loanId, String copyId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT return_date FROM loan_detail WHERE loan_id = ? AND copy_id = ?")) {
            ps.setString(1, loanId);
            ps.setString(2, copyId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return new NotFoundException("Bản sao trong phiếu " + loanId, copyId);
                Date returned = rs.getDate(1);
                return new BusinessException("Bản sao " + copyId + " đã được trả"
                        + (returned != null ? " ngày " + returned.toLocalDate() : ""));
            }
        }
    }

    /** Cùng quy tắc với bản bộ nhớ: mất thì Mất, hỏng thì Hư hỏng, còn lại về Sẵn sàng. */
    private static CopyStatus statusAfterReturn(ReturnCondition cond) {
        return switch (cond) {
            case LOST -> CopyStatus.LOST;
            case DAMAGED -> CopyStatus.DAMAGED;
            case NORMAL -> CopyStatus.AVAILABLE;
        };
    }

    /**
     * Chép NGUYÊN phiếu vào CSDL cho MigrationService (FR-14): phiếu cùng các
     * dòng chi tiết như đang có, kể cả ngày trả, tình trạng và tiền phạt. KHÔNG
     * kiểm tra luật mượn và KHÔNG đổi trạng thái bản sao (khác create). Làm
     * trong một transaction: lỗi thì không phiếu nào được ghi dở. Đã có phiếu
     * trùng mã thì ném IllegalStateException; MigrationService nên kiểm tra
     * existsById trước để bỏ qua. Độc giả và bản sao phải có sẵn trong CSDL
     * (chuyển độc giả và sách trước phiếu), nếu không khóa ngoại báo lỗi.
     */
    @Override
    public void insert(Loan loan) {
        try (Connection c = connections.get()) {
            c.setAutoCommit(false);
            try {
                if (existsIn(c, "SELECT 1 FROM loan WHERE id = ?", loan.getId())) {
                    throw new IllegalStateException("Phiếu " + loan.getId() + " đã tồn tại trong CSDL");
                }
                insertLoanRow(c, loan);
                insertDetailRows(c, loan);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                rollback(c);
                if (e instanceof SQLException se) {
                    throw dataError("Không chép được phiếu " + loan.getId(), se);
                }
                throw (RuntimeException) e;
            }
        } catch (SQLException e) {
            throw dataError("Không mở hoặc đóng được kết nối khi chép phiếu", e);
        }
    }

    private static void insertLoanRow(Connection c, Loan loan) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(INSERT_LOAN)) {
            ps.setString(1, loan.getId());
            ps.setString(2, loan.getReaderId());
            ps.setDate(3, Date.valueOf(loan.getBorrowDate()));
            ps.setDate(4, Date.valueOf(loan.getDueDate()));
            ps.setString(5, loan.getStatus().name());
            ps.setBoolean(6, loan.isExtended());
            ps.executeUpdate();
        }
    }

    /**
     * Batch INSERT chi tiết đủ cả return_date (NULL = chưa trả),
     * return_condition và fine.
     */
    private static void insertDetailRows(Connection c, Loan loan) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(INSERT_DETAIL_FULL)) {
            for (var d : loan.getDetails()) {
                ps.setString(1, loan.getId());
                ps.setString(2, d.getCopyId());
                if (d.getReturnDate() == null) {
                    ps.setNull(3, Types.DATE); 
                }else {
                    ps.setDate(3, Date.valueOf(d.getReturnDate()));
                }
                String condition = conditionName(d);
                if (condition == null) {
                    ps.setNull(4, Types.VARCHAR); 
                }else {
                    ps.setString(4, condition);
                }
                ps.setDouble(5, d.getFine());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Tên tình trạng khi trả (dạng NORMAL, DAMAGED, LOST), hoặc null nếu chưa
     * trả.
     */
    private static String conditionName(LoanDetail d) {
        Object condition = d.getCondition();
        if (condition == null) {
            return null;
        }
        if (condition instanceof Enum<?> e) {
            return e.name();   // ReturnCondition: lưu tên enum, không lưu nhãn tiếng Việt

                }return condition.toString();                           // trường hợp getCondition() trả về chuỗi
    }

    /**
     * Sửa đầu phiếu bằng MỘT câu UPDATE: hạn trả, cờ đã gia hạn và trạng thái (gia hạn FR-06 đổi due_date và extended;
     * đánh dấu quá hạn hoặc trả hết đổi status). Không đụng tới dòng chi tiết (trả sách là returnCopy của D).
     * Trả về true nếu có phiếu được sửa, false nếu không có phiếu mang mã đó.
     */
    @Override
    public boolean update(Loan loan) {
        String sql = """
                UPDATE loan SET due_date = ?, extended = ?, status = ?
                WHERE id = ?
                """;
        try (Connection c = connections.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(loan.getDueDate()));
            ps.setBoolean(2, loan.isExtended());
            ps.setString(3, loan.getStatus().name());   
            ps.setString(4, loan.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw dataError("Không sửa được phiếu " + loan.getId(), e);
        }
    }

    @Override
    public boolean deleteById(String id) {
        throw new UnsupportedOperationException("deleteById: chưa làm");
    }

    // =====================================================================
    // Tiện ích truy vấn
    // =====================================================================
    /**
     * Đọc các phiếu thỏa điều kiện kèm đầy đủ chi tiết; chi tiết lấy bằng MỘT
     * câu IN, không truy vấn lặp từng phiếu.
     */
    private List<Loan> loadLoans(String where, List<Object> params) {
        String sql = """
                SELECT l.id, l.reader_id, l.borrow_date, l.due_date, l.status, l.extended
                FROM loan l %s
                ORDER BY l.borrow_date, l.id
                """.formatted(where);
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
        if (heads.isEmpty()) {
            return new ArrayList<>();
        }

        Map<String, List<Object[]>> details = loadDetails(heads);
        List<Loan> loans = new ArrayList<>();
        for (Object[] h : heads) {
            String id = (String) h[0];
            List<Object[]> rows = details.getOrDefault(id, List.of());
            if (rows.isEmpty()) {
                throw new IllegalStateException("Phiếu " + id + " không có dòng chi tiết nào");
            }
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

    /**
     * loan_id -> các dòng {copy_id, return_date (có thể null), return_condition
     * (có thể null), fine}.
     */
    private Map<String, List<Object[]>> loadDetails(List<Object[]> heads) {
        String marks = String.join(", ", heads.stream().map(h -> "?").toList());
        // marks chỉ gồm các dấu ? cách nhau bằng dấu phẩy
        String sql = """
                SELECT loan_id, copy_id, return_date, return_condition, fine
                FROM loan_detail
                WHERE loan_id IN (%s)
                ORDER BY loan_id, copy_id
                """.formatted(marks);
        Map<String, List<Object[]>> map = new LinkedHashMap<>();
        try (Connection c = connections.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            for (Object[] h : heads) {
                ps.setString(i++, (String) h[0]);
            }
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
                while (rs.next()) {
                    ids.add(rs.getString(1));
                }
            }
        } catch (SQLException e) {
            throw dataError("Không đọc được mã phiếu mượn", e);
        }
        return ids;
    }

    private static void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            if (p instanceof LocalDate d) {
                ps.setDate(i++, Date.valueOf(d)); 
            }else if (p instanceof Integer n) {
                ps.setInt(i++, n); 
            }else {
                ps.setString(i++, (String) p);
            }
        }
    }

    /**
     * Bọc lỗi truy cập dữ liệu thành DataAccessException (đúng quy tắc README) để
     * service và UI không phụ thuộc java.sql. Giữ SQLException làm nguyên nhân gốc.
     */
    private static DataAccessException dataError(String message, SQLException e) {
        return new DataAccessException(message + ": " + e.getMessage(), e);
    }
}