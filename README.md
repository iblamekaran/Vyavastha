# VYAVASTHA
### Intelligent Examination Seating & Invigilation Management System
**Core Java • Swing • JDBC • MySQL**

---

## 📌 Project Overview
**Vyavastha** solves the real-world problem of exam seating arrangements. Arranging hundreds of students into exam rooms manually is slow, error-prone, and leads to duplicate seats, overfilled rooms, and students sitting next to others taking the same exam.

Vyavastha automates this using:
- **Greedy Largest-Group-First Seating Algorithm**: Prevents adjacent students from taking the same examination paper while balancing room capacities.
- **Two-Phase Validation**: Independent `ConflictChecker` catches hard errors (duplicate seats, seat outside room) and soft warnings (same-subject neighbors).
- **Invigilator Assignment**: Allocates one invigilator per room used without double-booking.
- **Transactional Database Persistence**: Ensures ACID guarantees using JDBC `commit()` and `rollback()`.
- **Swing Desktop UI**: Multi-tab management dashboard (`DashboardFrame`) for students, rooms, exams, invigilators, allocations, and seating reports with CSV export.

---

## 📁 Project Structure

```
Vyavastha/
├── pom.xml                     # Maven configuration for NetBeans / CLI builds
├── config.properties           # MySQL credentials (git-ignored)
├── config.example.properties   # Template MySQL credentials
├── .gitignore
├── README.md
├── sql/
│   ├── schema.sql              # Database DDL (tables, foreign keys, unique constraints)
│   ├── sample_data.sql         # 12 sample students, 3 rooms, 4 invigilators, 3 exams
│   └── scale_test.sql          # 500 dummy students scale test generator
├── reports/                    # Generated CSV files
└── src/
    ├── Main.java               # Launches the Swing GUI (DashboardFrame)
    ├── ConsoleDemo.java        # Milestone 1 console test (no database required)
    ├── DaoDemo.java            # Console test for database & service layers
    ├── model/                  # Plain Java objects (POJOs)
    │   ├── Student.java
    │   ├── Room.java
    │   ├── Exam.java
    │   ├── Seat.java
    │   ├── Invigilator.java
    │   └── Allocation.java
    ├── exception/              # Clean custom exceptions
    │   ├── ValidationException.java
    │   ├── AllocationException.java
    │   ├── RoomFullException.java
    │   └── DatabaseException.java
    ├── allocation/             # Core seating algorithm
    │   └── SeatingAlgorithm.java
    ├── database/               # JDBC Connection pool manager
    │   └── DBConnection.java
    ├── dao/                    # Pure SQL data access layer
    │   ├── StudentDAO.java
    │   ├── RoomDAO.java
    │   ├── ExamDAO.java
    │   ├── InvigilatorDAO.java
    │   └── AllocationDAO.java
    ├── service/                # Business logic and validation layer
    │   ├── ConflictChecker.java
    │   ├── StudentService.java
    │   ├── RoomService.java
    │   ├── ExamService.java
    │   ├── InvigilatorService.java
    │   ├── AllocationService.java
    │   └── ReportService.java
    └── ui/                     # Swing Desktop User Interface
        ├── FormTablePanel.java
        ├── StudentPanel.java
        ├── RoomPanel.java
        ├── ExamPanel.java
        ├── InvigilatorPanel.java
        ├── AllocationPanel.java
        ├── ReportPanel.java
        └── DashboardFrame.java
```

---

## 🚀 How to Open and Run in Apache NetBeans

### Step 1: Open the Project
1. Launch **Apache NetBeans**.
2. Click **File** > **Open Project...** (`Ctrl + Shift + O`).
3. Navigate to:
   ```
   C:\Users\98kar\.gemini\antigravity\scratch\Vyavastha
   ```
4. Select `Vyavastha` and click **Open Project**.
5. NetBeans will detect the Maven project and load all source packages and dependencies (`mysql-connector-j`) automatically.

### Step 2: Set Up MySQL Database
1. Open **MySQL Workbench** (or your MySQL command-line client).
2. Open and execute `sql/schema.sql` to create the `vyavastha` database and tables.
3. Open and execute `sql/sample_data.sql` to populate sample data.

### Step 3: Configure Database Credentials
Edit `config.properties` in the project root:
```properties
db.url=jdbc:mysql://localhost:3306/vyavastha
db.user=root
db.password=your_actual_mysql_password
```

### Step 4: Run the Application
- **Swing GUI**: Press **F6** (or right-click project > **Run**, or right-click `src/Main.java` > **Run File** `Shift + F6`).
- **No-Database Console Demo**: Right-click `src/ConsoleDemo.java` > **Run File** (`Shift + F6`).
- **Database Console Demo**: Right-click `src/DaoDemo.java` > **Run File** (`Shift + F6`).

---

## 🖥️ Swing GUI Screens
1. **Students**: View, add, and delete students (Roll No, Name, Subject).
2. **Rooms**: Manage examination rooms (Name, Rows, Columns, Capacity).
3. **Exams**: Schedule exams by Subject, Date (`yyyy-MM-dd`), and Slot (`MORNING`, `AFTERNOON`, `EVENING`).
4. **Invigilators**: Manage invigilator personnel.
5. **Allocation**: Pick a date and slot, then click **Run allocation** to seat students and assign invigilators.
6. **Reports**: View the visual ASCII seating chart grid and click **Export CSV** to generate reports in `reports/`.

---

## 🎓 Viva Questions & Key Concepts

1. **Why separate `ConflictChecker` from the algorithm?**
   * So a bug in the algorithm cannot validate itself. The checker serves as an independent second opinion.
2. **Why are same-subject neighbours a warning instead of an error?**
   * In single-exam sessions or disproportionately large single-subject registrations, separating neighbours is mathematically impossible. Errors are strict invariants (double seating, invalid seat index).
3. **What is the time complexity of the seating algorithm?**
   * $\mathcal{O}(\text{seats} \times \text{subjects})$. For thousands of students, it completes in milliseconds.
4. **Why use `PreparedStatement`?**
   * Prevents SQL injection attacks and lets the driver handle parameter quoting and type conversions efficiently.
5. **Where is a transaction used?**
   * In `AllocationDAO.saveSession()`: `c.setAutoCommit(false)`, batch inserts of all seat allocations and invigilator assignments, followed by `c.commit()`. If an exception occurs, `c.rollback()` cancels all changes.
6. **What do the `UNIQUE` constraints in MySQL provide?**
   * Database-level guarantees against double-booked seats `(exam_date, slot, room_id, row_no, col_no)`, students seated twice `(exam_date, slot, roll_no)`, and invigilator double-booking `(exam_date, slot, invigilator_id)`.
