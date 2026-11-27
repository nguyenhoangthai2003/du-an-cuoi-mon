import library.exception.DuplicateIdException;
import library.model.*;
import library.repository.memory.MemoryLoanRepository;
import java.time.LocalDate;
import java.util.List;

public class LoanTest {
    static int ok = 0, bad = 0;
    static void check(String n, boolean c) { System.out.println((c ? "PASS " : "FAIL ") + n); if (c) ok++; else bad++; }
    static void rejects(String n, Runnable r, String part) {
        try { r.run(); check(n, false); }
        catch (IllegalArgumentException e) { check(n + " -> " + e.getMessage(), e.getMessage().contains(part)); }
    }
    public static void main(String[] a) throws Exception {
        LocalDate d = LocalDate.of(2026, 10, 25);
        // ---- Bước 1: Loan ----
        Loan l = new Loan("PM20261025-001", "DG001", d, d.plusDays(14), List.of("S001-01", "S001-02", "S002-01"));
        check("tạo phiếu hợp lệ, trạng thái mặc định Đang mượn", l.getStatus() == LoanStatus.BORROWING && !l.isExtended());
        check("notReturnedCount = 3", l.notReturnedCount() == 3);
        l.detail("S001-01").get().markReturned(d.plusDays(16), ReturnCondition.NORMAL, 10_000);
        l.detail("S002-01").get().markReturned(d.plusDays(16), ReturnCondition.DAMAGED, 56_000);
        check("notReturnedCount = 1 sau khi trả 2 cuốn", l.notReturnedCount() == 1);
        check("totalFine = 66.000", l.totalFine() == 66_000);
        check("detail(mã lạ) rỗng", l.detail("S999-01").isEmpty());
        rejects("hạn trả = ngày mượn bị từ chối", () -> new Loan("PM20261025-002", "DG001", d, d, List.of("S001-01")), "sau ngày mượn");
        rejects("hạn trả trước ngày mượn bị từ chối", () -> new Loan("PM20261025-002", "DG001", d, d.minusDays(1), List.of("S001-01")), "sau ngày mượn");
        rejects("setDueDate sai bị từ chối", () -> l.setDueDate(d.minusDays(3)), "sau ngày mượn");
        rejects("mã phiếu sai dạng", () -> new Loan("PM001", "DG001", d, d.plusDays(1), List.of("S001-01")), "Mã phiếu");
        rejects("mã độc giả sai dạng", () -> new Loan("PM20261025-002", "X1", d, d.plusDays(1), List.of("S001-01")), "Mã độc giả");
        rejects("phiếu không có bản sao", () -> new Loan("PM20261025-002", "DG001", d, d.plusDays(1), List.of()), "ít nhất 1");
        rejects("bản sao trùng trong phiếu", () -> new Loan("PM20261025-002", "DG001", d, d.plusDays(1), List.of("S001-01", "S001-01")), "trùng");
        rejects("status null", () -> l.setStatus(null), "Trạng thái");
        try { l.getDetails().clear(); check("getDetails không sửa được", false); }
        catch (UnsupportedOperationException e) { check("getDetails không sửa được", true); }
        // ---- Bước 2: repository bộ nhớ ----
        MemoryLoanRepository repo = new MemoryLoanRepository();
        check("nextId ngày mới = -001", repo.nextId(d).equals("PM20261025-001"));
        repo.create(new Loan(repo.nextId(d), "DG001", d, d.plusDays(14), List.of("S001-01")));
        repo.create(new Loan(repo.nextId(d), "DG002", d, d.plusDays(30), List.of("S001-02")));
        check("nextId sau 2 phiếu = -003", repo.nextId(d).equals("PM20261025-003"));
        check("nextId ngày khác bắt đầu lại -001", repo.nextId(d.plusDays(1)).equals("PM20261026-001"));
        repo.deleteById("PM20261025-001");
        check("xóa phiếu -001 rồi nextId vẫn -003 (không trùng)", repo.nextId(d).equals("PM20261025-003"));
        try { repo.insert(new Loan("PM20261025-002", "DG003", d, d.plusDays(1), List.of("S003-01"))); check("insert trùng mã", false); }
        catch (DuplicateIdException e) { check("insert trùng mã -> " + e.getMessage(), true); }
        check("findById / existsById", repo.findById("PM20261025-002").isPresent() && repo.existsById("PM20261025-002") && !repo.existsById("PM20261025-009"));
        check("existsByReader", repo.existsByReader("DG002") && !repo.existsByReader("DG009"));
        Loan l2 = repo.findById("PM20261025-002").get(); l2.setStatus(LoanStatus.OVERDUE);
        check("update trả true với phiếu có sẵn, false với phiếu lạ", repo.update(l2) && !repo.update(l));
        check("findAll trả danh sách còn 1 phiếu", repo.findAll().size() == 1);
        System.out.println("\nTổng: " + ok + " đạt, " + bad + " lỗi");
        if (bad > 0) System.exit(1);
    }
}
