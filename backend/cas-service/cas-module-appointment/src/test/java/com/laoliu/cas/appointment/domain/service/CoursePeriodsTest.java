package com.laoliu.cas.appointment.domain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CAS 课表节次展示")
class CoursePeriodsTest {

    @Test
    @DisplayName("教室/设备课节区间显示节次标注，教师咨询固定时段保持原样")
    void shouldFormatSummaryWindow() {
        assertThat(CoursePeriods.formatWindow("08:05", "08:50")).isEqualTo("第一节课（8:05-8:50）");
        assertThat(CoursePeriods.formatWindow("08:05", "09:35")).isEqualTo("第一节课至第二节课（8:05-9:35）");
        assertThat(CoursePeriods.formatWindow("19:40", "20:25")).isEqualTo("第十二节课（19:40-20:25）");
        assertThat(CoursePeriods.formatWindow("09:00", "10:00")).isEqualTo("09:00-10:00");
        assertThat(CoursePeriods.formatWindow("14:00", "15:00")).isEqualTo("14:00-15:00");
        assertThat(CoursePeriods.formatWindow("08:00", "12:00")).isEqualTo("08:00-12:00");
    }

    @Test
    @DisplayName("锁定全部 12 节课标注（与前端/KB 三端同步）")
    void shouldLockAllTwelveLabels() {
        String[] expected = {
                "第一节课（8:05-8:50）", "第二节课（8:50-9:35）", "第三节课（9:45-10:30）", "第四节课（10:40-11:25）",
                "第五节课（11:25-12:10）", "第六节课（13:20-14:05）", "第七节课（14:10-14:55）", "第八节课（15:05-15:50）",
                "第九节课（15:55-16:40）", "第十节课（18:00-18:45）", "第十一节课（18:50-19:35）", "第十二节课（19:40-20:25）"
        };
        String[][] times = {
                {"08:05", "08:50"}, {"08:50", "09:35"}, {"09:45", "10:30"}, {"10:40", "11:25"},
                {"11:25", "12:10"}, {"13:20", "14:05"}, {"14:10", "14:55"}, {"15:05", "15:50"},
                {"15:55", "16:40"}, {"18:00", "18:45"}, {"18:50", "19:35"}, {"19:40", "20:25"}
        };
        for (int i = 0; i < 12; i++) {
            assertThat(CoursePeriods.formatWindow(times[i][0], times[i][1])).isEqualTo(expected[i]);
        }
    }
}
