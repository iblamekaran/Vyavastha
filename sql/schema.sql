CREATE DATABASE IF NOT EXISTS vyavastha;
USE vyavastha;

CREATE TABLE student (
    roll_no INT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    subject_code VARCHAR(20) NOT NULL
);

CREATE TABLE subject_config (
    subject_code VARCHAR(20) PRIMARY KEY,
    subject_name VARCHAR(100) NOT NULL DEFAULT '',
    duration_minutes INT NOT NULL DEFAULT 180,
    CONSTRAINT chk_subject_duration CHECK (duration_minutes >= 15 AND duration_minutes <= 720)
);

CREATE TABLE student_enrollment (
    roll_no INT NOT NULL,
    subject_code VARCHAR(20) NOT NULL,
    PRIMARY KEY (roll_no, subject_code),
    INDEX idx_enrollment_subject (subject_code),
    FOREIGN KEY (roll_no) REFERENCES student(roll_no) ON DELETE CASCADE
);

CREATE TABLE room (
    room_id INT AUTO_INCREMENT PRIMARY KEY,
    room_name VARCHAR(50) NOT NULL UNIQUE,
    total_rows INT NOT NULL,
    total_cols INT NOT NULL
);

CREATE TABLE exam (
    exam_id INT AUTO_INCREMENT PRIMARY KEY,
    subject_code VARCHAR(20) NOT NULL,
    exam_date DATE NULL,
    slot VARCHAR(40) NOT NULL DEFAULT 'CUSTOM',
    start_time TIME NULL,
    end_time TIME NULL,
    duration_minutes INT NOT NULL DEFAULT 180,
    buffer_minutes INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    schedule_notes VARCHAR(500) NULL,
    INDEX idx_exam_date_time (exam_date, start_time, end_time),
    INDEX idx_exam_subject (subject_code)
);

CREATE TABLE invigilator (
    invigilator_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

CREATE TABLE exam_room_assignment (
    id INT AUTO_INCREMENT PRIMARY KEY,
    exam_id INT NOT NULL,
    room_id INT NOT NULL,
    invigilator_id INT NULL,
    UNIQUE KEY uq_era_exam_room (exam_id, room_id),
    FOREIGN KEY (exam_id) REFERENCES exam(exam_id) ON DELETE CASCADE,
    FOREIGN KEY (room_id) REFERENCES room(room_id) ON DELETE CASCADE,
    FOREIGN KEY (invigilator_id) REFERENCES invigilator(invigilator_id) ON DELETE SET NULL
);

CREATE TABLE allocation (
    allocation_id INT AUTO_INCREMENT PRIMARY KEY,
    exam_id INT NULL,
    exam_date DATE NOT NULL,
    slot VARCHAR(40) NOT NULL,
    roll_no INT NOT NULL,
    room_id INT NOT NULL,
    row_no INT NOT NULL,
    col_no INT NOT NULL,
    UNIQUE KEY uq_alloc_exam_roll (exam_id, roll_no),
    UNIQUE KEY uq_alloc_exam_seat (exam_id, room_id, row_no, col_no),
    INDEX idx_alloc_session (exam_date, slot),
    FOREIGN KEY (exam_id) REFERENCES exam(exam_id) ON DELETE CASCADE,
    FOREIGN KEY (roll_no) REFERENCES student(roll_no) ON DELETE CASCADE,
    FOREIGN KEY (room_id) REFERENCES room(room_id) ON DELETE CASCADE
);

CREATE TABLE invigilator_assignment (
    assignment_id INT AUTO_INCREMENT PRIMARY KEY,
    exam_id INT NULL,
    exam_date DATE NOT NULL,
    slot VARCHAR(40) NOT NULL,
    room_id INT NOT NULL,
    invigilator_id INT NOT NULL,
    UNIQUE KEY uq_invig_exam_room (exam_id, room_id),
    UNIQUE KEY uq_invig_exam_person (exam_id, invigilator_id),
    INDEX idx_invig_session (exam_date, slot),
    FOREIGN KEY (exam_id) REFERENCES exam(exam_id) ON DELETE CASCADE,
    FOREIGN KEY (room_id) REFERENCES room(room_id) ON DELETE CASCADE,
    FOREIGN KEY (invigilator_id) REFERENCES invigilator(invigilator_id) ON DELETE CASCADE
);
