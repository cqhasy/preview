-- 示例数据：1 位教师 + 6 位学生，1 门课，1 次作业（3 个评分维度），4 份提交
-- 所有账号初始密码均为 123456（SHA-256）
USE peer_review;

INSERT INTO users (username, password_hash, display_name, role, student_no) VALUES
 ('teacher', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '王老师',   'TEACHER', NULL),
 ('s01',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '陈一',     'STUDENT', '20230001'),
 ('s02',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '李二',     'STUDENT', '20230002'),
 ('s03',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '张三',     'STUDENT', '20230003'),
 ('s04',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '刘四',     'STUDENT', '20230004'),
 ('s05',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '赵五',     'STUDENT', '20230005'),
 ('s06',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '孙六',     'STUDENT', '20230006');

INSERT INTO courses (code, name, teacher_id, semester, description) VALUES
 ('CS2101', '软件构造', 1, '2026 秋', '软件构造课程设计演示课程');

INSERT INTO course_students (course_id, student_id) VALUES (1,2),(1,3),(1,4),(1,5),(1,6),(1,7);

INSERT INTO assignments (id, course_id, title, description, blind_review, reviews_per_submission, review_open_time, review_deadline) VALUES
 (1, 1, '课程设计：AI 辅助同伴互评工具', '完成需求分析、模块化设计、数据库设计、GUI 实现，并提交设计报告。', 1, 2, '2026-11-01 00:00:00', '2026-12-31 23:59:59');

INSERT INTO rubric_items (assignment_id, seq, name, description, weight, min_score, max_score) VALUES
 (1, 1, '完整性',   '是否覆盖需求分析、设计、实现、测试、文档等全部环节', 40, 0, 100),
 (1, 2, '规范性',   '编码规范、注释、命名、UML 与文档格式是否规范',     30, 0, 100),
 (1, 3, '创新性',   '是否有自己的思考、拓展功能或改进',                 30, 0, 100);

INSERT INTO submissions (assignment_id, student_id, content, submitted_at) VALUES
 (1, 2, '需求分析：本系统面向课堂互评场景……\n模块划分：model / rule / service / dao / gui。\n数据库设计：10 张表，详见报告。', '2026-11-20 10:00:00'),
 (1, 3, '我采用策略模式实现加权评分，使用单例管理数据库连接。\n测试：JUnit 覆盖加权计算与随机分配边界。', '2026-11-21 15:30:00'),
 (1, 4, '一、需求分析\n二、系统模块化分解\n三、UML 类图\n四、数据库表结构\n五、重构说明（策略模式、单例）', '2026-11-22 09:12:00'),
 (1, 5, '完成了课程管理、作业提交、互评分配、盲评、统计导出等全部核心功能，并实现了日志与附件拓展功能。', '2026-11-23 20:45:00');
