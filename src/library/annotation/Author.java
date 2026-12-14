package library.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Ghi người phụ trách của một lớp (gắn lên service, Bước 8).
 * Giữ lại đến lúc chạy (RUNTIME) để ConsoleUI.printAuthors() đọc bằng Reflection.
 * Dùng được nhiều lần trên cùng một lớp, vì service như LoanService do hai người cùng viết.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Repeatable(Author.Authors.class)
public @interface Author {

    /** Tên người phụ trách. */
    String name();

    /** Việc người đó phụ trách trong lớp này. */
    String task();

    /** Vỏ chứa khi một lớp có nhiều @Author; Java tự dùng, không cần viết tay. */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.TYPE)
    @interface Authors {
        Author[] value();
    }
}
