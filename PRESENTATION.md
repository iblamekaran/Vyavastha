# VYAVASTHA (व्यवस्था)
## Intelligent Examination Seating & Invigilation Management System
### PowerPoint Presentation (PPT) Script & Slide Deck
**Continuous Evaluation — Project Milestone Test No: 3 (25 Marks)**  
**Course Code:** 25CSE0202 | **Course Title:** Programming in Java  
**Institution:** Department of Computer Science & Engineering, Chitkara University (CUIET)  
**Student:** Karanvir Singh (Batch 2025, 3rd Semester B.E. CSE)

---

## Slide 1: Title Slide
- **Slide Title:** VYAVASTHA (व्यवस्था)
- **Subtitle:** Intelligent Examination Seating & Invigilation Management System
- **Academic Context:** 
  - Continuous Evaluation — Project Milestone Test No: 3
  - Course Code: **25CSE0202 (Programming in Java)**
  - Department of Computer Science & Engineering
  - Chitkara University Institute of Engineering & Technology (Accredited NAAC A+)
- **Candidate Details:**
  - Name: **Karanvir Singh**
  - Programme: B.E. (Computer Science & Engineering)
  - Semester: 3rd Semester (Batch 2025)
  - GitHub: `github.com/iblamekaran/Vyavastha`
- **Visuals:** University crest / logo on top left, clean tech theme (Deep Indigo & Emerald).
> 🗣️ **Speaker Script (30s):**  
> *"Respected evaluators, good morning. Today, I present 'Vyavastha'—an Intelligent Examination Seating and Invigilation Management System developed in Core Java, Swing, JDBC, and MySQL. This project tackles the critical administrative bottleneck of exam hall seating by applying core object-oriented principles, robust algorithmic heuristics, and transactional database integrity."*

---

## Slide 2: The Problem Statement & Motivation
- **The Administrative Bottleneck:**
  - Manual exam seating for hundreds of students across multiple halls is tedious, error-prone, and time-intensive.
- **Three Critical Real-World Failures in Manual Systems:**
  1. **Academic Malpractice Proximity:** Students appearing for the identical subject paper placed adjacent to each other.
  2. **Double-Booking & Ghost Seats:** Allocating one student to multiple rooms or assigning two students to the same physical desk.
  3. **Room Capacity Overflow & Invigilator Clashes:** Overcrowding classrooms beyond row-column dimensions and scheduling a professor to two halls simultaneously.
- **Project Objective:**
  - Build an automated, conflict-free, transactional seating engine that assigns seats and invigilators in sub-second execution time with mathematical guarantees.
> 🗣️ **Speaker Script (45s):**  
> *"In university examination cells, allocating seats manually causes three recurring hazards: academic dishonesty when same-subject peers sit together, accidental double-booking of seats, and invigilator clashes. Vyavastha provides a mathematically verified, automated alternative that places students intelligently and guarantees zero double-seatings."*

---

## Slide 3: System Overview & Dual-Interface Architecture
- **Complete End-to-End Workflow:**
  - **Input:** Student registrations, room grid capacities ($Rows \times Cols$), exam schedules, invigilator roster.
  - **Processing:** Greedy largest-group-first heuristic seating placement + independent two-phase conflict verification.
  - **Output:** Room-wise visual ASCII seating maps, relational DB persistence, and downloadable Excel CSV charts.
- **Dual Client Implementation:**
  - **Desktop Edition (`master` branch):** Pure Core Java + Java Swing (`JFrame`, `JTable`, `DefaultTableModel`).
  - **Modern Web Edition (`react-ui` branch):** Java REST API (`com.sun.net.httpserver`) + React 19 interactive 2D desk matrix.
> 🗣️ **Speaker Script (45s):**  
> *"Vyavastha is architected in two editions: our primary desktop evaluation build using pure Core Java and Swing, and a modern web edition on the `react-ui` branch powered by a custom Java REST API and React. Both run on the exact same business logic and database engine."*

---

## Slide 4: 4-Tier Architectural Layering (Separation of Concerns)
- **Layer 1: User Interface (`ui` / `frontend`):**
  - Swing Panels (`StudentPanel`, `RoomPanel`, `AllocationPanel`, `ReportPanel`).
  - *Strict Rule:* UI talks **only** to the Service layer; never calls DAOs or executes SQL.
- **Layer 2: Service Layer (`service`):**
  - Business logic, coordinate validation, data normalization (upper-casing), exception wrapping.
  - Coordinates between the Seating Engine and Data Access Objects.
- **Layer 3: Allocation Engine (`allocation`):**
  - **Pure Algorithmic Logic:** Zero database imports, zero UI dependencies.
  - Operates completely in-memory using Java Collections for unit testability.
