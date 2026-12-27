package com.amway.assessment.lottery.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "draw_records", indexes = {
        @Index(name = "idx_draw_records_activity_user", columnList = "activity_id, user_id"),
        @Index(name = "idx_draw_records_idempotency", columnList = "activity_id, user_id, idempotency_key")
})
public class DrawRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "activity_id", nullable = false)
    private Long activityId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "prize_id")
    private Long prizeId;

    @Column(name = "prize_name", nullable = false, length = 120)
    private String prizeName;

    @Column(name = "is_win", nullable = false)
    private Boolean win;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "drawn_at", nullable = false, updatable = false)
    private Instant drawnAt;

    protected DrawRecordEntity() {
    }

    public DrawRecordEntity(Long activityId, Long userId, Long prizeId, String prizeName,
            Boolean win, String idempotencyKey) {
        this.activityId = activityId;
        this.userId = userId;
        this.prizeId = prizeId;
        this.prizeName = prizeName;
        this.win = win;
        this.idempotencyKey = idempotencyKey;
        this.drawnAt = Instant.now();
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

    public Long getPrizeId() {
        return prizeId;
    }

    public String getPrizeName() {
        return prizeName;
    }

    public Boolean getWin() {
        return win;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getDrawnAt() {
        return drawnAt;
    }
}
