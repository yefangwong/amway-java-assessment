package com.amway.assessment.lottery.application.command;

import com.amway.assessment.lottery.domain.exception.DrawLimitExceededException;
import com.amway.assessment.lottery.infrastructure.persistence.entity.LotteryActivityEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.PrizeEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.UserActivityQuotaEntity;
import com.amway.assessment.lottery.infrastructure.persistence.repository.LotteryActivityRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.PrizeRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.UserActivityQuotaRepository;
import com.amway.assessment.lottery.interfaces.dto.DrawResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class LotteryConcurrencyIntegrationTest {

    @Autowired
    private DrawLotteryCommandService drawCommandService;

    @Autowired
    private LotteryActivityRepository activityRepository;

    @Autowired
    private PrizeRepository prizeRepository;

    @Autowired
    private UserActivityQuotaRepository quotaRepository;

    @Test
    @DisplayName("50 concurrent users competing for 3 guaranteed-probability prizes: zero overselling")
    void shouldNeverOversellPrizeUnderHighConcurrency() throws Exception {
        Instant now = Instant.now();
        LotteryActivityEntity activity = activityRepository.save(new LotteryActivityEntity(
                "Concurrency Anti-Oversell Test",
                LotteryActivityEntity.STATUS_ACTIVE,
                1,
                now.minus(1, ChronoUnit.HOURS),
                now.plus(1, ChronoUnit.HOURS)
        ));
        PrizeEntity prize = prizeRepository.save(new PrizeEntity(
                activity.getId(), "Limited Gold Prize", 3, 3, 10_000));

        int threadCount = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger totalWins = new AtomicInteger(0);
        AtomicInteger totalFallbacks = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 1; i <= threadCount; i++) {
            final long userId = 10_000L + i;
            futures.add(pool.submit(() -> {
                try {
                    startGate.await();
                    DrawResponse response = drawCommandService.execute(userId, activity.getId(), 1, null);
                    if (Boolean.TRUE.equals(response.results().get(0).win())) {
                        totalWins.incrementAndGet();
                    } else {
                        totalFallbacks.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }

        startGate.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        PrizeEntity updatedPrize = prizeRepository.findById(prize.getId()).orElseThrow();
        assertEquals(3, totalWins.get(), "Exactly 3 winners should be awarded");
        assertEquals(47, totalFallbacks.get(), "Remaining 47 draws must fall back to 銘謝惠顧");
        assertEquals(0, updatedPrize.getRemainingStock(), "Stock must never drop below zero");
    }

    @Test
    @DisplayName("20 concurrent requests from the same user with maxDrawsPerUser=3: never exceeds limit")
    void shouldNeverExceedPerUserQuotaUnderHighConcurrency() throws Exception {
        Instant now = Instant.now();
        LotteryActivityEntity activity = activityRepository.save(new LotteryActivityEntity(
                "Per-User Quota Race Test",
                LotteryActivityEntity.STATUS_ACTIVE,
                3,
                now.minus(1, ChronoUnit.HOURS),
                now.plus(1, ChronoUnit.HOURS)
        ));
        prizeRepository.save(new PrizeEntity(activity.getId(), "Coupon", 100, 100, 5000));

        long singleUserId = 99_999L;
        int threadCount = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger(0);
        AtomicInteger rejected = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(pool.submit(() -> {
                try {
                    startGate.await();
                    drawCommandService.execute(singleUserId, activity.getId(), 1, null);
                    succeeded.incrementAndGet();
                } catch (DrawLimitExceededException ex) {
                    rejected.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }

        startGate.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        UserActivityQuotaEntity quota = quotaRepository
                .findByActivityIdAndUserId(activity.getId(), singleUserId).orElseThrow();
        assertEquals(3, succeeded.get());
        assertEquals(17, rejected.get());
        assertEquals(3, quota.getUsedCount());
    }

    @Test
    @DisplayName("Idempotency-Key prevents double-draw and multi-draw handles mid-loop stock depletion")
    void shouldEnforceIdempotencyAndMultiDrawDepletion() {
        Instant now = Instant.now();
        LotteryActivityEntity activity = activityRepository.save(new LotteryActivityEntity(
                "Idempotency & Multi-Draw Test",
                LotteryActivityEntity.STATUS_ACTIVE,
                5,
                now.minus(1, ChronoUnit.HOURS),
                now.plus(1, ChronoUnit.HOURS)
        ));
        PrizeEntity prize = prizeRepository.save(new PrizeEntity(
                activity.getId(), "Limited Gift", 2, 2, 10_000));

        long userId = 88_888L;
        DrawResponse first = drawCommandService.execute(userId, activity.getId(), 4, "req-idem-001");
        assertEquals(4, first.results().size());
        assertEquals(1, first.remainingDraws());
        assertEquals(Boolean.FALSE, first.idempotentReplay());
        long wins = first.results().stream().filter(r -> Boolean.TRUE.equals(r.win())).count();
        assertEquals(2, wins, "Multi-draw must stop awarding once stock hits 0");

        // Replay with identical Idempotency-Key returns same result without deducting remaining draw
        DrawResponse replay = drawCommandService.execute(userId, activity.getId(), 4, "req-idem-001");
        assertEquals(Boolean.TRUE, replay.idempotentReplay());
        assertEquals(first.results(), replay.results());
        assertEquals(1, replay.remainingDraws());
        assertEquals(0, prizeRepository.findById(prize.getId()).orElseThrow().getRemainingStock());
    }

    @Test
    @DisplayName("Drawing on a non-existent activity throws 404 without creating orphan quota rows")
    void shouldNotCreateOrphanQuotaForNonExistentActivity() {
        long missingActivityId = 999_999L;
        long userId = 77_777L;

        assertThrows(com.amway.assessment.lottery.domain.exception.ResourceNotFoundException.class,
                () -> drawCommandService.execute(userId, missingActivityId, 1, "orphan-check-key"));
        assertTrue(quotaRepository.findByActivityIdAndUserId(missingActivityId, userId).isEmpty(),
                "No quota row should be created for a non-existent activity");
    }

    @Test
    @DisplayName("10 concurrent double-click requests with identical Idempotency-Key execute only once")
    void shouldSerializeConcurrentSameIdempotencyKeyRequests() throws Exception {
        Instant now = Instant.now();
        LotteryActivityEntity activity = activityRepository.save(new LotteryActivityEntity(
                "Concurrent Idempotency Race Test",
                LotteryActivityEntity.STATUS_ACTIVE,
                5,
                now.minus(1, ChronoUnit.HOURS),
                now.plus(1, ChronoUnit.HOURS)
        ));
        prizeRepository.save(new PrizeEntity(activity.getId(), "Voucher", 10, 10, 10_000));

        long userId = 66_666L;
        String sharedKey = "double-click-race-key-001";
        int threadCount = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<DrawResponse>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(pool.submit(() -> {
                startGate.await();
                return drawCommandService.execute(userId, activity.getId(), 1, sharedKey);
            }));
        }

        startGate.countDown();
        int freshCount = 0;
        int replayCount = 0;
        for (Future<DrawResponse> f : futures) {
            DrawResponse res = f.get(15, TimeUnit.SECONDS);
            assertEquals(1, res.results().size());
            assertEquals(4, res.remainingDraws());
            if (Boolean.TRUE.equals(res.idempotentReplay())) {
                replayCount++;
            } else {
                freshCount++;
            }
        }
        pool.shutdown();

        UserActivityQuotaEntity quota = quotaRepository
                .findByActivityIdAndUserId(activity.getId(), userId).orElseThrow();
        assertEquals(1, freshCount, "Exactly 1 request should execute freshly");
        assertEquals(9, replayCount, "Remaining 9 concurrent duplicates must replay cached result");
        assertEquals(1, quota.getUsedCount(), "Quota must be decremented exactly once");
    }
}
