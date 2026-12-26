package com.kb.infrastructure.rag.rewrite;

import com.kb.domain.chat.BookingSlots;
import com.kb.domain.chat.CoursePeriods;
import lombok.extern.slf4j.Slf4j;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 预约槽位抽取器（规则驱动）
 * <p>
 * 从中文提问中抽取校区、业务分类、日期、时段等条件.
 * 之所以用规则而不是完全交给 LLM：这些条件有强约定（校区只有两个、时段是 HH:mm），
 * 规则抽取<b>确定性强、零额外 LLM 开销</b>，且在未配置 LLM Key 时依然可用.
 * LLM 负责它更擅长的部分——自然语言的指代消解与意图判断.
 *
 * @author forever-king
 */
@Slf4j
public final class BookingSlotExtractor {

    /** 时段区间：9-10点 / 9:00-10:00 / 09:00~10:00 / 9点到10点 */
    private static final Pattern TIME_RANGE = Pattern.compile(
            "(\\d{1,2})\\s*[:：点时]?\\s*(\\d{2})?\\s*[-~—到至]\\s*(\\d{1,2})\\s*[:：点时]?\\s*(\\d{2})?\\s*点?");

    /** 单个时点：9点 / 09:30 / 9时30 */
    private static final Pattern TIME_POINT = Pattern.compile(
            "(\\d{1,2})\\s*[:：点时]\\s*(\\d{2})?");

    private static final Pattern DATE_FULL = Pattern.compile(
            "(\\d{4})\\s*[-/年]\\s*(\\d{1,2})\\s*[-/月]\\s*(\\d{1,2})");

    private static final Pattern DATE_SHORT = Pattern.compile(
            "(?<!\\d)(\\d{1,2})\\s*[月/]\\s*(\\d{1,2})\\s*[日号]?");

    /** 裸日期：只有"日/号"没有月份，如"26号""3日"（必须排在 DATE_SHORT 之后匹配） */
    private static final Pattern DATE_DAY_ONLY = Pattern.compile(
            "(?<!\\d)(\\d{1,2})\\s*[日号](?![\\d])");

    private static final Pattern WEEKDAY = Pattern.compile(
            "(下{0,1})\\s*(?:周|星期|礼拜)\\s*([一二三四五六日天1-7])");

    private static final String PERIOD_NUM_TOKEN = "(1[0-2]|[1-9]|十[一二]?|[一二三四五六七八九])";

    /** 课节区间：第1-2节 / 第1节到第2节 / 第一节课到第二节课 */
    private static final Pattern PERIOD_RANGE = Pattern.compile(
            "第\\s*" + PERIOD_NUM_TOKEN + "\\s*(?:节(?:课)?\\s*)?(?:到|至|和|[-~—–、，,])\\s*(?:第\\s*)?"
                    + PERIOD_NUM_TOKEN + "\\s*节(?:课)?");

    /** 单节课节：第1节 / 第3节课 / 第三节 */
    private static final Pattern PERIOD_SINGLE = Pattern.compile(
            "第\\s*" + PERIOD_NUM_TOKEN + "\\s*节(?:课)?");

    private BookingSlotExtractor() {
    }

    /**
     * 从用户提问中抽取预约条件
     */
    public static BookingSlots extract(String text) {
        return extract(text, LocalDate.now());
    }

    static BookingSlots extract(String text, LocalDate today) {
        BookingSlots slots = new BookingSlots();
        if (text == null || text.isBlank()) {
            return slots;
        }
        String q = text.toLowerCase(Locale.ROOT);

        slots.setCampus(extractCampus(q));
        slots.setCategory(extractCategory(q));

        // 先抽日期并把命中片段从文本中剔除：
        // 否则"2026-09-12"里的数字会被时段正则误当成"20:26-09"这样的伪时段
        String[] dateAndRest = extractDateAndRest(q, today);
        slots.setDate(dateAndRest[0]);
        String rest = dateAndRest[1];

        String[] window = extractTimeWindow(rest);
        slots.setStartTime(window[0]);
        slots.setEndTime(window[1]);

        return slots;
    }

    // ==================== 校区 ====================

    private static String extractCampus(String q) {
        if (q.contains("下沙") || q.contains("xs校区")) {
            return "xs";
        }
        if (q.contains("仓前") || q.contains("cq校区")) {
            return "cq";
        }
        return null;
    }

    // ==================== 业务分类 ====================

    private static String extractCategory(String q) {
        // 注意顺序：先判更具体的词，避免"咨询师"被"咨询"抢先
        if (containsAny(q, "教师咨询", "咨询师", "老师", "教师", "辅导", "心理咨询")) {
            return "teacher";
        }
        if (containsAny(q, "设备", "借用", "器材", "投影", "借用")) {
            return "equipment";
        }
        if (containsAny(q, "教室", "自习室", "会议室", "场地", "空间")) {
            return "space";
        }
        if (containsAny(q, "活动", "报名", "讲座", "比赛")) {
            return "activity";
        }
        // 兜底：单独的"咨询"也算教师咨询
        if (q.contains("咨询")) {
            return "teacher";
        }
        return null;
    }

