package edu.peerreview.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** 防御性编程：输入校验与非法时间输入处理（第 4 章）。 */
class ValidationUtilTest {

    @Test
    void blankRejected() {
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireNonBlank("  ", "作业内容"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireNonBlank(null, "作业内容"));
        assertEquals("abc", ValidationUtil.requireNonBlank("  abc ", "x"));
    }

    @Test
    void validDateTimeParsed() {
        LocalDateTime t = ValidationUtil.parseDateTime("2026-12-31 23:59", "截止时间");
        assertEquals(2026, t.getYear());
        assertEquals(12, t.getMonthValue());
        assertEquals(31, t.getDayOfMonth());
        assertEquals(23, t.getHour());
    }

    @Test
    void blankDateTimeIsNull() {
        assertNull(ValidationUtil.parseDateTime("", "x"));
        assertNull(ValidationUtil.parseDateTime(null, "x"));
    }

    @Test
    void invalidDateTimeRejected() {
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parseDateTime("2026-12-31", "截止"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parseDateTime("2026-13-01 10:00", "截止"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parseDateTime("2026-12-32 10:00", "截止"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parseDateTime("明天", "截止"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.parseDateTime("2026-12-31 24:00", "截止"));
    }

    @Test
    void timeOrderEnforced() {
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireOrdered(
                LocalDateTime.of(2026, 12, 31, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0)));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireOrdered(
                LocalDateTime.of(2026, 12, 31, 0, 0), LocalDateTime.of(2026, 12, 31, 0, 0)));
        assertDoesNotThrow(() -> ValidationUtil.requireOrdered(null, LocalDateTime.now()));
        assertDoesNotThrow(() -> ValidationUtil.requireOrdered(LocalDateTime.now(), null));
    }

    @Test
    void scoreRangeChecked() {
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireInRange(101, 0, 100, "得分"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireInRange(-1, 0, 100, "得分"));
        assertEquals(0, ValidationUtil.requireInRange(0, 0, 100, "得分"));
        assertEquals(100, ValidationUtil.requireInRange(100, 0, 100, "得分"));
    }

    @Test
    void usernameAndCourseCodeFormat() {
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireUsername("ab"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireUsername("has space"));
        assertEquals("s_01", ValidationUtil.requireUsername("s_01"));
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireCourseCode("CS 101"));
        assertEquals("CS2101", ValidationUtil.requireCourseCode("CS2101"));
    }

    @Test
    void lengthLimit() {
        assertThrows(IllegalArgumentException.class, () -> ValidationUtil.requireMaxLength("abcdef", 5, "名称"));
        assertDoesNotThrow(() -> ValidationUtil.requireMaxLength(null, 5, "名称"));
    }
}
