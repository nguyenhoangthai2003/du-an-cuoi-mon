package library.repository.file;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

import library.exception.DataAccessException;
import library.model.Identifiable;
import library.repository.MemoryRepository;

// Cài đặt Giai đoạn 1 dùng chung: mỗi thực thể một file .dat, trong bộ nhớ là Map<ID, T>
// (Map nằm sẵn trong MemoryRepository). Lớp con chỉ việc kế thừa rồi thêm phương thức riêng.
// T phải Serializable để ObjectOutputStream ghi được.
public class FileRepository<T extends Identifiable<ID> & Serializable, ID>
        extends MemoryRepository<T, ID> {

    private final File file;

    // Mở repository: đọc file nếu có; không có hoặc rỗng thì bắt đầu rỗng
    public FileRepository(String path) {
        this.file = new File(path);
        load();
    }

    // ===== Đọc =====

    @SuppressWarnings("unchecked")
    private void load() {
        if (!file.exists() || file.length() == 0) {
            return;   // chưa có dữ liệu: bắt đầu rỗng, không cần báo lỗi
        }
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(file))) {
            Map<ID, T> loaded = (Map<ID, T>) in.readObject();
            data.putAll(loaded);   // data là final nên chỉ được nạp thêm, không gán lại
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            // File hỏng (sai định dạng, bị cắt cụt, class đã đổi cấu trúc...)
            quarantine(e);
        }
    }

    // File hỏng: đổi tên thành .bak để giữ lại xem, rồi bắt đầu rỗng. Không bao giờ để chương trình sập.
    private void quarantine(Exception cause) {
        data.clear();
        File bak = new File(file.getPath() + ".bak");
        try {
            Files.move(file.toPath(), bak.toPath(), StandardCopyOption.REPLACE_EXISTING);
            System.out.println("[!] File " + file.getName() + " bị hỏng ("
                    + cause.getClass().getSimpleName() + "). Đã đổi tên thành "
                    + bak.getName() + ", bắt đầu với dữ liệu rỗng.");
        } catch (IOException ex) {
            System.out.println("[!] File " + file.getName() + " bị hỏng và không đổi tên được ("
                    + ex.getMessage() + "). Bắt đầu với dữ liệu rỗng.");
        }
    }

    // ===== Ghi =====

    // Ghi cả Map xuống file. try-with-resources tự đóng stream.
    // Lỗi I/O được bọc thành DataAccessException (unchecked) để service và ui không phụ thuộc java.io.
    public void save() {
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();   // thư mục data chưa có thì tạo
        }
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file))) {
            out.writeObject(new LinkedHashMap<>(data));   // ghi bản sao, giữ thứ tự thêm vào
        } catch (IOException e) {
            throw new DataAccessException("Không ghi được file " + file.getPath(), e);
        }
    }

    // ===== Tự lưu sau mỗi thay đổi =====
    // Nhờ vậy tắt chương trình đột ngột cũng không mất dữ liệu (FR-12).
    // Lớp con có phương thức riêng làm thay đổi dữ liệu (ví dụ create phiếu) phải tự gọi save().

    @Override
    public void insert(T entity) {
        super.insert(entity);
        save();
    }

    @Override
    public boolean update(T entity) {
        boolean ok = super.update(entity);
        if (ok) {
            save();
        }
        return ok;
    }

    @Override
    public boolean deleteById(ID id) {
        boolean ok = super.deleteById(id);
        if (ok) {
            save();
        }
        return ok;
    }
}
