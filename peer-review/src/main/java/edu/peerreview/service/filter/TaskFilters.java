package edu.peerreview.service.filter;

import edu.peerreview.ValidationException;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.TaskStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 表驱动编程（第 4 章）：多条件过滤规则放在一张“键 -> 解析函数”的表里，
 * 新增过滤条件只需在表中加一行，不必修改过滤流程代码。
 * <p>
 * 过滤表达式形如 {@code status=PENDING}、{@code assignment=3}、{@code keyword=设计}。
 */
public final class TaskFilters {

    private TaskFilters() {}

    private static final Pattern INT = Pattern.compile("-?\\d+");

    /** 过滤条件表：key -> (值 -> 任务谓词)。解析时立即校验值（eager），语法错误在 parse 阶段抛出。 */
    private static final Map<String, Function<String, Predicate<ReviewTask>>> TABLE = Map.of(
            "status",     v -> { TaskStatus s = parseStatus(v); return t -> t.status() == s; },
            "assignment", v -> { int id = parseInt(v, "assignment"); return t -> t.assignmentId() == id; },
            "submission", v -> { int id = parseInt(v, "submission"); return t -> t.submissionId() == id; },
            "reviewer",   v -> { int id = parseInt(v, "reviewer"); return t -> t.reviewerId() == id; },
            "blind",      v -> { boolean b = parseBoolean(v); return t -> t.blindReview() == b; },
            "keyword",    v -> { String k = v.toLowerCase(); return t -> t.assignmentTitle() != null && t.assignmentTitle().toLowerCase().contains(k); });

    public static List<String> supportedKeys() {
        return TABLE.keySet().stream().sorted().collect(Collectors.toList());
    }

    /** 解析单个表达式为谓词。 */
    public static Predicate<ReviewTask> parse(String spec) {
        if (spec == null || spec.isBlank()) return t -> true;
        int eq = spec.indexOf('=');
        if (eq <= 0) {
            throw new ValidationException("过滤表达式格式应为 key=value：" + spec);
        }
        String key = spec.substring(0, eq).trim().toLowerCase();
        String value = spec.substring(eq + 1).trim();
        Function<String, Predicate<ReviewTask>> maker = TABLE.get(key);
        if (maker == null) {
            throw new ValidationException("不支持的过滤字段：" + key + "（可选：" + supportedKeys() + "）");
        }
        return maker.apply(value);
    }

    /** 依次应用所有条件（AND 语义）。 */
    public static List<ReviewTask> apply(List<ReviewTask> tasks, List<String> specs) {
        List<Predicate<ReviewTask>> ps = new ArrayList<>();
        for (String s : specs) ps.add(parse(s));
        return tasks.stream().filter(t -> ps.stream().allMatch(p -> p.test(t))).collect(Collectors.toList());
    }

    private static int parseInt(String v, String key) {
        if (!INT.matcher(v).matches()) throw new ValidationException("过滤字段 " + key + " 需要整数：" + v);
        return Integer.parseInt(v);
    }

    private static TaskStatus parseStatus(String v) {
        try {
            return TaskStatus.valueOf(v.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ValidationException("任务状态只能是 PENDING 或 COMPLETED：" + v);
        }
    }

    private static boolean parseBoolean(String v) {
        if (v.equalsIgnoreCase("true") || v.equals("1")) return true;
        if (v.equalsIgnoreCase("false") || v.equals("0")) return false;
        throw new ValidationException("过滤字段 blind 需要 true/false：" + v);
    }
}
