import library.model.*;
import library.repository.memory.MemoryLoanRepository;
import library.service.LoanService;
import library.ui.*;
import java.time.LocalDate;
import java.util.List;

public class MenuDemo {
    public static void main(String[] args) throws Exception {
        TestData t = new TestData();
        MemoryLoanRepository repo = new MemoryLoanRepository(t.readers, t.books);
        LoanService s = new LoanService(repo, t.readers);
        LocalDate today = LocalDate.now();
        for (int i = 1; i <= 6; i++) {   // vài phiếu có sẵn để thử tra cứu và phân trang (kích thước trang 5)
            LocalDate day = today.minusDays(40 - i);
            repo.insert(new Loan(repo.nextId(day), "DG004", day, day.plusDays(14), List.of("S001-0" + i)));
        }
        new LoanMenu(new Input(), s).show();
    }
}
