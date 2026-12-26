package com.laoliu.cas.appointment.domain.service;

/**
 * 杭师大标准课表节次（12 节）展示工具
 * <p>
 * 三端同源修改清单（调作息须同步改全）：
 * 1. 前端 frontend/src/common/coursePeriods.ts
 * 2. KB com.kb.domain.chat.CoursePeriods
 * 3. CAS com.laoliu.cas.appointment.domain.service.CoursePeriods（本类）
 * <p>
 * 预约存储与重叠校验继续使用 HH:mm，仅在草稿摘要等人类可读文案中
 * 把对齐课节边界的时间窗标注为「第一节课（8:05-8:50）」
 *
 * @author forever-king
 */
public final class CoursePeriods {

    private static final String[] CN_NUMS = {
            "一", "二", "三", "四", "五", "六", "七", "八", "九", "十", "十一", "十二"
    };

    private static final String[][] TIMES = {
            {"08:05", "08:50"},
            {"08:50", "09:35"},
            {"09:45", "10:30"},
            {"10:40", "11:25"},
            {"11:25", "12:10"},
            {"13:20", "14:05"},
            {"14:10", "14:55"},
            {"15:05", "15:50"},
            {"15:55", "16:40"},
            {"18:00", "18:45"},
            {"18:50", "19:35"},
            {"19:40", "20:25"}
    };

    private CoursePeriods() {
    }

    public static String formatWindow(String startTime, String endTime) {
        if (startTime == null || endTime == null) {
            return "";
        }
        Integer sp = findByStart(startTime);
        Integer ep = findByEnd(endTime);
        if (sp == null || ep == null || sp > ep) {
            return startTime + "-" + endTime;
        }
        String hm = shortHm(startTime) + "-" + shortHm(endTime);
        if (sp.equals(ep)) {
            return "第" + CN_NUMS[sp - 1] + "节课（" + hm + "）";
        }
        return "第" + CN_NUMS[sp - 1] + "节课至第" + CN_NUMS[ep - 1] + "节课（" + hm + "）";
    }

    private static Integer findByStart(String startTime) {
        for (int i = 0; i < TIMES.length; i++) {
            if (TIMES[i][0].equals(startTime)) {
                return i + 1;
            }
        }
        return null;
    }

    private static Integer findByEnd(String endTime) {
        for (int i = 0; i < TIMES.length; i++) {
            if (TIMES[i][1].equals(endTime)) {
                return i + 1;
            }
        }
        return null;
    }

    private static String shortHm(String hm) {
        int idx = hm.indexOf(':');
        if (idx <= 0) {
            return hm;
        }
        int hour = Integer.parseInt(hm.substring(0, idx));
        return hour + hm.substring(idx);
    }
}
