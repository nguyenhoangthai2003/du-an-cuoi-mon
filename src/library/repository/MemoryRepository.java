package library.repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import library.model.Identifiable;

public class MemoryRepository<T extends Identifiable<ID>, ID> implements GenericRepository<T, ID> {
    protected final Map<ID, T> data = new LinkedHashMap<>();
    /** Móc cho lớp con (bản file) ghi dữ liệu ra đĩa sau mỗi thay đổi. Bản bộ nhớ không làm gì. */
    protected void afterChange() {
    }
    @Override
    public List<T> findAll() {
        return new ArrayList<>(data.values());   // trả bản sao để bên ngoài không sửa vào Map
    }

    @Override
    public Optional<T> findById(ID id) {
        return Optional.ofNullable(data.get(id));
    }

    @Override
    public boolean existsById(ID id) {
        return data.containsKey(id);
    }

    @Override
    public void insert(T entity) {
        data.put(entity.getId(), entity);
    }

    @Override
    public boolean update(T entity) {
        if (!data.containsKey(entity.getId())) {
            return false;
        }
        data.put(entity.getId(), entity);
        return true;
    }

    @Override
    public boolean deleteById(ID id) {
        return data.remove(id) != null;
    }
}
