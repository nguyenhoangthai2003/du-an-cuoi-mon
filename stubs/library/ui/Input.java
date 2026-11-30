package library.ui;
import java.util.Scanner;
/** STUB của B: đọc số nguyên (nhập sai thì hỏi lại) và đọc một dòng. */
public class Input {
    private final Scanner sc = new Scanner(System.in, "UTF-8");
    public int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try { return Integer.parseInt(sc.nextLine().trim()); }
            catch (NumberFormatException e) { System.out.println("Vui lòng nhập một số nguyên."); }
        }
    }
    public String readLine(String prompt) {
        System.out.print(prompt);
        return sc.nextLine();
    }
}
