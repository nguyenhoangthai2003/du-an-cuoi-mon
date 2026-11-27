package library.repository;
import library.exception.DuplicateIdException;
import java.util.List;
import java.util.Optional;
/** STUB của B: chữ ký theo README mục 8. */
public interface GenericRepository<T, ID> {
    List<T> findAll();
    Optional<T> findById(ID id);
    boolean existsById(ID id);
    void insert(T entity) throws DuplicateIdException;
    boolean update(T entity);
    boolean deleteById(ID id);
}
