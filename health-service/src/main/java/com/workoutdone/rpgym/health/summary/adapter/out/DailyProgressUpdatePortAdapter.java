package com.workoutdone.rpgym.health.summary.adapter.out;

import com.workoutdone.rpgym.health.activity.application.DailyGoals;
import com.workoutdone.rpgym.health.activity.application.DailyProgressUpdatePort;
import com.workoutdone.rpgym.health.activity.application.SyncedActivity;
import com.workoutdone.rpgym.health.summary.application.DailyGoalLoader;
import com.workoutdone.rpgym.health.summary.application.HealthSummarySyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DailyProgressUpdatePortAdapter implements DailyProgressUpdatePort {

    private final HealthSummarySyncService healthSummarySyncService;
    private final DailyGoalLoader dailyGoalLoader;

    @Override
    public DailyGoals loadGoals(UUID userId, LocalDate activityDate) {
        return dailyGoalLoader.load(userId, activityDate);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void applySync(SyncedActivity syncedActivity, DailyGoals goals) {
        healthSummarySyncService.sync(syncedActivity, goals);
    }
}
