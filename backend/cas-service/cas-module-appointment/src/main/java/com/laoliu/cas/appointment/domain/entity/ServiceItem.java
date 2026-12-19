package com.laoliu.cas.appointment.domain.entity;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 服务领域实体
 * 纯净，不依赖任何框架注解
 *
 * @author forever-king
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode()
@ToString
@Builder
public class ServiceItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 服务ID */
    private Long serviceId;
    /** 服务名称 */
    private String serviceName;
    /** 服务描述 */
    private String serviceDescribe;
    /** 服务状态 */
    private Integer serviceState;
    /** 可预约容量（-1=不限） */
    private Integer capacity;
    /** 已预约数 */
    private Integer bookedCount;

    /**
     * 活动/通用服务完结日期（无时段预约的自动完结依据）.
     * 早于该日期的次日，其已通过预约由定时任务自动置为完成；null=长期有效，不自动完结.
     */
    private LocalDate endDate;

    /** 业务分类ID（代码级外键 → service_category.id） */
    private Long categoryId;

    /** 业务分类编码（冗余展示/判断用，读取时按 categoryId 从 service_category 回填） */
    private String categoryCode;

    /** 业务分类中文名（读取时按 categoryId 从 service_category 回填） */
    private String categoryName;

    /** 校区: cq仓前 / xs下沙 */
    private String campus;

    /** 服务封面图URL */
    private String imageUrl;

    /**
     * 领域行为：检查服务是否可用
     */
    public boolean isAvailable() {
        return Objects.equals(this.serviceState, 1);
    }

    /**
     * 领域行为：是否还有剩余容量（-1=不限，否则已预约数 < 容量）
     */
    public boolean hasCapacity() {
        if (capacity == null || capacity == -1) {
            return true;
        }
        return bookedCount == null || bookedCount < capacity;
    }

    /**
     * 领域行为：禁用服务
     */
    public void disable() {
        this.serviceState = 0;
    }

    /**
     * 领域行为：启用服务
     */
    public void enable() {
        this.serviceState = 1;
    }
}
