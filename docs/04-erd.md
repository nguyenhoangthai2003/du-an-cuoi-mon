# ERD – CSDL `library_loan`

```mermaid
erDiagram
    reader ||--o{ loan : "muon"
    loan ||--|{ loan_detail : "gom"
    book ||--|{ book_copy : "co"
    book_copy ||--o{ loan_detail : "duoc muon"

    reader {
        varchar id PK "DG001"
        nvarchar name
        varchar phone "NULL, 10 so bat dau bang 0"
        varchar reader_type "STUDENT, LECTURER"
        bit active
    }
    book {
        varchar id PK "S001"
        nvarchar title
        nvarchar author
        nvarchar category
        int publish_year ">= 1900"
        decimal price "> 0"
    }
    book_copy {
        varchar id PK "S001-01"
        varchar book_id FK
        varchar status "AVAILABLE, BORROWED, DAMAGED, LOST"
    }
    loan {
        varchar id PK "PM20261025-001"
        varchar reader_id FK
        date borrow_date
        date due_date "sau borrow_date"
        bit extended
        varchar status "BORROWING, OVERDUE, RETURNED"
    }
    loan_detail {
        varchar loan_id PK "FK"
        varchar copy_id PK "FK"
        date return_date "NULL = chua tra"
        varchar return_condition "NULL, NORMAL, DAMAGED, LOST"
        decimal fine ">= 0"
    }
```

## Ghi chú thiết kế

| Quyết định | Lý do |
|---|---|
| Enum lưu bằng **tên** (`STUDENT`, `AVAILABLE`...) kèm `CHECK` | Không phụ thuộc thứ tự khai báo; giá trị sai bị CSDL chặn |
| `book_copy.book_id` có `ON DELETE CASCADE` | Xóa đầu sách thì xóa luôn bản sao của nó |
| `loan_detail.copy_id` **không** cascade | Bản sao đã từng được mượn thì không xóa được: giữ lịch sử |
| `loan.reader_id` **không** cascade | Độc giả đã có phiếu thì không xóa được (khớp BR-09) |
| `loan_detail` khóa chính ghép `(loan_id, copy_id)` | Một bản sao chỉ xuất hiện một lần trong một phiếu |
| `return_date` cho phép `NULL` | `NULL` nghĩa là chưa trả; Java đọc bằng `rs.getDate(...)` rồi kiểm tra `null` |
| Giá sách `DECIMAL(12,2)` | Tránh sai số của số thực khi tính phạt phần trăm |
| Năm xuất bản chỉ chặn dưới (`>= 1900`) trong CSDL | Chặn trên là năm hiện tại, do `Book` kiểm tra ở tầng ứng dụng |

## Quan hệ với đặc tả

- `Book` chứa `List<BookCopy>` ↔ bảng `book_copy` (khóa ngoại `book_id`).
- `Loan` chứa `List<LoanDetail>` ↔ bảng `loan_detail` (khóa ngoại `loan_id`).
- `LoanDetail.condition` ↔ cột `return_condition` (đổi tên để tránh trùng từ khóa SQL).
