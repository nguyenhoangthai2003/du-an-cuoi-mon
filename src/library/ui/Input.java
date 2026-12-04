package library.ui;
// luôn hỏi lại để nhập

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Scanner;

public class Input {
    // viết thành dd/MM/yyyy
public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy").withResolverStyle(ResolverStyle.STRICT);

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

    public static Integer optionalInt(String prompt, int min, int max) {
        while (true) {
            String s = line(prompt + " (Enter để bỏ qua): ");
            if (s.isEmpty()) {
                return null;
            }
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

    // số thực >= min
    public static double decimal(String prompt, double min) {
        while (true) {
            String s = line(prompt);
            try {
                double d = Double.parseDouble(s);
                if (d >= min) {
                    return d;
                }
                System.out.println("Giá trị phải từ " + min + " trở lên!");
            } catch (NumberFormatException e) {
                System.out.println("Phải nhập một số!");
            }
        }
    }

    public static Double optionalDecimal(String prompt, double min){
        while (true) {
            String s = line(prompt + " (Enter để bỏ qua): ");
            if(s.isEmpty()){
                return null;
            }
            try{
                double d = Double.parseDouble(s);
                if(d >= min){
                    return d;
                }
                System.out.println("Giá trị phải từ " + min + " trở lên!");
            }catch(NumberFormatException e){
                System.out.println("Phải nhập một số!");
            }
        }
    }

    // định dạng ngày dd/MM/yyyy -> sai thì hỏi nhập lại
    public static LocalDate date(String prompt){
        while (true) {
            String s = line(prompt + " (dd/MM/yyyy): ");
            try{
                return LocalDate.parse(s, DATE);
            }catch(DateTimeParseException e){
                System.out.println("Ngày không hợp lệ, nhập dạng dd/MM/yyyy!");
            }
        }
    }

    public static LocalDate optionalDate(String prompt){
        while (true) {
            String s = line(prompt + " (dd/MM/yyyy. Enter để bỏ qua): ");
            if(s.isEmpty()){
                return null;
            }
            try{
                return LocalDate.parse(s, DATE);
            }catch(DateTimeParseException e){
                System.out.println("Ngày không hợp lệ, nhập dạng dd/MM/yyyy!");
            }
        }
    }

    // Chọn một hằng enum theo số thứ tự. Enum nên có toString() trả nhãn tiếng Việt.
    public static <E extends Enum<E>> E choose(String prompt, Class<E> type) {
        E[] all = type.getEnumConstants();
        for (int i = 0; i < all.length; i++) {
            System.out.println("  " + (i + 1) + ". " + all[i]);
        }
        int n = integer(prompt, 1, all.length);
        return all[n - 1];
    }

    // Như choose nhưng 0 = bỏ qua, trả về null
    public static <E extends Enum<E>> E chooseOptional(String prompt, Class<E> type) {
        E[] all = type.getEnumConstants();
        System.out.println("  0. Bỏ qua");
        for (int i = 0; i < all.length; i++) {
            System.out.println("  " + (i + 1) + ". " + all[i]);
        }
        int n = integer(prompt, 0, all.length);
        return n == 0 ? null : all[n - 1];
    }

    // Hỏi có / không (y/n)
    public static boolean confirm(String prompt) {
        while (true) {
            String s = line(prompt + " (y/n): ").toLowerCase();
            if (s.equals("y") || s.equals("yes") || s.equals("c")) {
                return true;
            }
            if (s.equals("n") || s.equals("no") || s.equals("k")) {
                return false;
            }
            System.out.println("Chỉ nhập y hoặc n!");
        }
    }
}
