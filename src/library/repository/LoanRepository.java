package library.repository;

import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.Loan;
import library.model.LoanCriteria;
import library.model.LoanSummary;
import library.model.Page;

import java.time.LocalDate;

/**
 * Phần của C trong LoanRepository (B chốt interface cuối cùng; D thêm returnCopy).
 * Bản bộ nhớ, bản file và bản JDBC cùng cài đặt.
 */
public interface LoanRepository extends GenericRepository<Loan, String> {
    /**
     * Ghi phiếu mới và chuyển các bản sao sang "Đang mượn". Tất cả bản sao phải đang "Sẵn sàng",
     * nếu không ném BusinessException và không đổi gì (bản JDBC: UPDATE có điều kiện, 0 dòng thì rollback).
     */
    void create(Loan loan) throws BusinessException, NotFoundException, DuplicateIdException;

    /** Đánh dấu quá hạn mọi phiếu còn sách chưa trả mà hạn trả đã qua; trả về số phiếu vừa đổi (FR-07). */
    int markOverdue(LocalDate today);

    /** Tra cứu phiếu mượn có lọc và phân trang (FR-09), mới nhất trước. */
    Page<LoanSummary> search(LoanCriteria criteria, int page, int size);

    boolean existsByReader(String readerId);

    /** Đầu sách đã từng xuất hiện trong phiếu mượn nào chưa (bản sao có mã dạng S001-01). */
    boolean existsByBook(String bookId);

    /** Mã phiếu kế tiếp trong ngày, dạng PM20261025-001. */
    String nextId(LocalDate date);
}
