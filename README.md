# VYAVASTHA (व्यवस्था)
### Intelligent Examination Seating & Invigilation Management System

**3rd Semester Final Project • Core Java (JDK 17+) • Java Swing • JDBC • MySQL 8.0**

---

## 🎓 Academic & Team Information

- **Project Type:** 3rd Semester Final Project
- **Course:** Programming in Java (`25CSE0202`)
- **Program:** B.E. Computer Science & Engineering — 3rd Semester (Batch 2025)
- **Institution:** Department of Computer Science & Engineering, Chitkara University (CUIET), Punjab
- **Faculty Mentor:** Dr. Jatin Arora (Associate Professor, Department of CSE)

### Team Members

| # | Name | Roll No. |
|---|---|---|
| 1 | **Karanvir Singh** | `2510990746` |
| 2 | **Harmanpreet Singh** | `2510991133` |
| 3 | **Tushar Rattan** | `2510990838` |
| 4 | **Gunvir Singh Ahluwalia** | `2510990841` |

---

## 📌 Project Overview

**Vyavastha** automates examination hall seating and faculty invigilation scheduling. Manual exam seating for large cohorts is slow and prone to critical mistakes: students taking the same exam sitting side-by-side, duplicate seat assignments, room overcrowding, and invigilators assigned to multiple rooms in the same slot.

Vyavastha solves these problems with:
- **Greedy Largest-Group-First Seating Algorithm (`SeatingAlgorithm`)**: Maximizes separation between students appearing for the same subject while respecting room grid dimensions.
- **Independent Two-Phase Verification (`ConflictChecker`)**: Separates hard physical errors (duplicate student seating, double-booked desk, out-of-bounds seat) from soft adjacency warnings (same-subject neighbors when separation is mathematically unavoidable).
- **Automated Invigilator Allocation**: Assigns one distinct invigilator per occupied room for each session.
- **ACID-Compliant MySQL Persistence**: Saves seat allocations and invigilator assignments atomically via JDBC transactions (`setAutoCommit(false)`, `executeBatch()`, `commit()`, `rollback()`).
- **Pure Java Swing Desktop GUI**: 7-tab desktop application featuring summary metrics, CRUD tables, allocation execution, a color-coded **Visual Seating Grid** with live student search, formatted text seating charts, and UTF-8 CSV export.

---

## 🏛️ 4-Tier Architecture

The codebase enforces strict separation of concerns across four layers:

```
┌────────────────────────────────────────────────────────────┐
│              USER INTERFACE (src/ui — Java Swing)          │
│ OverviewPanel, StudentPanel, RoomPanel, ExamPanel,         │
│ InvigilatorPanel, AllocationPanel, ReportPanel             │
└─────────────────────────────┬──────────────────────────────┘
                              │ calls only Service classes
                              ▼
┌────────────────────────────────────────────────────────────┐
│                SERVICE LAYER (src/service)                 │
│ Validation, Stream Queries, ConflictChecker, ReportService │
└──────────────┬─────────────────────────────┬───────────────┘
               │ (in-memory only)            │ (SQL via DAOs)
               ▼                             ▼
┌────────────────────────────┐ ┌─────────────────────────────┐
│ ALLOCATION ENGINE          │ │ DATA ACCESS LAYER (src/dao) │
│ (src/allocation)           │ │ PreparedStatement & ACID    │
│ SeatingAlgorithm           │ │ Transactions                │
└────────────────────────────┘ └──────────────┬──────────────┘
                                              │
                                              ▼
                               ┌─────────────────────────────┐
                               │ DATABASE (MySQL 8.0)        │
                               │ Relational Schema & UNIQUE  │
                               │ Constraints                 │
                               └─────────────────────────────┘
```

### Key Architectural Rules
- **UI Decoupling**: Swing panels (`src/ui`) interact only with `src/service` classes and never import `dao` or `java.sql` classes directly.
- **Pure Algorithm Package**: `src/allocation/SeatingAlgorithm.java` has zero database or UI imports, so it can run standalone via `ConsoleDemo`.
- **Defense in Depth**: Application validation is reinforced by database `UNIQUE` and `FOREIGN KEY ... ON DELETE CASCADE` constraints.

