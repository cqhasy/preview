package edu.peerreview.service;

import edu.peerreview.AuthException;
import edu.peerreview.ConflictException;
import edu.peerreview.NotFoundException;
import edu.peerreview.ValidationException;
import edu.peerreview.dao.AssignmentDao;
import edu.peerreview.dao.CourseDao;
import edu.peerreview.dao.LogDao;
import edu.peerreview.dao.ReviewRecordDao;
import edu.peerreview.dao.ReviewTaskDao;
import edu.peerreview.dao.SubmissionDao;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.ReviewRecord;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.Submission;
import edu.peerreview.model.TaskStatus;
import edu.peerreview.model.User;
import edu.peerreview.rule.ScoringStrategy;
import edu.peerreview.service.filter.TaskFilters;
import edu.peerreview.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 互评业务：任务列表、打开评审工作区（含盲评屏蔽）、提交人工打分与评语。
 * <p>
 * AI 辅助意见由 {@link edu.peerreview.ai.AiService} 单独提供，只进入界面展示，不进入本类的任何保存路径。
 */
public final class ReviewService {

    private static final int MAX_COMMENT = 2000;

    /** 评审工作区：界面渲染所需的全部数据。 */
    public record ReviewWorkItem(ReviewTask task, Assignment assignment, Submission submission,
                                 String authorLabel, ReviewRecord existing) {
        public boolean isBlind() { return task.blindReview(); }
        public boolean isCompleted() { return existing != null; }
    }

    private final ReviewTaskDao tasks;
    private final ReviewRecordDao records;
    private final AssignmentDao assignments;
    private final SubmissionDao submissions;
    private final CourseDao courses;
    private final LogDao logs;
    private final ScoringStrategy strategy;

    ReviewService(ReviewTaskDao tasks, ReviewRecordDao records, AssignmentDao assignments, SubmissionDao submissions,
                  CourseDao courses, LogDao logs, ScoringStrategy strategy) {
        this.tasks = tasks;
        this.records = records;
        this.assignments = assignments;
        this.submissions = submissions;
        this.courses = courses;
        this.logs = logs;
        this.strategy = strategy;
    }

    /** 学生的任务列表（可附加表驱动过滤条件，如 status=PENDING）。 */
    public List<ReviewTask> tasksFor(User student, List<String> filters) {
        AuthService.requireStudent(student);
        return TaskFilters.apply(tasks.findByReviewer(student.id()), filters);
    }

    /** 教师查看某作业的全部任务。 */
    public List<ReviewTask> tasksForAssignment(User teacher, int assignmentId, List<String> filters) {
        AuthService.requireTeacher(teacher);
        requireAssignmentOwner(teacher, assignmentId);
        return TaskFilters.apply(tasks.findByAssignment(assignmentId), filters);
    }

    public List<ReviewRecord> recordsForAssignment(User teacher, int assignmentId) {
        AuthService.requireTeacher(teacher);
        requireAssignmentOwner(teacher, assignmentId);
        return records.findByAssignment(assignmentId);
    }

    private void requireAssignmentOwner(User teacher, int assignmentId) {
        Assignment a = assignments.findById(assignmentId).orElseThrow(() -> new NotFoundException("作业不存在：" + assignmentId));
        var course = courses.findById(a.courseId()).orElseThrow(() -> new NotFoundException("课程不存在"));
        CourseService.requireOwner(teacher, course);
    }

    public ReviewRecord recordForTask(int taskId) {
        return records.findByTask(taskId).orElse(null);
    }

    /**
     * 打开评审工作区。盲评模式下返回的 submission 已屏蔽作者信息（name=匿名学生, studentId=0）。
     */
    public ReviewWorkItem open(User requester, int taskId) {
        ReviewTask task = tasks.findById(taskId).orElseThrow(() -> new NotFoundException("互评任务不存在：" + taskId));
        if (requester.id() != task.reviewerId() && !requester.isTeacher()) {
            throw new AuthException("只能查看自己的互评任务");
        }
        Assignment a = assignments.findById(task.assignmentId()).orElseThrow(() -> new NotFoundException("作业不存在"));
        Submission s = submissions.findById(task.submissionId()).orElseThrow(() -> new NotFoundException("提交不存在"));
        if (requester.id() == s.studentId()) {
            throw new ConflictException("不能评审自己的作业");
        }
        boolean blind = task.blindReview() && !requester.isTeacher();
        String authorLabel = blind ? AllocationService.ANONYMOUS_LABEL : s.studentName();
        Submission shown = blind
                ? new Submission(s.id(), s.assignmentId(), s.assignmentTitle(), 0, AllocationService.ANONYMOUS_LABEL,
                                 s.content(), s.attachmentPath(), s.submittedAt())
                : s;
        return new ReviewWorkItem(task, a, shown, authorLabel, recordForTask(taskId));
    }

    /**
     * 提交人工互评：校验任务归属 / 状态 / 时间窗 / 冲突，计算加权总分并保存。
     * AI 参考意见不会出现在参数中，因此无法被保存。
     */
    public ReviewRecord submit(User reviewer, int taskId, Map<Integer, Double> scores, String comment) {
        AuthService.requireStudent(reviewer);
        ReviewTask task = tasks.findById(taskId).orElseThrow(() -> new NotFoundException("互评任务不存在：" + taskId));
        if (task.reviewerId() != reviewer.id()) throw new AuthException("只能提交自己的互评任务");
        if (task.status() == TaskStatus.COMPLETED || records.findByTask(taskId).isPresent()) {
            throw new ConflictException("该任务已完成互评，不能重复提交");
        }
        Assignment a = assignments.findById(task.assignmentId()).orElseThrow(() -> new NotFoundException("作业不存在"));
        LocalDateTime now = LocalDateTime.now();
        if (!a.isReviewOpen(now)) {
            throw new ValidationException("当前不在互评时间窗口内（开启 " + ValidationUtil.formatDateTime(a.reviewOpenTime())
                    + " ~ 截止 " + ValidationUtil.formatDateTime(a.reviewDeadline()) + "）");
        }
        Submission s = submissions.findById(task.submissionId()).orElseThrow(() -> new NotFoundException("提交不存在"));
        if (s.studentId() == reviewer.id()) throw new ConflictException("不能评审自己的作业");

        String text = ValidationUtil.requireNonBlank(comment, "人工评语");
        if (text.length() > MAX_COMMENT) throw new ValidationException("评语不能超过 " + MAX_COMMENT + " 字符");

        double total = strategy.compute(a.rubricItems(), scores);
        ReviewRecord saved = records.insert(new ReviewRecord(0, taskId, s.id(), reviewer.id(), reviewer.displayName(),
                total, text, Map.copyOf(scores), now));
        logs.safeInsert(reviewer.id(), "REVIEW_SUBMIT", "任务 #" + taskId + " 总分=" + total + " 策略=" + strategy.name());
        return saved;
    }
}
