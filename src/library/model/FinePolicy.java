package library.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Chính sách phạt khi trả sách (BR-06).
 *  - Trễ hạn: perDay đồng cho mỗi ngày trễ (không âm).
 *  - Hỏng: cộng thêm damagedRate x giá sách.
 *  - Mất: cộng thêm lostRate x giá sách.
 * Là record nên bất biến; các con số nằm ở DEFAULT, service không viết cứng số.
 */
public record FinePolicy(double perDay, double damagedRate, double lostRate) {

    /** Chính sách mặc định: 5.000đ/ngày, hỏng 30% giá, mất 100% giá. */
    public static final FinePolicy DEFAULT = new FinePolicy(5_000, 0.30, 1.00);

    public FinePolicy {
        if (perDay < 0 || damagedRate < 0 || lostRate < 0)
            throw new IllegalArgumentException("Mức phạt không âm");
    }

    /** Số ngày trễ so với hạn trả; trả đúng hạn hoặc sớm thì bằng 0. */
    public long daysLate(LocalDate dueDate, LocalDate returnDate) {
        return Math.max(0, ChronoUnit.DAYS.between(dueDate, returnDate));
    }

    /** Tiền phạt một cuốn: trễ hạn + hỏng / mất theo giá sách. */
    public double fine(LocalDate dueDate, LocalDate returnDate, ReturnCondition cond, double bookPrice) {
        if (dueDate == null || returnDate == null)
            throw new IllegalArgumentException("Thiếu ngày hạn trả hoặc ngày trả");
        if (cond == null)
            throw new IllegalArgumentException("Thiếu tình trạng sách khi trả");
        if (bookPrice < 0)
            throw new IllegalArgumentException("Giá sách không âm");

        double fine = perDay * daysLate(dueDate, returnDate);
        switch (cond) {
            case DAMAGED -> fine += damagedRate * bookPrice;
            case LOST    -> fine += lostRate * bookPrice;
            case NORMAL  -> { }
        }
        return fine;
    }
}