- **Layer 4: Data Access & Database (`dao`, `database`, `MySQL`):**
  - Dedicated DAOs executing parameterized SQL queries (`PreparedStatement`).
  - Atomic transactions (`setAutoCommit(false)`, `commit()`, `rollback()`).
> 🗣️ **Speaker Script (60s):**  
> *"To ensure software maintainability, we strictly follow a 4-tier architecture. UI communicates exclusively with Services. The allocation algorithm is decoupled entirely from MySQL, allowing it to run standalone without a database. SQL queries live strictly inside DAOs."*

---

## Slide 5: Core OOP Concepts Applied (Syllabus Mapping)
- **1. Encapsulation & Immutability:**
  - Entities (`Student`, `Room`, `Seat`, `Exam`, `Allocation`) use `private final` identifiers.
  - Overridden `equals()` and `hashCode()` based strictly on unique business keys (e.g., `rollNo`, `roomId`).
- **2. Inheritance & Abstraction:**
  - Abstract base class `FormTablePanel` implements the **Template Method Pattern**.
  - Provides standardized CRUD button wiring (`Add`, `Delete`, `Refresh`), table layouts, and unified exception handling; child panels only implement `onAdd()`, `onDelete()`, and `loadData()`.
- **3. Polymorphism:**
  - Dynamic method dispatch across Swing listeners (`ActionListener`), HTTP handlers, and custom exception rendering.
> 🗣️ **Speaker Script (60s):**  
> *"We applied foundational OOP principles throughout. Our domain models are encapsulated and immutable. To prevent repetitive code across our four management screens, we created an abstract `FormTablePanel` utilizing the Template Method pattern, handling table modeling, button events, and dialogs uniformly."*

---

## Slide 6: The Seating Algorithm: Greedy Largest-Group-First
- **Algorithm Strategy:**
  - Sorts candidates by roll number ascending for **deterministic reproducibility**.
  - Groups candidates into queues keyed by subject inside a `TreeMap`.
- **The Core Adjacency Rule:**
  - Traverses room grids row-by-row, column-by-column ($1$-indexed).
  - For seat $(r, c)$, inspects its **immediate left neighbor** $(r, c-1)$ and **immediate upper neighbor** $(r-1, c)$.
- **Greedy Heuristic:**
  - Picks the subject with the **largest remaining student queue** that differs from both neighbors.
  - *Why largest group first?* Prevents one large subject group from being stranded at the end with no alternative subjects left to interleave with!
- **Asymptotic Complexity:**
  - Time: $\mathcal{O}(S \times K)$ where $S$ = seats, $K$ = distinct subjects.
  - Space: $\mathcal{O}(N)$ in-memory queues.
> 🗣️ **Speaker Script (60s):**  
> *"The core algorithm uses a Greedy Largest-Group-First strategy. For every seat, it inspects the upper and left neighbor, selecting the subject with the largest remaining student pool that doesn't match either. Prioritizing the largest subject prevents subject stranding at the end of the room."*

---

## Slide 7: Independent Validation & Conflict Checker
- **Why Separate `ConflictChecker` from `SeatingAlgorithm`?**
  - **Single Responsibility Principle (SRP):** An algorithm must never be the sole validator of its own output.
  - Prevents subtle algorithmic bugs from validating themselves.
- **Two-Tier Validation Model:**
  - **Tier 1: Hard Errors (Allocation Automatically Rejected):**
    - Duplicate student seating (`seenStudents.add(roll)`).
    - Double-booked physical seat (`seenSeats.add(roomId:row:col)`).
    - Coordinates outside physical room boundaries ($row > totalRows$ or $col > totalCols$).
  - **Tier 2: Soft Warnings (Admin Alerted, Execution Allowed):**
    - Same-subject side-by-side or front-and-back neighbors.
    - Occurs only when mathematically unavoidable (e.g. single-subject exam sessions).
> 🗣️ **Speaker Script (45s):**  
> *"We separated ConflictChecker from SeatingAlgorithm so that the engine doesn't validate itself. It splits checks into hard physical errors that immediately cancel the transaction, and soft warnings for when adjacent same-subject placement is mathematically unavoidable."*

---

## Slide 8: Java Collections Framework Deep-Dive
- **Selection Rationale for Each Data Structure:**

