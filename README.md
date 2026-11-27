# Thư viện mượn – trả

Đồ án nhóm MOB1024 – Đề tài 2, cơ sở dữ liệu `library_loan` (SQL Server).
Thành viên: A: Thái · B: Hiếu · C: M.Long · D: T.Long

Bản README đầy đủ và đặc tả do B duy trì; file này là khung ban đầu.

## Biên dịch và chạy thử (JDK 17+)
```
javac -encoding UTF-8 -d out $(find src stubs test -name '*.java')
java -cp out LoanTest
```
Thư mục `stubs/` chỉ là bản tạm của các lớp người khác; xóa dần khi bản thật được gộp vào `src/`.
