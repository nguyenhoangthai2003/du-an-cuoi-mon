package library.service;

import library.annotation.Author;
import library.model.Identifiable;
import library.repository.GenericRepository;
import library.repository.Repositories;

// FR-14: chuyển dữ liệu từ nguồn (file) sang đích (SQL Server).
// Mã đã có ở đích thì BỎ QUA, nên chạy lại bao nhiêu lần cũng không nhân đôi dữ liệu.
@Author(name = "Hiếu", task = "Chuyển dữ liệu từ file vào CSDL (FR-14)")
public class MigrationService {

    // Kết quả một lần chuyển: số bản ghi thêm mới và số bản ghi bị bỏ qua vì trùng mã
    public record Result(int added, int skipped) { }

    // Dùng được cho mọi loại thực thể, vì chỉ dựa vào GenericRepository
    public <T extends Identifiable<ID>, ID> Result migrate(
            GenericRepository<T, ID> from, GenericRepository<T, ID> to) {
        int added = 0;
        int skipped = 0;
        for (T item : from.findAll()) {
            if (to.existsById(item.getId())) {
                skipped++;
            } else {
                to.insert(item);
                added++;
            }
        }
        return new Result(added, skipped);
    }
        // Kết quả chuyển cả ba loại dữ liệu
    public record Summary(Result readers, Result books, Result loans) { }

        // Thứ tự theo đặc tả FR-14: sách (kèm bản sao), độc giả, phiếu mượn.
    // Phiếu phải đứng cuối vì tham chiếu độc giả và bản sao bằng khóa ngoại.
    public Summary migrateAll(Repositories from, Repositories to) {
        Result books = migrate(from.books(), to.books());
        Result readers = migrate(from.readers(), to.readers());
        Result loans = migrate(from.loans(), to.loans());
        return new Summary(readers, books, loans);
    }
}