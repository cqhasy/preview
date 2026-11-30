package edu.peerreview.service;

import edu.peerreview.config.AppConfig;
import edu.peerreview.dao.AssignmentDao;
import edu.peerreview.dao.CourseDao;
import edu.peerreview.dao.LogDao;
import edu.peerreview.dao.ReviewRecordDao;
import edu.peerreview.dao.ReviewTaskDao;
import edu.peerreview.dao.SubmissionDao;
import edu.peerreview.dao.UserDao;
import edu.peerreview.rule.ScoringStrategy;
import edu.peerreview.rule.ScoringStrategies;

/**
 * 业务层门面：持有各 DAO 与服务实例（进程内单例），GUI 只依赖它。
 */
public final class Services {

    private static Services instance;

    public final UserDao userDao = new UserDao();
    public final CourseDao courseDao = new CourseDao();
    public final AssignmentDao assignmentDao = new AssignmentDao();
    public final SubmissionDao submissionDao = new SubmissionDao();
    public final ReviewTaskDao reviewTaskDao = new ReviewTaskDao();
    public final ReviewRecordDao reviewRecordDao = new ReviewRecordDao();
    public final LogDao logDao = new LogDao();

    public final ScoringStrategy scoringStrategy;
    public final AuthService auth;
    public final CourseService courses;
    public final AssignmentService assignments;
    public final SubmissionService submissions;
    public final AllocationService allocation;
    public final ReviewService reviews;
    public final StatsService stats;
    public final SearchService search;

    private Services() {
        AppConfig cfg = AppConfig.getInstance();
        this.scoringStrategy = ScoringStrategies.of(cfg.get("scoring.strategy", "normalized"));
        this.auth = new AuthService(userDao, logDao);
        this.courses = new CourseService(courseDao, userDao, assignmentDao, logDao);
        this.assignments = new AssignmentService(assignmentDao, courseDao, submissionDao, reviewRecordDao, logDao);
        this.submissions = new SubmissionService(submissionDao, assignmentDao, courseDao, logDao,
                cfg.get("attachment.dir", "data/attachments"));
        this.allocation = new AllocationService(assignmentDao, submissionDao, reviewTaskDao, userDao, courseDao, logDao,
                cfg.getInt("allocation.reviews-per-submission", 3));
        this.reviews = new ReviewService(reviewTaskDao, reviewRecordDao, assignmentDao, submissionDao, courseDao, logDao, scoringStrategy);
        this.stats = new StatsService(assignmentDao, submissionDao, reviewRecordDao);
        this.search = new SearchService(submissionDao, reviewRecordDao, assignmentDao, courseDao);
    }

    public static synchronized Services get() {
        if (instance == null) instance = new Services();
        return instance;
    }
}
