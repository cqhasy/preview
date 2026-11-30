package edu.peerreview.util;

import edu.peerreview.ValidationException;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** 正则工具（第 4 章 正则表达式）。语法错误被转成 IllegalArgumentException，避免非法正则让程序崩溃。 */
public final class RegexUtil {

    private RegexUtil() {}

    /** 编译正则，语法错误抛 IllegalArgumentException。 */
    public static Pattern compile(String regex) {
        if (regex == null || regex.isBlank()) {
            throw new ValidationException("搜索表达式不能为空");
        }
        try {
            return Pattern.compile(regex.trim(), Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);
        } catch (PatternSyntaxException e) {
            throw new ValidationException("正则表达式语法错误：" + e.getDescription());
        }
    }

    /** 文本中是否存在匹配（find 语义，而非整串匹配）。 */
    public static boolean matches(String regex, String text) {
        if (text == null) return false;
        return compile(regex).matcher(text).find();
    }

    /** 返回所有匹配片段（用于界面高亮/预览）。 */
    public static List<String> findall(String regex, String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        Matcher m = compile(regex).matcher(text);
        while (m.find()) out.add(m.group());
        return out;
    }

    /** 生成正则谓词，供表驱动过滤 / Stream 使用。 */
    public static Predicate<String> predicate(String regex) {
        Pattern p = compile(regex);
        return s -> s != null && p.matcher(s).find();
    }
}
