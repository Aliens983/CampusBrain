package com.kb.domain.chat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("课表节次工具")
class CoursePeriodsTest {

    @Test
    @DisplayName("单节与跨节时间窗输出标准课节格式")
    void shouldFormatCourseWindows() {
        assertEquals("第一节课（8:05-8:50）", CoursePeriods.describeWindow("08:05", "08:50"));
        assertEquals("第二节课（8:50-9:35）", CoursePeriods.describeWindow("08:50", "09:35"));
        assertEquals("第十节课（18:00-18:45）", CoursePeriods.describeWindow("18:00", "18:45"));
        assertEquals("第一节课至第五节课（8:05-12:10）", CoursePeriods.describeWindow("08:05", "12:10"));
        assertEquals("第一节课至第二节课（8:05-9:35）", CoursePeriods.describeWindow("08:05", "09:35"));
    }

    @Test
    @DisplayName("非课节边界时间窗原样保留 HH:mm-HH:mm")
    void shouldKeepNonBoundaryWindows() {
        assertEquals("09:00-10:00", CoursePeriods.describeWindow("09:00", "10:00"));
        assertEquals("11:00-12:00", CoursePeriods.describeWindow("11:00", "12:00"));
        assertEquals("16:00-17:00", CoursePeriods.describeWindow("16:00", "17:00"));
    }

    @Test
    @DisplayName("按节次序号查询时间窗")
    void shouldResolveWindowByIndex() {
        assertArrayEquals(new String[]{"08:05", "09:35"}, CoursePeriods.windowOf(1, 2));
        assertArrayEquals(new String[]{"19:40", "20:25"}, CoursePeriods.windowOf(12, 12));
        assertNull(CoursePeriods.windowOf(0, 1));
        assertNull(CoursePeriods.windowOf(3, 2));
        assertNull(CoursePeriods.windowOf(11, 13));
    }

    @Test
    @DisplayName("锁定全部 12 节课起止时间（与前端/CAS 三端同步）")
    void shouldLockAllTwelvePeriodTimes() {
        String[][] expected = {
                {"08:05", "08:50"}, {"08:50", "09:35"}, {"09:45", "10:30"}, {"10:40", "11:25"},
                {"11:25", "12:10"}, {"13:20", "14:05"}, {"14:10", "14:55"}, {"15:05", "15:50"},
                {"15:55", "16:40"}, {"18:00", "18:45"}, {"18:50", "19:35"}, {"19:40", "20:25"}
        };
        for (int i = 1; i <= 12; i++) {
            assertEquals(expected[i - 1][0], CoursePeriods.startOf(i), "第" + i + "节开始时间");
            assertEquals(expected[i - 1][1], CoursePeriods.endOf(i), "第" + i + "节结束时间");
        }
    }
}
