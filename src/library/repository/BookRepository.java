package library.repository;

import java.util.List;
import java.util.Optional;

import library.exception.NotFoundException;
import library.model.Book;
import library.model.BookCopy;
import library.model.Criteria.BookCriteria;
import library.model.Criteria.BookView;
import library.model.Page;

/**
 * Repository đầu sách + bản sao. Service chỉ biết interface này,
 * nên đổi bộ nhớ / file / SQL Server không phải sửa service.
 *
 * Người phụ trách: A (B sẽ gộp vào nhóm interface repository ở Bước 4 nếu muốn).
 */
public interface BookRepository extends GenericRepository<Book, String> {

    // Tìm nhiều tiêu chí + sắp xếp + phân trang (trang đếm từ 1) - FR-08
    Page<BookView> search(BookCriteria criteria, int page, int size);

    // Thêm n bản sao AVAILABLE cùng lúc. Trả về mã các bản sao mới.
    List<String> addCopies(String bookId, int n) throws NotFoundException;

    Optional<BookCopy> findCopy(String copyId);

    List<BookCopy> findAllCopies();
}
