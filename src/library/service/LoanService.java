package library.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import library.annotation.Author;
import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary;
import library.model.Book;
import library.model.BookCopy;
import library.model.FinePolicy;
import library.model.Loan;
import library.model.LoanDetail;
import library.model.LoanStatus;
import library.model.Page;
import library.model.Reader;
import library.model.ReturnCondition;
import library.model.ReturnLine;
import library.repository.BookRepository;
import library.repository.LoanRepository;
import library.repository.ReaderRepository;

/**
 * Bước 4 (Exception và Generics): nghiệp vụ mượn, gia hạn, quá hạn (phần của C).
 * Phần trả sách và biên lai (returnBooks, receipt) do D thêm vào cùng lớp này.
 * Giới hạn số cuốn và số ngày mượn đọc từ ReaderType, không viết số cứng ở đây.
 */
@Author(name = "M.Long", task = "Mượn sách, gia hạn, quá hạn (FR-04, FR-06, FR-07, FR-09)")
@Author(name = "T.Long", task = "Trả sách, tính phạt, biên lai (FR-05)")
public class LoanService {
    /** BR-05: mỗi lần gia hạn thêm 7 ngày, tối đa một lần. */
    public static final int EXTEND_DAYS = 7;

    private final LoanRepository loans;
    private final ReaderRepository readers;
    private final BookRepository books;                    // D thêm: tra giá và tên sách khi trả
    private final FinePolicy finePolicy = FinePolicy.DEFAULT;   // D thêm: BR-06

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

    // =====================================================================
    // FR-05: Trả sách và biên lai (phần của D)
    // =====================================================================

    private static final Locale VN = Locale.forLanguageTag("vi-VN");

    /** Một bản sao đã kiểm tra hợp lệ, sẵn sàng để trả. */
    private record Pending(String copyId, String title, double price) { }

    /**
     * FR-05: trả một hoặc nhiều cuốn trong phiếu.
     * copyIds rỗng = trả cả phiếu (mọi cuốn chưa trả, tình trạng NORMAL); ngược lại dùng condition cho các cuốn đã chọn.
     * Kiểm tra HẾT các bản sao trước, hợp lệ rồi mới ghi dữ liệu, nên một bản sao sai thì không cuốn nào bị trả.
     * Tiền phạt tính bằng FinePolicy (BR-06).
     *
     * @throws NotFoundException bản sao không có trong phiếu
     * @throws BusinessException bản sao đã trả, phiếu đã trả hết, ngày trả sai, thiếu tình trạng
     */
    public List<ReturnLine> returnBooks(String loanId, List<String> copyIds, ReturnCondition condition, LocalDate date)
            throws NotFoundException, BusinessException {
        Loan loan = getLoan(loanId);
        if (date == null)
            throw new BusinessException("Thiếu ngày trả");
        if (date.isBefore(loan.getBorrowDate()))
            throw new BusinessException("Ngày trả không được trước ngày mượn (" + loan.getBorrowDate() + ")");

        List<String> targets;
        ReturnCondition cond;
        if (copyIds == null || copyIds.isEmpty()) {
            targets = loan.getDetails().stream().filter(d -> !d.isReturned()).map(LoanDetail::getCopyId).toList();
            cond = ReturnCondition.NORMAL;
            if (targets.isEmpty())
                throw new BusinessException("Phiếu " + loanId + " đã trả hết, không còn cuốn nào để trả");
        } else {
            if (condition == null)
                throw new BusinessException("Phải chọn tình trạng sách khi trả");
            if (new HashSet<>(copyIds).size() != copyIds.size())
                throw new BusinessException("Danh sách bản sao có mã bị trùng");
            targets = copyIds;
            cond = condition;
        }

        // Bước 1: kiểm tra tất cả trước, chưa đổi dữ liệu
        List<Pending> pending = new ArrayList<>();
        for (String copyId : targets) {
            LoanDetail detail = loan.detail(copyId)
                    .orElseThrow(() -> new NotFoundException("Bản sao trong phiếu " + loanId, copyId));
            if (detail.isReturned())
                throw new BusinessException("Bản sao " + copyId + " đã được trả ngày " + detail.getReturnDate());
            BookCopy copy = books.findCopy(copyId).orElseThrow(() -> new NotFoundException("Bản sao", copyId));
            Book book = books.findById(copy.getBookId())
                    .orElseThrow(() -> new NotFoundException("Đầu sách", copy.getBookId()));
            pending.add(new Pending(copyId, book.getTitle(), book.getPrice()));
        }

        // Bước 2: tính phạt và ghi
        long daysLate = finePolicy.daysLate(loan.getDueDate(), date);
        List<ReturnLine> lines = new ArrayList<>();
        for (Pending p : pending) {
            double fine = finePolicy.fine(loan.getDueDate(), date, cond, p.price());
            loans.returnCopy(loanId, p.copyId(), date, cond, fine);
            lines.add(new ReturnLine(p.copyId(), p.title(), daysLate, cond, fine));
        }
        return lines;
    }

    /** Biên lai trả sách (Text Block). */
    public String receipt(String loanId, List<ReturnLine> lines) throws NotFoundException {
        Loan loan = getLoan(loanId);
        String readerName = readers.findById(loan.getReaderId()).map(Reader::getName).orElse("(không rõ)");
        LocalDate returnDate = lines.stream()
                .map(l -> loan.detail(l.copyId()).map(LoanDetail::getReturnDate).orElse(null))
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(LocalDate.now());
        String rows = lines.stream()
                .map(l -> "%-8s %-24s %5d  %-12s %12s".formatted(
                        l.copyId(), cut(l.title(), 24), l.daysLate(), l.condition().getLabel(), money(l.fine())))
                .collect(java.util.stream.Collectors.joining("\n"));
        double total = lines.stream().mapToDouble(ReturnLine::fine).sum();
        String left = loan.notReturnedCount() == 0
                ? "Phiếu đã trả hết"
                : "Còn " + loan.notReturnedCount() + " cuốn chưa trả";
        return """
                ======== BIÊN LAI TRẢ SÁCH ========
                Phiếu    : %s
                Độc giả  : %s - %s
                Ngày trả : %s
                ------------------------------------------------------------------
                %-8s %-24s %5s  %-12s %12s
                %s
                ------------------------------------------------------------------
                Tổng tiền phạt: %s
                Trạng thái phiếu: %s (%s)
                """.formatted(loanId, loan.getReaderId(), readerName,
                returnDate.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                "Mã", "Tên sách", "Trễ", "Tình trạng", "Tiền phạt",
                rows, money(total), loan.getStatus().getLabel(), left);
    }

    private static String money(double v) {
        return String.format(VN, "%,.0f đ", v);
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}