package library.repository.file;

import java.nio.file.Path;
import library.repository.BookRepository;
import library.repository.LoanRepository;
import library.repository.ReaderRepository;
import library.repository.Repositories;

// Bộ repository dùng file: mỗi thực thể một file .dat trong thư mục dir (FR-13, chế độ File)
public class FileRepositories implements Repositories {
    private final FileBookRepository books;
    private final FileReaderRepository readers;
    private final FileLoanRepository loans;

    public FileRepositories(String dir) {
        this.books = new FileBookRepository(dir + "/books.dat");
        this.readers = new FileReaderRepository(dir + "/readers.dat");
        this.loans = new FileLoanRepository(Path.of(dir, "loans.dat"), readers, books);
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