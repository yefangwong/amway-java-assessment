package com.amway.assessment.lottery.infrastructure.config;

import com.amway.assessment.lottery.infrastructure.persistence.entity.LotteryActivityEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.PrizeEntity;
import com.amway.assessment.lottery.infrastructure.persistence.entity.UserEntity;
import com.amway.assessment.lottery.infrastructure.persistence.repository.LotteryActivityRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.PrizeRepository;
import com.amway.assessment.lottery.infrastructure.persistence.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Seeds demo accounts and one sample 3-prize lottery activity in dev profile
 * for instant Swagger evaluation.
 */
@Component
@Profile("dev")
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final LotteryActivityRepository activityRepository;
    private final PrizeRepository prizeRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
            LotteryActivityRepository activityRepository,
            PrizeRepository prizeRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.activityRepository = activityRepository;
        this.prizeRepository = prizeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.findByUsername("admin").isEmpty()) {
            userRepository.save(new UserEntity("admin", passwordEncoder.encode("admin123"), "ADMIN"));
        }
        if (userRepository.findByUsername("user1").isEmpty()) {
            userRepository.save(new UserEntity("user1", passwordEncoder.encode("user123"), "USER"));
        }
        if (activityRepository.count() == 0) {
            Instant now = Instant.now();
            LotteryActivityEntity activity = activityRepository.save(new LotteryActivityEntity(
                    "Amway 2026 週年慶幸運轉盤",
                    LotteryActivityEntity.STATUS_ACTIVE,
                    5,
                    now.minus(1, ChronoUnit.DAYS),
                    now.plus(30, ChronoUnit.DAYS)));
            prizeRepository.saveAll(List.of(
                    new PrizeEntity(activity.getId(), "頭獎：空氣清淨機", 5, 5, 500),
                    new PrizeEntity(activity.getId(), "二獎：營養蛋白素禮盒", 20, 20, 1500),
                    new PrizeEntity(activity.getId(), "三獎：購物折價券 NT$200", 100, 100, 3000)));
            log.info("Seeded demo activity id={} with 3 prizes (50% total win rate, 50% 銘謝惠顧)", activity.getId());
        }
    }
}
