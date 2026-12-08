package library.service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary;
import library.model.Loan;
import library.model.LoanStatus;
import library.model.Page;
import library.model.Reader;
import library.repository.BookRepository;
import library.repository.LoanRepository;
import library.repository.ReaderRepository;

/**
 * Bước 4 (Exception và Generics): nghiệp vụ mượn, gia hạn, quá hạn (phần của C).
 * Phần trả sách và biên lai (returnBooks, receipt) do D thêm vào cùng lớp này.
 * Giới hạn số cuốn và số ngày mượn đọc từ ReaderType, không viết số cứng ở đây.
 */
public class LoanService {
    /** BR-05: mỗi lần gia hạn thêm 7 ngày, tối đa một lần. */
    public static final int EXTEND_DAYS = 7;

    private final LoanRepository loans;
    private final ReaderRepository readers;
    private final BookRepository books;   // phần của C chưa dùng; D (returnBooks, receipt) sẽ dùng

    public LoanService(LoanRepository loans, ReaderRepository readers, BookRepository books) {
        this.loans = loans;
        this.readers = readers;
        this.books = books;
    }

    /** Số cuốn độc giả đang giữ (chưa trả) trên mọi phiếu. */
    public int borrowingCount(String readerId) {
        return loans.findByReader(readerId).stream().mapToInt(Loan::notReturnedCount).sum();
    }

    /**
     * FR-04: một phiếu nhiều bản sao. Kiểm tra hết các luật trước, hợp lệ rồi mới đổi dữ liệu:
     * BR-01 giới hạn số cuốn, BR-02 không có phiếu quá hạn, BR-03 thẻ không bị khóa, BR-07 hạn trả theo loại độc giả.
     * BR-04 (bản sao tồn tại và đang Sẵn sàng, một bản sai thì không bản nào bị đổi) do repository.create kiểm tra.
     */
    public Loan borrow(String readerId, List<String> copyIds, LocalDate today)
            throws BusinessException, NotFoundException, DuplicateIdException {
        Reader reader = readers.findById(readerId)
                .orElseThrow(() -> new NotFoundException("Độc giả", readerId));
        if (copyIds == null || copyIds.isEmpty())
            throw new BusinessException("Phải chọn ít nhất 1 bản sao để mượn");
        if (new HashSet<>(copyIds).size() != copyIds.size())
            throw new BusinessException("Danh sách bản sao có mã bị trùng");

        // BR-03: độc giả đang bị khóa thì không được mượn
        if (!reader.isActive())
            throw new BusinessException("BR-03: Độc giả " + readerId + " đang bị khóa, không được mượn");

        // BR-02: có phiếu quá hạn thì không được mượn (tính cả phiếu chưa kịp đánh dấu)
        boolean hasOverdue = loans.findByReader(readerId).stream()
                .anyMatch(l -> l.getStatus() == LoanStatus.OVERDUE
                        || (l.getStatus() == LoanStatus.BORROWING && l.notReturnedCount() > 0
                            && today.isAfter(l.getDueDate())));
        if (hasOverdue)
            throw new BusinessException("BR-02: Độc giả còn phiếu quá hạn, phải trả trước khi mượn mới");

        // BR-01: số đang giữ + mượn mới <= giới hạn của loại độc giả
        int max = reader.getType().getMaxBooks();
        int holding = borrowingCount(readerId);
        if (holding + copyIds.size() > max)
            throw new BusinessException("BR-01: " + reader.getType().getLabel() + " được giữ tối đa " + max
                    + " cuốn, đang giữ " + holding + ", muốn mượn thêm " + copyIds.size());

        // BR-07: hạn trả = hôm nay + số ngày mượn của loại độc giả
        LocalDate due = today.plusDays(reader.getType().getLoanDays());
        Loan loan = new Loan(loans.nextId(today), readerId, today, due, copyIds);
        loans.create(loan);   // BR-04: kiểm tra TẤT CẢ bản sao, hợp lệ hết mới đổi sang Đang mượn
        return loan;
    }

    /** FR-06 (BR-05): gia hạn một lần, +7 ngày, chỉ khi phiếu chưa quá hạn và còn sách chưa trả. */
    public Loan extend(String loanId, LocalDate today) throws BusinessException, NotFoundException {
        Loan loan = getLoan(loanId);
        if (loan.getStatus() == LoanStatus.RETURNED || loan.notReturnedCount() == 0)
            throw new BusinessException("BR-05: Phiếu " + loanId + " đã trả hết, không gia hạn được");
        if (loan.getStatus() == LoanStatus.OVERDUE || today.isAfter(loan.getDueDate()))
            throw new BusinessException("BR-05: Phiếu " + loanId + " đã quá hạn, không gia hạn được");
        if (loan.isExtended())
            throw new BusinessException("BR-05: Phiếu " + loanId + " đã gia hạn một lần rồi");
        loan.setDueDate(loan.getDueDate().plusDays(EXTEND_DAYS));
        loan.setExtended(true);
        if (!loans.update(loan)) throw new NotFoundException("Phiếu mượn", loanId);
        return loan;
    }

    /** FR-07: gọi mỗi lần khởi động; trả về số phiếu vừa chuyển sang Quá hạn. */
    public int markOverdue(LocalDate today) {
        return loans.markOverdue(today);
    }

    /** FR-09: tra cứu phiếu mượn có phân trang (page tính từ 1). */
    public Page<LoanSummary> search(LoanCriteria criteria, int page, int size) {
        return loans.search(criteria, page, size);
    }

    public Loan getLoan(String loanId) throws NotFoundException {
        return loans.findById(loanId).orElseThrow(() -> new NotFoundException("Phiếu mượn", loanId));
    }
}
