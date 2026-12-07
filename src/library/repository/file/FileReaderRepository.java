package library.repository.file;

import library.model.Reader;
import library.repository.ReaderRepository;

// Độc giả chỉ dùng CRUD chung nên không có phương thức riêng
public class FileReaderRepository extends FileRepository<Reader, String>
        implements ReaderRepository {

    public FileReaderRepository(String path) {
        super(path);
    }
}
