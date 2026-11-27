package library.exception;
/** STUB của B. */
public class DuplicateIdException extends Exception {
    public DuplicateIdException(String what, Object id) { super(what + " đã tồn tại: " + id); }
}
