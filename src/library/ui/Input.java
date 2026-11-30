package library.ui;
// luôn hỏi lại để nhập

import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Scanner;

public class Input {
    // viết thành dd/MM/yyyy
    public static final DateTimeFormatter Date = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    // chỉ dùng 1 Scanner
    private static final Scanner SC = new Scanner(System.in);

    private Input() {
    }

    // dùng để đọc 1 dòng đã cắt khoảng trắng, có thể rỗng
    public static String line(String prompt) {
        System.out.print(prompt);
        return SC.nextLine().trim();
    }

    // hàm bắt buộc phải nhập, hỏi lại để nhập
    public static String required(String prompt) {
        while (true) {
            String s = line(prompt);
            if (!s.isEmpty()) {
                return s;
            }
            System.out.println("Không được để trống, vui lòng nhập lại!");
        }
    }

    // enter để bỏ trống -> trả về null
    public static String optional(String prompt) {
        String s = line(prompt + " (Enter để bỏ qua): ");
        return s.isEmpty() ? null : s;
    }

    // số nguyên trong khoảng min->max
    public static int integer(String prompt, int min, int max) {
        while (true) {
            String s = line(prompt);
            try {
                int n = Integer.parseInt(s);
                if (n >= min && n <= max) {
                    return n;
                }
                System.out.println("Nhập số từ " + min + " đến " + max + "!");
            } catch (NumberFormatException e) {
                System.out.println("Phải nhập một số nguyên!");
            }
        }
    }

    public static Integer optionalInt(String prompt, int min, int max){
        while (true) {
            String s = line(prompt + " (Enter để bỏ qua): ");
            if (s.isEmpty()) {
                return null;
            }
            try{
                int n = Integer.parseInt(s);
                if(n >= min && n <= max) {
                    return n;
                }
                System.out.println("Nhập số từ " + min + " đến " + max + "!");
            } catch (NumberFormatException e) {
                System.out.println("Phải nhập một số nguyên!");
        }
        }
    }


}
