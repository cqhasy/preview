package edu.peerreview.util;

import java.util.List;

/** CSV 工具（第 4 章 数据处理）：实现 RFC 4180 转义，供成绩导出。 */
public final class CsvUtil {

    private CsvUtil() {}

    /** 单元格转义：含逗号/引号/换行时加引号，引号加倍。 */
    public static String escape(String cell) {
        if (cell == null) return "";
        String s = cell;
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    /** 一行数据 -> CSV 行（不含换行符）。 */
    public static String line(List<?> cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            Object c = cells.get(i);
            sb.append(c == null ? "" : escape(c.toString()));
        }
        return sb.toString();
    }

    /** 带表头 + BOM（便于 Excel 直接打开中文不乱码）。 */
    public static String document(List<String> header, List<List<?>> rows) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(line(header)).append("\r\n");
        for (List<?> r : rows) sb.append(line(r)).append("\r\n");
        return sb.toString();
    }
}