| Collection Used | File / Location | Why This Specific Collection? |
|---|---|---|
| **`TreeMap<String, Deque<Student>>`** | `SeatingAlgorithm.java` | Keeps subject queues in predictable, sorted order so output is deterministic. |
| **`ArrayDeque<Student>`** | `SeatingAlgorithm.java` | Offers $\mathcal{O}(1)$ time complexity for `poll()` and `add()` operations at head/tail. |
| **`HashSet<String>` / `HashSet<Integer>`** | `ConflictChecker.java` | Provides $\mathcal{O}(1)$ average-time duplicate detection for roll numbers and seats. |
| **`LinkedHashSet<Room>`** | `AllocationService.java` | Preserves insertion order of rooms while filtering out duplicates. |
| **`LinkedHashMap<Room, Invigilator>`** | `AllocationDAO.java` | Preserves ordered room-to-invigilator mapping for reliable reporting. |
| **`ArrayList<Allocation>`** | Across DAOs/Services | Fast indexed traversal and batch insertions. |
| **`Comparator.comparingInt(...)`** | `SeatingAlgorithm.java` | Lambda-based comparator for sorting roll numbers ascending. |
> 🗣️ **Speaker Script (60s):**  
> *"Our choice of collections was deliberate: `TreeMap` guarantees deterministic execution; `ArrayDeque` delivers $\mathcal{O}(1)$ queue polling; `HashSet` provides $\mathcal{O}(1)$ seat collision detection; and `LinkedHashMap` guarantees that invigilator assignments retain exact room order."*

---

## Slide 9: Database Architecture & ACID Transactions
- **Relational Schema Design (Normalized to 3NF):**
  - `student`, `room`, `exam`, `invigilator`, `allocation`, `invigilator_assignment`.
- **Database-Level Defense in Depth (Safety Nets):**
  - `UNIQUE (exam_date, slot, roll_no)` &rarr; Prevents double-booking a student in MySQL.
  - `UNIQUE (exam_date, slot, room_id, row_no, col_no)` &rarr; Prevents two students on one seat.
  - `UNIQUE (exam_date, slot, invigilator_id)` &rarr; Prevents double-booking faculty.
- **ACID Transaction Implementation (`AllocationDAO.java`):**
  ```java
  c.setAutoCommit(false); // Begin Transaction
  try {
      clear(c, date, slot);       // Delete previous run
      ps1.executeBatch();         // Batch insert seats
      ps2.executeBatch();         // Batch insert invigilators
      c.commit();                 // Permanent commit
  } catch (SQLException e) {
      c.rollback();               // Atomic rollback on failure
      throw e;
  }
  ```
> 🗣️ **Speaker Script (60s):**  
> *"In `AllocationDAO`, we wrap multi-table modifications in atomic database transactions using `setAutoCommit(false)` and batch operations. If any statement encounters an error, `rollback()` guarantees the database is never left in a corrupted or half-updated state. Furthermore, MySQL `UNIQUE` constraints provide a hardware-level safety net."*

---

## Slide 10: Exception Handling & Defensive Design
- **Custom Exception Hierarchy:**
  - Base: `RuntimeException` (Unchecked, avoids cluttered `throws` signatures).
  - `ValidationException`: Input issues (negative roll number, empty room name, invalid slot).
  - `AllocationException`: Business rule violations (insufficient invigilators, algorithm conflict).
  - `RoomFullException`: Subclass of `AllocationException` when total students > room capacity.
  - `DatabaseException`: Wraps low-level checked `SQLException` with clear contextual diagnostics.
- **Exception-Safe Resource Management:**
  - All JDBC connections, prepared statements, and result sets use **try-with-resources** (`AutoCloseable`), preventing memory leaks and database connection exhaustion.
> 🗣️ **Speaker Script (45s):**  
> *"We designed a clean unchecked exception hierarchy. User mistakes trigger `ValidationException` which renders friendly dialogs; system faults trigger `DatabaseException`. All database and file I/O operations strictly employ try-with-resources to guarantee zero socket or memory leaks."*

---

## Slide 11: Advanced Java: Lambdas, Streams & Concurrency
- **1. Lambda Expressions & Method References:**
  - Swing ActionListeners: `addButton.addActionListener(e -> run(this::onAdd));`
  - Comparator pipelines: `Comparator.comparingInt(Student::getRollNo)`
- **2. Java 8+ Stream API:**
  - Filtering & aggregation in Services:
    ```java
    // Total capacity calculation via Stream pipeline
    dao.findAll().stream().mapToInt(Room::capacity).sum();
    // Distinct subject extraction
    dao.findAll().stream().map(Student::getSubjectCode).distinct().sorted().toList();
    ```
- **3. Multithreading & Event Dispatch Thread (EDT):**
  - Desktop UI initiated via `SwingUtilities.invokeLater()` to avoid GUI thread deadlocks.
  - REST API uses `Executors.newCachedThreadPool()` for concurrent HTTP request handling.
> 🗣️ **Speaker Script (45s):**  
> *"We utilized modern Java features including the Stream API for declarative data transformation, method references, and lambda expressions. The Swing interface is pinned to the Event Dispatch Thread via `invokeLater`, preventing race conditions during UI repaints."*

