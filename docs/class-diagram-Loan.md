# Class diagram – phần của C (Loan, LoanStatus)

```mermaid
classDiagram
    class Identifiable~ID~ {
        <<interface>>
        +getId() ID
    }
    class Loan {
        -String id  «final»
        -String readerId  «final»
        -LocalDate borrowDate  «final»
        -LocalDate dueDate
        -boolean extended
        -LoanStatus status
        -List~LoanDetail~ details
        +Loan(id, readerId, borrowDate, dueDate, copyIds)
        +notReturnedCount() int
        +totalFine() long
        +detail(copyId) Optional~LoanDetail~
        +setDueDate(LocalDate)
        +setExtended(boolean)
        +setStatus(LoanStatus)
        +getDetails() List~LoanDetail~
    }
    class LoanStatus {
        <<enumeration>>
        BORROWING "Đang mượn"
        OVERDUE "Quá hạn"
        RETURNED "Đã trả"
        +getLabel() String
    }
    class LoanDetail {
        -String copyId  «final»
        -LocalDate returnDate
        -ReturnCondition condition
        -long fine
        +isReturned() boolean
        +markReturned(date, condition, fine)
    }
    class MemoryLoanRepository {
        -Map~String,Loan~ store
        +create(Loan)
        +existsByReader(readerId) boolean
        +nextId(LocalDate) String
    }
    class GenericRepository~T,ID~ {
        <<interface>>
    }

    Identifiable <|.. Loan
    Loan "1" *-- "N" LoanDetail : details
    Loan --> LoanStatus
    GenericRepository <|.. MemoryLoanRepository
    MemoryLoanRepository o-- Loan
```

Ghi chú: `Loan` tham chiếu độc giả bằng mã `readerId` (không giữ đối tượng `Reader`); `LoanDetail` tham chiếu bản sao bằng `copyId`. `LoanDetail` là của D.
