package com.qeapi.quest.task;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.quest.QuestProgress;
import com.qeapi.util.TextMutator;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

// soft dependency on Spell Engine (see SpellEngineCompat); fires once per individual spell bound, no filter matches any bind
public record SpellBindTask(
        Optional<ResourceLocation> spellPool,
        List<ResourceLocation> spellIds,
        int amount,
        Optional<Integer> taskOrder,
        Optional<String> choiceGroup,
        Optional<ResourceLocation> textureOverrideId
) implements QuestTask {

    public static final MapCodec<SpellBindTask> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.optionalFieldOf("spell_pool").forGetter(SpellBindTask::spellPool),
                    ResourceLocation.CODEC.listOf().optionalFieldOf("spell_ids", List.of()).forGetter(SpellBindTask::spellIds),
                    Codec.INT.optionalFieldOf("amount", 1).forGetter(SpellBindTask::amount),
                    Codec.INT.optionalFieldOf("task_order").forGetter(SpellBindTask::taskOrder),
                    Codec.STRING.optionalFieldOf("choice_group").forGetter(SpellBindTask::choiceGroup),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(SpellBindTask::textureOverrideId)
            ).apply(instance, SpellBindTask::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_bind");
    }

    @Override
    public Component getDisplayText(QuestProgress progress, int taskIndex) {
        int current = Math.min(progress.getTaskProgress(taskIndex), amount);
        String poolName = !spellIds.isEmpty()
                ? spellIds.stream().map(ResourceLocation::toString).collect(java.util.stream.Collectors.joining(", "))
                : spellPool.map(id -> "#" + id).orElse("a spell");

        return TextMutator.mutate(
                Component.translatable(getDefaultTranslationKey()),
                Map.of(
                        "bind_amount", String.valueOf(amount),
                        "current_binds", String.valueOf(current),
                        "spell_pool_name", poolName
                )
        );
    }

    @Override
    public String getDefaultTranslationKey() {
        return "task.quest_api.spell_bind";
    }

    @Override
    public int getTargetAmount() {
        return amount;
    }

    public boolean matches(ResourceLocation boundSpell, ResourceLocation boundSpellPool) {
        if (!spellIds.isEmpty() && !spellIds.contains(boundSpell)) return false;
        if (spellPool.isEmpty()) return true;
        return boundSpellPool != null && spellPool.get().equals(boundSpellPool);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Optional<ResourceLocation> spellPool = Optional.empty();
        private List<ResourceLocation> spellIds = List.of();
        private int amount = 1;
        private Optional<Integer> taskOrder = Optional.empty();
        private Optional<String> choiceGroup = Optional.empty();
        private Optional<ResourceLocation> textureOverrideId = Optional.empty();

        public Builder spellPool(ResourceLocation pool) {
            this.spellPool = Optional.of(pool);
            return this;
        }

        public Builder spellPool(String pool) {
            return spellPool(ResourceLocation.parse(pool));
        }

        public Builder spellIds(ResourceLocation... ids) {
            this.spellIds = List.of(ids);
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

        public SpellBindTask build() {
            return new SpellBindTask(spellPool, spellIds, amount, taskOrder, choiceGroup, textureOverrideId);
        }
    }
}
