package com.qeapi.quest.task;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.data.VillagerFilterData;
import com.qeapi.quest.QuestProgress;
import com.qeapi.util.TextMutator;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Counts every single trade with a villager, wandering traders don't count. */
public record TradeWithVillagerTask(
        VillagerFilterData villagerFilter,
        int amount,
        TaskBase base
) implements QuestTask {

    public static final ResourceLocation TYPE_ID = QuestAPI.id("trade_with_villager");
    public static final ResourceLocation DEFAULT_TEXTURE = ResourceLocation.withDefaultNamespace("textures/item/emerald.png");

    public static final MapCodec<TradeWithVillagerTask> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    VillagerFilterData.CODEC.optionalFieldOf("villager_filter_data", VillagerFilterData.EMPTY)
                            .forGetter(TradeWithVillagerTask::villagerFilter),
                    Codec.INT.optionalFieldOf("amount", 1).forGetter(TradeWithVillagerTask::amount),
                    TaskBase.MAP_CODEC.forGetter(TradeWithVillagerTask::base)
            ).apply(instance, TradeWithVillagerTask::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return TYPE_ID;
    }

    @Override
    public Optional<Integer> taskOrder() {
        return base.taskOrder();
    }

    @Override
    public Optional<String> choiceGroup() {
        return base.choiceGroup();
    }

    @Override
    public Optional<ResourceLocation> textureOverrideId() {
        return base.textureOverrideId();
    }

    @Override
    public Optional<ResourceLocation> getDisplayTexture() {
        return Optional.of(textureOverrideId().orElse(DEFAULT_TEXTURE));
    }

    @Override
    public Component getDisplayText(QuestProgress progress, int taskIndex) {
        return TextMutator.mutate(
                Component.translatable(getDefaultTranslationKey()),
                Map.of(
                        "trade_amount", String.valueOf(amount),
                        "current_trades", String.valueOf(Math.min(progress.getTaskProgress(taskIndex), amount)),
                        "villager_name", villagerNames()
                )
        );
    }

    private String villagerNames() {
        String villager = EntityType.VILLAGER.getDescriptionId();
        if (villagerFilter.professionIds().isEmpty()) return Component.translatable(villager).getString();
        return villagerFilter.professionIds().stream()
                .map(id -> Component.translatableWithFallback(villager + "." + id.getPath(), id.getPath()).getString())
                .collect(Collectors.joining(", "));
    }

    @Override
    public String getDefaultTranslationKey() {
        return "task.quest_api.trade_with_villager";
    }

    @Override
    public int getTargetAmount() {
        return amount;
    }

    public boolean matches(AbstractVillager merchant) {
        return merchant instanceof Villager && villagerFilter.matches(merchant);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private VillagerFilterData villagerFilter = VillagerFilterData.EMPTY;
        private int amount = 1;
        private Optional<Integer> taskOrder = Optional.empty();
        private Optional<String> choiceGroup = Optional.empty();
        private Optional<ResourceLocation> textureOverrideId = Optional.empty();

        public Builder villagerFilter(VillagerFilterData filter) {
            this.villagerFilter = filter;
            return this;
        }

        public Builder amount(int amount) {
            this.amount = amount;
            return this;
        }

        public Builder taskOrder(int order) {
            this.taskOrder = Optional.of(order);
            return this;
        }

        public Builder choiceGroup(String groupId) {
            this.choiceGroup = Optional.of(groupId);
            return this;
        }

        public Builder textureOverrideId(ResourceLocation id) {
            this.textureOverrideId = Optional.of(id);
            return this;
        }

        public TradeWithVillagerTask build() {
            return new TradeWithVillagerTask(villagerFilter, amount, new TaskBase(taskOrder, choiceGroup, textureOverrideId));
        }
    }
}
