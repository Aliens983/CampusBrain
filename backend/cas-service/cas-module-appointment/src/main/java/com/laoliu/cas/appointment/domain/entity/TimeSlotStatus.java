package com.laoliu.cas.appointment.domain.entity;

/**
 * 持久化的时段状态. 预约流程继续使用原有的布尔契约.
 *
 * @author forever-king
 */
public enum TimeSlotStatus {
    SCHEDULED(1),
    OCCUPIED(0),
    CANCELLED(-1);

    private final int code;

    TimeSlotStatus(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
