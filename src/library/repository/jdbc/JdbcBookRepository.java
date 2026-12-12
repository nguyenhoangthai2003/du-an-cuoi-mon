package library.repository.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import library.exception.DataAccessException;
import library.exception.NotFoundException;
import library.model.Book;
import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.Criteria.BookCriteria;
import library.model.Criteria.BookView;
import library.model.Page;
import library.repository.BookRepository;

// Đầu sách + bản sao ↔ bảng book, book_copy (Bước 6-7-8).
// findAll/findById/existsById/deleteById dùng lại từ JdbcRepository; lớp này viết mapRow, insert, update,
// search (FR-08), addCopies (FR-02) và các hàm đọc bản sao.
// Bản sao nằm CÙNG đối tượng Book nên mọi hàm trả Book đều nạp luôn danh sách bản sao.
public class JdbcBookRepository extends JdbcRepository<Book, String> implements BookRepository {

    // FR-08: số bản / số bản rảnh bằng LEFT JOIN + GROUP BY, số lượt mượn bằng truy vấn con.
    // %s thứ tự: WHERE, HAVING, ORDER BY (cột sắp xếp lấy từ enum BookSort, không phải chữ người dùng nhập)
    private static final String SEARCH_SQL = """
            SELECT b.id, b.title, b.author, b.category, b.publish_year,
                   COUNT(c.id) AS total_copies,
                   COALESCE(SUM(CASE WHEN c.status = 'AVAILABLE' THEN 1 ELSE 0 END), 0) AS available,
                   (SELECT COUNT(*)
                      FROM loan_detail d
                      JOIN book_copy c2 ON c2.id = d.copy_id
                     WHERE c2.book_id = b.id) AS loan_count
            FROM book b
            LEFT JOIN book_copy c ON c.book_id = b.id
            %s
            GROUP BY b.id, b.title, b.author, b.category, b.publish_year
            %s
            ORDER BY %s, b.id
            OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
            """;

    // Đếm tổng số đầu sách thỏa tiêu chí để tính "Trang x/y"
    private static final String COUNT_SQL = """
            SELECT COUNT(*) FROM (
                SELECT b.id
                FROM book b
                LEFT JOIN book_copy c ON c.book_id = b.id
                %s
                GROUP BY b.id
                %s
            ) t
            """;

    // Chỉ lấy sách còn ít nhất một bản rảnh
    private static final String HAVING_AVAILABLE =
            "HAVING SUM(CASE WHEN c.status = 'AVAILABLE' THEN 1 ELSE 0 END) > 0";

    private static final String SELECT_COPY = "SELECT id, book_id, status FROM book_copy";

    public JdbcBookRepository() {
        super("book", "id");
    }

    // ===================== Đọc =====================

    // Một dòng bảng book -> Book (chưa có bản sao; các hàm bên dưới nạp bản sao sau)
    @Override
    protected Book mapRow(ResultSet rs) throws SQLException {
        return new Book(
                rs.getString("id"),
                rs.getString("title"),
                rs.getString("author"),
                rs.getString("category"),
                rs.getInt("publish_year"),
                rs.getDouble("price"));
    }

    @Override
    public List<Book> findAll() {
        List<Book> books = super.findAll();
        attachCopies(books);
        return books;
    }

    @Override
    public Optional<Book> findById(String id) {
        Optional<Book> book = super.findById(id);
        book.ifPresent(b -> attachCopies(List.of(b)));
        return book;
    }

    // Một lần truy vấn lấy mọi bản sao rồi chia về từng đầu sách (tránh N+1 truy vấn)
    private void attachCopies(List<Book> books) {
        if (books.isEmpty()) {
            return;
        }
        Map<String, Book> byId = new HashMap<>();
        books.forEach(b -> byId.put(b.getId(), b));
        for (BookCopy copy : queryCopies(SELECT_COPY + " ORDER BY book_id, id")) {
            Book owner = byId.get(copy.getBookId());
            if (owner != null) {
                owner.addCopy(copy);
            }
        }
    }

