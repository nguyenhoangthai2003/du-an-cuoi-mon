package library.repository.file;

import java.nio.file.Path;

import library.model.Loan;
import library.repository.BookRepository;
import library.repository.MemoryLoanRepository;
import library.repository.ReaderRepository;

/**
 * Bước 5: phiếu mượn lưu file. Kế thừa MemoryLoanRepository, chỉ thêm save() và ghi lại sau mỗi thay đổi
 * (cùng mẫu với FileBookRepository của A). create, markOverdue, search, nextId đã có sẵn ở lớp cha.
 * returnCopy của D: sửa dữ liệu xong thì gọi afterChange().
 * Mượn / trả đổi cả trạng thái bản sao (nằm trong file sách), nên afterChange cũng ghi file sách,
 * nếu không thì tắt mở lại phiếu và bản sao sẽ lệch nhau (FR-12).
 */
public class FileLoanRepository extends MemoryLoanRepository {
    private final Path file;

    public FileLoanRepository(Path file, ReaderRepository readers, BookRepository books) {
        super(readers, books);
        this.file = file;
        data.putAll(FileStore.<String, Loan>load(file));   // data là final ở lớp cha nên không gán lại được
    }

    public void save() {
        FileStore.save(file, data);
    }

    @Override
    protected void afterChange() {
        save();
        if (books instanceof FileRepository<?, ?> bookFile) {
            bookFile.save();   // trạng thái bản sao nằm trong file đầu sách
        }
    }
}