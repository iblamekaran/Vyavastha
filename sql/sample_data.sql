USE vyavastha;

INSERT INTO subject_config (subject_code, subject_name, duration_minutes) VALUES
('DBMS', 'Database Management Systems', 60),
('JAVA', 'Java Programming', 180),
('CN', 'Computer Networks', 120);

INSERT INTO student (roll_no, name, subject_code) VALUES
(101,'Rahul','DBMS'),(102,'Aman','JAVA'),(103,'Priya','CN'),
(104,'Simran','DBMS'),(105,'Arjun','JAVA'),(106,'Neha','CN'),
(107,'Karan','DBMS'),(108,'Riya','JAVA'),(109,'Dev','CN'),
(110,'Mehak','DBMS'),(111,'Yash','JAVA'),(112,'Tanya','CN');

INSERT INTO student_enrollment (roll_no, subject_code)
SELECT roll_no, subject_code FROM student;

INSERT INTO room (room_name, total_rows, total_cols) VALUES
('Room A',2,2),('Room B',2,2),('Room C',2,2);

INSERT INTO invigilator (name) VALUES
('Dr. Sharma'),('Prof. Gill'),('Dr. Kaur'),('Prof. Verma');

INSERT INTO exam (subject_code, exam_date, slot, start_time, end_time, duration_minutes, buffer_minutes, status, schedule_notes) VALUES
('DBMS','2026-12-10','MORNING','09:00:00','10:00:00',60,0,'DRAFT','Seeded 1h exam'),
('JAVA','2026-12-10','MORNING','09:00:00','12:00:00',180,0,'DRAFT','Seeded 3h exam'),
('CN','2026-12-10','MORNING','10:00:00','12:00:00',120,0,'DRAFT','Seeded 2h exam');
