package com.qeapi.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.data.MarkerTextureOverrides;
import com.qeapi.quest.condition.QuestCondition;
import com.qeapi.quest.requirement.QuestRequirement;
import com.qeapi.quest.reward.EntityAwareReward;
import com.qeapi.quest.reward.QuestReward;
import com.qeapi.quest.reward.RewardChoicePool;
import com.qeapi.quest.reward.RewardEntry;
import com.qeapi.quest.reward.TargetItemReward;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.util.EntityNameResolver;
import com.qeapi.util.TextMutator;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public record Quest(
        ResourceLocation id,
        int tier,
        Optional<String> requiredMod,
        Optional<Boolean> followQuestOrderOverride,
        TaskMode taskMode,
        int decisionCount,
        List<TaskChoiceGroup> taskChoiceGroups,
        Optional<Component> questName,
        Optional<Component> questDescription,
        List<QuestRequirement> requirements,
        List<QuestTask> tasks,
        List<RewardEntry> rewardEntries,
        int weight,
        Optional<Integer> repeatAfterDays,
        boolean shuffleRefreshingQuests,
        Optional<String> questGroup,
        Optional<String> questLine,
        Optional<ResourceLocation> acceptQuestSoundOverride,
        Optional<ResourceLocation> finishQuestSoundOverride,
        Optional<Component> overworldAvailableTextOverride,
        Optional<Component> overworldFinishedTextOverride,
        Optional<MarkerTextureOverrides> markerTextureOverride,
        List<QuestCondition> conditions,
        boolean retryAfterFail
) {
    public static final int MIN_TIER = 1;
    public static final int DEFAULT_REPEAT_AFTER_DAYS = 1;

    // DECISION treats the whole tasks list as one implicit choice group, explicit task_choice_groups still apply on top.
    public enum TaskMode implements StringRepresentable {
        ALL("all"),
        ORDER("order"),
        DECISION("decision");

        public static final Codec<TaskMode> CODEC = StringRepresentable.fromEnum(TaskMode::values);

        private final String name;

        TaskMode(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    // RecordCodecBuilder.group() caps at 16 args, so the task settings share one nested slot (still flat in the JSON).
    private record TaskSettings(Optional<Boolean> followQuestOrderOverride, TaskMode taskMode, int decisionCount,
                                 List<TaskChoiceGroup> taskChoiceGroups) {}

    // Same 16-arg trick for the quest-level sound/text/marker-texture overrides.
    private record OverrideSettings(Optional<ResourceLocation> acceptQuestSoundOverride, Optional<ResourceLocation> finishQuestSoundOverride,
                                     Optional<Component> overworldAvailableTextOverride, Optional<Component> overworldFinishedTextOverride,
                                     Optional<MarkerTextureOverrides> markerTextureOverride) {}

    private record FailSettings(List<QuestCondition> conditions, boolean retryAfterFail) {}

    public static final Codec<Quest> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    ResourceLocation.CODEC.optionalFieldOf("id", ResourceLocation.withDefaultNamespace("unknown"))
                            .forGetter(Quest::id),
                    Codec.intRange(MIN_TIER, Integer.MAX_VALUE).fieldOf("tier").forGetter(Quest::tier),
                    Codec.STRING.optionalFieldOf("required_mod").forGetter(Quest::requiredMod),
                    instance.group(
                            Codec.BOOL.optionalFieldOf("follow_quest_order").forGetter(Quest::followQuestOrderOverride),
                            TaskMode.CODEC.optionalFieldOf("type", TaskMode.ALL).forGetter(Quest::taskMode),
                            Codec.intRange(1, 64).optionalFieldOf("decision_count", 1).forGetter(Quest::decisionCount),
                            TaskChoiceGroup.CODEC.listOf().optionalFieldOf("task_choice_groups", List.of())
                                    .forGetter(Quest::taskChoiceGroups)
                    ).apply(instance, TaskSettings::new),
                    ComponentSerialization.CODEC.optionalFieldOf("quest_name").forGetter(Quest::questName),
                    ComponentSerialization.CODEC.optionalFieldOf("quest_description").forGetter(Quest::questDescription),
                    QuestRequirement.CODEC.listOf().optionalFieldOf("requirements", List.of())
                            .forGetter(Quest::requirements),
                    QuestTask.CODEC.listOf().fieldOf("tasks").forGetter(Quest::tasks),
                    RewardEntry.CODEC.listOf().fieldOf("rewards").forGetter(Quest::rewardEntries),
                    Codec.intRange(1, 1000).optionalFieldOf("weight", 100).forGetter(Quest::weight),
                    Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("repeat_after_days")
                            .forGetter(Quest::repeatAfterDays),
                    Codec.BOOL.optionalFieldOf("shuffle_refreshing_quests", false).forGetter(Quest::shuffleRefreshingQuests),
                    Codec.STRING.optionalFieldOf("quest_group").forGetter(Quest::questGroup),
                    Codec.STRING.optionalFieldOf("quest_line").forGetter(Quest::questLine),
                    instance.group(
                            ResourceLocation.CODEC.optionalFieldOf("accept_quest_sound_override").forGetter(Quest::acceptQuestSoundOverride),
                            ResourceLocation.CODEC.optionalFieldOf("finish_quest_sound_override").forGetter(Quest::finishQuestSoundOverride),
                            ComponentSerialization.CODEC.optionalFieldOf("overworld_available_text_override")
                                    .forGetter(Quest::overworldAvailableTextOverride),
                            ComponentSerialization.CODEC.optionalFieldOf("overworld_finished_text_override")
                                    .forGetter(Quest::overworldFinishedTextOverride),
                            MarkerTextureOverrides.CODEC.optionalFieldOf("quest_marker_texture_override")
                                    .forGetter(Quest::markerTextureOverride)
                    ).apply(instance, OverrideSettings::new),
                    instance.group(
                            QuestCondition.CODEC.listOf().optionalFieldOf("conditions", List.of()).forGetter(Quest::conditions),
                            Codec.BOOL.optionalFieldOf("retry_after_fail", true).forGetter(Quest::retryAfterFail)
                    ).apply(instance, FailSettings::new)
            ).apply(instance, (id, tier, requiredMod, taskSettings, questName, questDescription, requirements,
                    tasks, rewardEntries, weight, repeatAfterDays, shuffleRefreshingQuests, questGroup, questLine,
                    overrideSettings, failSettings) ->
                    new Quest(id, tier, requiredMod, taskSettings.followQuestOrderOverride(), taskSettings.taskMode(),
                            taskSettings.decisionCount(), taskSettings.taskChoiceGroups(), questName, questDescription,
                            requirements, tasks, rewardEntries, weight, repeatAfterDays, shuffleRefreshingQuests, questGroup,
                            questLine, overrideSettings.acceptQuestSoundOverride(), overrideSettings.finishQuestSoundOverride(),
                            overrideSettings.overworldAvailableTextOverride(), overrideSettings.overworldFinishedTextOverride(),
                            overrideSettings.markerTextureOverride(), failSettings.conditions(), failSettings.retryAfterFail()))
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, Quest> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public List<QuestReward> rewards() {
        List<QuestReward> result = new ArrayList<>();
        for (RewardEntry entry : rewardEntries) {
            if (entry instanceof RewardEntry.All all) {
                result.add(all.reward());
            }
        }
        return result;
    }

    public List<RewardChoicePool> rewardChoicePools() {
        List<RewardChoicePool> result = new ArrayList<>();
        for (RewardEntry entry : rewardEntries) {
            if (entry instanceof RewardEntry.Choice choice) {
                result.add(choice.pool());
            }
        }
        return result;
    }

    public static String defaultNameKey(ResourceLocation id) {
        return "quest." + id.getNamespace() + "." + id.getPath().replace("/", ".") + ".name";
    }

    public static String defaultDescriptionKey(ResourceLocation id) {
        return "quest." + id.getNamespace() + "." + id.getPath().replace("/", ".") + ".desc";
    }

    public Component getDisplayName() {
        return questName.orElseGet(() -> Component.translatable(defaultNameKey(id)));
    }

    public Component getDescription() {
        return questDescription.orElseGet(() ->
                Component.translatable(defaultDescriptionKey(id))
        );
    }

    public Component getDescription(Entity givingEntity) {
        return getDescription(EntityNameResolver.resolve(givingEntity));
    }

    public Component getDisplayName(Entity givingEntity) {
        return getDisplayName(EntityNameResolver.resolve(givingEntity));
    }

    public Component getDescription(String entityName) {
        Map<String, String> replacements = new HashMap<>();
        replacements.put("entity_name", entityName);
        for (int i = 0; i < tasks.size(); i++) {
            QuestTask task = tasks.get(i);
            String amount = String.valueOf(task.getTargetAmount());
            replacements.put("amount_" + i, amount);
            replacements.putIfAbsent("amount", amount);
            for (Map.Entry<String, String> value : task.getDescriptionValues().entrySet()) {
                replacements.put(value.getKey() + "_" + i, value.getValue());
                replacements.putIfAbsent(value.getKey(), value.getValue());
            }
        }
        return TextMutator.mutate(getDescription(), replacements);
    }

    public Component getDisplayName(String entityName) {
        return TextMutator.mutate(getDisplayName(), Map.of("entity_name", entityName));
    }

    public boolean isDueForRepeat(long completedAtDayTime, long currentDayTime) {
        if (repeatAfterDays.isEmpty() || completedAtDayTime < 0) {
            return false;
        }
        long elapsedDays = (currentDayTime - completedAtDayTime) / 24000L;
        return elapsedDays >= repeatAfterDays.get();
    }

    public long remainingRepeatTicks(long completedAtDayTime, long currentDayTime) {
        if (repeatAfterDays.isEmpty() || completedAtDayTime < 0) {
            return 0;
        }
        long totalTicks = repeatAfterDays.get() * 24000L;
        long elapsedTicks = currentDayTime - completedAtDayTime;
        return Math.max(0, totalTicks - elapsedTicks);
    }

    public boolean meetsRequirements(ServerPlayer player) {
        for (QuestRequirement requirement : requirements) {
            if (!requirement.isMet(player)) {
                return false;
            }
        }
        return true;
    }

    private record ResolvedChoiceGroup(List<Integer> taskIndices, int requiredCount) {}

    private List<ResolvedChoiceGroup> effectiveTaskChoiceGroups() {
        Map<String, List<Integer>> membersByGroup = new LinkedHashMap<>();
        for (int i = 0; i < tasks.size(); i++) {
            final int taskIndex = i;
            tasks.get(i).choiceGroup().ifPresent(groupId ->
                    membersByGroup.computeIfAbsent(groupId, id -> new ArrayList<>()).add(taskIndex));
        }

        List<ResolvedChoiceGroup> effective = new ArrayList<>();
        for (Map.Entry<String, List<Integer>> entry : membersByGroup.entrySet()) {
            int requiredCount = taskChoiceGroups.stream()
                    .filter(group -> group.groupId().equals(entry.getKey()))
                    .findFirst()
                    .map(TaskChoiceGroup::requiredCount)
                    .orElse(1);
            effective.add(new ResolvedChoiceGroup(entry.getValue(), Math.min(requiredCount, entry.getValue().size())));
        }

        if (taskMode == TaskMode.DECISION) {
            List<Integer> allIndices = new ArrayList<>();
            for (int i = 0; i < tasks.size(); i++) {
                if (!(tasks.get(i) instanceof com.qeapi.quest.task.SkippedTask)) allIndices.add(i);
            }
            if (!allIndices.isEmpty()) {
                effective.add(new ResolvedChoiceGroup(allIndices, Math.min(decisionCount, allIndices.size())));
            }
        }
        return effective;
    }

    public record TaskChoiceInfo(int requiredCount, int totalMembers) {}

    public Optional<TaskChoiceInfo> taskChoiceInfo(int taskIndex) {
        for (ResolvedChoiceGroup group : effectiveTaskChoiceGroups()) {
            if (group.taskIndices().contains(taskIndex)) {
                return Optional.of(new TaskChoiceInfo(group.requiredCount(), group.taskIndices().size()));
            }
        }
        return Optional.empty();
    }

    public Optional<TaskChoiceInfo> singleChoiceGroupCoveringAllTasks() {
        List<ResolvedChoiceGroup> groups = effectiveTaskChoiceGroups();
        if (groups.size() == 1 && groups.get(0).taskIndices().size() == tasks.size()) {
            ResolvedChoiceGroup group = groups.get(0);
            return Optional.of(new TaskChoiceInfo(group.requiredCount(), group.taskIndices().size()));
        }
        return Optional.empty();
    }

    // Tasks sharing a choice_group only need requiredCount of the group done (OR), tasks outside any group stay mandatory (AND).
    public boolean isComplete(QuestProgress progress) {
        Set<Integer> groupedIndices = new HashSet<>();
        for (ResolvedChoiceGroup group : effectiveTaskChoiceGroups()) {
            groupedIndices.addAll(group.taskIndices());
            long completedCount = group.taskIndices().stream()
                    .filter(index -> tasks.get(index).isComplete(progress, index))
                    .count();
            if (completedCount < group.requiredCount()) {
                return false;
            }
        }

        for (int i = 0; i < tasks.size(); i++) {
            if (!groupedIndices.contains(i) && !tasks.get(i).isComplete(progress, i)) {
                return false;
            }
        }
        return true;
    }

    private boolean isGroupSatisfied(List<ResolvedChoiceGroup> groups, QuestProgress progress, int taskIndex) {
        for (ResolvedChoiceGroup group : groups) {
            if (!group.taskIndices().contains(taskIndex)) continue;
            long completedCount = group.taskIndices().stream()
                    .filter(index -> tasks.get(index).isComplete(progress, index))
                    .count();
            return completedCount >= group.requiredCount();
        }
        return false;
    }

    private int effectiveOrder(int taskIndex) {
        return tasks.get(taskIndex).taskOrder().orElse(taskIndex);
    }

    public int stageCount() {
        if (taskMode != TaskMode.ORDER) return 0;
        return (int) java.util.stream.IntStream.range(0, tasks.size()).map(this::effectiveOrder).distinct().count();
    }

    public int currentStage(QuestProgress progress) {
        if (taskMode != TaskMode.ORDER) return 0;
        int[] orders = java.util.stream.IntStream.range(0, tasks.size()).map(this::effectiveOrder).distinct().sorted().toArray();
        int stage = 1;
        for (int s = 0; s < orders.length; s++) {
            for (int i = 0; i < tasks.size(); i++) {
                if (effectiveOrder(i) == orders[s] && isTaskUnlocked(progress, i)) {
                    stage = s + 1;
                    break;
                }
            }
        }
        return stage;
    }

    // Under ORDER a task only accepts progress once every task with a smaller order is complete.
    // An unfinished member of a satisfied choice group counts as done, so "A or B" stages don't lock later ones.
    public boolean isTaskUnlocked(QuestProgress progress, int taskIndex) {
        if (progress.isPaused()) return false;
        if (taskMode != TaskMode.ORDER) return true;
        int order = effectiveOrder(taskIndex);
        List<ResolvedChoiceGroup> groups = null;
        for (int i = 0; i < tasks.size(); i++) {
            if (i == taskIndex) continue;
            if (effectiveOrder(i) < order && !tasks.get(i).isComplete(progress, i)) {
                if (groups == null) groups = effectiveTaskChoiceGroups();
                if (!isGroupSatisfied(groups, progress, i)) return false;
            }
        }
        return true;
    }

    public boolean isTaskSettled(QuestProgress progress, int taskIndex) {
        return tasks.get(taskIndex).isComplete(progress, taskIndex)
                || isGroupSatisfied(effectiveTaskChoiceGroups(), progress, taskIndex);
    }

    // The first requiredCount complete members of each group, a complete member outside this set is "extra" and must be left alone.
    public Set<Integer> getSatisfyingTaskIndices(QuestProgress progress) {
        Set<Integer> satisfying = new HashSet<>();
        for (ResolvedChoiceGroup group : effectiveTaskChoiceGroups()) {
            int taken = 0;
            for (int index : group.taskIndices()) {
                if (taken >= group.requiredCount()) break;
                if (tasks.get(index).isComplete(progress, index)) {
                    satisfying.add(index);
                    taken++;
                }
            }
        }
        return satisfying;
    }

    public boolean isTaskConsumable(QuestProgress progress, int taskIndex) {
        boolean inAnyGroup = effectiveTaskChoiceGroups().stream()
                .anyMatch(group -> group.taskIndices().contains(taskIndex));
        if (!inAnyGroup) return true;
        return getSatisfyingTaskIndices(progress).contains(taskIndex);
    }

    // Direct API completion has no GUI picker, so a TargetItemReward without targetOptional is skipped with a warning.
    public void grantRewards(ServerPlayer player, Entity entity, List<List<Integer>> poolChoices) {
        grantRewards(player, entity, poolChoices, List.of(), List.of());
    }

    public void grantRewards(ServerPlayer player, Entity entity, List<List<Integer>> poolChoices, List<Integer> rewardTargetSlots) {
        grantRewards(player, entity, poolChoices, rewardTargetSlots, List.of());
    }

    public boolean hasValidTargetSlots(ServerPlayer player, List<Integer> rewardTargetSlots) {
        List<QuestReward> rewards = rewards();
        for (int i = 0; i < rewards.size(); i++) {
            TargetItemReward targeted = TargetItemReward.picker(rewards.get(i));
            if (targeted == null) continue;
            int slot = (rewardTargetSlots != null && i < rewardTargetSlots.size()) ? rewardTargetSlots.get(i) : -1;
            if (!isTargetSatisfied(player, targeted, slot)) return false;
        }
        return true;
    }

    public boolean hasValidPoolTargetSlots(ServerPlayer player, List<List<Integer>> poolChoices, List<List<Integer>> poolTargetSlots) {
        List<RewardChoicePool> rewardChoicePools = rewardChoicePools();
        for (int i = 0; i < rewardChoicePools.size() && i < poolChoices.size(); i++) {
            List<Integer> chosen = poolChoices.get(i);
            for (int j = 0; j < chosen.size(); j++) {
                TargetItemReward targeted = TargetItemReward.picker(rewardChoicePools.get(i).options().get(chosen.get(j)).reward());
                if (targeted == null) continue;
                if (!isTargetSatisfied(player, targeted, poolTargetSlot(poolTargetSlots, i, j))) return false;
            }
        }
        return true;
    }

    private static int poolTargetSlot(List<List<Integer>> poolTargetSlots, int pool, int pick) {
        if (poolTargetSlots == null || pool >= poolTargetSlots.size()) return -1;
        List<Integer> slots = poolTargetSlots.get(pool);
        return pick < slots.size() ? slots.get(pick) : -1;
    }

    private static boolean isTargetSatisfied(ServerPlayer player, TargetItemReward targeted, int slot) {
        if (slot < 0 && targeted.targetOptional() && !hasAnyCandidate(player, targeted)) return true;
        return TargetItemReward.isCandidate(targeted, player, slot);
    }

    private static boolean hasAnyCandidate(ServerPlayer player, TargetItemReward targeted) {
        for (int slot = 0; slot < TargetItemReward.slotCount(player); slot++) {
            if (TargetItemReward.isCandidate(targeted, player, slot)) return true;
        }
        return false;
    }

    public void grantRewards(ServerPlayer player, Entity entity, List<List<Integer>> poolChoices,
                             List<Integer> rewardTargetSlots, List<List<Integer>> poolTargetSlots) {
        List<QuestReward> rewards = rewards();
        for (int i = 0; i < rewards.size(); i++) {
            int slot = (rewardTargetSlots != null && i < rewardTargetSlots.size()) ? rewardTargetSlots.get(i) : -1;
            grantSingle(player, entity, rewards.get(i), slot);
        }
        List<RewardChoicePool> rewardChoicePools = rewardChoicePools();
        for (int i = 0; i < rewardChoicePools.size(); i++) {
            RewardChoicePool pool = rewardChoicePools.get(i);
            List<Integer> chosen = poolChoices.get(i);
            for (int j = 0; j < chosen.size(); j++) {
                grantSingle(player, entity, pool.options().get(chosen.get(j)).reward(), poolTargetSlot(poolTargetSlots, i, j));
            }
        }
    }

    private static void grantSingle(ServerPlayer player, Entity entity, QuestReward reward, int slot) {
        TargetItemReward targeted = TargetItemReward.picker(reward);
        if (targeted != null) {
            if (slot < 0 && targeted.targetOptional()) {
                reward.grant(player);
                return;
            }
            if (!TargetItemReward.isCandidate(targeted, player, slot)) {
                QuestAPI.LOGGER.warn("Chosen target slot {} is not valid for reward {} - skipping",
                        slot, reward.getTypeId());
                return;
            }
            targeted.applyToTarget(player, TargetItemReward.stackAt(player, slot));
        } else if (reward instanceof EntityAwareReward entityAware) {
            entityAware.grantWithEntity(player, entity);
        } else {
            reward.grant(player);
        }
    }

    public boolean isValidPoolChoice(List<List<Integer>> poolChoices) {
        List<RewardChoicePool> rewardChoicePools = rewardChoicePools();
        if (poolChoices.size() != rewardChoicePools.size()) return false;
        for (int i = 0; i < rewardChoicePools.size(); i++) {
            if (!rewardChoicePools.get(i).isValidChoice(poolChoices.get(i))) return false;
        }
        return true;
    }

    public boolean isModLoaded() {
        return requiredMod.isEmpty() || com.qeapi.compat.ModCompatUtil.isModLoaded(requiredMod.get());
    }

    @Deprecated
    public boolean followQuestOrder() {
        return followQuestOrderOverride.orElse(true);
    }

    public Quest withId(ResourceLocation newId) {
        return new Quest(newId, tier, requiredMod, followQuestOrderOverride, taskMode, decisionCount, taskChoiceGroups,
                questName, questDescription, requirements, tasks, rewardEntries, weight, repeatAfterDays,
                shuffleRefreshingQuests, questGroup, questLine, acceptQuestSoundOverride, finishQuestSoundOverride,
                overworldAvailableTextOverride, overworldFinishedTextOverride, markerTextureOverride, conditions, retryAfterFail);
    }

    public Quest withoutGates() {
        return new Quest(id, tier, requiredMod, followQuestOrderOverride, taskMode, decisionCount, taskChoiceGroups,
                questName, questDescription, List.of(), tasks, rewardEntries, weight, repeatAfterDays,
                shuffleRefreshingQuests, Optional.empty(), Optional.empty(), acceptQuestSoundOverride, finishQuestSoundOverride,
                overworldAvailableTextOverride, overworldFinishedTextOverride, markerTextureOverride, conditions, retryAfterFail);
    }

    public static Builder builder(ResourceLocation id) {
        return new Builder(id);
    }

    public static class Builder {
        private final ResourceLocation id;
        private int tier = 1;
        private Optional<String> requiredMod = Optional.empty();
        private Optional<Boolean> followQuestOrder = Optional.empty();
        private TaskMode taskMode = TaskMode.ALL;
        private int decisionCount = 1;
        private List<TaskChoiceGroup> taskChoiceGroups = new ArrayList<>();
        private Optional<Component> questName = Optional.empty();
        private Optional<Component> questDescription = Optional.empty();
        private List<QuestRequirement> requirements = List.of();
        private final List<QuestCondition> conditions = new ArrayList<>();
        private boolean retryAfterFail = true;
        private List<QuestTask> tasks = List.of();
        private List<QuestReward> rewards = List.of();
        private List<RewardChoicePool> rewardChoicePools = new ArrayList<>();
        private int weight = 100;
        private Optional<Integer> repeatAfterDays = Optional.empty();
        private boolean shuffleRefreshingQuests = false;
        private Optional<String> questGroup = Optional.empty();
        private Optional<String> questLine = Optional.empty();
        private Optional<ResourceLocation> acceptQuestSoundOverride = Optional.empty();
        private Optional<ResourceLocation> finishQuestSoundOverride = Optional.empty();
        private Optional<Component> overworldAvailableTextOverride = Optional.empty();
        private Optional<Component> overworldFinishedTextOverride = Optional.empty();
        private Optional<MarkerTextureOverrides> markerTextureOverride = Optional.empty();

        public Builder(ResourceLocation id) {
            this.id = id;
        }

        public Builder tier(int tier) {
            this.tier = tier;
            return this;
        }

        public Builder requiredMod(String modId) {
            this.requiredMod = Optional.of(modId);
            return this;
        }

        public Builder followQuestOrder(boolean follow) {
            this.followQuestOrder = Optional.of(follow);
            return this;
        }

        public Builder taskMode(TaskMode mode) {
            this.taskMode = mode;
            return this;
        }

        public Builder ordered() {
            return taskMode(TaskMode.ORDER);
        }

        public Builder decision(int requiredCount) {
            this.decisionCount = requiredCount;
            return taskMode(TaskMode.DECISION);
        }

        public Builder decision() {
            return decision(1);
        }

        // Overrides a choice_group's requiredCount above its default of 1;
        // membership itself comes from tagging tasks with the same groupId via their own .choiceGroup(String) call.
        public Builder taskChoiceGroup(String groupId, int requiredCount) {
            this.taskChoiceGroups.add(new TaskChoiceGroup(groupId, requiredCount));
            return this;
        }

        // Quest becomes acceptable again this many in-game days after completion;
        // absent (the default) means it's done forever once completed.
        public Builder repeatAfterDays(int days) {
            this.repeatAfterDays = Optional.of(days);
            return this;
        }

        public Builder repeatable() {
            return repeatAfterDays(DEFAULT_REPEAT_AFTER_DAYS);
        }

        // Once due to refresh, offer a different weighted-random repeatable quest from the same tier instead of always
        // re-offering this one.
        public Builder shuffleRefreshingQuests() {
            this.shuffleRefreshingQuests = true;
            return this;
        }

        // Only offered to a player who's chosen this group for the pool (see SetQuestGroupReward);
        // absent means offered regardless of any chosen group.
        public Builder questGroup(String group) {
            this.questGroup = Optional.of(group);
            return this;
        }

        // Marks this quest as one step of a named quest line, only offered while that line is the player's active line.
        public Builder questLine(String lineId) {
            this.questLine = Optional.of(lineId);
            return this;
        }

        public Builder name(Component name) {
            this.questName = Optional.of(name);
            return this;
        }

        public Builder description(Component description) {
            this.questDescription = Optional.of(description);
            return this;
        }

        public Builder requirements(List<QuestRequirement> requirements) {
            this.requirements = requirements;
            return this;
        }

        public Builder requirement(QuestRequirement requirement) {
            this.requirements = List.of(requirement);
            return this;
        }

        public Builder condition(QuestCondition condition) {
            this.conditions.add(condition);
            return this;
        }

        public Builder retryAfterFail(boolean retry) {
            this.retryAfterFail = retry;
            return this;
        }

        public Builder tasks(List<QuestTask> tasks) {
            this.tasks = tasks;
            return this;
        }

        public Builder task(QuestTask task) {
            this.tasks = List.of(task);
            return this;
        }

        public Builder rewards(List<QuestReward> rewards) {
            this.rewards = rewards;
            return this;
        }

        public Builder reward(QuestReward reward) {
            this.rewards = List.of(reward);
            return this;
        }

        public Builder rewardChoicePool(int pick, QuestReward... options) {
            this.rewardChoicePools.add(new RewardChoicePool(
                    java.util.Arrays.stream(options).map(RewardChoicePool.Option::of).toList(), pick));
            return this;
        }

        public Builder weight(int weight) {
            this.weight = weight;
            return this;
        }

        public Builder acceptQuestSoundOverride(ResourceLocation soundId) {
            this.acceptQuestSoundOverride = Optional.of(soundId);
            return this;
        }

        public Builder finishQuestSoundOverride(ResourceLocation soundId) {
            this.finishQuestSoundOverride = Optional.of(soundId);
            return this;
        }

        public Builder overworldAvailableTextOverride(Component text) {
            this.overworldAvailableTextOverride = Optional.of(text);
            return this;
        }

        public Builder overworldFinishedTextOverride(Component text) {
            this.overworldFinishedTextOverride = Optional.of(text);
            return this;
        }

        public Builder markerTextureOverride(MarkerTextureOverrides override) {
            this.markerTextureOverride = Optional.of(override);
            return this;
        }

        public Quest build() {
            if (tasks.isEmpty()) {
                throw new IllegalStateException("Quest must have at least one task");
            }
            if (rewards.isEmpty()) {
                throw new IllegalStateException("Quest must have at least one reward");
            }
            List<RewardEntry> rewardEntries = new ArrayList<>();
            for (QuestReward reward : rewards) {
                rewardEntries.add(new RewardEntry.All(reward));
            }
            for (RewardChoicePool pool : rewardChoicePools) {
                rewardEntries.add(new RewardEntry.Choice(pool));
            }
            return new Quest(id, tier, requiredMod, followQuestOrder, taskMode, decisionCount,
                    List.copyOf(taskChoiceGroups), questName, questDescription, requirements, tasks, rewardEntries,
                    weight, repeatAfterDays, shuffleRefreshingQuests, questGroup, questLine,
                    acceptQuestSoundOverride, finishQuestSoundOverride,
                    overworldAvailableTextOverride, overworldFinishedTextOverride, markerTextureOverride, conditions, retryAfterFail);
        }
    }
}
