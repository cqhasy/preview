package edu.peerreview.service;

import edu.peerreview.AuthException;
import edu.peerreview.ConflictException;
import edu.peerreview.NotFoundException;
import edu.peerreview.ValidationException;
import edu.peerreview.dao.AssignmentDao;
import edu.peerreview.dao.CourseDao;
import edu.peerreview.dao.LogDao;
import edu.peerreview.dao.ReviewRecordDao;
import edu.peerreview.dao.SubmissionDao;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.Course;
import edu.peerreview.model.RubricItem;
import edu.peerreview.model.User;
import edu.peerreview.util.ValidationUtil;

import java.util.ArrayList;
import java.util.List;

/** 作业与评分细则管理（含自定义多维度加权规则的校验）。 */
public final class AssignmentService {

    private final AssignmentDao assignments;
    private final CourseDao courses;
    private final SubmissionDao submissions;
    private final ReviewRecordDao records;
    private final LogDao logs;

    AssignmentService(AssignmentDao assignments, CourseDao courses, SubmissionDao submissions, ReviewRecordDao records, LogDao logs) {
        this.assignments = assignments;
        this.courses = courses;
        this.submissions = submissions;
        this.records = records;
        this.logs = logs;
    }

    public List<Assignment> listForCourse(User teacher, int courseId) {
        AuthService.requireTeacher(teacher);
        Course c = courses.findById(courseId).orElseThrow(() -> new NotFoundException("课程不存在：" + courseId));
        CourseService.requireOwner(teacher, c);
        return assignments.findByCourse(courseId);
    }

    public List<Assignment> listForStudent(int studentId) {
        return assignments.findByStudent(studentId);
    }

    public Assignment get(int id) {
        return assignments.findById(id).orElseThrow(() -> new NotFoundException("作业不存在：" + id));
    }

    /** 新增或更新作业（id==0 表示新增）。评分细则至少 1 条，权重 > 0，区间合法。 */
    public Assignment save(User teacher, Assignment a) {
        AuthService.requireTeacher(teacher);
        ValidationUtil.requireNonBlank(a.title(), "作业名称");
        ValidationUtil.requireMaxLength(a.title(), 100, "作业名称");
        ValidationUtil.requireMaxLength(a.description(), 5000, "作业描述");
        ValidationUtil.requirePositive(a.reviewsPerSubmission(), "每份作业评审人数");
        ValidationUtil.requireOrdered(a.reviewOpenTime(), a.reviewDeadline());
        validateRubric(a.rubricItems());

        Course course = courses.findById(a.courseId()).orElseThrow(() -> new NotFoundException("课程不存在：" + a.courseId()));
        CourseService.requireOwner(teacher, course);
        boolean rubricLocked = false;
        if (a.id() != 0) {
            Assignment existing = get(a.id());
            if (existing.courseId() != a.courseId() && submissions.findByAssignment(a.id()).size() > 0) {
                throw new ConflictException("已有提交的作业不能更换所属课程");
            }
            // 已有互评记录时，评分细则被 review_scores 外键引用，且改动会使历史分数失去意义
            rubricLocked = !records.findByAssignment(a.id()).isEmpty();
            if (rubricLocked && !sameRubric(existing.rubricItems(), a.rubricItems())) {
                throw new ConflictException("该作业已有互评记录，不能修改评分细则（可修改描述、时间、盲评开关等）");
            }
        }
        Assignment normalized = new Assignment(a.id(), a.courseId(), course.name(), a.title().trim(), a.description(),
                a.blindReview(), a.reviewsPerSubmission(), a.reviewOpenTime(), a.reviewDeadline(), a.attachmentPath(),
                null, rubricLocked ? get(a.id()).rubricItems() : normalizeRubric(a.rubricItems()));

        Assignment saved = a.id() == 0 ? assignments.insert(normalized) : saveUpdate(normalized, rubricLocked);
        logs.safeInsert(teacher.id(), a.id() == 0 ? "ASSIGNMENT_CREATE" : "ASSIGNMENT_UPDATE",
                "作业“" + saved.title() + "” 盲评=" + (saved.blindReview() ? "开" : "关") + " 维度数=" + saved.rubricItems().size());
        return saved;
    }

    private Assignment saveUpdate(Assignment a, boolean rubricLocked) {
        if (rubricLocked) {
            assignments.updateBasic(a);
        } else {
            assignments.update(a);
        }
        return get(a.id());
    }

    /** 快捷开关：开启 / 关闭匿名互评。 */
    public Assignment setBlindReview(User teacher, int assignmentId, boolean blind) {
        AuthService.requireTeacher(teacher);
        Assignment existing = get(assignmentId);
        Course c = courses.findById(existing.courseId()).orElseThrow(() -> new NotFoundException("课程不存在"));
        CourseService.requireOwner(teacher, c);
        Assignment changed = new Assignment(existing.id(), existing.courseId(), existing.courseName(), existing.title(),
                existing.description(), blind, existing.reviewsPerSubmission(), existing.reviewOpenTime(),
                existing.reviewDeadline(), existing.attachmentPath(), existing.createdAt(), existing.rubricItems());
        assignments.updateBasic(changed);
        logs.safeInsert(teacher.id(), "BLIND_TOGGLE", "作业“" + existing.title() + "” 匿名互评=" + (blind ? "开" : "关"));
        return get(assignmentId);
    }

    public void delete(User teacher, int assignmentId) {
        Assignment existing = get(assignmentId);
        Course c = courses.findById(existing.courseId()).orElseThrow(() -> new NotFoundException("课程不存在"));
        CourseService.requireOwner(teacher, c);
        if (submissions.findByAssignment(assignmentId).size() > 0) {
            throw new ConflictException("该作业已有学生提交，不能删除");
        }
        assignments.delete(assignmentId);
        logs.safeInsert(teacher.id(), "ASSIGNMENT_DELETE", "删除作业“" + existing.title() + "”");
    }

    /** 评分细则校验：至少一条；名称非空；权重 > 0；区间合法。GUI 表单也调用它做前置校验。 */
    public static void validateRubric(List<RubricItem> items) {
        ValidationUtil.requireNonEmpty(items, "评分细则");
        int seq = 0;
        for (RubricItem r : items) {
            seq++;
            String tag = "第 " + seq + " 条评分细则";
            ValidationUtil.requireNonBlank(r.name(), tag + "名称");
            ValidationUtil.requireMaxLength(r.name(), 50, tag + "名称");
            ValidationUtil.requireMaxLength(r.description(), 300, tag + "说明");
            ValidationUtil.requirePositive(r.weight(), tag + "权重");
            if (r.maxScore() <= r.minScore()) {
                throw new ValidationException(tag + "的最高分必须大于最低分");
            }
        }
    }

    /** 去掉 id（更新时重新插入），重排序号。 */
    static List<RubricItem> normalizeRubric(List<RubricItem> items) {
        List<RubricItem> out = new ArrayList<>();
        int seq = 1;
        for (RubricItem r : items) {
            out.add(new RubricItem(0, 0, seq++, r.name().trim(), r.description() == null ? "" : r.description().trim(),
                    r.weight(), r.minScore(), r.maxScore()));
        }
        return out;
    }

    /** 比较两组评分细则在业务上是否相同（忽略 id / assignmentId / seq）。 */
    static boolean sameRubric(List<RubricItem> a, List<RubricItem> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            RubricItem x = a.get(i), y = b.get(i);
            if (!x.name().trim().equals(y.name().trim()) || x.weight() != y.weight()
                    || x.minScore() != y.minScore() || x.maxScore() != y.maxScore()) return false;
        }
        return true;
    }
}