    // ==================== 日期 ====================

    /**
     * 选定日期并把所有日期形态片段从文本中剔除.
     *
     * @return [日期 yyyy-MM-dd（可为 null）, 剔除日期后的剩余文本]
     */
    private static String[] extractDateAndRest(String q, LocalDate today) {
        String date = null;

        // 1. 相对日期（顺序敏感："大后天"必须先于"后天"匹配）
        String[][] relatives = {
                {"大后天", today.plusDays(3).toString()},
                {"后天", today.plusDays(2).toString()},
                {"明天", today.plusDays(1).toString()},
                {"明日", today.plusDays(1).toString()},
                {"今天", today.toString()},
                {"今日", today.toString()},
                {"当天", today.toString()},
        };
        for (String[] kv : relatives) {
            if (q.contains(kv[0])) {
                date = kv[1];
                break;
            }
        }

        // 2. 星期
        if (date == null) {
            Matcher weekday = WEEKDAY.matcher(q);
            if (weekday.find()) {
                boolean nextWeek = "下".equals(weekday.group(1));
                DayOfWeek target = toDayOfWeek(weekday.group(2));
                if (target != null) {
                    LocalDate candidate = today.with(DayOfWeek.MONDAY).plusDays(target.getValue() - 1);
                    if (nextWeek || candidate.isBefore(today)) {
                        candidate = candidate.plusWeeks(1);
                    }
                    date = candidate.toString();
                }
            }
        }

        // 3. 完整日期
        if (date == null) {
            Matcher full = DATE_FULL.matcher(q);
            if (full.find()) {
                date = String.format("%s-%02d-%02d",
                        full.group(1), Integer.parseInt(full.group(2)), Integer.parseInt(full.group(3)));
            }
        }

        // 4. 月/日
        if (date == null) {
            Matcher shortDate = DATE_SHORT.matcher(q);
            if (shortDate.find()) {
                int month = Integer.parseInt(shortDate.group(1));
                int day = Integer.parseInt(shortDate.group(2));
                if (month >= 1 && month <= 12 && day >= 1 && day <= 31) {
                    LocalDate candidate = LocalDate.of(today.getYear(), month, day);
                    if (candidate.isBefore(today)) {
                        candidate = candidate.plusYears(1);
                    }
                    date = candidate.toString();
                }
            }
        }

        // 5. 裸"N号/N日"：本月该日（含今天），已过或本月无此日顺延下月
        if (date == null) {
            Matcher dayOnly = DATE_DAY_ONLY.matcher(q);
            if (dayOnly.find()) {
                LocalDate candidate = resolveDayOnly(today, Integer.parseInt(dayOnly.group(1)));
                if (candidate != null) {
                    date = candidate.toString();
                }
            }
        }

        // 关键：无论日期由哪一级确定，都把句中所有日期形态剔除干净.
        // 真实故障（2026-10-02）：同句出现"星期五"+"2026-10-02"时，旧逻辑在星期分支
        // 直接返回，完整日期残留，被时段正则误吃成 20:26-10:00（20+26 - 10）.
        return new String[]{date, stripDateFragments(q)};
    }

    /** 剔除全部日期形态片段（相对词/星期/完整日期/月日/裸日），供时段抽取使用 */
    private static String stripDateFragments(String q) {
        String rest = q;
        for (String word : List.of("大后天", "后天", "明天", "明日", "今天", "今日", "当天")) {
            rest = rest.replace(word, " ");
        }
        rest = WEEKDAY.matcher(rest).replaceAll(" ");
        rest = DATE_FULL.matcher(rest).replaceAll(" ");
        rest = DATE_SHORT.matcher(rest).replaceAll(" ");
        rest = DATE_DAY_ONLY.matcher(rest).replaceAll(" ");
        return rest;
    }

    /** 裸"N号/N日"解析：本月有该日取本月（含今天），本月该日已过或本月无此日则取下月 */
    private static LocalDate resolveDayOnly(LocalDate today, int day) {
        if (day <= today.lengthOfMonth()) {
            LocalDate candidate = today.withDayOfMonth(day);
            return candidate.isBefore(today) ? candidate.plusMonths(1) : candidate;
        }
        // 本月没有这一天（如 2 月说"31号"）：下月有则取下月，否则放弃避免抛 DateTimeException
        LocalDate nextMonth = today.plusMonths(1);
        return day <= nextMonth.lengthOfMonth() ? nextMonth.withDayOfMonth(day) : null;
    }

    // ==================== 时段 ====================

