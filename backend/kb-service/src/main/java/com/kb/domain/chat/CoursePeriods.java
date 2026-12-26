package com.kb.domain.chat;

/**
 * 杭师大标准课表节次（12 节），统一课节时间边界与展示文案
 * <p>
 * 三端同源修改清单（调作息须同步改全）：
 * 1. 前端 frontend/src/common/coursePeriods.ts
 * 2. KB com.kb.domain.chat.CoursePeriods（本类）
 * 3. CAS com.laoliu.cas.appointment.domain.service.CoursePeriods
 * <p>
 * 底层预约接口仍使用 HH:mm 字符串（与冲突重叠比较保持一致），
 * 本类只负责把课节边界时间窗转换为「第一节课（8:05-8:50）」这类人类可读描述，
 * 以及在解析用户口语「第几节课」时提供对应的 HH:mm 起止时间
 *
 * @author forever-king
 */
public final class CoursePeriods {

    /** 供 @P 注解引用的编译期常量：课节与 HH:mm 对照，便于模型把课节口语换算成精确起止时间 */
    public static final String TIME_HINT =
            "课节参考：第1节08:05-08:50，第2节08:50-09:35，第3节09:45-10:30，第4节10:40-11:25，"
                    + "第5节11:25-12:10，第6节13:20-14:05，第7节14:10-14:55，第8节15:05-15:50，"
                    + "第9节15:55-16:40，第10节18:00-18:45，第11节18:50-19:35，第12节19:40-20:25";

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

    public static String startOf(int period) {
        return TIMES[period - 1][0];
    }

    public static String endOf(int period) {
        return TIMES[period - 1][1];
    }

    /**
     * 返回第 startPeriod 节开始至第 endPeriod 节结束的 [startTime, endTime]（闭区间节次）
     * 节次不在 1..12 或起止颠倒时返回 null
     */
    public static String[] windowOf(int startPeriod, int endPeriod) {
        if (startPeriod < 1 || endPeriod > TIMES.length || startPeriod > endPeriod) {
            return null;
        }
        return new String[]{startOf(startPeriod), endOf(endPeriod)};
    }

    /**
     * 时间窗恰好对齐课节边界时输出「第一节课（8:05-8:50）」或「第一节课至第五节课（8:05-12:10）」，
     * 否则原样输出 HH:mm-HH:mm（如教师咨询固定时段 09:00-10:00）
     */
    public static String describeWindow(String startTime, String endTime) {
        if (startTime == null || endTime == null) {
            return "";
        }
        Integer sp = findByStart(startTime);
        Integer ep = findByEnd(endTime);
        String hm = shortHm(startTime) + "-" + shortHm(endTime);
        if (sp != null && ep != null && sp <= ep) {
            if (sp.equals(ep)) {
                return "第" + CN_NUMS[sp - 1] + "节课（" + hm + "）";
            }
            return "第" + CN_NUMS[sp - 1] + "节课至第" + CN_NUMS[ep - 1] + "节课（" + hm + "）";
        }
        return startTime + "-" + endTime;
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
