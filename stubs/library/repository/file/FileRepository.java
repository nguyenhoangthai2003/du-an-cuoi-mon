package library.repository.file;

import library.exception.DataAccessException;
import library.exception.DuplicateIdException;
import library.model.Identifiable;
import library.repository.GenericRepository;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * STUB của B (Bước 5): mỗi thực thể một file .dat, trong bộ nhớ là Map<ID, T>.
 * File rỗng hoặc hỏng thì đổi tên .bak và bắt đầu rỗng. Chữ ký thật do B quyết định.
 */
public abstract class FileRepository<T extends Identifiable<ID> & Serializable, ID>
        implements GenericRepository<T, ID> {
    protected final Map<ID, T> data = new LinkedHashMap<>();
    private final Path file;

    protected FileRepository(Path file) {
        this.file = file;
        load();
    }

    @SuppressWarnings("unchecked")
    private void load() {
        if (!Files.exists(file)) return;
        try {
            if (Files.size(file) == 0) { backup(); return; }
            try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
                data.putAll((Map<ID, T>) in.readObject());
            }
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            data.clear();
            backup();
        }
    }

    private void backup() {
        try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new DataAccessException("Không đổi tên được file lỗi " + file, e);
        }
    }

    protected void save() {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
                out.writeObject(new LinkedHashMap<>(data));
            }
        } catch (IOException e) {
            throw new DataAccessException("Không ghi được file " + file, e);
        }
    }

    @Override public List<T> findAll() { return new ArrayList<>(data.values()); }
    @Override public Optional<T> findById(ID id) { return Optional.ofNullable(data.get(id)); }
    @Override public boolean existsById(ID id) { return data.containsKey(id); }
    @Override public void insert(T e) throws DuplicateIdException {
        if (data.containsKey(e.getId())) throw new DuplicateIdException("Mã", e.getId());
        data.put(e.getId(), e);
        save();
    }
    @Override public boolean update(T e) {
        if (!data.containsKey(e.getId())) return false;
        data.put(e.getId(), e);
        save();
        return true;
    }
    @Override public boolean deleteById(ID id) {
        boolean removed = data.remove(id) != null;
        if (removed) save();
        return removed;
    }
}
