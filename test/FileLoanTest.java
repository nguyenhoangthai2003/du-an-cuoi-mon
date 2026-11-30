import library.exception.*;
import library.model.*;
import library.repository.file.FileLoanRepository;
import library.service.LoanService;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.List;

public class FileLoanTest extends Check {
    public static void main(String[] a) throws Exception {
        LocalDate d = LocalDate.of(2026, 10, 25);
        Path dir = Files.createTempDirectory("loans");
        Path file = dir.resolve("data").resolve("loans.dat");

        // ---- lần chạy 1: tạo phiếu ----
        TestData t = new TestData();
        FileLoanRepository repo = new FileLoanRepository(file, t.readers, t.books);
        check("file chưa có thì bắt đầu rỗng", repo.findAll().isEmpty());
        LoanService s = new LoanService(repo, t.readers);
        Loan l1 = s.borrow("DG001", List.of("S001-01", "S001-02"), d);
        Loan l2 = s.borrow("DG002", List.of("S001-03"), d);
        s.extend(l1.getId(), d.plusDays(1));
        check("tạo thư mục data và file loans.dat", Files.exists(file));
        check("create trùng mã bị từ chối", throwsDup(repo, l1));
        throwsMsg("BR-04 qua file repo: bản sao đang mượn", BusinessException.class, "BR-04", () -> s.borrow("DG004", List.of("S001-01"), d));
        check("lỗi BR-04 không ghi thêm phiếu", repo.findAll().size() == 2);

        // ---- lần chạy 2: tắt mở lại (TC-12 phần tắt mở lại) ----
        FileLoanRepository again = new FileLoanRepository(file, t.readers, t.books);
        check("mở lại còn nguyên 2 phiếu", again.findAll().size() == 2);
        Loan back = again.findById(l1.getId()).get();
        check("giữ nguyên hạn trả, cờ gia hạn, chi tiết", back.getDueDate().equals(l1.getDueDate()) && back.isExtended()
                && back.getDetails().size() == 2 && back.getReaderId().equals("DG001"));
        check("nextId tiếp tục sau khi mở lại = -003", again.nextId(d).equals("PM20261025-003"));
        check("search chạy trên dữ liệu đã nạp", again.search(new LoanCriteria("DG002", null, null, null), 1, 5).items().get(0).loanId().equals(l2.getId()));
        check("existsByReader / existsByBook sau khi nạp", again.existsByReader("DG001") && again.existsByBook("S001"));

        // ---- markOverdue khi khởi động rồi lưu ----
        check("khởi động ngày d+40: hai phiếu quá hạn", again.markOverdue(d.plusDays(40)) == 2);
        FileLoanRepository third = new FileLoanRepository(file, t.readers, t.books);
        check("trạng thái Quá hạn đã được ghi file", third.findAll().stream().allMatch(l -> l.getStatus() == LoanStatus.OVERDUE));
        check("khởi động lại cùng ngày không đổi thêm", third.markOverdue(d.plusDays(40)) == 0);
        check("xóa phiếu rồi mở lại: mất đúng phiếu đó", third.deleteById(l2.getId())
                && new FileLoanRepository(file, t.readers, t.books).findAll().size() == 1);

        // ---- file hỏng / rỗng: đổi tên .bak, bắt đầu rỗng ----
        Files.writeString(file, "đây không phải dữ liệu serialize");
        FileLoanRepository broken = new FileLoanRepository(file, t.readers, t.books);
        check("file hỏng: bắt đầu rỗng, không ném lỗi", broken.findAll().isEmpty());
        check("file hỏng được đổi tên thành loans.dat.bak", Files.exists(dir.resolve("data").resolve("loans.dat.bak")) && !Files.exists(file));
        Files.write(file, new byte[0]);
        FileLoanRepository empty = new FileLoanRepository(file, t.readers, t.books);
        check("file rỗng: bắt đầu rỗng, đổi tên .bak", empty.findAll().isEmpty() && !Files.exists(file));
        empty.insert(new Loan("PM20261026-001", "DG001", d, d.plusDays(5), List.of("S001-07")));
        check("ghi lại bình thường sau khi phục hồi", new FileLoanRepository(file, t.readers, t.books).findAll().size() == 1);
        finish();
    }

    static boolean throwsDup(FileLoanRepository repo, Loan l) {
        try { repo.create(l); return false; } catch (DuplicateIdException e) { return true; } catch (Exception e) { return false; }
    }
}
