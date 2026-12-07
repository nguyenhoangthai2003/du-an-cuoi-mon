package library.repository.file;

import java.nio.file.Path;

import library.repository.MemoryBookRepository;

/** Kế thừa MemoryBookRepository, chỉ thêm save(). */
public class FileBookRepository extends MemoryBookRepository {
    private final Path file;

    public FileBookRepository(Path file) {
        this.file = file;
        this.data = FileStore.load(file);
    }

    public void save() { 
        FileStore.save(file, data); 
    }

    @Override 
    protected void afterChange() { 
        save(); 
    }
}

