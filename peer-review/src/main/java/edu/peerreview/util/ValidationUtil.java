package edu.peerreview.util;

import edu.peerreview.ValidationException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** 输入校验工具（第 4 章 防御性编程）。所有方法校验失败抛 IllegalArgumentException，由业务层转成用户可读信息。 */
public final class ValidationUtil {

    public static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Pattern DATE_TIME_TEXT = Pattern.compile("^\\d{4}-\\d{2}-\\d{2} ([01]\\d|2[0-3]):[0-5]\\d$");
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,20}$");
    private static final Pattern COURSE_CODE = Pattern.compile("^[A-Za-z0-9]{2,30}$");

    private ValidationUtil() {}

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + "不能为空");
        }
        return value.trim();
    }

    public static String requireMaxLength(String value, int max, String fieldName) {
        if (value != null && value.length() > max) {
            throw new ValidationException(fieldName + "长度不能超过 " + max + " 个字符");
        }
        return value;
    }

    public static String requireUsername(String value) {
        requireNonBlank(value, "用户名");
        if (!USERNAME.matcher(value).matches()) {
            throw new ValidationException("用户名只能由 3~20 位字母、数字、下划线组成");
        }
        return value;
    }

    public static String requireCourseCode(String value) {
        requireNonBlank(value, "课程代码");
        if (!COURSE_CODE.matcher(value).matches()) {
            throw new ValidationException("课程代码只能由 2~30 位字母或数字组成，例如 CS2101");
        }
        return value;
    }

    public static int requirePositive(int value, String fieldName) {
        if (value <= 0) throw new ValidationException(fieldName + "必须大于 0");
        return value;
    }

    public static double requirePositive(double value, String fieldName) {
        if (value <= 0) throw new ValidationException(fieldName + "必须大于 0");
        return value;
    }

    /** 分数区间校验：min <= score <= max。 */
    public static double requireInRange(double score, double min, double max, String fieldName) {
        if (score < min || score > max) {
            throw new ValidationException(String.format("%s必须在 %.1f ~ %.1f 之间（当前 %.1f）", fieldName, min, max, score));
        }
        return score;
    }

    /** 解析 "yyyy-MM-dd HH:mm" 文本；为空返回 null；非法输入抛 IllegalArgumentException。 */
    public static LocalDateTime parseDateTime(String text, String fieldName) {
        if (text == null || text.isBlank()) return null;
        String t = text.trim();
        if (!DATE_TIME_TEXT.matcher(t).matches()) {
            throw new ValidationException(fieldName + "格式应为 yyyy-MM-dd HH:mm，例如 2026-12-31 23:59");
        }
        try {
            return LocalDateTime.parse(t, DATE_TIME_FORMAT);
        } catch (DateTimeParseException e) {
            throw new ValidationException(fieldName + "不是合法日期：" + t);
        }
    }

    /** 校验互评时间窗：截止时间必须晚于开启时间（二者都填写时）。 */
    public static void requireOrdered(LocalDateTime open, LocalDateTime deadline) {
        if (open != null && deadline != null && !deadline.isAfter(open)) {
            throw new ValidationException("互评截止时间必须晚于开启时间");
        }
    }

    public static LocalDateTime now() { return LocalDateTime.now(); }

    /** 列表不为空。 */
    public static <T> List<T> requireNonEmpty(List<T> list, String fieldName) {
        if (list == null || list.isEmpty()) throw new ValidationException(fieldName + "不能为空");
        return list;
    }

    public static String formatDateTime(LocalDateTime t) {
        return t == null ? "—" : t.format(DATE_TIME_FORMAT);
    }
}