    /**
     * 返回 [startTime, endTime]，无法识别时元素为 null
     */
    private static String[] extractTimeWindow(String q) {
        // 课节优先于通用时间区间：否则「第1-2节」里的 1-2 会被 TIME_RANGE 误吃成 01:00-02:00
        Matcher periodRange = PERIOD_RANGE.matcher(q);
        if (periodRange.find()) {
            Integer sp = parsePeriodNum(periodRange.group(1));
            Integer ep = parsePeriodNum(periodRange.group(2));
            if (sp != null && ep != null && sp <= ep) {
                String[] window = CoursePeriods.windowOf(sp, ep);
                if (window != null) {
                    return window;
                }
            }
            // 课节区间形态已明确但节次无效（越界或起止颠倒）：不再落入通用时间正则误吃数字
            return new String[]{null, null};
        }

        Matcher periodSingle = PERIOD_SINGLE.matcher(q);
        if (periodSingle.find()) {
            Integer p = parsePeriodNum(periodSingle.group(1));
            if (p != null) {
                String[] window = CoursePeriods.windowOf(p, p);
                if (window != null) {
                    return window;
                }
            }
        }

        Matcher range = TIME_RANGE.matcher(q);
        if (range.find()) {
            String start = normalizeTime(range.group(1), range.group(2), false);
            String end = normalizeTime(range.group(3), range.group(4), false);
            // "9-10点" 这类省略分钟 + 无上午/下午修饰时，按上午/下午推断
            start = applyPeriod(start, q);
            end = applyPeriod(end, q);
            return new String[]{start, end};
        }

        Matcher point = TIME_POINT.matcher(q);
        if (point.find()) {
            String start = normalizeTime(point.group(1), point.group(2), false);
            start = applyPeriod(start, q);
            return new String[]{start, plusOneHour(start)};
        }

        // 只有时段词（上午/下午/晚上）
        String[] period = periodWindow(q);
        if (period != null) {
            return period;
        }
        return new String[]{null, null};
    }

    /** 把 12 小时制的小时数按"上午/下午/晚上"修正为 24 小时制 */
    private static String applyPeriod(String time, String q) {
        if (time == null) {
            return null;
        }
        int hour = Integer.parseInt(time.substring(0, 2));
        if (hour >= 12) {
            return time;
        }
        if (q.contains("下午") || q.contains("中午")) {
            return String.format("%02d:%s", hour + 12, time.substring(3));
        }
        if (q.contains("晚上") || q.contains("傍晚")) {
            return String.format("%02d:%s", hour + 12, time.substring(3));
        }
        return time;
    }

    private static String[] periodWindow(String q) {
        // 时段词对齐课表上课边界（上午第1-5节、下午第6-9节、晚上第10-12节），避免混入午休或放学后时段
        if (q.contains("上午") || q.contains("早上") || q.contains("早晨")) {
            return CoursePeriods.windowOf(1, 5);
        }
        if (q.contains("中午")) {
            return new String[]{"11:00", "13:00"};
        }
        if (q.contains("下午")) {
            return CoursePeriods.windowOf(6, 9);
        }
        if (q.contains("晚上") || q.contains("傍晚")) {
            return CoursePeriods.windowOf(10, 12);
        }
        return null;
    }

    private static Integer parsePeriodNum(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        if (token.chars().allMatch(Character::isDigit)) {
            int n = Integer.parseInt(token);
            return (n >= 1 && n <= 12) ? n : null;
        }
        return switch (token) {
            case "一" -> 1;
            case "二" -> 2;
            case "三" -> 3;
            case "四" -> 4;
            case "五" -> 5;
            case "六" -> 6;
            case "七" -> 7;
            case "八" -> 8;
            case "九" -> 9;
            case "十" -> 10;
            case "十一" -> 11;
            case "十二" -> 12;
            default -> null;
        };
    }

    private static String normalizeTime(String hour, String minute, boolean pad) {
        int h = Integer.parseInt(hour);
        if (h < 0 || h > 23) {
            return null;
        }
        int m = (minute == null || minute.isBlank()) ? 0 : Integer.parseInt(minute);
        return String.format("%02d:%02d", h, m);
    }

    private static String plusOneHour(String time) {
        if (time == null) {
            return null;
        }
        int h = Integer.parseInt(time.substring(0, 2));
        int m = Integer.parseInt(time.substring(3));
        h = (h + 1) % 24;
        return String.format("%02d:%02d", h, m);
    }

    private static DayOfWeek toDayOfWeek(String token) {
        return switch (token) {
            case "一", "1" -> DayOfWeek.MONDAY;
            case "二", "2" -> DayOfWeek.TUESDAY;
            case "三", "3" -> DayOfWeek.WEDNESDAY;
            case "四", "4" -> DayOfWeek.THURSDAY;
            case "五", "5" -> DayOfWeek.FRIDAY;
            case "六", "6" -> DayOfWeek.SATURDAY;
            case "日", "天", "7" -> DayOfWeek.SUNDAY;
            default -> null;
        };
    }

    private static boolean containsAny(String q, String... keywords) {
        for (String k : keywords) {
            if (q.contains(k)) {
                return true;
            }
        }
        return false;
    }
}
