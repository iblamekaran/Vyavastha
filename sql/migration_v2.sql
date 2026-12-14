-- Idempotent schema migration for Vyavastha v2 (Time-Interval Scheduling & Multi-Subject Enrollments).
-- Run against a target database (recommended: test on a backup copy first), e.g.:
--   mysql -u root -p vyavastha_backup < sql/migration_v2.sql
--   mysql -u root -p vyavastha < sql/migration_v2.sql

CREATE TABLE IF NOT EXISTS subject_config (
    subject_code VARCHAR(20) PRIMARY KEY,
    subject_name VARCHAR(100) NOT NULL DEFAULT '',
    duration_minutes INT NOT NULL DEFAULT 180,
    CONSTRAINT chk_subject_duration CHECK (duration_minutes >= 15 AND duration_minutes <= 720)
);

CREATE TABLE IF NOT EXISTS student_enrollment (
    roll_no INT NOT NULL,
    subject_code VARCHAR(20) NOT NULL,
    PRIMARY KEY (roll_no, subject_code),
    INDEX idx_enrollment_subject (subject_code),
    FOREIGN KEY (roll_no) REFERENCES student(roll_no) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS exam_room_assignment (
    id INT AUTO_INCREMENT PRIMARY KEY,
    exam_id INT NOT NULL,
    room_id INT NOT NULL,
    invigilator_id INT NULL,
    UNIQUE KEY uq_era_exam_room (exam_id, room_id),
    FOREIGN KEY (exam_id) REFERENCES exam(exam_id) ON DELETE CASCADE,
    FOREIGN KEY (room_id) REFERENCES room(room_id) ON DELETE CASCADE,
    FOREIGN KEY (invigilator_id) REFERENCES invigilator(invigilator_id) ON DELETE SET NULL
);

DROP PROCEDURE IF EXISTS migrate_vyavastha_v2;

DELIMITER //
CREATE PROCEDURE migrate_vyavastha_v2()
BEGIN
    DECLARE v_idx_name VARCHAR(64);
    DECLARE v_done INT DEFAULT 0;

    DECLARE alloc_idx_cur CURSOR FOR
        SELECT DISTINCT INDEX_NAME
        FROM INFORMATION_SCHEMA.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'allocation'
          AND NON_UNIQUE = 0
          AND INDEX_NAME LIKE 'exam_date%';

    DECLARE invig_idx_cur CURSOR FOR
        SELECT DISTINCT INDEX_NAME
        FROM INFORMATION_SCHEMA.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'invigilator_assignment'
          AND NON_UNIQUE = 0
          AND INDEX_NAME LIKE 'exam_date%';

    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = 1;

    -- 1. Extend exam table columns
    ALTER TABLE exam MODIFY COLUMN exam_date DATE NULL;
    ALTER TABLE exam MODIFY COLUMN slot VARCHAR(40) NOT NULL DEFAULT 'CUSTOM';

    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam' AND COLUMN_NAME = 'start_time') THEN
        ALTER TABLE exam ADD COLUMN start_time TIME NULL AFTER slot;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam' AND COLUMN_NAME = 'end_time') THEN
        ALTER TABLE exam ADD COLUMN end_time TIME NULL AFTER start_time;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam' AND COLUMN_NAME = 'duration_minutes') THEN
        ALTER TABLE exam ADD COLUMN duration_minutes INT NOT NULL DEFAULT 180 AFTER end_time;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam' AND COLUMN_NAME = 'buffer_minutes') THEN
        ALTER TABLE exam ADD COLUMN buffer_minutes INT NOT NULL DEFAULT 0 AFTER duration_minutes;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam' AND COLUMN_NAME = 'status') THEN
        ALTER TABLE exam ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' AFTER buffer_minutes;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam' AND COLUMN_NAME = 'schedule_notes') THEN
        ALTER TABLE exam ADD COLUMN schedule_notes VARCHAR(500) NULL AFTER status;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam' AND INDEX_NAME = 'idx_exam_date_time') THEN
        ALTER TABLE exam ADD INDEX idx_exam_date_time (exam_date, start_time, end_time);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam' AND INDEX_NAME = 'idx_exam_subject') THEN
        ALTER TABLE exam ADD INDEX idx_exam_subject (subject_code);
    END IF;

    -- 2. Extend allocation table
    ALTER TABLE allocation MODIFY COLUMN slot VARCHAR(40) NOT NULL;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'allocation' AND COLUMN_NAME = 'exam_id') THEN
        ALTER TABLE allocation ADD COLUMN exam_id INT NULL AFTER allocation_id;
    END IF;

    SET v_done = 0;
    OPEN alloc_idx_cur;
    alloc_loop: LOOP
        FETCH alloc_idx_cur INTO v_idx_name;
        IF v_done = 1 THEN LEAVE alloc_loop; END IF;
        SET @sql_stmt = CONCAT('ALTER TABLE allocation DROP INDEX `', v_idx_name, '`');
        PREPARE stmt FROM @sql_stmt;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END LOOP;
    CLOSE alloc_idx_cur;

    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'allocation' AND INDEX_NAME = 'uq_alloc_exam_roll') THEN
        ALTER TABLE allocation ADD UNIQUE KEY uq_alloc_exam_roll (exam_id, roll_no);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'allocation' AND INDEX_NAME = 'uq_alloc_exam_seat') THEN
        ALTER TABLE allocation ADD UNIQUE KEY uq_alloc_exam_seat (exam_id, room_id, row_no, col_no);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'allocation' AND INDEX_NAME = 'idx_alloc_session') THEN
        ALTER TABLE allocation ADD INDEX idx_alloc_session (exam_date, slot);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'allocation' AND CONSTRAINT_NAME = 'fk_alloc_exam') THEN
        ALTER TABLE allocation ADD CONSTRAINT fk_alloc_exam FOREIGN KEY (exam_id) REFERENCES exam(exam_id) ON DELETE CASCADE;
    END IF;

    -- 3. Extend invigilator_assignment table
    ALTER TABLE invigilator_assignment MODIFY COLUMN slot VARCHAR(40) NOT NULL;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'invigilator_assignment' AND COLUMN_NAME = 'exam_id') THEN
        ALTER TABLE invigilator_assignment ADD COLUMN exam_id INT NULL AFTER assignment_id;
    END IF;

    SET v_done = 0;
    OPEN invig_idx_cur;
    invig_loop: LOOP
        FETCH invig_idx_cur INTO v_idx_name;
        IF v_done = 1 THEN LEAVE invig_loop; END IF;
        SET @sql_stmt = CONCAT('ALTER TABLE invigilator_assignment DROP INDEX `', v_idx_name, '`');
        PREPARE stmt FROM @sql_stmt;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END LOOP;
    CLOSE invig_idx_cur;

    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'invigilator_assignment' AND INDEX_NAME = 'uq_invig_exam_room') THEN
        ALTER TABLE invigilator_assignment ADD UNIQUE KEY uq_invig_exam_room (exam_id, room_id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'invigilator_assignment' AND INDEX_NAME = 'uq_invig_exam_person') THEN
        ALTER TABLE invigilator_assignment ADD UNIQUE KEY uq_invig_exam_person (exam_id, invigilator_id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'invigilator_assignment' AND INDEX_NAME = 'idx_invig_session') THEN
        ALTER TABLE invigilator_assignment ADD INDEX idx_invig_session (exam_date, slot);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'invigilator_assignment' AND CONSTRAINT_NAME = 'fk_invig_exam') THEN
        ALTER TABLE invigilator_assignment ADD CONSTRAINT fk_invig_exam FOREIGN KEY (exam_id) REFERENCES exam(exam_id) ON DELETE CASCADE;
    END IF;
