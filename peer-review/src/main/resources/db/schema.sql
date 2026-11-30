-- ==============================================================
-- AI 辅助课堂同伴互评工具 数据库脚本（MySQL 8.x，utf8mb4）
-- 程序首次启动时自动执行（DbInitializer）；也可手工执行：
--   mysql -uroot -p < src/main/resources/db/schema.sql
-- ==============================================================
CREATE DATABASE IF NOT EXISTS peer_review DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE peer_review;

-- 用户表：教师 / 学生 两类角色
CREATE TABLE IF NOT EXISTS users (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash CHAR(64)     NOT NULL,
    display_name  VARCHAR(50)  NOT NULL,
    role          VARCHAR(10)  NOT NULL,
    student_no    VARCHAR(20),
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 课程表
CREATE TABLE IF NOT EXISTS courses (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(30)  NOT NULL UNIQUE,
    name        VARCHAR(100) NOT NULL,
    teacher_id  INT          NOT NULL,
    semester    VARCHAR(20),
    description VARCHAR(500),
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (teacher_id) REFERENCES users(id)
) ENGINE=InnoDB;

-- 选课表：课程 <-> 学生 多对多
CREATE TABLE IF NOT EXISTS course_students (
    course_id   INT NOT NULL,
    student_id  INT NOT NULL,
    PRIMARY KEY (course_id, student_id),
    FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE CASCADE,
    FOREIGN KEY (student_id) REFERENCES users(id)
) ENGINE=InnoDB;

-- 作业表：含盲评开关、每份作业评审人数、互评开启 / 截止时间、教师附件
CREATE TABLE IF NOT EXISTS assignments (
    id                       INT AUTO_INCREMENT PRIMARY KEY,
    course_id                INT          NOT NULL,
    title                    VARCHAR(100) NOT NULL,
    description              TEXT,
    blind_review             TINYINT(1)   NOT NULL DEFAULT 0,
    reviews_per_submission   INT          NOT NULL DEFAULT 3,
    review_open_time         DATETIME,
    review_deadline          DATETIME,
    attachment_path          VARCHAR(500),
    created_at               DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (course_id) REFERENCES courses(id)
) ENGINE=InnoDB;

-- 评分细则项：动态多维度，每个维度含权重与分值区间
CREATE TABLE IF NOT EXISTS rubric_items (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    assignment_id INT          NOT NULL,
    seq           INT          NOT NULL,
    name          VARCHAR(50)  NOT NULL,
    description   VARCHAR(300),
    weight        DECIMAL(6,2) NOT NULL,
    min_score     DECIMAL(6,2) NOT NULL DEFAULT 0,
    max_score     DECIMAL(6,2) NOT NULL DEFAULT 100,
    FOREIGN KEY (assignment_id) REFERENCES assignments(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 作业提交表
CREATE TABLE IF NOT EXISTS submissions (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    assignment_id   INT          NOT NULL,
    student_id      INT          NOT NULL,
    content         TEXT         NOT NULL,
    attachment_path VARCHAR(500),
    submitted_at    DATETIME     NOT NULL,
    FOREIGN KEY (assignment_id) REFERENCES assignments(id) ON DELETE CASCADE,
    FOREIGN KEY (student_id) REFERENCES users(id),
    CONSTRAINT uk_submission UNIQUE (assignment_id, student_id),
    INDEX idx_sub_assignment (assignment_id)
) ENGINE=InnoDB;

-- 互评任务表：状态 PENDING / COMPLETED
CREATE TABLE IF NOT EXISTS review_tasks (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    assignment_id INT          NOT NULL,
    submission_id INT          NOT NULL,
    reviewer_id   INT          NOT NULL,
    status        VARCHAR(10)  NOT NULL,
    created_at    DATETIME     NOT NULL,
    FOREIGN KEY (submission_id) REFERENCES submissions(id) ON DELETE CASCADE,
    FOREIGN KEY (reviewer_id) REFERENCES users(id),
    CONSTRAINT uk_task UNIQUE (submission_id, reviewer_id),
    INDEX idx_task_assignment (assignment_id),
    INDEX idx_task_reviewer (reviewer_id, status)
) ENGINE=InnoDB;

-- 互评记录表：一条任务对应一条记录
CREATE TABLE IF NOT EXISTS review_records (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    task_id       INT          NOT NULL UNIQUE,
    submission_id INT          NOT NULL,
    reviewer_id   INT          NOT NULL,
    total_score   DECIMAL(6,2) NOT NULL,
    comment       TEXT         NOT NULL,
    created_at    DATETIME     NOT NULL,
    FOREIGN KEY (task_id) REFERENCES review_tasks(id),
    FOREIGN KEY (submission_id) REFERENCES submissions(id) ON DELETE CASCADE,
    FOREIGN KEY (reviewer_id) REFERENCES users(id),
    INDEX idx_record_sub (submission_id)
) ENGINE=InnoDB;

-- 互评各维度得分表
CREATE TABLE IF NOT EXISTS review_scores (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    review_id      INT          NOT NULL,
    rubric_item_id INT          NOT NULL,
    score          DECIMAL(6,2) NOT NULL,
    FOREIGN KEY (review_id) REFERENCES review_records(id) ON DELETE CASCADE,
    FOREIGN KEY (rubric_item_id) REFERENCES rubric_items(id)
) ENGINE=InnoDB;

-- 操作日志表（拓展功能：日志模块）
CREATE TABLE IF NOT EXISTS operation_logs (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    user_id    INT,
    action     VARCHAR(50) NOT NULL,
    detail     VARCHAR(1000),
    created_at DATETIME    NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;

-- 说明：索引以内联方式声明（MySQL 不支持 CREATE INDEX IF NOT EXISTS，内联写法可随 CREATE TABLE IF NOT EXISTS 幂等执行）
