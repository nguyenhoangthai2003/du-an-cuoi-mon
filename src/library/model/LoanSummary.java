package library.model;

import java.time.LocalDate;

/** Một dòng trong danh sách tra cứu phiếu mượn (FR-09). */
public record LoanSummary(String loanId, String readerId, String readerName,
                          LocalDate borrowDate, LocalDate dueDate, LoanStatus status,
                          int copyCount, int notReturned) {
}
