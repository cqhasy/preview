package edu.peerreview.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 正则表达式搜索测试（第 4 章）。 */
class RegexUtilTest {

    @Test
    void findsSubstring() {
        assertTrue(RegexUtil.matches("策略模式", "我使用策略模式实现评分"));
        assertTrue(RegexUtil.matches("strateg\\w+", "using Strategy pattern"));
    }

    @Test
    void findSemanticsNotFullMatch() {
        assertTrue(RegexUtil.matches("数据库", "课程设计：数据库设计"));
        assertTrue(RegexUtil.matches("设计", "课程设计：数据库设计"));
    }

    @Test
    void caseInsensitiveAndMultiline() {
        assertTrue(RegexUtil.matches("^第二行", "第一行\n第二行"));
        assertTrue(RegexUtil.matches("JUNIT", "junit 测试"));
    }

    @Test
    void nullTextNeverMatches() {
        assertFalse(RegexUtil.matches("a", null));
    }

    @Test
    void findAllReturnsEveryMatch() {
        assertEquals(List.of("80", "90", "60"), RegexUtil.findall("\\d+", "完整性80 规范性90 创新性60"));
        assertTrue(RegexUtil.findall("\\d+", "无数字").isEmpty());
    }

    @Test
    void invalidRegexRejectedAsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> RegexUtil.compile("("));
        assertThrows(IllegalArgumentException.class, () -> RegexUtil.compile("[a-"));
        assertThrows(IllegalArgumentException.class, () -> RegexUtil.matches("", "x"));
    }

    @Test
    void predicateReusable() {
        var p = RegexUtil.predicate("设计");
        assertTrue(p.test("数据库设计"));
        assertFalse(p.test("需求分析"));
    }
}