    @Override
    public Optional<BookCopy> findCopy(String copyId) {
        return queryCopies(SELECT_COPY + " WHERE id = ?", copyId).stream().findFirst();
    }

    @Override
    public List<BookCopy> findAllCopies() {
        return queryCopies(SELECT_COPY + " ORDER BY book_id, id");
    }

    // ===================== Ghi =====================

    // Thêm đầu sách (kèm bản sao nếu đối tượng đã có) trong MỘT transaction
    @Override
    public void insert(Book b) {
        String sql = """
                INSERT INTO book (id, title, author, category, publish_year, price)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    bind(ps, b.getId(), b.getTitle(), b.getAuthor(), b.getCategory(),
                            b.getPublishYear(), b.getPrice());
                    ps.executeUpdate();
                }
                insertCopies(conn, b.getCopies());
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Lỗi thêm đầu sách: " + e.getMessage(), e);
        }
    }

    // Sửa thông tin đầu sách và đồng bộ trạng thái các bản sao (BookService.changeCopyStatus đổi trạng thái
    // trên đối tượng rồi gọi update). Trả false nếu mã đầu sách không tồn tại.
    @Override
    public boolean update(Book b) {
        String sql = """
                UPDATE book
                   SET title = ?, author = ?, category = ?, publish_year = ?, price = ?
                 WHERE id = ?
                """;
        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int rows;
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    bind(ps, b.getTitle(), b.getAuthor(), b.getCategory(),
                            b.getPublishYear(), b.getPrice(), b.getId());
                    rows = ps.executeUpdate();
                }
                if (rows == 0) {
                    conn.rollback();
                    return false;
                }
                syncCopies(conn, b);
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Lỗi sửa đầu sách: " + e.getMessage(), e);
        }
    }

    // Bản sao xóa theo đầu sách (ON DELETE CASCADE); bản sao đã có trong phiếu mượn thì khóa ngoại chặn
    @Override
    public boolean deleteById(String id) {
        try {
            return super.deleteById(id);
        } catch (DataAccessException e) {
            if (e.getCause() instanceof SQLException sql && sql.getErrorCode() == 547) {
                throw new DataAccessException(
                        "Đầu sách " + id + " đã có lịch sử mượn nên không xóa được", e);
            }
            throw e;
        }
    }

    // FR-02: thêm n bản sao AVAILABLE bằng MỘT lệnh batch, mã nối tiếp số thứ tự đã có
    @Override
    public List<String> addCopies(String bookId, int n) throws NotFoundException {
        try (Connection conn = DBConnect.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (!bookExists(conn, bookId)) {
                    throw new NotFoundException("đầu sách", bookId);
                }
                int max = 0;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id FROM book_copy WHERE book_id = ?")) {
                    bind(ps, bookId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            max = Math.max(max, BookCopy.numberOf(rs.getString("id")));
                        }
                    }
                }
                List<String> ids = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO book_copy (id, book_id, status) VALUES (?, ?, 'AVAILABLE')")) {
                    for (int i = 1; i <= n; i++) {
                        String copyId = BookCopy.makeId(bookId, max + i);
                        bind(ps, copyId, bookId);
                        ps.addBatch();
                        ids.add(copyId);
                    }
                    ps.executeBatch();
                }
                conn.commit();
                return ids;
            } catch (SQLException | RuntimeException | NotFoundException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Lỗi thêm bản sao: " + e.getMessage(), e);
        }
    }

    // ===================== FR-08: tìm sách =====================

    @Override
    public Page<BookView> search(BookCriteria criteria, int page, int size) {
        BookCriteria c = criteria != null ? criteria : BookCriteria.none();
        int pageNo = page < 1 ? 1 : page;
        int pageSize = size < 1 ? 10 : size;

        // SqlFilter: điều kiện do code viết, giá trị người dùng nhập luôn đi qua dấu ?
        SqlFilter f = new SqlFilter()
                .addIfPresent("b.title LIKE ? ESCAPE '\\'", like(c.title()))
                .addIfPresent("b.author LIKE ? ESCAPE '\\'", like(c.author()))
                .addIfPresent("b.category LIKE ? ESCAPE '\\'", like(c.category()))
                .addIfPresent("b.publish_year >= ?", c.yearFrom())
                .addIfPresent("b.publish_year <= ?", c.yearTo());
        String having = c.availableOnly() ? HAVING_AVAILABLE : "";

        long total = count(COUNT_SQL.formatted(f.where(), having), f.params());

        String sql = SEARCH_SQL.formatted(f.where(), having, c.sortOrDefault().getSql());
        List<Object> params = new ArrayList<>(List.of(f.params()));
        params.add((pageNo - 1) * pageSize);   // OFFSET
        params.add(pageSize);                   // FETCH NEXT

        List<BookView> items = new ArrayList<>();
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params.toArray());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new BookView(
                            rs.getString("id"),
                            rs.getString("title"),
                            rs.getString("author"),
                            rs.getString("category"),
                            rs.getInt("publish_year"),
                            rs.getInt("total_copies"),
                            rs.getInt("available"),
                            rs.getInt("loan_count")));
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Lỗi tìm sách: " + e.getMessage(), e);
        }
        return new Page<>(items, pageNo, pageSize, total);
    }

    // ===================== Hàm phụ =====================

    // Từ khóa -> "%từ khóa%"; bỏ trống thì null (SqlFilter bỏ qua điều kiện).
    // Escape % _ [ \ để người dùng gõ ký tự này vẫn được tìm đúng nghĩa đen.
    private static String like(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String escaped = keyword.trim()
                .replace("\\", "\\\\").replace("%", "\\%")
                .replace("_", "\\_").replace("[", "\\[");
        return SqlFilter.contains(escaped);
    }

    // SELECT bản sao; trạng thái lưu bằng TÊN enum (AVAILABLE...) nên đọc bằng valueOf
    private List<BookCopy> queryCopies(String sql, Object... params) {
        try (Connection conn = DBConnect.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<BookCopy> copies = new ArrayList<>();
                while (rs.next()) {
                    copies.add(new BookCopy(
                            rs.getString("id"),
                            rs.getString("book_id"),
                            CopyStatus.valueOf(rs.getString("status"))));
                }
                return copies;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Lỗi đọc bản sao: " + e.getMessage(), e);
        }
    }

    private static boolean bookExists(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM book WHERE id = ?")) {
            bind(ps, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Thêm nhiều bản sao bằng một lệnh batch (dùng khi insert đầu sách kèm bản sao)
    private static void insertCopies(Connection conn, List<BookCopy> copies) throws SQLException {
        if (copies.isEmpty()) {
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO book_copy (id, book_id, status) VALUES (?, ?, ?)")) {
            for (BookCopy c : copies) {
                bind(ps, c.getId(), c.getBookId(), c.getStatus());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    // Bản sao đã có thì cập nhật trạng thái nếu khác; bản sao chưa có trong CSDL thì thêm
    private static void syncCopies(Connection conn, Book b) throws SQLException {
        Set<String> existing = new LinkedHashSet<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM book_copy WHERE book_id = ?")) {
            bind(ps, b.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    existing.add(rs.getString("id"));
                }
            }
        }
        List<BookCopy> missing = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE book_copy SET status = ? WHERE id = ? AND status <> ?")) {
            for (BookCopy c : b.getCopies()) {
                if (existing.contains(c.getId())) {
                    bind(ps, c.getStatus(), c.getId(), c.getStatus());
                    ps.addBatch();
                } else {
                    missing.add(c);
                }
            }
            ps.executeBatch();
        }
        insertCopies(conn, missing);
    }
}