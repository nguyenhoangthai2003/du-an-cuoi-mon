package library.repository.memory;
import library.exception.DuplicateIdException;
import library.model.Reader;
import library.repository.ReaderRepository;
import java.util.*;
/** STUB của B. */
public class MemoryReaderRepository implements ReaderRepository {
    private final Map<String, Reader> map = new LinkedHashMap<>();
    @Override public List<Reader> findAll() { return new ArrayList<>(map.values()); }
    @Override public Optional<Reader> findById(String id) { return Optional.ofNullable(map.get(id)); }
    @Override public boolean existsById(String id) { return map.containsKey(id); }
    @Override public void insert(Reader r) throws DuplicateIdException {
        if (map.containsKey(r.getId())) throw new DuplicateIdException("Độc giả", r.getId());
        map.put(r.getId(), r);
    }
    @Override public boolean update(Reader r) { return map.replace(r.getId(), r) != null; }
    @Override public boolean deleteById(String id) { return map.remove(id) != null; }
}
