    package library.service;

    import library.exception.BusinessException;
    import library.exception.DuplicateIdException;
    import library.exception.NotFoundException;
    import library.model.*;
    import library.repository.BookRepository;
    import library.repository.LoanRepository;
    import library.repository.ReaderRepository;

    import java.time.LocalDate;
    import java.util.HashSet;
    import java.util.List;

    /**
     * Nghiệp vụ mượn, gia hạn, quá hạn (phần của C; phần trả sách và biên lai do D thêm vào cùng lớp).
     * Giới hạn số cuốn và số ngày mượn đọc từ ReaderType, không viết số cứng ở đây.
     */
    public class LoanService {
        /** BR-05: gia hạn một lần, thêm 7 ngày. */
        public static final int EXTEND_DAYS = 7;
        public static final int MAX_EXTENSIONS = 1;

        private final LoanRepository loans;
        private final ReaderRepository readers;
        private final BookRepository books;

        public LoanService(LoanRepository loans, ReaderRepository readers, BookRepository books) {
            this.loans = loans;
            this.readers = readers;
            this.books = books;
        }

        /** Số cuốn độc giả đang giữ (chưa trả) trên mọi phiếu. */
        public int borrowingCount(String readerId) {
            return loans.findAll().stream()
                    .filter(l -> l.getReaderId().equals(readerId))
                    .mapToInt(Loan::notReturnedCount)
                    .sum();
        }

        /**
         * FR-04: một phiếu nhiều bản sao. Kiểm tra BR-01 đến BR-04 trước, hợp lệ hết mới đổi dữ liệu:
         * BR-01..03 kiểm tra ở đây, BR-04 kiểm tra cho cả danh sách ngay trong repository.create
         * (một bản sao sai thì không bản nào bị đổi trạng thái).
         */
        public Loan borrow(String readerId, List<String> copyIds, LocalDate today)
                throws BusinessException, NotFoundException, DuplicateIdException {
            Reader reader = readers.findById(readerId)
                    .orElseThrow(() -> new NotFoundException("Độc giả", readerId));
            if (copyIds == null || copyIds.isEmpty()) {
                throw new BusinessException("Phải chọn ít nhất 1 bản sao để mượn");
            }
            if (new HashSet<>(copyIds).size() != copyIds.size()) {
                throw new BusinessException("Danh sách bản sao có mã bị trùng");
            }
            // BR-01: số đang mượn + mượn mới <= giới hạn của loại độc giả
            int max = reader.getType().getMaxBooks();                                
            int holding = borrowingCount(readerId);
            if (holding + copyIds.size() > max) {
                throw new BusinessException("BR-01: " + reader.getType().getLabel() + " được giữ tối đa "
                        + max + " cuốn, đang giữ " + holding + ", muốn mượn thêm " + copyIds.size());
            }
            // BR-02: có phiếu quá hạn thì không được mượn (tính cả phiếu chưa kịp đánh dấu)
            boolean hasOverdue = loans.findAll().stream()                               
                    .anyMatch(l -> l.getReaderId().equals(readerId) && l.getStatus() == LoanStatus.OVERDUE);
            if (hasOverdue) {
                throw new BusinessException("BR-02: Độc giả còn phiếu quá hạn, phải trả trước khi mượn mới");
            }
            // BR-03: độc giả đang bị khóa thì không được mượn
            if (!reader.isActive()) {                                                   
                throw new BusinessException("BR-03: Độc giả đang bị khóa, không được mượn");
            }
            // BR-07: hạn trả = hôm nay + số ngày mượn của loại độc giả
            LocalDate due = today.plusDays(reader.getType().getLoanDays());             
            Loan loan = new Loan(loans.nextId(today), readerId, today, due, copyIds);
            loans.create(loan);
                return loan;
            }                
                
        /** FR-06 (BR-05): gia hạn một lần, +7 ngày, chỉ khi phiếu chưa quá hạn và còn sách chưa trả. */
        public Loan extend(String loanId, LocalDate today) throws BusinessException, NotFoundException {
            Loan loan = getLoan(loanId);
            if (loan.getStatus() == LoanStatus.RETURNED || loan.notReturnedCount() == 0) {
                throw new BusinessException("BR-05: Phiếu " + loanId + " đã trả hết, không gia hạn được");
            }
            if (loan.getStatus() == LoanStatus.OVERDUE || today.isAfter(loan.getDueDate())) {
                throw new BusinessException("BR-05: Phiếu " + loanId + " đã quá hạn, không gia hạn được");
            }
            if (loan.isExtended()) {
                throw new BusinessException("BR-05: Phiếu " + loanId + " đã gia hạn một lần rồi");
            }
            loan.setDueDate(loan.getDueDate().plusDays(EXTEND_DAYS));
            loan.setExtended(true);
            loans.update(loan);
            return loan;
        }

        /** FR-07: gọi mỗi khi khởi động; trả về số phiếu vừa chuyển sang Quá hạn. */
        public int markOverdue(LocalDate today) {
            return loans.markOverdue(today);
        }

        /** FR-09: tra cứu phiếu mượn có phân trang. */
        public Page<LoanSummary> search(LoanCriteria criteria, int page, int size) {
            return loans.search(criteria, page, size);
        }

        public Loan getLoan(String loanId) throws NotFoundException {
            return loans.findById(loanId).orElseThrow(() -> new NotFoundException("Phiếu mượn", loanId));
        }
    }

