import library.exception.*;
import library.model.*;
import library.repository.memory.MemoryLoanRepository;
import library.service.*;
import java.time.LocalDate;
import java.util.List;
import static library.model.CopyStatus.*;

public class LoanFlowTest extends Check {
    public static void main(String[] a) throws Exception {
        LocalDate d = LocalDate.of(2026, 10, 25);
        TestData t = new TestData();
        MemoryLoanRepository repo = new MemoryLoanRepository(t.readers, t.books);
        LoanService s = new LoanService(repo, t.readers);

        // ---------- Bước 1-2: Loan + repo bộ nhớ ----------
        Loan l = new Loan("PM20261025-009", "DG001", d, d.plusDays(14), List.of("S001-01", "S001-02", "S002-01"));
        l.detail("S001-01").get().markReturned(d.plusDays(16), ReturnCondition.NORMAL, 10_000);
        check("notReturnedCount = 2, totalFine = 10.000", l.notReturnedCount() == 2 && l.totalFine() == 10_000);
        throwsMsg("hạn trả = ngày mượn", IllegalArgumentException.class, "sau ngày mượn",
                () -> new Loan("PM20261025-002", "DG001", d, d, List.of("S001-01")));
        throwsMsg("bản sao trùng trong phiếu", IllegalArgumentException.class, "trùng",
                () -> new Loan("PM20261025-002", "DG001", d, d.plusDays(1), List.of("S001-01", "S001-01")));

        // ---------- Bước 4: borrow ----------
        Loan l1 = s.borrow("DG001", List.of("S001-01", "S001-02"), d);
        check("mã phiếu đầu tiên PM20261025-001", l1.getId().equals("PM20261025-001"));
        check("hạn trả sinh viên = ngày mượn + loanDays (14)", l1.getDueDate().equals(d.plusDays(ReaderType.STUDENT.getLoanDays())));
        check("bản sao chuyển sang Đang mượn", t.books.findCopy("S001-01").get().getStatus() == BORROWED);
        check("borrowingCount = 2", s.borrowingCount("DG001") == 2);
        throwsMsg("BR-01 vượt giới hạn sinh viên", BusinessException.class, "BR-01",
                () -> s.borrow("DG001", List.of("S001-03", "S001-04"), d));
        check("lỗi BR-01 không đổi dữ liệu", t.books.findCopy("S001-03").get().getStatus() == AVAILABLE && s.borrowingCount("DG001") == 2);
        check("mượn đúng đủ giới hạn (còn 1 cuốn) được", s.borrow("DG001", List.of("S001-03"), d).getDetails().size() == 1);
        throwsMsg("BR-03 độc giả bị khóa", BusinessException.class, "BR-03", () -> s.borrow("DG003", List.of("S001-04"), d));
        throwsMsg("BR-04 bản sao đang mượn", BusinessException.class, "BR-04", () -> s.borrow("DG002", List.of("S001-01"), d));
        throwsMsg("BR-04 bản sao hư hỏng", BusinessException.class, "BR-04", () -> s.borrow("DG002", List.of("S002-01"), d));
        throwsMsg("BR-04: một bản sao sai thì cả phiếu bị từ chối", BusinessException.class, "BR-04",
                () -> s.borrow("DG002", List.of("S001-05", "S002-01"), d));
        check("...và S001-05 vẫn Sẵn sàng, không có phiếu mới", t.books.findCopy("S001-05").get().getStatus() == AVAILABLE
                && repo.findAll().size() == 2);
        throwsMsg("bản sao không tồn tại", NotFoundException.class, "S999-01", () -> s.borrow("DG002", List.of("S999-01"), d));
        throwsMsg("độc giả không tồn tại", NotFoundException.class, "DG999", () -> s.borrow("DG999", List.of("S001-05"), d));
        throwsMsg("danh sách rỗng", BusinessException.class, "ít nhất 1", () -> s.borrow("DG002", List.of(), d));
        Loan l3 = s.borrow("DG002", List.of("S001-05", "S001-06", "S001-07"), d);
        check("giảng viên hạn +30 ngày, mã phiếu -003", l3.getDueDate().equals(d.plusDays(30)) && l3.getId().endsWith("-003"));

        // ---------- Bước 4: extend ----------
        Loan e = s.extend(l1.getId(), d.plusDays(3));
        check("gia hạn +7 ngày, extended = true", e.getDueDate().equals(d.plusDays(21)) && e.isExtended());
        throwsMsg("BR-05 gia hạn lần hai", BusinessException.class, "đã gia hạn", () -> s.extend(l1.getId(), d.plusDays(4)));
        throwsMsg("gia hạn phiếu không tồn tại", NotFoundException.class, "PM20261025-099", () -> s.extend("PM20261025-099", d));
        Loan fresh = s.borrow("DG004", List.of("S001-08"), d);
        throwsMsg("BR-05 gia hạn sau hạn trả", BusinessException.class, "quá hạn", () -> s.extend(fresh.getId(), d.plusDays(15)));
        s.extend(fresh.getId(), d.plusDays(14));
        check("gia hạn đúng ngày hạn trả vẫn được", fresh.getDueDate().equals(d.plusDays(21)));
        fresh.detail("S001-08").get().markReturned(d.plusDays(15), ReturnCondition.NORMAL, 0);
        Loan returned = new Loan("PM20261025-050", "DG004", d, d.plusDays(14), List.of("S001-08"));
        returned.detail("S001-08").get().markReturned(d.plusDays(2), ReturnCondition.NORMAL, 0);
        returned.setStatus(LoanStatus.RETURNED); repo.insert(returned);
        throwsMsg("BR-05 phiếu đã trả hết", BusinessException.class, "đã trả hết", () -> s.extend("PM20261025-050", d));

        // ---------- Bước 3: markOverdue (FR-07) ----------
        check("chưa quá hạn thì không đổi", s.markOverdue(d.plusDays(14)) == 0);
        check("ngày 21: chỉ phiếu DG001 không gia hạn (hạn ngày 14) quá hạn", s.markOverdue(d.plusDays(21)) == 1);
        check("phiếu đã trả hết (fresh) không bị đánh dấu dù qua hạn", repo.findById(fresh.getId()).get().getStatus() == LoanStatus.BORROWING);
        check("ngày 22: phiếu l1 (đã gia hạn tới ngày 21) quá hạn", s.markOverdue(d.plusDays(22)) == 1);
        check("l1 thành Quá hạn", repo.findById(l1.getId()).get().getStatus() == LoanStatus.OVERDUE);
        check("chạy lại không đổi thêm", s.markOverdue(d.plusDays(22)) == 0);
        check("ngày 31: phiếu l3 của giảng viên (hạn ngày 30) quá hạn", s.markOverdue(d.plusDays(31)) == 1);
        throwsMsg("BR-02 còn phiếu quá hạn (giảng viên giữ 3/5 nên không vướng BR-01)", BusinessException.class, "BR-02",
                () -> s.borrow("DG002", List.of("S001-04"), d.plusDays(31)));
        throwsMsg("quá hạn thì không gia hạn", BusinessException.class, "quá hạn", () -> s.extend(l1.getId(), d.plusDays(22)));

        // ---------- Bước 3: search FR-09 ----------
        TestData t2 = new TestData();
        MemoryLoanRepository r2 = new MemoryLoanRepository(t2.readers, t2.books);
        for (int i = 1; i <= 7; i++) {
            LocalDate day = d.plusDays(i);
            r2.insert(new Loan(r2.nextId(day), i % 2 == 0 ? "DG002" : "DG001", day, day.plusDays(10), List.of("S001-0" + i)));
        }
        Page<LoanSummary> p1 = r2.search(LoanCriteria.all(), 1, 3);
        Page<LoanSummary> p3 = r2.search(LoanCriteria.all(), 3, 3);
        check("phân trang 7 phiếu, 3/trang: trang 1 có 3, trang 3 có 1, tổng 3 trang",
                p1.items().size() == 3 && p3.items().size() == 1 && p1.totalPages() == 3 && p1.totalItems() == 7);
        check("sắp xếp mới nhất trước", p1.items().get(0).borrowDate().equals(d.plusDays(7)));
        check("trang vượt quá cuối trả rỗng, không lỗi", r2.search(LoanCriteria.all(), 9, 3).items().isEmpty());
        check("lọc theo độc giả DG002 = 3 phiếu, có tên độc giả",
                r2.search(new LoanCriteria("DG002", null, null, null), 1, 10).totalItems() == 3
                        && r2.search(new LoanCriteria("DG002", null, null, null), 1, 10).items().get(0).readerName().equals("Nguyễn Văn A"));
        check("lọc khoảng ngày mượn gồm hai đầu = 3 phiếu",
                r2.search(new LoanCriteria(null, null, d.plusDays(2), d.plusDays(4)), 1, 10).totalItems() == 3);
        check("lọc trạng thái Quá hạn = 0 phiếu", r2.search(new LoanCriteria(null, LoanStatus.OVERDUE, null, null), 1, 10).totalItems() == 0);
        check("Enter (chuỗi rỗng) = không lọc độc giả", new LoanCriteria("  ", null, null, null).readerId() == null);
        throwsMsg("từ ngày sau đến ngày", IllegalArgumentException.class, "Từ ngày",
                () -> new LoanCriteria(null, null, d.plusDays(5), d));
        check("existsByReader / existsByBook", r2.existsByReader("DG002") && !r2.existsByReader("DG004")
                && r2.existsByBook("S001") && !r2.existsByBook("S002"));

        // ---------- Bước 3: thống kê TK-06, TK-07 ----------
        List<LoanStats.ReaderLoanCount> top = LoanStats.topReaders(repo.findAll(), t.readers, 2);
        check("TK-06: top 2 độc giả theo số cuốn (DG002 mượn 3, DG001 mượn 3)", top.size() == 2 && top.get(0).books() >= top.get(1).books());
        List<LoanStats.MonthLoanCount> months = LoanStats.loansByMonth(r2.findAll());
        check("TK-07: 7 phiếu rơi vào 2 tháng 10 và 11/2026, tháng cũ trước",
                months.size() == 2 && months.get(0).month().toString().equals("2026-10")
                        && months.stream().mapToLong(LoanStats.MonthLoanCount::loans).sum() == 7);
        finish();
    }
}