---

## 📁 Project Structure

```
Vyavastha/
├── build.bat                         # Compiles all Java sources using bundled JDBC driver
├── run.bat                           # Builds and launches the Java Swing GUI (Main)
├── config.example.properties         # Template database configuration
├── config.properties                 # Local MySQL credentials (git-ignored)
├── .gitignore
├── README.md
├── lib/
│   └── mysql-connector-j.jar         # Bundled MySQL JDBC driver for direct javac/java CLI runs
├── sql/
│   ├── schema.sql                    # DDL for all 6 tables and integrity constraints
│   ├── sample_data.sql               # Seed data: 12 students, 3 rooms, 4 invigilators, 3 exams
│   └── scale_test.sql                # Generates 500 students across 5 subjects for scale testing
├── reports/                          # Generated CSV seating exports (git-ignored)
└── src/
    ├── Main.java                     # Launches Java Swing DashboardFrame on the EDT
    ├── ConsoleDemo.java              # Standalone seating & conflict check demo (no DB required)
    ├── DaoDemo.java                  # End-to-end DB allocation & chart demo
    ├── model/                        # Domain entities (Student, Room, Seat, Exam, Invigilator, Allocation)
    ├── exception/                    # Custom runtime exceptions
    │   ├── ValidationException.java
    │   ├── AllocationException.java
    │   ├── RoomFullException.java
    │   └── DatabaseException.java
    ├── allocation/
    │   └── SeatingAlgorithm.java     # Largest-group-first greedy seating engine
    ├── database/
    │   └── DBConnection.java         # Loads config.properties and provides JDBC connections
    ├── dao/                          # JDBC Data Access Objects
    │   ├── StudentDAO.java
    │   ├── RoomDAO.java
    │   ├── ExamDAO.java
    │   ├── InvigilatorDAO.java
    │   └── AllocationDAO.java
    ├── service/                      # Business rules, Stream API helpers, reporting
    │   ├── StudentService.java
    │   ├── RoomService.java
    │   ├── ExamService.java
    │   ├── InvigilatorService.java
    │   ├── AllocationService.java
    │   ├── ConflictChecker.java
    │   └── ReportService.java
    └── ui/                           # Pure Java Swing GUI
        ├── DashboardFrame.java       # Main JFrame window with JTabbedPane
        ├── OverviewPanel.java        # Dashboard metrics, capacity utilization & subject breakdown
        ├── FormTablePanel.java       # Abstract base CRUD panel (Template Method pattern)
        ├── StudentPanel.java         # Student management tab
        ├── RoomPanel.java            # Room management tab
        ├── ExamPanel.java            # Exam scheduling tab
        ├── InvigilatorPanel.java     # Invigilator management tab
        ├── AllocationPanel.java      # Execute or clear session allocations
        ├── ReportPanel.java          # Visual Seating Grid, Text Seating Chart & CSV export
        ├── SubjectColors.java        # Shared Swing badge/card color palette
        └── UITheme.java              # Shared rounded cards, buttons, fonts & table/tab theme
```

---

## ⚡ Seating Algorithm & Complexity

`SeatingAlgorithm.allocate(date, slot, students, rooms)` places candidates deterministically:

1. **Capacity Check**: Computes total capacity across all rooms. Throws `RoomFullException` if `students.size() > totalSeats`.
2. **Deterministic Grouping**: Sorts students ascending by `rollNo` and populates per-subject FIFO `ArrayDeque` queues inside a sorted `TreeMap`.
3. **Grid Traversal**: Iterates room-by-room, row-by-row, column-by-column (1-indexed coordinates `R1C1`, `R1C2`, ...).
4. **Neighbor Avoidance**: Inspects the immediate left `(r, c - 1)` and upper `(r - 1, c)` neighbors, then picks the subject queue with the **largest remaining count** that does not match either neighbor.
5. **Graceful Fallback**: If only clashing subjects remain, places the largest remaining group and lets `ConflictChecker.findWarnings(...)` flag the adjacency for the administrator.

