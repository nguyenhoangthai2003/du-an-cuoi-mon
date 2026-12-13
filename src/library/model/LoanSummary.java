package library.model;

import java.time.LocalDate;

/** Một dòng kết quả tra cứu phiếu mượn (FR-09): books = tổng số cuốn trong phiếu, fine = tổng tiền phạt. */
public record LoanSummary(String id, String readerName, LocalDate borrowDate, LocalDate dueDate,
                          LoanStatus status, int books, int notReturned, double fine) {

    public static LoanSummary of(Loan loan, String readerName) {
        return new LoanSummary(loan.getId(), readerName, loan.getBorrowDate(), loan.getDueDate(),
                loan.getStatus(), loan.getDetails().size(), loan.notReturnedCount(), loan.totalFine());
    }
}
