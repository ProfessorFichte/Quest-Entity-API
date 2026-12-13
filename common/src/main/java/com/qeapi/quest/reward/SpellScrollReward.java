package com.qeapi.quest.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.compat.SpellEngineCompat;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

// Rolls a random spell matching the filters unless spell_id is set. from_equipped_book rolls from the equipped book's unbound spells,
// falling back to the normal filters. Uses Spell Engine's ScrollItem.applySpell, so scrolls match naturally found ones.
public record SpellScrollReward(
        Optional<ResourceLocation> spellId,
        Optional<ResourceLocation> pool,
        int tierMin,
        int tierMax,
        List<ResourceLocation> excludedSpells,
        int amount,
        Optional<ResourceLocation> textureOverrideId,
        boolean fromEquippedBook
) implements QuestReward {

    public static final MapCodec<SpellScrollReward> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.optionalFieldOf("spell_id").forGetter(SpellScrollReward::spellId),
                    ResourceLocation.CODEC.optionalFieldOf("pool").forGetter(SpellScrollReward::pool),
                    Codec.INT.optionalFieldOf("tier_min", 1).forGetter(SpellScrollReward::tierMin),
                    Codec.INT.optionalFieldOf("tier_max", Integer.MAX_VALUE).forGetter(SpellScrollReward::tierMax),
                    ResourceLocation.CODEC.listOf().optionalFieldOf("excluded_spells", List.of()).forGetter(SpellScrollReward::excludedSpells),
                    Codec.INT.optionalFieldOf("amount", 1).forGetter(SpellScrollReward::amount),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(SpellScrollReward::textureOverrideId),
                    Codec.BOOL.optionalFieldOf("from_equipped_book", false).forGetter(SpellScrollReward::fromEquippedBook)
            ).apply(instance, SpellScrollReward::new)
    );

    @Override
    public ResourceLocation getTypeId() {
        return ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_scroll");
    }

    @Override
    public void grant(ServerPlayer player) {
        if (!SpellEngineCompat.isLoaded()) {
            QuestAPI.LOGGER.warn("[SpellScrollReward] Spell Engine isn't loaded - skipping reward");
            return;
        }
        for (int i = 0; i < Math.max(1, amount); i++) {
            ItemStack scroll = SpellEngineCompat.createSpellScroll(
                    player, spellId, pool, tierMin, tierMax, excludedSpells, fromEquippedBook);
            if (scroll.isEmpty()) continue;
            if (!player.getInventory().add(scroll)) {
                player.drop(scroll, false);
            }
        }
    }

    public boolean picksFromBook() {
        return fromEquippedBook && spellId.isEmpty();
    }

    @Override
    public Component getDisplayText() {
        if (picksFromBook()) {
            return Component.translatable("reward.quest_api.spell_scroll_random", amount);
        }
        Component target;
        if (SpellEngineCompat.isLoaded() && pool.isPresent()) {
            target = SpellEngineCompat.scrollDisplayName(pool.get());
        } else {
            target = Component.literal(spellId.map(ResourceLocation::toString)
                    .or(() -> pool.map(id -> "#" + id))
                    .orElse("random spell"));
        }
        return Component.translatable("reward.quest_api.spell_scroll", amount, target);
    }

    @Override
    public Optional<ItemStack> getDisplayItem() {
        return Optional.empty();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Optional<ResourceLocation> spellId = Optional.empty();
        private Optional<ResourceLocation> pool = Optional.empty();
        private int tierMin = 1;
        private int tierMax = Integer.MAX_VALUE;
        private List<ResourceLocation> excludedSpells = List.of();
        private int amount = 1;
        private Optional<ResourceLocation> textureOverrideId = Optional.empty();
        private boolean fromEquippedBook = false;

        public Builder spellId(ResourceLocation id) {
            this.spellId = Optional.of(id);
            return this;
        }

        public Builder spellId(String id) {
            return spellId(ResourceLocation.parse(id));
        }

        public Builder pool(ResourceLocation pool) {
            this.pool = Optional.of(pool);
            return this;
        }

        public Builder pool(String pool) {
            return pool(ResourceLocation.parse(pool));
        }

        public Builder tierRange(int min, int max) {
            this.tierMin = min;
            this.tierMax = max;
            return this;
        }

        public Builder excludedSpells(ResourceLocation... ids) {
            this.excludedSpells = List.of(ids);
            return this;
        }

        public Builder excludedSpells(String... ids) {
            this.excludedSpells = java.util.Arrays.stream(ids).map(ResourceLocation::parse).toList();
            return this;
        }

        public Builder amount(int amount) {
            this.amount = amount;
            return this;
        }

        public Builder textureOverrideId(ResourceLocation id) {
            this.textureOverrideId = Optional.of(id);
            return this;
        }

        public Builder fromEquippedBook(boolean fromEquippedBook) {
            this.fromEquippedBook = fromEquippedBook;
            return this;
        }

        public SpellScrollReward build() {
            return new SpellScrollReward(spellId, pool, tierMin, tierMax, excludedSpells, amount, textureOverrideId, fromEquippedBook);
        }
    }
}