- **Time Complexity**: $\mathcal{O}(N \log N + S \times K)$
- **Space Complexity**: $\mathcal{O}(N + S)$  
*(where $N$ = number of students, $S$ = total seats traversed, $K$ = distinct subjects)*

---

## 🗄️ Database Schema

```mermaid
erDiagram
    STUDENT ||--o{ ALLOCATION : "assigned seat"
    ROOM ||--o{ ALLOCATION : "hosts"
    ROOM ||--o{ INVIGILATOR_ASSIGNMENT : "monitored by"
    INVIGILATOR ||--o{ INVIGILATOR_ASSIGNMENT : "assigned to"

    STUDENT {
        int roll_no PK
        varchar name
        varchar subject_code
    }
    ROOM {
        int room_id PK
        varchar room_name UK
        int total_rows
        int total_cols
    }
    EXAM {
        int exam_id PK
        varchar subject_code
        date exam_date
        varchar slot
    }
    INVIGILATOR {
        int invigilator_id PK
        varchar name
    }
    ALLOCATION {
        int allocation_id PK
        date exam_date
        varchar slot
        int roll_no FK
        int room_id FK
        int row_no
        int col_no
    }
    INVIGILATOR_ASSIGNMENT {
        int assignment_id PK
        date exam_date
        varchar slot
        int room_id FK
        int invigilator_id FK
    }
```

### Integrity Constraints (`sql/schema.sql`)
- `UNIQUE (exam_date, slot, roll_no)` — prevents seating the same student twice in one session.
- `UNIQUE (exam_date, slot, room_id, row_no, col_no)` — prevents double-booking a physical desk.
- `UNIQUE (exam_date, slot, room_id)` — ensures one primary invigilator per room per session.
- `UNIQUE (exam_date, slot, invigilator_id)` — prevents assigning an invigilator to multiple rooms in the same slot.

---

## 🚀 Prerequisites & Setup

### Prerequisites
- **Java Development Kit (JDK) 17 or higher** (verified on Java 25 LTS)
- **MySQL Server 8.0** running on `localhost:3306`
- *(No external build tool required — `lib/mysql-connector-j.jar` is bundled in the repository.)*

### 1. Clone the Repository
```bash
git clone https://github.com/iblamekaran/Vyavastha.git
cd Vyavastha
```

### 2. Initialize the MySQL Database
Run the schema and sample data scripts against your local MySQL server:
```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/sample_data.sql
```
*(Optional: run `sql/scale_test.sql` to insert 500 additional students for large-scale testing.)*

### 3. Configure Database Credentials
Copy `config.example.properties` to `config.properties` in the project root and set your MySQL password:
```properties
db.url=jdbc:mysql://localhost:3306/vyavastha
db.user=root
db.password=your_password_here
```

---

## ▶️ Build & Run

### Option A: Using the Windows Build & Run Scripts (Recommended)
Double-click `run.bat` in Explorer, or run from PowerShell / Command Prompt:
```powershell
.\build.bat   # Compile only -> out\production\Vyavastha
.\run.bat     # Compile and launch the Java Swing GUI
```

### Option B: Using `javac` and `java` Directly (PowerShell on Windows)
```powershell
New-Item -ItemType Directory -Force -Path "out\production\Vyavastha" | Out-Null
$files = (Get-ChildItem -Path src -Recurse -Filter *.java).FullName
javac -encoding UTF-8 -cp "lib\mysql-connector-j.jar" -d "out\production\Vyavastha" $files
java -cp "out\production\Vyavastha;lib\mysql-connector-j.jar" Main
```
In **IntelliJ IDEA**, **Apache NetBeans**, or **VS Code**, open the project folder, mark `src` as the Sources Root, add `lib/mysql-connector-j.jar` as a library dependency, and run `Main.java`.

### Option C: Run Console Demos
- **No-Database Algorithm Demo**:
  ```powershell
  java -cp "out\production\Vyavastha;lib\mysql-connector-j.jar" ConsoleDemo
  ```
- **Database & Report Demo** (requires MySQL configured):
  ```powershell
  java -cp "out\production\Vyavastha;lib\mysql-connector-j.jar" DaoDemo
  ```

---

## 🖥️ Java Swing GUI Tabs

