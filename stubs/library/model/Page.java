package library.model;

import java.util.List;

/** STUB của A: kết quả một trang. */
public record Page<T>(List<T> items, int page, int size, int totalItems) {
    public static <T> Page<T> of(List<T> all, int page, int size) {
        if (page < 1 || size < 1) {
            throw new IllegalArgumentException("Trang và kích thước trang phải từ 1 trở lên");
        }
        int from = (int) Math.min((long) (page - 1) * size, all.size());
        int to = Math.min(from + size, all.size());
        return new Page<>(List.copyOf(all.subList(from, to)), page, size, all.size());
    }

    public int totalPages() {
        return (totalItems + size - 1) / size;
    }
}
