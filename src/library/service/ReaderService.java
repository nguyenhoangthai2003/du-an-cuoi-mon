package library.service;

import java.util.List;

import library.annotation.Author;
import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.repository.LoanRepository;
import library.repository.ReaderRepository;
import library.model.Reader;

@Author(name = "Hiếu", task = "Độc giả: thêm, sửa, khóa / mở khóa (FR-03)")
public class ReaderService {
    private final ReaderRepository readers;
    private final LoanRepository loans; // chỉ dùng để kiểm tra trước khi xóa

    public ReaderService(ReaderRepository readers, LoanRepository loans) {
        this.readers = readers;
        this.loans = loans;
    }

    public List<Reader> allReaders() {
        return readers.findAll();
    }

    // Không có thì ném NotFoundException (các hàm khác dùng lại hàm này)
    public Reader getReader(String id) throws NotFoundException {
        return readers.findById(id)
                .orElseThrow(() -> new NotFoundException("độc giả", id));
    }

    // Trùng mã thì ném DuplicateIdException. Dữ liệu sai đã bị Reader chặn từ
    // constructor.
    public void addReader(Reader r) throws DuplicateIdException {
        if (readers.existsById(r.getId())) {
            throw new DuplicateIdException("độc giả", r.getId());
        }
        readers.insert(r);
    }

    // update trả false nghĩa là mã không tồn tại
    public void updateReader(Reader r) throws NotFoundException {
        if (!readers.update(r)) {
            throw new NotFoundException("độc giả", r.getId());
        }
    }

    // Giữ đúng chữ ký theo đặc tả: throws NotFoundException, BusinessException.
    // Độc giả đã có phiếu mượn thì không được xóa (BR-09)
    public void deleteReader(String id) throws NotFoundException, BusinessException {
        getReader(id); // không có thì ném NotFoundException ngay
        if (loans.existsByReader(id)) {
            throw new BusinessException(
                    "Độc giả " + id + " đã có phiếu mượn, không thể xóa!");
        }
        readers.deleteById(id);
    }
}
