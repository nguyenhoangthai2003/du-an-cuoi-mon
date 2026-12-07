# Các quyết định đã chốt

| # | Quyết định | Lý do |
|---|---|---|
| 1 | Enum nằm trong package `library.model`, `Input` nằm trong `library.ui` | Theo sơ đồ mục 9.1 của đặc tả, dễ đối chiếu |
| 2 | Nhãn trạng thái bản sao: "Sẵn sàng", "Hư hỏng" | Theo mục 9.3; tên hằng số (`AVAILABLE`, `DAMAGED`) giữ nguyên |
| 3 | Mỗi interface repository một file riêng | Nhiều người sửa cùng lúc không xung đột Git |
| 4 | Tách `ReaderService` và `ReaderMenu` khỏi `BookService` và `ConsoleUI` | Tránh hai người sửa cùng một file; đặc tả cho phép tách lớp |
| 5 | `ReaderType` giữ `maxBooks` và `loanDays`; service đọc từ enum | BR-01 và BR-07, không viết số 3, 5, 14, 30 trong service |
| 6 | `DataAccessException` là `RuntimeException` | Đúng mục 9.5; `GenericRepository` không khai báo `throws` |
| 7 | `FileRepository` tự lưu sau mỗi thay đổi (`insert`, `update`, `deleteById`) | Tắt đột ngột không mất dữ liệu (FR-12); lớp con có phương thức riêng phải tự gọi `save()` |
| 8 | Nhánh `main` chỉ nhận thay đổi qua pull request, có ít nhất một người xem | Tránh lọt lỗi như `getLable` |

## Việc đang chờ

- Kiểm tra BR-09 (độc giả đã có phiếu không được xóa) đã có; cài đặt `existsByReader` thuộc C.
- 15 phiếu mượn trong `SampleData`: chờ `LoanDetail` của D.