package edu.peerreview.service;

import edu.peerreview.AuthException;
import edu.peerreview.ConflictException;
import edu.peerreview.NotFoundException;
import edu.peerreview.ValidationException;
import edu.peerreview.dao.AssignmentDao;
import edu.peerreview.dao.CourseDao;
import edu.peerreview.dao.LogDao;
import edu.peerreview.dao.ReviewTaskDao;
import edu.peerreview.dao.SubmissionDao;
import edu.peerreview.dao.UserDao;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.Course;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.Submission;
import edu.peerreview.model.TaskStatus;
import edu.peerreview.model.User;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * 互评任务随机分配（第 2 章 关注点分离：分配算法独立于 DAO 与 GUI）。
 * <p>
 * 规则：
 * <ul>
 *   <li>一份作业分配给 N 名学生评审（N 由作业定义，默认取配置）；</li>
 *   <li>评审人不能是作业作者；同一评审人不重复评审同一作业（拓展：冲突检测）；</li>
 *   <li>在满足条件的学生中随机挑选，并优先分配当前任务数少的学生（负载均衡）；</li>
 *   <li>重复执行只“补齐”未满 N 的提交，不破坏已完成的任务。</li>
 * </ul>
 */
public final class AllocationService {

    public static final String ANONYMOUS_LABEL = "匿名学生";

    /** 分配结果。 */
    public record AllocationResult(int assignmentId, int reviewsPerSubmission, int created,
                                   Map<Integer, Integer> coverage, List<String> warnings) {
        public boolean hasWarnings() { return !warnings.isEmpty(); }
    }

    private final AssignmentDao assignments;
    private final SubmissionDao submissions;
    private final ReviewTaskDao tasks;
    private final UserDao users;
    private final CourseDao courses;
    private final LogDao logs;
    private final int defaultN;

    AllocationService(AssignmentDao assignments, SubmissionDao submissions, ReviewTaskDao tasks, UserDao users,
                      CourseDao courses, LogDao logs, int defaultN) {
        this.assignments = assignments;
        this.submissions = submissions;
        this.tasks = tasks;
        this.users = users;
        this.courses = courses;
        this.logs = logs;
        this.defaultN = defaultN;
    }

    public AllocationResult allocate(User teacher, int assignmentId) {
        return allocate(teacher, assignmentId, new Random());
    }

    AllocationResult allocate(User teacher, int assignmentId, Random random) {
        AuthService.requireTeacher(teacher);
        Assignment a = assignments.findById(assignmentId).orElseThrow(() -> new NotFoundException("作业不存在：" + assignmentId));
        Course c = courses.findById(a.courseId()).orElseThrow(() -> new NotFoundException("课程不存在"));
        CourseService.requireOwner(teacher, c);

        List<Submission> subs = submissions.findByAssignment(assignmentId);
        if (subs.isEmpty()) throw new ValidationException("该作业尚无学生提交，无法分配互评任务");
        List<Integer> studentIds = users.findStudentsByCourse(a.courseId()).stream().map(User::id).toList();
        if (studentIds.size() < 2) throw new ValidationException("课程至少需要 2 名学生才能进行互评");

        int n = a.reviewsPerSubmission() > 0 ? a.reviewsPerSubmission() : defaultN;

        List<ReviewTask> existingTasks = tasks.findByAssignment(assignmentId);
        Map<Integer, Set<Integer>> existing = new HashMap<>();
        Map<Integer, Integer> load = new HashMap<>();
        for (ReviewTask t : existingTasks) {
            existing.computeIfAbsent(t.submissionId(), k -> new HashSet<>()).add(t.reviewerId());
            load.merge(t.reviewerId(), 1, Integer::sum);
        }
        Map<Integer, Integer> authorOf = new LinkedHashMap<>();
        List<Integer> submissionIds = new ArrayList<>();
        for (Submission s : subs) {
            submissionIds.add(s.id());
            authorOf.put(s.id(), s.studentId());
        }

        List<String> warnings = new ArrayList<>();
        Map<Integer, List<Integer>> plan = plan(submissionIds, authorOf, studentIds, existing, load, n, random, warnings);

        LocalDateTime now = LocalDateTime.now();
        List<ReviewTask> toInsert = new ArrayList<>();
        plan.forEach((subId, reviewers) -> {
            for (int r : reviewers) {
                toInsert.add(new ReviewTask(0, assignmentId, a.title(), a.blindReview(), subId, r, "",
                        TaskStatus.PENDING, now));
            }
        });
        if (!toInsert.isEmpty()) tasks.insertBatch(toInsert);

        Map<Integer, Integer> coverage = new LinkedHashMap<>();
        for (int sid : submissionIds) {
            coverage.put(sid, existing.getOrDefault(sid, Set.of()).size() + plan.getOrDefault(sid, List.of()).size());
        }
        AllocationResult result = new AllocationResult(assignmentId, n, toInsert.size(), coverage, warnings);
        logs.safeInsert(teacher.id(), "ALLOCATE", "作业“" + a.title() + "” N=" + n + " 新增任务=" + toInsert.size()
                + " 警告=" + warnings.size());
        return result;
    }

