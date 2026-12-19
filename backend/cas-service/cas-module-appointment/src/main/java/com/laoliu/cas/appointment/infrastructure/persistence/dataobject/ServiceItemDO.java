package com.laoliu.cas.appointment.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.laoliu.cas.appointment.domain.entity.ServiceItem;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
/**
 * 服务数据对象 - 用于 MyBatis-Plus ORM
 * 
 * @author forever-king
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@TableName("services")
public class ServiceItemDO {

    @TableId(type = IdType.AUTO)
    private Long serviceId;

    /** 服务名称 */
    private String serviceName;

    /** 服务描述 */
    private String serviceDescribe;

    /** 服务状态（0-禁用，1-启用） */
    private Integer serviceState;

    /** 可预约容量（-1=不限） */
    private Integer capacity;

    /** 已预约数 */
    private Integer bookedCount;

    /** 活动/通用服务完结日期（无时段预约自动完结依据；null=长期有效） */
    private LocalDate endDate;

    /** 业务分类ID（代码级外键 → service_category.id） */
    private Long categoryId;

    /** 校区: cq仓前 / xs下沙 */
    private String campus;

    /** 服务封面图URL */
    private String imageUrl;

    public ServiceItem toEntity() {
        return ServiceItem.builder()
                .serviceId(serviceId).serviceName(serviceName)
                .serviceDescribe(serviceDescribe).serviceState(serviceState)
                .capacity(capacity).bookedCount(bookedCount).endDate(endDate)
                .categoryId(categoryId).campus(campus).imageUrl(imageUrl)
                .build();
    }

    public static ServiceItemDO fromEntity(ServiceItem entity) {
        if (entity == null) return null;
        return ServiceItemDO.builder()
                .serviceId(entity.getServiceId()).serviceName(entity.getServiceName())
                .serviceDescribe(entity.getServiceDescribe()).serviceState(entity.getServiceState())
                .capacity(entity.getCapacity()).bookedCount(entity.getBookedCount()).endDate(entity.getEndDate())
                .categoryId(entity.getCategoryId()).campus(entity.getCampus()).imageUrl(entity.getImageUrl())
                .build();
    }
}
