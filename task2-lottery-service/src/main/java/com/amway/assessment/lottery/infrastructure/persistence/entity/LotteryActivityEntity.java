package com.amway.assessment.lottery.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "lottery_activities")
public class LotteryActivityEntity {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "max_draws_per_user", nullable = false)
    private Integer maxDrawsPerUser;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    @Version
    private Long version;

    protected LotteryActivityEntity() {
    }

    public LotteryActivityEntity(String name, String status, Integer maxDrawsPerUser, Instant startTime,
            Instant endTime) {
        this.name = name;
        this.status = status;
        this.maxDrawsPerUser = maxDrawsPerUser;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getStatus() {
        return status;
    }

    public Integer getMaxDrawsPerUser() {
        return maxDrawsPerUser;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public Long getVersion() {
        return version;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
