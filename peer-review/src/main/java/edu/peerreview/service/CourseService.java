package edu.peerreview.service;

import edu.peerreview.AuthException;
import edu.peerreview.ConflictException;
import edu.peerreview.NotFoundException;
import edu.peerreview.ValidationException;
import edu.peerreview.dao.AssignmentDao;
import edu.peerreview.dao.CourseDao;
import edu.peerreview.dao.LogDao;
import edu.peerreview.dao.UserDao;
import edu.peerreview.model.Course;
import edu.peerreview.model.Role;
import edu.peerreview.model.User;
import edu.peerreview.util.ValidationUtil;

import java.util.List;
import java.util.Objects;

/** 课程与选课管理。 */
public final class CourseService {

    private final CourseDao courses;
    private final UserDao users;
    private final AssignmentDao assignments;
    private final LogDao logs;

    CourseService(CourseDao courses, UserDao users, AssignmentDao assignments, LogDao logs) {
        this.courses = courses;
        this.users = users;
        this.assignments = assignments;
        this.logs = logs;
    }

    public List<Course> listForTeacher(User teacher) {
        AuthService.requireTeacher(teacher);
        return courses.findByTeacher(teacher.id());
    }

    public List<Course> listForStudent(int studentId) {
        return courses.findByStudent(studentId);
    }

    public Course get(int id) {
        return courses.findById(id).orElseThrow(() -> new NotFoundException("课程不存在：" + id));
    }

    /** 新增或更新课程（id==0 表示新增）。 */
    public Course save(User teacher, Course course) {
        AuthService.requireTeacher(teacher);
        ValidationUtil.requireCourseCode(course.code());
        ValidationUtil.requireNonBlank(course.name(), "课程名称");
        ValidationUtil.requireMaxLength(course.name(), 100, "课程名称");
        ValidationUtil.requireMaxLength(course.description(), 500, "课程描述");
        if (course.id() == 0) {
            Course saved = courses.insert(new Course(0, course.code(), course.name(), teacher.id(), "",
                    course.semester(), course.description(), null, 0));
            logs.safeInsert(teacher.id(), "COURSE_CREATE", "新增课程 " + saved.code() + " " + saved.name());
            return get(saved.id());
        }
        Course existing = get(course.id());
        if (existing.teacherId() != teacher.id()) {
            throw new AuthException("只能编辑自己创建的课程");
        }
        courses.update(new Course(course.id(), course.code(), course.name(), teacher.id(), "",
                course.semester(), course.description(), null, 0));
        logs.safeInsert(teacher.id(), "COURSE_UPDATE", "更新课程 " + course.code());
        return get(course.id());
    }

    public void delete(User teacher, int courseId) {
        Course existing = get(courseId);
        if (existing.teacherId() != teacher.id()) throw new AuthException("只能删除自己创建的课程");
        if (!assignments.findByCourse(courseId).isEmpty()) {
            throw new ConflictException("该课程下已有作业，请先删除作业");
        }
        courses.delete(courseId);
        logs.safeInsert(teacher.id(), "COURSE_DELETE", "删除课程 " + existing.code());
    }

    /** 设置选课学生列表；所有 id 必须是学生角色。 */
    public void setStudents(User teacher, int courseId, List<Integer> studentIds) {
        Course existing = get(courseId);
        if (existing.teacherId() != teacher.id()) throw new AuthException("只能管理自己创建的课程");
        for (int sid : studentIds) {
            User u = users.findById(sid).orElseThrow(() -> new ValidationException("用户不存在：" + sid));
            if (u.role() != Role.STUDENT) throw new ValidationException("只能选入学生账号：" + u.username());
        }
        courses.setStudents(courseId, studentIds);
        logs.safeInsert(teacher.id(), "COURSE_ENROLL", "课程 " + existing.code() + " 选课人数=" + studentIds.size());
    }

    public List<Integer> studentIds(int courseId) {
        return courses.findStudentIds(courseId);
    }

    public List<User> studentsOf(int courseId) {
        return users.findStudentsByCourse(courseId);
    }

    public boolean isEnrolled(int courseId, int studentId) {
        return courses.findStudentIds(courseId).contains(studentId);
    }

    public static void requireOwner(User teacher, Course course) {
        if (!Objects.equals(course.teacherId(), teacher.id())) throw new AuthException("无权操作他人的课程");
    }
}
