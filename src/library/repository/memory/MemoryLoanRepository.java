package library.repository.memory;

import library.exception.DuplicateIdException;
import library.model.Loan;
import library.repository.GenericRepository;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Repository phiếu mượn lưu trên bộ nhớ (Bước 2): Map<mã phiếu, Loan>. */
public class MemoryLoanRepository implements GenericRepository<Loan, String> {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final Map<String, Loan> store = new LinkedHashMap<>();

    @Override
    public List<Loan> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public Optional<Loan> findById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(String id) {
        return store.containsKey(id);
    }

    @Override
    public void insert(Loan loan) throws DuplicateIdException {
        if (store.containsKey(loan.getId())) {
            throw new DuplicateIdException("Phiếu mượn", loan.getId());
        }
        store.put(loan.getId(), loan);
    }

    @Override
    public boolean update(Loan loan) {
        if (!store.containsKey(loan.getId())) {
            return false;
        }
        store.put(loan.getId(), loan);
        return true;
    }

    @Override
    public boolean deleteById(String id) {
        return store.remove(id) != null;
    }

    // ---- phần riêng của LoanRepository ----

    /** Lưu phiếu mới (LoanService gọi sau khi đã kiểm tra nghiệp vụ). */
    public void create(Loan loan) throws DuplicateIdException {
        insert(loan);
    }

    /** Độc giả đã từng có phiếu mượn chưa (dùng khi xóa độc giả). */
    public boolean existsByReader(String readerId) {
        return store.values().stream().anyMatch(l -> l.getReaderId().equals(readerId));
    }

    /** Mã phiếu kế tiếp trong ngày, dạng PM20261025-001. Lấy số lớn nhất + 1 nên xóa phiếu không gây trùng. */
    public String nextId(LocalDate date) {
        String prefix = "PM" + DAY.format(date) + "-";
        int max = store.keySet().stream()
                .filter(k -> k.startsWith(prefix))
                .mapToInt(k -> Integer.parseInt(k.substring(prefix.length())))
                .max().orElse(0);
        if (max >= 999) {
            throw new IllegalStateException("Đã hết số thứ tự phiếu trong ngày " + date);
        }
        return prefix + String.format("%03d", max + 1);
    }
}
