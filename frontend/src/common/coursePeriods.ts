export interface CoursePeriod {
  period: number
  label: string
  start: string
  end: string
}

const CN_NUMS = ['一', '二', '三', '四', '五', '六', '七', '八', '九', '十', '十一', '十二']

/** 杭州师范大学标准作息时间表 12 节次
 * 三端同源修改清单（调作息须同步改全）：
 * 1. 前端 frontend/src/common/coursePeriods.ts
 * 2. KB com.kb.domain.chat.CoursePeriods
 * 3. CAS com.laoliu.cas.appointment.domain.service.CoursePeriods
 */
const RAW_PERIODS: Array<[string, string]> = [
  ['08:05', '08:50'],
  ['08:50', '09:35'],
  ['09:45', '10:30'],
  ['10:40', '11:25'],
  ['11:25', '12:10'],
  ['13:20', '14:05'],
  ['14:10', '14:55'],
  ['15:05', '15:50'],
  ['15:55', '16:40'],
  ['18:00', '18:45'],
  ['18:50', '19:35'],
  ['19:40', '20:25'],
]

export function shortHm(hm: string): string {
  const [h, m] = hm.split(':')
  return `${Number(h)}:${m}`
}

export function periodCnName(period: number): string {
  return `第${CN_NUMS[period - 1] ?? period}节课`
}

export const COURSE_PERIODS: CoursePeriod[] = RAW_PERIODS.map(([start, end], idx) => {
  const period = idx + 1
  return {
    period,
    start,
    end,
    label: `${periodCnName(period)}（${shortHm(start)}-${shortHm(end)}）`,
  }
})

export const courseStartOptions = COURSE_PERIODS.map(p => ({ label: p.label, value: p.start }))
export const courseEndOptions = COURSE_PERIODS.map(p => ({ label: p.label, value: p.end }))

/** 时间窗恰好落在课节边界上时返回课节文案，否则原样返回 HH:mm-HH:mm */
export function describeCourseWindow(startTime?: string, endTime?: string): string {
  if (!startTime || !endTime) return ''
  const startPeriod = COURSE_PERIODS.find(p => p.start === startTime)
  const endPeriod = COURSE_PERIODS.find(p => p.end === endTime)
  if (startPeriod && endPeriod && startPeriod.period <= endPeriod.period) {
    if (startPeriod.period === endPeriod.period) {
      return startPeriod.label
    }
    return `${periodCnName(startPeriod.period)}至${periodCnName(endPeriod.period)}（${shortHm(startTime)}-${shortHm(endTime)}）`
  }
  return `${startTime}-${endTime}`
}

/** 默认选中今天尚未开始的最近一节课，今天已下课则回退第一节课 */
export function defaultCourseWindow(now: Date = new Date()): { start: string, end: string } {
  const nowHm = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`
  const next = COURSE_PERIODS.find(p => p.start > nowHm) ?? COURSE_PERIODS[0]
  return { start: next.start, end: next.end }
}
