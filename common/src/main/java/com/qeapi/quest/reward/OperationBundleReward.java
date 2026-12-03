package com.qeapi.quest.reward;

import java.util.List;

// Rewards that bundle several enhance operations; lets screens treat them alike (e.g. the rotating operation icon).
public interface OperationBundleReward {
    List<EnhanceOperation> operations();
}