END //
DELIMITER ;

CALL migrate_vyavastha_v2();
DROP PROCEDURE IF EXISTS migrate_vyavastha_v2;

-- 4. Backfill enrollments and subject durations
INSERT IGNORE INTO student_enrollment (roll_no, subject_code)
SELECT roll_no, UPPER(TRIM(subject_code)) FROM student;

INSERT INTO subject_config (subject_code, subject_name, duration_minutes) VALUES
('DBMS', 'Database Management Systems', 60),
('JAVA', 'Java Programming', 180),
('CN', 'Computer Networks', 120)
ON DUPLICATE KEY UPDATE
    subject_name = IF(subject_name = '', VALUES(subject_name), subject_name),
    duration_minutes = VALUES(duration_minutes);

INSERT IGNORE INTO subject_config (subject_code, subject_name, duration_minutes)
SELECT DISTINCT UPPER(TRIM(subject_code)), '', 180 FROM student;

INSERT IGNORE INTO subject_config (subject_code, subject_name, duration_minutes)
SELECT DISTINCT UPPER(TRIM(subject_code)), '', 180 FROM exam;

-- 5. Backfill legacy exam rows with default times and configured durations
UPDATE exam e
LEFT JOIN subject_config sc ON UPPER(TRIM(e.subject_code)) = sc.subject_code
SET
    e.duration_minutes = COALESCE(sc.duration_minutes, e.duration_minutes, 180),
    e.start_time = CASE
        WHEN e.start_time IS NOT NULL THEN e.start_time
        WHEN UPPER(TRIM(e.subject_code)) = 'CN' AND UPPER(e.slot) = 'MORNING' THEN '10:00:00'
        WHEN UPPER(e.slot) = 'MORNING' THEN '09:00:00'
        WHEN UPPER(e.slot) = 'AFTERNOON' THEN '13:30:00'
        WHEN UPPER(e.slot) = 'EVENING' THEN '17:30:00'
        ELSE '09:00:00'
    END
WHERE e.start_time IS NULL;

UPDATE exam
SET end_time = ADDTIME(start_time, SEC_TO_TIME(duration_minutes * 60))
WHERE start_time IS NOT NULL AND end_time IS NULL;
