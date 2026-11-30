package edu.peerreview.service;

import edu.peerreview.AuthException;
import edu.peerreview.NotFoundException;
import edu.peerreview.dao.AssignmentDao;
import edu.peerreview.dao.ReviewRecordDao;
import edu.peerreview.dao.SubmissionDao;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.ReviewRecord;
import edu.peerreview.model.RubricItem;
import edu.peerreview.model.Submission;
import edu.peerreview.model.User;
import edu.peerreview.util.CsvUtil;
import edu.peerreview.util.ValidationUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** 成绩统计与 CSV 导出。 */
public final class StatsService {

    /** 单份提交的互评统计。avg/max/min 为 null 表示尚无互评。 */
    public record SubmissionStats(Submission submission, int reviewerCount, Double avg, Double max, Double min,
                                  Map<Integer, Double> avgByRubric, List<String> comments) { }

    private final AssignmentDao assignments;
    private final SubmissionDao submissions;
    private final ReviewRecordDao records;

    StatsService(AssignmentDao assignments, SubmissionDao submissions, ReviewRecordDao records) {
        this.assignments = assignments;
        this.submissions = submissions;
        this.records = records;
    }

    public List<SubmissionStats> summarize(User teacher, int assignmentId) {
        AuthService.requireTeacher(teacher);
        Assignment a = assignments.findById(assignmentId).orElseThrow(() -> new NotFoundException("作业不存在：" + assignmentId));
        Map<Integer, List<ReviewRecord>> bySubmission = records.findByAssignment(assignmentId).stream()
                .collect(Collectors.groupingBy(ReviewRecord::submissionId));
        List<SubmissionStats> out = new ArrayList<>();
        for (Submission s : submissions.findByAssignment(assignmentId)) {
            List<ReviewRecord> rs = bySubmission.getOrDefault(s.id(), List.of());
            out.add(statOf(a, s, rs));
        }
        return out;
    }

    /** 纯函数：由互评记录计算统计值（便于白盒测试）。 */
    static SubmissionStats statOf(Assignment a, Submission s, List<ReviewRecord> rs) {
        if (rs.isEmpty()) return new SubmissionStats(s, 0, null, null, null, Map.of(), List.of());
        DoubleSummaryStatistics st = rs.stream().mapToDouble(ReviewRecord::totalScore).summaryStatistics();
        Map<Integer, Double> avgByRubric = new LinkedHashMap<>();
        for (RubricItem item : a.rubricItems()) {
            rs.stream().map(r -> r.scoresByRubricItemId().get(item.id())).filter(Objects::nonNull)
                    .mapToDouble(Double::doubleValue).average().ifPresent(v -> avgByRubric.put(item.id(), round(v)));
        }
        List<String> comments = rs.stream().map(ReviewRecord::comment).toList();
        return new SubmissionStats(s, rs.size(), round(st.getAverage()), round(st.getMax()), round(st.getMin()),
                avgByRubric, comments);
    }

    /** 导出 CSV（UTF-8 BOM，Excel 可直接打开）。返回文件路径。 */
    public Path exportCsv(User teacher, int assignmentId, Path target) {
        AuthService.requireTeacher(teacher);
        Assignment a = assignments.findById(assignmentId).orElseThrow(() -> new NotFoundException("作业不存在：" + assignmentId));
        List<SubmissionStats> stats = summarize(teacher, assignmentId);

        List<String> header = new ArrayList<>(List.of("课程", "作业", "学号", "姓名", "提交时间", "评审人数", "平均分", "最高分", "最低分"));
        for (RubricItem r : a.rubricItems()) header.add(r.name() + "平均");
        header.add("评语汇总");

        List<List<?>> rows = new ArrayList<>();
        for (SubmissionStats st : stats) {
            List<Object> row = new ArrayList<>();
            row.add(a.courseName());
            row.add(a.title());
            row.add("");
            row.add(st.submission().studentName());
            row.add(ValidationUtil.formatDateTime(st.submission().submittedAt()));
            row.add(st.reviewerCount());
            row.add(st.avg() == null ? "" : String.format("%.2f", st.avg()));
            row.add(st.max() == null ? "" : String.format("%.2f", st.max()));
            row.add(st.min() == null ? "" : String.format("%.2f", st.min()));
            for (RubricItem r : a.rubricItems()) {
                Double v = st.avgByRubric().get(r.id());
                row.add(v == null ? "" : String.format("%.2f", v));
            }
            row.add(String.join(" | ", st.comments()));
            rows.add(row);
        }
        Path file = target;
        if (Files.isDirectory(target)) {
            file = target.resolve(safeName(a.title()) + "_互评成绩.csv");
        }
        try {
            edu.peerreview.util.FileUtil.writeText(file, CsvUtil.document(header, rows));
        } catch (RuntimeException e) {
            throw new edu.peerreview.AppException("导出失败：" + e.getMessage(), e);
        }
        return file;
    }

    private static double round(double v) { return Math.round(v * 100.0) / 100.0; }

    private static String safeName(String s) { return s.replaceAll("[\\\\/:*?\"<>|\\s]+", "_"); }
}
