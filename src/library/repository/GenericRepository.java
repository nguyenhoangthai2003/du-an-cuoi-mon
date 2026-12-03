package library.repository;

import java.util.List;
import java.util.Optional;

public interface GenericRepository<T, ID> {
      List<T> findAll();

    Optional<T> findById(ID id);

    boolean existsById(ID id);

    void insert(T entity);

    // Trả false nếu mã không tồn tại
    boolean update(T entity);

    // Trả false nếu mã không tồn tại
    boolean deleteById(ID id);
}
