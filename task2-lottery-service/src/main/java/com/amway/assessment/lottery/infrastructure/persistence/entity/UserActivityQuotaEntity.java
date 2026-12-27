package com.amway.assessment.lottery.infrastructure.persistence.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "user_activity_quotas", uniqueConstraints = @UniqueConstraint(name = "uk_quota_activity_user", columnNames = {
        "activity_id", "user_id" }))
public class UserActivityQuotaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "activity_id", nullable = false)
    private Long activityId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "used_count", nullable = false)
    private Integer usedCount;

    protected UserActivityQuotaEntity() {
    }

    public UserActivityQuotaEntity(Long activityId, Long userId, Integer usedCount) {
        this.activityId = activityId;
        this.userId = userId;
        this.usedCount = usedCount;
    }

    public Long getId() {
        return id;
    }

    public Long getActivityId() {
        return activityId;
    }

    public Long getUserId() {
        return userId;
    }

    public Integer getUsedCount() {
        return usedCount;
    }
}
