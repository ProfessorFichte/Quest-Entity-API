package com.qeapi.client.compat;

import com.qeapi.compat.ModCompatUtil;
import com.qeapi.compat.SpellEngineCompat;
import com.qeapi.quest.reward.SpellScrollReward;
import com.qeapi.quest.reward.SpellBindReward;
import com.qeapi.util.TextFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.SpellDataComponents;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.client.gui.SpellTooltip;
import net.spell_engine.client.util.SpellRender;
import net.spell_engine.item.ScrollItem;
import net.spell_engine.item.SpellEngineItems;
import net.spell_engine.item.UniversalSpellBookItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;

// Client-only, a dedicated server has no Spell Engine client classes.
public final class SpellEngineClientCompat {

    private SpellEngineClientCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded("spell_engine");
    }

    public static ResourceLocation iconTexture(ResourceLocation spellId) {
        return SpellRender.iconTexture(spellId);
    }

    public static List<Component> tooltipLines(ResourceLocation spellId, Player player) {
        return SpellTooltip.spellEntry(spellId, player, ItemStack.EMPTY, true, 0);
    }

    public static String spellName(ResourceLocation spellId, Player player) {
        List<Component> lines = tooltipLines(spellId, player);
        return lines.isEmpty() ? spellId.toString() : lines.get(0).getString();
    }

    public static Component spellBindText(SpellBindReward reward, Player player) {
        return reward.displayText(reward.spellId().map(id -> spellName(id, player))
                .orElseGet(() -> poolDisplayName(reward.spellPool().orElseThrow())));
    }

    public static List<ResourceLocation> spellsInPool(Level level, ResourceLocation poolId) {
        List<ResourceLocation> spells = new ArrayList<>();
        for (Holder<Spell> entry : SpellRegistry.entries(level, poolId)) {
            entry.unwrapKey().ifPresent(key -> spells.add(key.location()));
        }
        return spells;
    }

    public static List<ResourceLocation> spellsInPool(Level level, ResourceLocation poolId, int tierMin, int tierMax,
                                                       List<ResourceLocation> excludedSpells) {
        List<ResourceLocation> spells = new ArrayList<>();
        for (Holder<Spell> entry : SpellRegistry.entries(level, poolId)) {
            ResourceLocation id = entry.unwrapKey().map(key -> key.location()).orElse(null);
            if (id == null || excludedSpells.contains(id)) continue;
            int tier = entry.value().tier;
            if (tier >= tierMin && tier <= tierMax) {
                spells.add(id);
            }
        }
        return spells;
    }

    public static String poolDisplayName(ResourceLocation poolId) {
        String key = ScrollItem.translationKeyForPool(poolId);
        return Language.getInstance().has(key) ? Component.translatable(key).getString() : "#" + poolId;
    }

    public static final ResourceLocation SCHOOL_GENERIC_ICON =
            ResourceLocation.fromNamespaceAndPath("spell_power", "textures/mob_effect/generic.png");

    public static Component schoolDisplayName(ResourceLocation schoolId) {
        return Component.literal(TextFormatting.titleCaseWords(schoolId.getPath()));
    }

    private static final ResourceLocation SPELL_BINDING_TABLE_ID =
            ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_binding");

    public static ItemStack spellBindingTableItemStack() {
        return new ItemStack(BuiltInRegistries.ITEM.get(SPELL_BINDING_TABLE_ID));
    }

    public static ItemStack genericScrollItemStack(Optional<ResourceLocation> pool) {
        ItemStack stack = new ItemStack(SpellEngineItems.SCROLL.get());
        pool.ifPresent(p -> stack.set(SpellDataComponents.ITEM_MODEL, ScrollItem.modelIdForPool(p)));
        return stack;
    }

    public static ItemStack bookScrollItemStack(SpellScrollReward reward) {
        return genericScrollItemStack(bookScrollPool(reward));
    }

    public static boolean hasBookSpell(SpellScrollReward reward) {
        return bookScrollPool(reward).isPresent();
    }

    private static Optional<ResourceLocation> bookScrollPool(SpellScrollReward reward) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return Optional.empty();

        long now = System.currentTimeMillis();
        BookIconKey key = new BookIconKey(reward.tierMin(), reward.tierMax(), reward.excludedSpells());
        CachedBookIcon cached = BOOK_ICON_CACHE.get(key);
        if (cached == null || now - cached.timeMs() > 500) {
            if (BOOK_ICON_CACHE.size() > 16) BOOK_ICON_CACHE.clear();
            cached = new CachedBookIcon(now, SpellEngineCompat.equippedBookScrollPool(
                    mc.player, mc.level, reward.tierMin(), reward.tierMax(), reward.excludedSpells()));
            BOOK_ICON_CACHE.put(key, cached);
        }
        return cached.pool();
    }

    private record BookIconKey(int tierMin, int tierMax, List<ResourceLocation> excluded) {}
    private record CachedBookIcon(long timeMs, Optional<ResourceLocation> pool) {}
    private static final Map<BookIconKey, CachedBookIcon> BOOK_ICON_CACHE = new HashMap<>();

    // modelIdForPool already adds the "item/" prefix, so the file to probe is models/<path>.json.
    public static ItemStack genericSpellBookItemStack(ResourceLocation poolId) {
        ResourceLocation modelId = UniversalSpellBookItem.modelIdForPool(poolId);
        ResourceLocation modelFile = ResourceLocation.fromNamespaceAndPath(
                modelId.getNamespace(), "models/" + modelId.getPath() + ".json");
        ItemStack stack = new ItemStack(SpellEngineItems.SPELL_BOOK.get());
        if (Minecraft.getInstance().getResourceManager().getResource(modelFile).isPresent()) {
            stack.set(SpellDataComponents.ITEM_MODEL, modelId);
        }
        return stack;
    }
}