    /** 清除待互评任务后重新分配（已完成任务保留）。 */
    public AllocationResult reallocate(User teacher, int assignmentId) {
        AuthService.requireTeacher(teacher);
        Assignment a = assignments.findById(assignmentId).orElseThrow(() -> new NotFoundException("作业不存在"));
        Course c = courses.findById(a.courseId()).orElseThrow(() -> new NotFoundException("课程不存在"));
        CourseService.requireOwner(teacher, c);
        tasks.deleteByAssignment(assignmentId);
        logs.safeInsert(teacher.id(), "REALLOCATE", "作业“" + a.title() + "” 清除待评任务并重新分配");
        return allocate(teacher, assignmentId);
    }

    /**
     * 纯函数：为每份提交挑选评审人（便于白盒测试）。
     *
     * @param submissionIds 提交 id 列表（顺序决定分配顺序）
     * @param authorOf      提交 id -> 作者 studentId
     * @param students      可选评审人 id
     * @param existing      提交 id -> 已分配的评审人集合
     * @param load          评审人 -> 当前任务数（会被就地累加）
     * @param n             每份提交需要的评审人数
     * @return 提交 id -> 本次新分配的评审人列表
     */
    static Map<Integer, List<Integer>> plan(List<Integer> submissionIds, Map<Integer, Integer> authorOf,
                                            List<Integer> students, Map<Integer, Set<Integer>> existing,
                                            Map<Integer, Integer> load, int n, Random random, List<String> warnings) {
        if (n <= 0) throw new ValidationException("每份作业评审人数必须大于 0");
        Map<Integer, List<Integer>> out = new LinkedHashMap<>();
        int maxReviewers = students.size() - 1;
        if (maxReviewers < n) {
            warnings.add("课程学生人数（" + students.size() + "）不足以让每份作业获得 " + n + " 名评审，将尽量分配 " + maxReviewers + " 名");
        }
        for (int sid : submissionIds) {
            Integer author = authorOf.get(sid);
            Set<Integer> already = existing.getOrDefault(sid, Collections.emptySet());
            int need = n - already.size();
            if (need <= 0) continue;
            List<Integer> candidates = new ArrayList<>();
            for (int s : students) {
                if (!Objects.equals(s, author) && !already.contains(s)) candidates.add(s);
            }
            if (candidates.size() < need) {
                warnings.add("提交 #" + sid + " 可选评审人不足，只能分配 " + candidates.size() + "/" + need + " 名");
            }
            // 先随机打乱，再按负载稳定排序：负载相同者顺序随机，实现“随机 + 均衡”
            Collections.shuffle(candidates, random);
            candidates.sort(Comparator.comparingInt(s -> load.getOrDefault(s, 0)));
            List<Integer> picks = new ArrayList<>(candidates.subList(0, Math.min(need, candidates.size())));
            for (int p : picks) load.merge(p, 1, Integer::sum);
            if (!picks.isEmpty()) out.put(sid, picks);
        }
        return out;
    }

    /** 冲突检测：同一评审人是否已评审同一作业。 */
    public boolean hasConflict(int submissionId, int reviewerId) {
        return tasks.exists(submissionId, reviewerId);
    }
}