1. **Overview**: Live counts of students, rooms, seating capacity, scheduled exams, and invigilators, plus capacity utilization bar and subject breakdown badges.
2. **Students**: Register and delete students (`Roll No`, `Name`, `Subject code`).
3. **Rooms**: Add and remove examination halls (`Room name`, `Rows`, `Columns`, auto-computed capacity).
4. **Exams**: Schedule exams by `Subject code`, `Date (yyyy-MM-dd)`, and `Slot` (`MORNING`, `AFTERNOON`, `EVENING`).
5. **Invigilators**: Maintain the faculty invigilator roster.
6. **Allocation**: Select a session date and slot, run the conflict-free allocation engine, inspect room-wise invigilator assignments and warnings, or clear a session.
7. **Reports**:
   - **Visual Seating Grid**: Interactive room-by-room seat grid with color-coded subjects, teacher's desk indicator, empty seat slots, and live student search highlighting.
   - **Text Seating Chart**: Monospace notice-board chart output.
   - **Export CSV**: Writes `reports/seating_<date>_<slot>.csv` in UTF-8 with CSV quote escaping.

---

## 🧠 Design & Viva Quick Reference

- **Why is `ConflictChecker` separate from `SeatingAlgorithm`?**  
  Following the Single Responsibility Principle, verification is independent from placement so algorithmic bugs cannot validate themselves.
- **Why are same-subject neighbors warnings instead of errors?**  
  When all candidates in a slot belong to one subject, avoiding adjacent same-subject seats is impossible. Hard errors are reserved for physical impossibilities (duplicate students, overlapping seats, invalid coordinates).
- **How is transactional atomicity ensured?**  
  `AllocationDAO.saveSession()` disables auto-commit (`c.setAutoCommit(false)`), batches all seat and invigilator inserts, commits once on success, and calls `c.rollback()` on any SQL failure.
- **How is SQL injection prevented?**  
  Every database query uses `PreparedStatement` with bound `?` parameters rather than string concatenation.

---

## 📚 Core Java Concepts Implemented

- **Object-Oriented Design & Template Method Pattern**: Encapsulated domain models (`Student`, `Room`, `Seat`, `Exam`, `Invigilator`, `Allocation`) and shared CRUD panel behavior via `FormTablePanel`.
- **Java Collections Framework**: `TreeMap`, `ArrayDeque`, `LinkedHashMap`, `HashMap`, `HashSet`, and `TreeSet` for deterministic grouping, O(1) duplicate detection, and ordered allocations.
- **Java Stream API & Lambdas**: Used in `StudentService` (`filter`, `map`, `distinct`, `sorted`, `collect`) and `RoomService` (`mapToInt`, `sum`, `filter`, `sorted`).
- **Custom Exception Hierarchy**: `ValidationException`, `AllocationException`, `RoomFullException`, and `DatabaseException`.
- **JDBC & ACID Transactions**: Parameterized `PreparedStatement`, batch inserts (`addBatch()` / `executeBatch()`), and explicit `commit()` / `rollback()` in `AllocationDAO`.
- **File I/O (Java NIO) & Swing Desktop GUI**: UTF-8 CSV report generation via `Files.write(...)` and event-driven Swing components on the EDT (`SwingUtilities.invokeLater`).

---

## ✅ Sample Verification Output (`ConsoleDemo`)

Running `ConsoleDemo` produces conflict-free seating across `Room A`, `Room B`, and `Room C`:

```text
Room A R1C1 -> 103 - Priya (CN)
Room A R1C2 -> 101 - Rahul (DBMS)
Room A R2C1 -> 102 - Aman (JAVA)
Room A R2C2 -> 106 - Neha (CN)
Room B R1C1 -> 104 - Simran (DBMS)
Room B R1C2 -> 105 - Arjun (JAVA)
Room B R2C1 -> 109 - Dev (CN)
Room B R2C2 -> 107 - Karan (DBMS)
Room C R1C1 -> 108 - Riya (JAVA)
Room C R1C2 -> 112 - Tanya (CN)
Room C R2C1 -> 110 - Mehak (DBMS)
Room C R2C2 -> 111 - Yash (JAVA)
Errors: []
Warnings: []
```
