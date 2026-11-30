package edu.peerreview.service;

import edu.peerreview.AuthException;
import edu.peerreview.ConflictException;
import edu.peerreview.NotFoundException;
import edu.peerreview.ValidationException;
import edu.peerreview.dao.AssignmentDao;
import edu.peerreview.dao.CourseDao;
import edu.peerreview.dao.LogDao;
import edu.peerreview.dao.SubmissionDao;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.Course;
import edu.peerreview.model.Submission;
import edu.peerreview.model.User;
import edu.peerreview.util.FileUtil;
import edu.peerreview.util.ValidationUtil;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

/** 作业提交（学生）与查看（教师）。 */
public final class SubmissionService {

    private static final int MAX_CONTENT = 20000;

    private final SubmissionDao submissions;
    private final AssignmentDao assignments;
    private final CourseDao courses;
    private final LogDao logs;
    private final String attachmentDir;

    SubmissionService(SubmissionDao submissions, AssignmentDao assignments, CourseDao courses,
                      LogDao logs, String attachmentDir) {
        this.submissions = submissions;
        this.assignments = assignments;
        this.courses = courses;
        this.logs = logs;
        this.attachmentDir = attachmentDir;
    }

    /** 学生提交作业；attachment 可为 null。返回带 id 的提交记录。 */
    public Submission submit(User student, int assignmentId, String content, Path attachment) {
        AuthService.requireStudent(student);
        Assignment a = assignments.findById(assignmentId).orElseThrow(() -> new NotFoundException("作业不存在：" + assignmentId));
        if (!courses.findStudentIds(a.courseId()).contains(student.id())) {
            throw new AuthException("你未选修该课程，不能提交");
        }
        String text = validateContent(content);
        if (submissions.findByAssignmentAndStudent(assignmentId, student.id()).isPresent()) {
            throw new ConflictException("你已提交过该作业，请使用“更新提交”修改");
        }
        String attachmentPath = attachment == null ? null : FileUtil.storeAttachment(attachment, Path.of(attachmentDir));
        Submission saved = submissions.insert(new Submission(0, assignmentId, a.title(), student.id(), student.displayName(),
                text, attachmentPath, LocalDateTime.now()));
        logs.safeInsert(student.id(), "SUBMIT", "提交作业“" + a.title() + "” " + text.length() + " 字");
        return saved;
    }

    /** 学生更新自己的提交。 */
    public Submission update(User student, int submissionId, String content, Path attachment) {
        AuthService.requireStudent(student);
        Submission existing = submissions.findById(submissionId).orElseThrow(() -> new NotFoundException("提交不存在：" + submissionId));
        if (existing.studentId() != student.id()) throw new AuthException("只能修改自己的提交");
        String text = validateContent(content);
        String attachmentPath = existing.attachmentPath();
        if (attachment != null) attachmentPath = FileUtil.storeAttachment(attachment, Path.of(attachmentDir));
        submissions.update(submissionId, text, attachmentPath);
        logs.safeInsert(student.id(), "SUBMIT_UPDATE", "更新提交 id=" + submissionId);
        return submissions.findById(submissionId).orElseThrow();
    }

    public List<Submission> listForAssignment(User teacher, int assignmentId) {
        AuthService.requireTeacher(teacher);
        Assignment a = assignments.findById(assignmentId).orElseThrow(() -> new NotFoundException("作业不存在：" + assignmentId));
        Course c = courses.findById(a.courseId()).orElseThrow(() -> new NotFoundException("课程不存在"));
        CourseService.requireOwner(teacher, c);
        return submissions.findByAssignment(assignmentId);
    }

    public List<Submission> listForCourse(User teacher, int courseId) {
        AuthService.requireTeacher(teacher);
        Course c = courses.findById(courseId).orElseThrow(() -> new NotFoundException("课程不存在：" + courseId));
        CourseService.requireOwner(teacher, c);
        return submissions.findByCourse(courseId);
    }

    public List<Submission> listForStudent(int studentId) {
        return submissions.findByStudent(studentId);
    }

    /** 学生在某作业下的提交（用于提交 / 更新按钮状态）。 */
    public java.util.Optional<Submission> findMine(int assignmentId, int studentId) {
        return submissions.findByAssignmentAndStudent(assignmentId, studentId);
    }

    public Submission get(int id) {
        return submissions.findById(id).orElseThrow(() -> new NotFoundException("提交不存在：" + id));
    }

    public void delete(User teacher, int submissionId) {
        AuthService.requireTeacher(teacher);
        Submission s = get(submissionId);
        Assignment a = assignments.findById(s.assignmentId()).orElseThrow(() -> new NotFoundException("作业不存在"));
        Course c = courses.findById(a.courseId()).orElseThrow(() -> new NotFoundException("课程不存在"));
        CourseService.requireOwner(teacher, c);
        submissions.delete(submissionId);
        if (s.attachmentPath() != null) FileUtil.deleteIfExists(Path.of(s.attachmentPath()));
        logs.safeInsert(teacher.id(), "SUBMISSION_DELETE", "删除提交 id=" + submissionId);
    }

    static String validateContent(String content) {
        String text = ValidationUtil.requireNonBlank(content, "作业内容");
        if (text.length() > MAX_CONTENT) {
            throw new ValidationException("作业内容不能超过 " + MAX_CONTENT + " 字符");
        }
        return text;
    }
}
