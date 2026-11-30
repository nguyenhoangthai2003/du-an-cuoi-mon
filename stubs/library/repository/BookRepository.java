package library.repository;
import library.model.BookCopy;
import java.util.Optional;
/**
 * STUB của A/B: chỉ phần C cần. updateCopy là TÊN GIẢ ĐỊNH (FR-02 "đổi trạng thái bản sao"
 * chắc chắn cần một phương thức ghi lại bản sao): chốt tên thật với A/B.
 */
public interface BookRepository {
    Optional<BookCopy> findCopy(String copyId);
    boolean updateCopy(BookCopy copy);
}
