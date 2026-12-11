package library.model;

/** Kết quả trả một cuốn, dùng để in biên lai (FR-05). */
public record ReturnLine(String copyId, String title, long daysLate,
                         ReturnCondition condition, double fine) { }
