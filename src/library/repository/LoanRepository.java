package library.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.Loan;
import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary;
import library.model.Page;
import library.model.ReturnCondition;

/**
 * Kho phiếu mượn. Các thao tác thêm, sửa, xóa, xem chung lấy từ GenericRepository
 * (findAll, findById, existsById, insert, update, deleteById); ở đây chỉ khai báo phần riêng của phiếu mượn.
 * Có ba bản cài đặt: bộ nhớ (MemoryLoanRepository), file (FileLoanRepository), SQL Server (JdbcLoanRepository).
 */
public interface LoanRepository extends GenericRepository<Loan, String> {

    /**
     * Lập phiếu (FR-04): kiểm tra TẤT CẢ bản sao trong phiếu trước (tồn tại và đang Sẵn sàng),
     * hợp lệ hết mới chuyển sang Đang mượn rồi ghi phiếu. Một bản sao sai thì không bản nào bị đổi (BR-04).
     * Bản JDBC làm trong một transaction: lỗi giữa chừng thì rollback.
     *
     * @throws DuplicateIdException mã phiếu đã tồn tại
     * @throws NotFoundException    có bản sao không tồn tại
     * @throws BusinessException    có bản sao không ở trạng thái Sẵn sàng
     */
    void create(Loan loan) throws BusinessException, NotFoundException, DuplicateIdException;

    /** Phiếu của độc giả đang chứa bản sao đó mà chưa trả (dùng khi trả sách). */
    Optional<Loan> findByReaderAndCopy(String readerId, String copyId);

    /** Mọi phiếu của một độc giả (kể cả đã trả); dùng để đếm số cuốn đang giữ và kiểm tra phiếu quá hạn. */
    List<Loan> findByReader(String readerId);

    /**
     * FR-07: đánh dấu Quá hạn mọi phiếu đang mượn còn sách chưa trả mà hạn trả đã qua (trước ngày today).
     * Gọi mỗi lần khởi động chương trình.
     *
     * @return số phiếu vừa chuyển sang Quá hạn
     */
    int markOverdue(LocalDate today);

    /**
     * FR-09: tra cứu phiếu theo tiêu chí, ngày mượn mới nhất trước, có phân trang
     * (page tính từ 1, size là số dòng mỗi trang).
     */
    Page<LoanSummary> search(LoanCriteria criteria, int page, int size);

    /** Độc giả đã từng có phiếu mượn nào chưa (chặn xóa độc giả đã có lịch sử mượn). */
    boolean existsByReader(String readerId);

    /** Đầu sách đã từng xuất hiện trong phiếu mượn nào chưa (chặn xóa đầu sách; mã bản sao dạng S001-01). */
    boolean existsByBook(String bookId);

    /** Mã phiếu kế tiếp trong ngày, dạng PM20261025-001 (số thứ tự đếm lại từ 001 mỗi ngày). */
    String nextId(LocalDate date);
// returnCopy(...) do D thêm khi viết phần trả sách (FR-05); C và D thống nhất chữ ký rồi mới khai báo ở đây.
    void returnCopy(String loanId, String copyId, LocalDate date, ReturnCondition cond, double fine)
        throws BusinessException, NotFoundException;
}