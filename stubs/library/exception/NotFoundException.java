package library.exception;
/** STUB của B. */
public class NotFoundException extends Exception {
    public NotFoundException(String what, Object id) { super("Không tìm thấy " + what + ": " + id); }
}
