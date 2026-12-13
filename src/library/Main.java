package library;

import java.time.LocalDate;

import library.repository.Repositories;
import library.service.BookService;
import library.service.LoanService;
import library.service.ReaderService;
import library.service.ReportService;
import library.ui.BookMenu;
import library.ui.ConsoleUI;
import library.ui.LoanMenu;
import library.ui.ReaderMenu;
import library.ui.SourceMenu;

public class Main {
    public static void main(String[] args) {
        // 1. Chọn nguồn dữ liệu: File hoặc SQL Server (FR-13)
        Repositories repos = SourceMenu.choose();

        // 2. Đánh dấu phiếu quá hạn mỗi lần khởi động (FR-07)
        int overdue = repos.loans().markOverdue(LocalDate.now());
        if (overdue > 0) {
            System.out.println("Có " + overdue + " phiếu vừa chuyển sang Quá hạn.");
        }

        // 3. Dựng service từ bộ repository (nghiệp vụ không biết dữ liệu ở file hay CSDL)
        BookService bookService = new BookService(repos.books(), repos.loans());
        ReaderService readerService = new ReaderService(repos.readers(), repos.loans());
        LoanService loanService = new LoanService(repos.loans(), repos.readers(), repos.books());
        ReportService reportService = new ReportService(repos.loans(), repos.books(), repos.readers());

        // 4. Dựng menu và chạy vòng lặp chính
        new ConsoleUI(
                new BookMenu(bookService),
                new ReaderMenu(readerService),
                new LoanMenu(loanService),
                reportService,
                loanService).start();
    }
}