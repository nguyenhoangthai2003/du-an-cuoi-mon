package library.repository;

// Gom ba repository thành một bộ, để service và Main chỉ giữ một đối tượng.
// Hai bản cài đặt: FileRepositories (Bước 5) và JdbcRepositories (Bước 6-7).
public interface Repositories {
    BookRepository books();

    ReaderRepository readers();

    LoanRepository loans();
}