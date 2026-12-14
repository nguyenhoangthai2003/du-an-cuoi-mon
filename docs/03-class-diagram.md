# Class diagram

## Thực thể (model)

```mermaid
classDiagram
    direction LR
    class Identifiable~ID~ {
        <<interface>>
        +getId() ID
    }
    class Book {
        -String id
        -String title
        -String author
        -String category
        -int publishYear
        -double price
        +addCopy(BookCopy)
        +nextCopyId() String
        +availableCount() long
    }
    class BookCopy {
        -String id
        -String bookId
        -CopyStatus status
    }
    class Reader {
        -String id
        -String name
        -String phone
        -ReaderType type
        -boolean active
    }
    class Loan {
        -String id
        -String readerId
        -LocalDate borrowDate
        -LocalDate dueDate
        -boolean extended
        -LoanStatus status
        +notReturnedCount() long
        +totalFine() double
        +detail(String copyId) LoanDetail
    }
    class LoanDetail {
        -String copyId
        -LocalDate returnDate
        -ReturnCondition condition
        -double fine
        +markReturned(LocalDate, ReturnCondition, double)
    }
    class CopyStatus {
        <<enumeration>>
        AVAILABLE
        BORROWED
        DAMAGED
        LOST
    }
    class LoanStatus {
        <<enumeration>>
        BORROWING
        OVERDUE
        RETURNED
    }
    class ReaderType {
        <<enumeration>>
        STUDENT
        LECTURER
        +getMaxBooks() int
        +getLoanDays() int
    }
    class ReturnCondition {
        <<enumeration>>
        NORMAL
        DAMAGED
        LOST
    }

    Identifiable <|.. Book
    Identifiable <|.. BookCopy
    Identifiable <|.. Reader
    Identifiable <|.. Loan
    Book "1" *-- "N" BookCopy : copies
    Loan "1" *-- "N" LoanDetail : details
    Loan "N" --> "1" Reader : readerId
    LoanDetail "N" --> "1" BookCopy : copyId
    BookCopy --> CopyStatus
    Reader --> ReaderType
    Loan --> LoanStatus
    LoanDetail --> ReturnCondition
```

## Tầng repository và service (phần độc giả)

```mermaid
classDiagram
    direction TB
    class GenericRepository~T,ID~ {
        <<interface>>
        +findAll() List
        +findById(ID) Optional
        +existsById(ID) boolean
        +insert(T)
        +update(T) boolean
        +deleteById(ID) boolean
    }
    class MemoryRepository~T,ID~ {
        #Map data
    }
    class FileRepository~T,ID~ {
        -File file
        +save()
    }
    class ReaderRepository {
        <<interface>>
    }
    class FileReaderRepository
    class ReaderService
    class ReaderMenu

    GenericRepository <|.. MemoryRepository
    MemoryRepository <|-- FileRepository
    GenericRepository <|-- ReaderRepository
    FileRepository <|-- FileReaderRepository
    ReaderRepository <|.. FileReaderRepository
    ReaderService --> ReaderRepository
    ReaderMenu --> ReaderService
```

## Chọn nguồn dữ liệu và chuyển dữ liệu (vai B)

```mermaid
classDiagram
    direction LR
    class Repositories {
        <<interface>>
        +books() BookRepository
        +readers() ReaderRepository
        +loans() LoanRepository
    }
    class FileRepositories
    class JdbcRepositories
    class SourceMenu {
        +choose() Repositories
    }
    class MigrationService {
        +migrate(from, to) Result
        +migrateAll(Repositories, Repositories) Summary
    }
    class Main
    Repositories <|.. FileRepositories
    Repositories <|.. JdbcRepositories
    SourceMenu ..> Repositories
    MigrationService ..> Repositories
    Main ..> SourceMenu
```