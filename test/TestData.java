import library.model.*;
import library.repository.memory.*;

class TestData {
    final MemoryReaderRepository readers = new MemoryReaderRepository();
    final MemoryBookRepository books = new MemoryBookRepository();

    TestData() throws Exception {
        readers.insert(new Reader("DG001", "Lê Minh Long", ReaderType.STUDENT));
        readers.insert(new Reader("DG002", "Nguyễn Văn A", ReaderType.LECTURER));
        Reader locked = new Reader("DG003", "Trần Thị Khóa", ReaderType.STUDENT);
        locked.setActive(false);
        readers.insert(locked);
        readers.insert(new Reader("DG004", "Phạm Thị D", ReaderType.STUDENT));
        for (int i = 1; i <= 8; i++) books.addCopy(new BookCopy(String.format("S001-%02d", i), "S001"));
        books.addCopy(new BookCopy("S002-01", "S002"));
        books.findCopy("S002-01").get().setStatus(CopyStatus.DAMAGED);
    }
}
