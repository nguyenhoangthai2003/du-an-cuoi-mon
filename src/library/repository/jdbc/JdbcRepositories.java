package library.repository.jdbc;

import java.sql.Connection;
import java.sql.SQLException;

import library.repository.BookRepository;
import library.repository.LoanRepository;
import library.repository.ReaderRepository;
import library.repository.Repositories;

// Bộ repository dùng SQL Server (FR-13, chế độ CSDL).
// Dữ liệu mẫu do script sql/02_sample_data.sql nạp, nên chế độ này không gọi SampleData.seed.
public class JdbcRepositories implements Repositories {
    private final JdbcBookRepository books = new JdbcBookRepository();
    private final JdbcReaderRepository readers = new JdbcReaderRepository();
    private final JdbcLoanRepository loans = new JdbcLoanRepository(DBConnect::getConnection);

    /** Thử mở một kết nối để biết SQL Server có sẵn sàng không; lỗi thì ném SQLException. */
    public static void checkConnection() throws SQLException {
        try (Connection c = DBConnect.getConnection()) {
            // mở được là đủ, try-with-resources tự đóng kết nối
        }
    }

    @Override
    public BookRepository books() {
        return books;
    }

    @Override
    public ReaderRepository readers() {
        return readers;
    }

    @Override
    public LoanRepository loans() {
        return loans;
    }
}