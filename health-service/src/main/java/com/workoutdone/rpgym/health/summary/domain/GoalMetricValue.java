package com.workoutdone.rpgym.health.summary.domain;

import com.workoutdone.rpgym.common.exception.BaseException;

import java.math.BigDecimal;
import java.math.RoundingMode;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode
@Embeddable
public class GoalMetricValue {

    protected GoalMetricValue() {
    }

    @Column(name = "target_value", nullable = false, precision = 10, scale = 2)
    private BigDecimal targetValue;

    @Column(name = "achieved_value", nullable = false, precision = 10, scale = 2)
    private BigDecimal achievedValue;

    @Column(name = "unit", nullable = false, length = 10)
    private String unit;

    @Column(name = "shortage_value", nullable = false, precision = 10, scale = 2)
    private BigDecimal shortageValue;

    @Column(name = "is_achieved", nullable = false)
    private boolean achieved;

    private GoalMetricValue(BigDecimal targetValue, BigDecimal achievedValue, String unit) {
        this.targetValue = targetValue;
        this.achievedValue = achievedValue;
        this.unit = unit;
        this.shortageValue = targetValue.subtract(achievedValue).max(BigDecimal.ZERO);
        this.achieved = achievedValue.compareTo(targetValue) >= 0;
    }

    public static GoalMetricValue of(BigDecimal targetValue, BigDecimal achievedValue, MetricType metricType) {
        validateNotNegative(targetValue);
        validateNotNegative(achievedValue);
        return new GoalMetricValue(targetValue, achievedValue, metricType.getUnit());
    }

    private static void validateNotNegative(BigDecimal value) {
        if (value == null || value.signum() < 0) {
            throw new BaseException(SummaryErrorCode.INVALID_GOAL_METRIC_VALUE);
        }
    }

    public BigDecimal getShortageValue() {
        return shortageValue;
    }

    public BigDecimal getTargetValue() {
        return targetValue;
    }

    public BigDecimal getAchievedValue() {
        return achievedValue;
    }

    public String getUnit() {
        return unit;
    }

    /**
     * 달성률(%). 0~100 정수로, 소수점은 버린다.
     * 반올림하면 99.6%가 100으로 보여 달성 여부(isAchieved)와 어긋난다.
     * 목표가 0이면 이미 달성한 것으로 보고 100을 준다.
     */
    public int getAchievementRate() {
        if (achieved) {
            return 100;
        }
        return achievedValue.multiply(BigDecimal.valueOf(100))
                .divide(targetValue, 0, RoundingMode.DOWN)
                .intValue();
    }

    public boolean isAchieved() {
        return achieved;
    }

    public GoalMetricValue withAchieved(BigDecimal newAchievedValue) {
        validateNotNegative(newAchievedValue);
        return new GoalMetricValue(this.targetValue, newAchievedValue, this.unit);
    }
}