package library.repository.memory;
import library.model.BookCopy;
import library.repository.BookRepository;
import java.util.*;
/** STUB của A: chỉ giữ bản sao. */
public class MemoryBookRepository implements BookRepository {
    private final Map<String, BookCopy> copies = new LinkedHashMap<>();
    public void addCopy(BookCopy c) { copies.put(c.getId(), c); }
    @Override public Optional<BookCopy> findCopy(String id) { return Optional.ofNullable(copies.get(id)); }
    @Override public boolean updateCopy(BookCopy c) { return copies.replace(c.getId(), c) != null; }
}
