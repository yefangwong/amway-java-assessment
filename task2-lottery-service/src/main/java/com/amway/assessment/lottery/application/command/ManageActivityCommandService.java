package com.amway.assessment.lottery.application.command;

import com.amway.assessment.lottery.domain.exception.InvalidConfigException;
import com.amway.assessment.lottery.domain.exception.ResourceNotFoundException;
import com.amway.assessment.lottery.domain.service.WeightedRandomPicker;
import com.amway.assessment.lottery.infrastructure.persistence.entity.LotteryActivityEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.PrizeEntity;
import com.amway.assessment.lottery.infrastructure.persistence.repository.LotteryActivityRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.PrizeRepository;
import com.amway.assessment.lottery.interfaces.dto.ActivityDetailResponse;
import com.amway.assessment.lottery.interfaces.dto.CreateActivityRequest;
import com.amway.assessment.lottery.interfaces.dto.PrizeConfigItem;
import com.amway.assessment.lottery.interfaces.dto.PrizeView;
import com.amway.assessment.lottery.interfaces.dto.UpdatePrizesRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CQRS Command Service for ADMIN dynamic creation and configuration of lottery
 * activities and prizes.
 */
@Service
public class ManageActivityCommandService {

    private final LotteryActivityRepository activityRepository;
    private final PrizeRepository prizeRepository;

    public ManageActivityCommandService(LotteryActivityRepository activityRepository,
            PrizeRepository prizeRepository) {
        this.activityRepository = activityRepository;
        this.prizeRepository = prizeRepository;
    }

    @Transactional
    public ActivityDetailResponse createActivity(CreateActivityRequest request) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new InvalidConfigException("endTime must be strictly after startTime.");
        }
        List<Integer> bpsList = request.prizes().stream().map(PrizeConfigItem::probabilityBps).toList();
        int noPrizeBps = WeightedRandomPicker.calculateNoPrizeBps(bpsList);

        LotteryActivityEntity activity = activityRepository.save(new LotteryActivityEntity(
                request.name().trim(),
                LotteryActivityEntity.STATUS_ACTIVE,
                request.maxDrawsPerUser(),
                request.startTime(),
                request.endTime()));

        List<PrizeEntity> savedPrizes = savePrizes(activity.getId(), request.prizes());
        return toDetailResponse(activity, savedPrizes, noPrizeBps);
    }

    @Transactional
    public ActivityDetailResponse updatePrizes(Long activityId, UpdatePrizesRequest request) {
        LotteryActivityEntity activity = activityRepository.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Lottery activity not found: " + activityId));

        List<Integer> bpsList = request.prizes().stream().map(PrizeConfigItem::probabilityBps).toList();
        int noPrizeBps = WeightedRandomPicker.calculateNoPrizeBps(bpsList);

        prizeRepository.deleteByActivityId(activityId);
        prizeRepository.flush();
        List<PrizeEntity> savedPrizes = savePrizes(activityId, request.prizes());
        return toDetailResponse(activity, savedPrizes, noPrizeBps);
    }

    private List<PrizeEntity> savePrizes(Long activityId, List<PrizeConfigItem> items) {
        List<PrizeEntity> entities = items.stream()
                .map(item -> new PrizeEntity(
                        activityId,
                        item.name().trim(),
                        item.stock(),
                        item.stock(),
                        item.probabilityBps()))
                .toList();
        return prizeRepository.saveAll(entities);
    }

    private ActivityDetailResponse toDetailResponse(LotteryActivityEntity activity,
            List<PrizeEntity> prizes,
            int noPrizeBps) {
        List<PrizeView> prizeViews = prizes.stream()
                .map(p -> new PrizeView(p.getId(), p.getName(), p.getTotalStock(), p.getRemainingStock(),
                        p.getProbabilityBps()))
                .toList();
        return new ActivityDetailResponse(
                activity.getId(),
                activity.getName(),
                activity.getStatus(),
                activity.getMaxDrawsPerUser(),
                activity.getMaxDrawsPerUser(),
                activity.getStartTime(),
                activity.getEndTime(),
                prizeViews,
                noPrizeBps);
    }
}
