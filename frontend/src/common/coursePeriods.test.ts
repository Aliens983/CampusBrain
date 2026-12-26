import { describe, expect, it } from 'vitest'
import { COURSE_PERIODS, courseEndOptions, courseStartOptions, defaultCourseWindow, describeCourseWindow } from './coursePeriods'

describe('coursePeriods 课表节次', () => {
  it('包含杭师大 12 节课且按时间递增', () => {
    expect(COURSE_PERIODS).toHaveLength(12)
    for (let i = 1; i < COURSE_PERIODS.length; i++) {
      expect(COURSE_PERIODS[i].start >= COURSE_PERIODS[i - 1].end).toBe(true)
    }
  })

  it('锁定全部 12 节课起止时间（与 KB/CAS 三端同步）', () => {
    expect(COURSE_PERIODS.map(p => [p.start, p.end])).toEqual([
      ['08:05', '08:50'], ['08:50', '09:35'], ['09:45', '10:30'], ['10:40', '11:25'],
      ['11:25', '12:10'], ['13:20', '14:05'], ['14:10', '14:55'], ['15:05', '15:50'],
      ['15:55', '16:40'], ['18:00', '18:45'], ['18:50', '19:35'], ['19:40', '20:25'],
    ])
  })

  it('课节标签格式为 第N节课（H:mm-H:mm）', () => {
    expect(COURSE_PERIODS[0].label).toBe('第一节课（8:05-8:50）')
    expect(COURSE_PERIODS[1].label).toBe('第二节课（8:50-9:35）')
    expect(COURSE_PERIODS[9].label).toBe('第十节课（18:00-18:45）')
    expect(COURSE_PERIODS[11].label).toBe('第十二节课（19:40-20:25）')
    expect(courseStartOptions[0]).toEqual({ label: '第一节课（8:05-8:50）', value: '08:05' })
    expect(courseEndOptions[0]).toEqual({ label: '第一节课（8:05-8:50）', value: '08:50' })
  })

  it('课节区间描述与后端 HH:mm 契约兼容', () => {
    expect(describeCourseWindow('08:05', '08:50')).toBe('第一节课（8:05-8:50）')
    expect(describeCourseWindow('08:05', '09:35')).toBe('第一节课至第二节课（8:05-9:35）')
    expect(describeCourseWindow('08:05', '12:10')).toBe('第一节课至第五节课（8:05-12:10）')
    expect(describeCourseWindow('09:00', '10:00')).toBe('09:00-10:00')
    expect(describeCourseWindow('', '10:00')).toBe('')
  })

  it('默认窗口取今天尚未开始的最近一节课', () => {
    expect(defaultCourseWindow(new Date(2026, 11, 26, 7, 30))).toEqual({ start: '08:05', end: '08:50' })
    expect(defaultCourseWindow(new Date(2026, 11, 26, 9, 0))).toEqual({ start: '09:45', end: '10:30' })
    expect(defaultCourseWindow(new Date(2026, 11, 26, 21, 0))).toEqual({ start: '08:05', end: '08:50' })
  })
})
