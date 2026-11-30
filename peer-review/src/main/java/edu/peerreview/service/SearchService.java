package edu.peerreview.service;

import edu.peerreview.AuthException;
import edu.peerreview.NotFoundException;
import edu.peerreview.dao.AssignmentDao;
import edu.peerreview.dao.CourseDao;
import edu.peerreview.dao.ReviewRecordDao;
import edu.peerreview.dao.SubmissionDao;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.Course;
import edu.peerreview.model.ReviewRecord;
import edu.peerreview.model.Submission;
import edu.peerreview.model.User;
import edu.peerreview.util.RegexUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** 正则检索（第 4 章）：搜索作业内容与评语文本，可按课程 / 作业缩小范围。 */
public final class SearchService {

    /** 检索范围：二者皆 null 表示全部。 */
    public record Scope(Integer courseId, Integer assignmentId) { }

    private final SubmissionDao submissions;
    private final ReviewRecordDao records;
    private final AssignmentDao assignments;
    private final CourseDao courses;

    SearchService(SubmissionDao submissions, ReviewRecordDao records, AssignmentDao assignments, CourseDao courses) {
        this.submissions = submissions;
        this.records = records;
        this.assignments = assignments;
        this.courses = courses;
    }

    /** 正则搜索作业内容（教师）。 */
    public List<Submission> searchSubmissions(User teacher, String regex, Scope scope) {
        AuthService.requireTeacher(teacher);
        Predicate<String> p = RegexUtil.predicate(regex);
        return baseSubmissions(teacher, scope).stream().filter(s -> p.test(s.content())).collect(Collectors.toList());
    }

    /** 正则搜索人工评语（教师）。 */
    public List<ReviewRecord> searchReviews(User teacher, String regex, Scope scope) {
        AuthService.requireTeacher(teacher);
        Predicate<String> p = RegexUtil.predicate(regex);
        List<Integer> ids = baseSubmissions(teacher, scope).stream().map(Submission::assignmentId).distinct().toList();
        List<ReviewRecord> out = new ArrayList<>();
        for (int id : ids) {
            records.findByAssignment(id).stream().filter(r -> p.test(r.comment())).forEach(out::add);
        }
        return out;
    }

    /** 取范围内的提交（已做课程归属校验）。 */
    private List<Submission> baseSubmissions(User teacher, Scope scope) {
        if (scope.assignmentId() != null) {
            Assignment a = assignments.findById(scope.assignmentId()).orElseThrow(() -> new NotFoundException("作业不存在：" + scope.assignmentId()));
            requireOwner(teacher, a.courseId());
            return submissions.findByAssignment(a.id());
        }
        int courseId = scope.courseId() != null ? scope.courseId() : -1;
        if (courseId < 0) {
            // 全部课程：逐个校验归属后合并
            List<Submission> all = new ArrayList<>();
            for (Course c : courses.findByTeacher(teacher.id())) all.addAll(submissions.findByCourse(c.id()));
            return all;
        }
        requireOwner(teacher, courseId);
        return submissions.findByCourse(courseId);
    }

    private void requireOwner(User teacher, int courseId) {
        Course c = courses.findById(courseId).orElseThrow(() -> new NotFoundException("课程不存在：" + courseId));
        CourseService.requireOwner(teacher, c);
    }
}
