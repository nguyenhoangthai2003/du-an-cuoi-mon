package library.repository.memory;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary;
import library.model.Loan;
import library.model.LoanStatus;
import library.model.Page;
import library.repository.BookRepository;
import library.repository.LoanRepository;
import library.repository.ReaderRepository;

/**
 * Bước 2 (Enum, Collection, Map): repository phiếu mượn lưu trên bộ nhớ, Map<mã phiếu, Loan>.
 * Chỉ dùng MỘT map là `data` (protected) để FileLoanRepository (Bước 5) kế thừa và ghi ra file.
 */
public class MemoryLoanRepository implements LoanRepository {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    protected final Map<String, Loan> data = new LinkedHashMap<>();
    protected final ReaderRepository readers;
    protected final BookRepository books;

    public MemoryLoanRepository(ReaderRepository readers, BookRepository books) {
        this.readers = readers;
        this.books = books;
    }

    // ---------- GenericRepository ----------

    @Override
    public List<Loan> findAll() { return new ArrayList<>(data.values()); }

    @Override
    public Optional<Loan> findById(String id) { return Optional.ofNullable(data.get(id)); }

    @Override
    public boolean existsById(String id) { return data.containsKey(id); }

    @Override
    public void insert(Loan loan) throws DuplicateIdException {
        if (data.containsKey(loan.getId())) throw new DuplicateIdException("Phiếu mượn", loan.getId());
        data.put(loan.getId(), loan);
    }

    @Override
    public boolean update(Loan loan) { return data.replace(loan.getId(), loan) != null; }

    @Override
    public boolean deleteById(String id) { return data.remove(id) != null; }

    // ---------- LoanRepository ----------

    /**
     * Lập phiếu: kiểm tra TẤT CẢ bản sao trước (tồn tại và đang Sẵn sàng), hợp lệ hết mới
     * chuyển sang Đang mượn và ghi phiếu. Một bản sao sai thì không bản nào bị đổi (BR-04).
     */
    @Override
    public void create(Loan loan) throws BusinessException, NotFoundException, DuplicateIdException {
        if (data.containsKey(loan.getId())) throw new DuplicateIdException("Phiếu mượn", loan.getId());
        List<BookCopy> copies = new ArrayList<>();
        for (var d : loan.getDetails()) {
            BookCopy copy = books.findCopy(d.getCopyId())
                    .orElseThrow(() -> new NotFoundException("Bản sao", d.getCopyId()));
            if (copy.getStatus() != CopyStatus.AVAILABLE)
                throw new BusinessException("Bản sao " + d.getCopyId() + " không sẵn sàng ("
                        + copy.getStatus().getLabel() + ")");
            copies.add(copy);
        }
        copies.forEach(c -> c.setStatus(CopyStatus.BORROWED));   // tới đây mới đổi dữ liệu
        data.put(loan.getId(), loan);
    }

    @Override
    public List<Loan> findByReader(String readerId) {
        return data.values().stream().filter(l -> l.getReaderId().equals(readerId)).collect(Collectors.toList());
    }

    /** Phiếu của độc giả đang chứa bản sao đó mà chưa trả. */
    @Override
    public Optional<Loan> findByReaderAndCopy(String readerId, String copyId) {
        return data.values().stream()
                .filter(l -> l.getReaderId().equals(readerId))
                .filter(l -> l.detail(copyId).map(d -> !d.isReturned()).orElse(false))
                .findFirst();
    }

    @Override
    public boolean existsByReader(String readerId) {
        return data.values().stream().anyMatch(l -> l.getReaderId().equals(readerId));
    }

    /** Đầu sách (S001) từng xuất hiện trong phiếu nào chưa; mã bản sao có dạng S001-01. */
    @Override
    public boolean existsByBook(String bookId) {
        String prefix = bookId + "-";
        return data.values().stream()
                .anyMatch(l -> l.getDetails().stream().anyMatch(d -> d.getCopyId().startsWith(prefix)));
    }

    /** Mã phiếu kế tiếp trong ngày, dạng PM20261025-001 (số thứ tự đếm lại theo từng ngày). */
    @Override
    public String nextId(LocalDate date) { return nextId(data.values(), date); }

    static String nextId(Collection<Loan> loans, LocalDate date) {
        String prefix = "PM" + DAY.format(date) + "-";
        int max = 0;
        for (Loan l : loans) {
            if (l.getId().startsWith(prefix)) {
                try {
                    max = Math.max(max, Integer.parseInt(l.getId().substring(prefix.length())));
                } catch (NumberFormatException ignored) {
                    // mã lạ (không đúng dạng) thì bỏ qua, không làm hỏng việc sinh mã
                }
            }
        }
        return prefix + String.format("%03d", max + 1);
    }

    // ---------- để Bước 3 ----------

    /** FR-07: bản đầy đủ viết ở Bước 3; đây là bản gọn để repository dùng được ngay. */
    @Override
    public int markOverdue(LocalDate today) {
        int n = 0;
        for (Loan l : data.values()) {
            if (l.getStatus() == LoanStatus.BORROWING && l.notReturnedCount() > 0 && today.isAfter(l.getDueDate())) {
                l.setStatus(LoanStatus.OVERDUE);
                n++;
            }
        }
        return n;
    }

    /** FR-09: viết ở Bước 3 (LoanCriteria, LoanSummary, Page). */
    @Override
    public Page<LoanSummary> search(LoanCriteria criteria, int page, int size) {
        throw new UnsupportedOperationException("FR-09 làm ở Bước 3");
    }
}
