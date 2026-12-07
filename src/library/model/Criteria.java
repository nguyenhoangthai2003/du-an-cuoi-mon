package library.model;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;

/** Lớp chỉ để chứa các record tiêu chí / kết quả và enum sắp xếp (constructor private). */
public final class Criteria {
    private Criteria() {}

    // ---- Tìm sách ----
    public record BookCriteria(String title, String author, String category,
                               Integer year, boolean availableOnly, BookSort sort) {
        public BookSort sortOrDefault() { return sort == null ? BookSort.TITLE : sort; }
    }

    public record BookView(String id, String title, String author, String category,
                           int year, int totalCopies, int available, int loanCount) {}

    public enum BookSort {
        TITLE("Tên sách", "b.title ASC",
                Comparator.comparing(BookView::title, String.CASE_INSENSITIVE_ORDER)),
        AUTHOR("Tác giả", "b.author ASC",
                Comparator.comparing(BookView::author, String.CASE_INSENSITIVE_ORDER)),
        YEAR_DESC("Năm XB mới nhất", "b.publish_year DESC",
                Comparator.comparingInt(BookView::year).reversed()),
        LOANS_DESC("Lượt mượn nhiều nhất", "loan_count DESC",
                Comparator.comparingInt(BookView::loanCount).reversed());

        private final String label;
        private final String sql;                       // ORDER BY cho bản JDBC (lấy từ enum)
        private final Comparator<BookView> comparator;  // cho bản bộ nhớ / file

        BookSort(String label, String sql, Comparator<BookView> comparator) {
            this.label = label;
            this.sql = sql;
            this.comparator = comparator;
        }

        public String getLabel() { 
            return label; 
        }


        public String getSql() { 
            return sql; 
        }


        public Comparator<BookView> getComparator() { 
            return comparator; 
        }


        @Override
        public String toString() { 
            return label; 
        }
    }
}
