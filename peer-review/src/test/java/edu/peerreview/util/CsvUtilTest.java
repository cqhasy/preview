package edu.peerreview.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** CSV 转义测试（第 4 章 数据处理）。 */
class CsvUtilTest {

    @Test
    void plainCellUnchanged() {
        assertEquals("张三", CsvUtil.escape("张三"));
        assertEquals("", CsvUtil.escape(null));
    }

    @Test
    void commaQuoted() {
        assertEquals("\"a,b\"", CsvUtil.escape("a,b"));
    }

    @Test
    void quotesDoubledAndWrapped() {
        assertEquals("\"he said \"\"hi\"\"\"", CsvUtil.escape("he said \"hi\""));
    }

    @Test
    void newlineWrapped() {
        assertEquals("\"line1\nline2\"", CsvUtil.escape("line1\nline2"));
    }

    @Test
    void lineJoinsWithComma() {
        assertEquals("1,张三,\"a,b\",", CsvUtil.line(java.util.Arrays.asList(1, "张三", "a,b", null)));
    }

    @Test
    void documentHasBomHeaderAndCrlf() {
        String doc = CsvUtil.document(List.of("姓名", "分数"), List.of(List.of("李,四", 90), List.of("王五", "85\n分")));
        assertTrue(doc.startsWith("\uFEFF姓名,分数\r\n"));
        assertEquals("\"李,四\",90\r\n", doc.split("\r\n")[1] + "\r\n");
        assertTrue(doc.contains("\"85\n分\""));
        assertEquals(3, doc.split("\r\n").length);
    }
}