---

## Slide 12: File Handling & Reporting Integration
- **1. Byte Streams (`FileInputStream`):**
  - Externalized properties loader in `DBConnection.java`: Reads `config.properties` securely outside the source tree.
- **2. Character Streams & NIO (`Files.write`):**
  - Generates official UTF-8 encoded CSV files (`reports/seating_YYYY-MM-DD_SLOT.csv`) formatted for Excel.
  - Escapes quote marks (`""`) preventing delimiter injection in exported names.
- **3. Formatted ASCII Seating Matrix:**
  - Generates human-readable grid charts displaying Room name, dimensions, invigilator, and desk-by-desk student roll numbers for notice-board printing.
> 🗣️ **Speaker Script (30s):**  
> *"For reporting, `ReportService` writes character-safe CSV files using `java.nio.file.Files` with proper quotation escaping for spreadsheet software, and generates formatted ASCII seating charts suitable for examination hall door notices."*

---

## Slide 13: Live Test Plan & Scale Verification
- **10/10 Test Scenarios Successfully Executed:**

| Test Case | Scenario Tested | Outcome |
|---|---|:---:|
| **Test 1** | Baseline Sample Data (12 Students, 3 Rooms, 3 Exams) | **12 Seated, 0 Hard Errors, 0 Warnings** |
| **Test 2** | Idempotence (Re-running same session) | **Clean Session Replacement, 12 Rows Maintained** |
| **Test 3** | Duplicate Roll Number Insertion | **Caught `ValidationException`** |
| **Test 4** | Empty Student / Room Name | **Caught `ValidationException`** |
| **Test 5** | Non-numeric Roll Input Handling | **Caught `NumberFormatException`** |
| **Test 6** | Capacity Overflow (12 students, 4 seats) | **Caught `RoomFullException`** |
| **Test 7** | Faculty Shortage (3 rooms, 2 invigilators) | **Caught `AllocationException`** |
| **Test 8** | Unscheduled Date/Slot Allocation | **Caught `ValidationException`** |
| **Test 9** | Unallocated Report Generation | **Caught `ValidationException`** |
| **Test 10** | **Large-Scale Benchmark (500 Students, 6 Rooms)** | **Allocated in 6 milliseconds (0 Errors)** |
> 🗣️ **Speaker Script (45s):**  
> *"Our verification test suite validated all 10 test cases. Under an intensive benchmark with 500 generated students across 5 subjects and 6 large halls, the algorithm computed and validated the entire schedule in just 6 milliseconds."*

---

## Slide 14: Future Scope & Enhancements
- **1. 4-Way Diagonal Separation:** Extending the neighbor check from 2-way (left and up) to 4-way diagonal separation.
- **2. Multi-Subject Paper Distribution:** Dynamic inter-leaving based on question paper version codes (Set A, Set B, Set C).
- **3. Dynamic Invigilator Ratios:** Automated multi-invigilator assignment based on student count thresholds (e.g., 1 invigilator per 30 students).
- **4. Native PDF Generation:** Direct PDF seating slips and student admit card generation using open-source PDF libraries.
> 🗣️ **Speaker Script (30s):**  
> *"For future work, we plan to extend the adjacency checking to 8-direction diagonal separation, introduce student-to-invigilator ratios for large halls, and generate barcode-enabled PDF student admit slips."*

---

## Slide 15: Conclusion & Viva Voce Quick-Reference
- **Summary:**
  - Full-stack desktop and web architecture built with pure Core Java, Swing, JDBC, MySQL, and React.
  - Successfully satisfies all curricular objectives of **25CSE0202 (Programming in Java)**.
- **Top 4 Examiner Questions & 10-Second Answers:**
  - **Q: Why not use an ORM like Hibernate?**  
    *A:* Raw JDBC demonstrates mastery of SQL parameter binding, cursor navigation, connection pooling, and low-level transaction control.
  - **Q: How is SQL Injection prevented?**  
    *A:* All queries strictly use `PreparedStatement` with parameterized placeholders (`?`); user input is never concatenated into SQL strings.
  - **Q: Why are same-subject neighbors a warning, not an error?**  
    *A:* If all students take the same exam paper, adjacent seating is mathematically unavoidable; hard errors are strictly for physical impossibilities.
  - **Q: What happens if the power cuts mid-transaction?**  
    *A:* The uncommitted transaction is rolled back by the MySQL storage engine, leaving the previous session data untouched.
> 🗣️ **Speaker Script (30s):**  
> *"In conclusion, Vyavastha demonstrates how core object-oriented programming, thoughtful collection selection, and rigorous database design solve complex real-world scheduling problems. Thank you, and I am now open to your questions."*
