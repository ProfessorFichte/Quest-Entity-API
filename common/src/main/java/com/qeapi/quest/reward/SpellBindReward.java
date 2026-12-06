package com.qeapi.quest.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.qeapi.QuestAPI;
import com.qeapi.compat.SpellEngineCompat;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Optional;

// Binds either one fixed spell (spell_id) or a random one from a spell tag (spell_pool).
// A spell the item already has is never bound twice, an item with nothing left to bind isn't offered in the picker.
// clearExisting drops the item's spells first, so max_spell_cap only matters without it.
public record SpellBindReward(Optional<ResourceLocation> spellId, Optional<ResourceLocation> spellPool, boolean clearExisting,
                              Optional<TagKey<Item>> restrictionItemTag, Optional<Integer> maxSpellCap,
                              Optional<ResourceLocation> textureOverrideId) implements QuestReward, TargetItemReward, EnhanceOperation {

    public SpellBindReward(ResourceLocation spellId) {
        this(spellId, false, Optional.empty());
    }

    public SpellBindReward(ResourceLocation spellId, boolean clearExisting) {
        this(spellId, clearExisting, Optional.empty());
    }

    public SpellBindReward(ResourceLocation spellId, boolean clearExisting, Optional<ResourceLocation> textureOverrideId) {
        this(Optional.of(spellId), Optional.empty(), clearExisting, Optional.empty(), Optional.empty(), textureOverrideId);
    }

    public static final MapCodec<SpellBindReward> CODEC = RecordCodecBuilder.<SpellBindReward>mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.optionalFieldOf("spell_id").forGetter(SpellBindReward::spellId),
                    ResourceLocation.CODEC.optionalFieldOf("spell_pool").forGetter(SpellBindReward::spellPool),
                    Codec.BOOL.optionalFieldOf("clear_existing", false).forGetter(SpellBindReward::clearExisting),
                    TagKey.codec(Registries.ITEM).optionalFieldOf("restriction_item_tag").forGetter(SpellBindReward::restrictionItemTag),
                    Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("max_spell_cap").forGetter(SpellBindReward::maxSpellCap),
                    ResourceLocation.CODEC.optionalFieldOf("texture_override_id").forGetter(SpellBindReward::textureOverrideId)
            ).apply(instance, SpellBindReward::new)
    ).validate(reward -> reward.spellId().isPresent() == reward.spellPool().isPresent()
            ? DataResult.error(() -> "spell_bind needs exactly one of spell_id or spell_pool")
            : DataResult.success(reward));

    @Override
    public ResourceLocation getTypeId() {
        return ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_bind");
    }

    @Override
    public boolean isValidTarget(Level level, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (restrictionItemTag.isPresent() && !stack.is(restrictionItemTag.get())) return false;
        if (!SpellEngineCompat.isLoaded()) return true;
        return SpellEngineCompat.canBindSpell(level, stack, spellId, spellPool, clearExisting, maxSpellCap);
    }

    @Override
    public void applyToTarget(ServerPlayer player, ItemStack stack) {
        bindToTarget(player, stack);
    }

    public boolean bindToTarget(ServerPlayer player, ItemStack stack) {
        if (!SpellEngineCompat.isLoaded()) {
            QuestAPI.LOGGER.warn("[SpellBindReward] Spell Engine isn't loaded - skipping reward");
            return false;
        }
        return SpellEngineCompat.bindSpellToItem(player.serverLevel(), stack, spellId, spellPool, clearExisting);
    }

    @Override
    public void grant(ServerPlayer player) {
        QuestAPI.LOGGER.warn("[SpellBindReward] grant(player) called without a target item - ignoring");
    }

    @Override
    public Component getDisplayText() {
        return displayText(spellId.map(ResourceLocation::toString).orElseGet(() -> "#" + spellPool.orElseThrow()));
    }

    // spellOrPoolName is the raw id on the server, the GUI passes the translated name instead
    public Component displayText(String spellOrPoolName) {
        MutableComponent text = Component.translatable(
                spellId.isPresent() ? "reward.quest_api.spell_bind" : "reward.quest_api.spell_bind_random", spellOrPoolName);
        maxSpellCap.ifPresent(cap -> text.append(Component.translatable("reward.quest_api.spell_bind.cap", cap)));
        return text;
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
        private Optional<ResourceLocation> spellPool = Optional.empty();
        private boolean clearExisting = false;
        private Optional<TagKey<Item>> restrictionItemTag = Optional.empty();
        private Optional<Integer> maxSpellCap = Optional.empty();
        private Optional<ResourceLocation> textureOverrideId = Optional.empty();

        public Builder spellId(ResourceLocation id) {
            this.spellId = Optional.of(id);
            return this;
        }

        public Builder spellId(String id) {
            return spellId(ResourceLocation.parse(id));
        }

        public Builder spellPool(ResourceLocation pool) {
            this.spellPool = Optional.of(pool);
            return this;
        }

        public Builder spellPool(String pool) {
            return spellPool(ResourceLocation.parse(pool));
        }

        public Builder clearExisting() {
            this.clearExisting = true;
            return this;
        }

        public Builder restrictionItemTag(TagKey<Item> tag) {
            this.restrictionItemTag = Optional.of(tag);
            return this;
        }

        public Builder restrictionItemTag(String tag) {
            return restrictionItemTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(tag)));
        }

        public Builder maxSpellCap(int cap) {
            this.maxSpellCap = Optional.of(cap);
            return this;
        }

        public Builder textureOverrideId(ResourceLocation id) {
            this.textureOverrideId = Optional.of(id);
            return this;
        }

        public SpellBindReward build() {
            if (spellId.isPresent() == spellPool.isPresent()) {
                throw new IllegalStateException("SpellBindReward requires exactly one of spellId or spellPool");
            }
            return new SpellBindReward(spellId, spellPool, clearExisting, restrictionItemTag, maxSpellCap, textureOverrideId);
        }
    }
}
