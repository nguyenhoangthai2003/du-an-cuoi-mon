package library.repository;

import java.time.LocalDate;

import library.exception.BusinessException;
import library.exception.NotFoundException;
import library.model.Loan;
import library.model.ReturnCondition;

// Phương thức riêng của phiếu mượn (đặc tả mục 9.6).
// Hai bản cài đặt (file ở Bước 5, JDBC ở Bước 6-7) do C và D viết.
public interface LoanRepository extends GenericRepository<Loan, String> {

    // Lưu phiếu và chuyển các bản sao sang BORROWED, được hết hoặc không gì cả
    void create(Loan loan) throws BusinessException;

    // Ghi nhận trả 1 bản sao, đóng phiếu nếu đã trả đủ
    void returnCopy(String loanId, String copyId, LocalDate date,
                    ReturnCondition cond, double fine)
            throws BusinessException, NotFoundException;

    // Phiếu BORROWING có hạn trả < today thì thành OVERDUE; trả về số phiếu bị đánh dấu
    int markOverdue(LocalDate today);

    // Có phiếu nào tham chiếu tới độc giả này không (kiểm tra trước khi xóa độc giả)
    boolean existsByReader(String readerId);

    // Có phiếu nào tham chiếu tới đầu sách này không (kiểm tra trước khi xóa sách)
    boolean existsByBook(String bookId);

    // Mã phiếu kế tiếp dạng PM20261025-001
    String nextId(LocalDate date);

    // Page<LoanSummary> search(LoanCriteria criteria, int page, int size);
    // ^ Bước 3: bỏ chú thích khi LoanCriteria và LoanSummary của C đã có
}
