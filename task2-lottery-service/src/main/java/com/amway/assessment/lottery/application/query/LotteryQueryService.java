package com.amway.assessment.lottery.application.query;

import com.amway.assessment.lottery.domain.exception.ResourceNotFoundException;
import com.amway.assessment.lottery.domain.service.WeightedRandomPicker;
import com.amway.assessment.lottery.infrastructure.persistence.entity.DrawRecordEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.LotteryActivityEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.PrizeEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.UserActivityQuotaEntity;
import com.amway.assessment.lottery.infrastructure.persistence.repository.DrawRecordRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.LotteryActivityRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.PrizeRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.UserActivityQuotaRepository;
import com.amway.assessment.lottery.interfaces.dto.ActivityDetailResponse;
import com.amway.assessment.lottery.interfaces.dto.DrawRecordResponse;
import com.amway.assessment.lottery.interfaces.dto.PagedDrawRecordsResponse;
import com.amway.assessment.lottery.interfaces.dto.PrizeView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CQRS Read-Only Query Service (no write locks, lightweight DTO projection).
 */
@Service
@Transactional(readOnly = true)
public class LotteryQueryService {

        private static final int MAX_PAGE_SIZE = 100;

        private final LotteryActivityRepository activityRepository;
        private final PrizeRepository prizeRepository;
        private final UserActivityQuotaRepository quotaRepository;
        private final DrawRecordRepository drawRecordRepository;

        public LotteryQueryService(LotteryActivityRepository activityRepository,
                        PrizeRepository prizeRepository,
                        UserActivityQuotaRepository quotaRepository,
                        DrawRecordRepository drawRecordRepository) {
                this.activityRepository = activityRepository;
                this.prizeRepository = prizeRepository;
                this.quotaRepository = quotaRepository;
                this.drawRecordRepository = drawRecordRepository;
        }

        public List<ActivityDetailResponse> listActivities(String status, Long currentUserId) {
                String effectiveStatus = (status == null || status.isBlank())
                                ? LotteryActivityEntity.STATUS_ACTIVE
                                : status.trim().toUpperCase();
                return activityRepository.findByStatusOrderByIdAsc(effectiveStatus).stream()
                                .map(activity -> buildActivityDetail(activity, currentUserId))
                                .toList();
        }

        public ActivityDetailResponse getActivityDetail(Long activityId, Long currentUserId) {
                LotteryActivityEntity activity = activityRepository.findById(activityId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Lottery activity not found: " + activityId));
                return buildActivityDetail(activity, currentUserId);
        }

        public PagedDrawRecordsResponse getMyDrawRecords(Long activityId, Long currentUserId, int page, int size) {
                if (!activityRepository.existsById(activityId)) {
                        throw new ResourceNotFoundException("Lottery activity not found: " + activityId);
                }
                int safePage = Math.max(0, page);
                int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
                Page<DrawRecordEntity> result = drawRecordRepository
                                .findByActivityIdAndUserIdOrderByDrawnAtDesc(activityId, currentUserId,
                                                PageRequest.of(safePage, safeSize));
                List<DrawRecordResponse> items = result.getContent().stream()
                                .map(r -> new DrawRecordResponse(r.getId(), r.getActivityId(), r.getPrizeId(),
                                                r.getPrizeName(), r.getWin(), r.getDrawnAt()))
                                .toList();
                return new PagedDrawRecordsResponse(items, result.getNumber(), result.getSize(),
                                result.getTotalElements(), result.getTotalPages());
        }

        private ActivityDetailResponse buildActivityDetail(LotteryActivityEntity activity, Long currentUserId) {
                List<PrizeEntity> prizes = prizeRepository.findByActivityIdOrderByIdAsc(activity.getId());
                int totalWinBps = prizes.stream().mapToInt(PrizeEntity::getProbabilityBps).sum();
                int noPrizeBps = Math.max(0, WeightedRandomPicker.TOTAL_BASIS_POINTS - totalWinBps);
                int used = quotaRepository.findByActivityIdAndUserId(activity.getId(), currentUserId)
                                .map(UserActivityQuotaEntity::getUsedCount)
                                .orElse(0);
                int remaining = Math.max(0, activity.getMaxDrawsPerUser() - used);

                List<PrizeView> prizeViews = prizes.stream()
                                .map(p -> new PrizeView(p.getId(), p.getName(), p.getTotalStock(),
                                                p.getRemainingStock(), p.getProbabilityBps()))
                                .toList();

                return new ActivityDetailResponse(
                                activity.getId(),
                                activity.getName(),
                                activity.getStatus(),
                                activity.getMaxDrawsPerUser(),
                                remaining,
                                activity.getStartTime(),
                                activity.getEndTime(),
                                prizeViews,
                                noPrizeBps);
        }
}
