package library.repository.file;

import java.io.*;
import java.nio.file.*;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tiện ích đọc/ghi Map ra file bằng Serializable (data/*.dat).
 * File không tồn tại hoặc rỗng -> trả Map rỗng.
 * File hỏng -> đổi tên thành .bak rồi trả Map rỗng.
 */
public final class FileStore {

    private FileStore() {}

    @SuppressWarnings("unchecked")
    public static <K, V> Map<K, V> load(Path file) {
        try {
            if (Files.notExists(file) || Files.size(file) == 0) {
                return new LinkedHashMap<>();
            }
            try (ObjectInputStream in = new ObjectInputStream(
                    new BufferedInputStream(Files.newInputStream(file)))) {
                return (Map<K, V>) in.readObject();
            }
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            backup(file);
            return new LinkedHashMap<>();
        }
    }

    public static void save(Path file, Map<?, ?> data) {
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            try (ObjectOutputStream out = new ObjectOutputStream(
                    new BufferedOutputStream(Files.newOutputStream(file)))) {
                out.writeObject(new LinkedHashMap<>(data));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Không ghi được file: " + file, e);
        }
    }

    private static void backup(Path file) {
        try {
            Files.move(file, Paths.get(file + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // không đổi tên được thì vẫn tiếp tục với dữ liệu rỗng
        }
    }
}
