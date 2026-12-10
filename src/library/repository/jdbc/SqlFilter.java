package library.repository.jdbc;

import java.util.ArrayList;
import java.util.List;

// Ghép điều kiện WHERE động cho tìm kiếm nhiều tiêu chí.
// Phần điều kiện do CODE viết (hằng chuỗi); mọi giá trị người dùng nhập đều đi qua dấu ?,
// không bao giờ nối vào chuỗi SQL.
// Ví dụ: new SqlFilter().add("price >= ?", min).addIfPresent("title LIKE ?", SqlFilter.contains(kw))
public class SqlFilter {
    private final List<String> conditions = new ArrayList<>();
    private final List<Object> params = new ArrayList<>();

    // Thêm một điều kiện kèm các giá trị tương ứng với các dấu ? trong điều kiện đó
    public SqlFilter add(String condition, Object... values) {
        conditions.add(condition);
        params.addAll(List.of(values));
        return this;
    }

    // Tiêu chí tùy chọn: người dùng bỏ trống (null) thì bỏ qua điều kiện
    public SqlFilter addIfPresent(String condition, Object value) {
        if (value != null) {
            add(condition, value);
        }
        return this;
    }

    // " WHERE a AND b" hoặc chuỗi rỗng nếu chưa có điều kiện nào
    public String where() {
        return conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
    }

    // Các giá trị theo đúng thứ tự dấu ? trong where()
    public Object[] params() {
        return params.toArray();
    }

    // Từ khóa tìm kiếm chứa trong chuỗi: "java" thành "%java%"
    public static String contains(String keyword) {
        return "%" + keyword.trim() + "%";
    }
}   