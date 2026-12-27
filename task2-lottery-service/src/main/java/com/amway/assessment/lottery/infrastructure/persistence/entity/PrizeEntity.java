package com.amway.assessment.lottery.infrastructure.persistence.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "prizes")
public class PrizeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "activity_id", nullable = false)
    private Long activityId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "total_stock", nullable = false)
    private Integer totalStock;

    @Column(name = "remaining_stock", nullable = false)
    private Integer remainingStock;

    @Column(name = "probability_bps", nullable = false)
    private Integer probabilityBps;

    @Version
    private Long version;

    protected PrizeEntity() {
    }

    public PrizeEntity(Long activityId, String name, Integer totalStock, Integer remainingStock,
            Integer probabilityBps) {
        this.activityId = activityId;
        this.name = name;
        this.totalStock = totalStock;
        this.remainingStock = remainingStock;
        this.probabilityBps = probabilityBps;
    }

    public Long getId() {
        return id;
    }

    public Long getActivityId() {
        return activityId;
    }

    public String getName() {
        return name;
    }

    public Integer getTotalStock() {
        return totalStock;
    }

    public Integer getRemainingStock() {
        return remainingStock;
    }

    public Integer getProbabilityBps() {
        return probabilityBps;
    }

    public Long getVersion() {
        return version;
    }
}
