package com.qeapi.client.compat;

import com.qeapi.compat.ModCompatUtil;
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
import java.util.List;
import java.util.Optional;

// Separate from SpellEngineCompat because a dedicated server never has Spell Engine's client
// classes available. Only call from client-only code, after confirming Spell Engine is loaded.
public final class SpellEngineClientCompat {

    private SpellEngineClientCompat() {}

    public static boolean isLoaded() {
        return ModCompatUtil.isModLoaded("spell_engine");
    }

    // one standalone PNG per spell, addressed by convention from the spell id (not an atlas sprite)
    public static ResourceLocation iconTexture(ResourceLocation spellId) {
        return SpellRender.iconTexture(spellId);
    }

    public static List<Component> tooltipLines(ResourceLocation spellId, Player player) {
        return SpellTooltip.spellEntry(spellId, player, ItemStack.EMPTY, true, 0);
    }

    // first tooltip line, for task/requirement text instead of the raw spell_id; falls back to the id itself
    public static String spellName(ResourceLocation spellId, Player player) {
        List<Component> lines = tooltipLines(spellId, player);
        return lines.isEmpty() ? spellId.toString() : lines.get(0).getString();
    }

    public static Component spellBindText(SpellBindReward reward, Player player) {
        return reward.displayText(reward.spellId().map(id -> spellName(id, player))
                .orElseGet(() -> poolDisplayName(reward.spellPool().orElseThrow())));
    }

    // spell ids in a pool (a Spell Engine registry tag); used to rotate through pool contents in the quest GUI
    public static List<ResourceLocation> spellsInPool(Level level, ResourceLocation poolId) {
        List<ResourceLocation> spells = new ArrayList<>();
        for (Holder<Spell> entry : SpellRegistry.entries(level, poolId)) {
            entry.unwrapKey().ifPresent(key -> spells.add(key.location()));
        }
        return spells;
    }

    // same, but filtered the same way SpellEngineCompat.createSpellScroll rolls its candidates -
    // for previewing every spell a spell_scroll reward with this pool/tier range could actually grant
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

    // Spell Engine's own translation-key convention for a pool (item.<namespace>.<pool_path>, see
    // ScrollItem.onSpellAdded) - resolves to a content mod's themed book name (e.g. "Tome of Frost")
    // where a lang entry exists, falls back to the raw tag otherwise
    public static String poolDisplayName(ResourceLocation poolId) {
        String key = ScrollItem.translationKeyForPool(poolId);
        return Language.getInstance().has(key) ? Component.translatable(key).getString() : "#" + poolId;
    }

    // only icon available for a spell_school selector - Spell Power has no per-school icon
    public static final ResourceLocation SCHOOL_GENERIC_ICON =
            ResourceLocation.fromNamespaceAndPath("spell_power", "textures/mob_effect/generic.png");

    // SpellSchool has no display name of its own (its ownedBoostEffect is a granted status effect
    // like "Arcane Power", not the school's own name) - title-case the id path instead
    public static Component schoolDisplayName(ResourceLocation schoolId) {
        return Component.literal(TextFormatting.titleCaseWords(schoolId.getPath()));
    }

    private static final ResourceLocation SPELL_BINDING_TABLE_ID =
            ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_binding");

    public static ItemStack spellBindingTableItemStack() {
        return new ItemStack(BuiltInRegistries.ITEM.get(SPELL_BINDING_TABLE_ID));
    }

    // Placeholder for previewing SpellScrollReward in the GUI before the real spell is picked at
    // claim time - Spell Engine keys its model presets by pool rather than by spell, so this
    // previews accurately without pre-rolling one.
    public static ItemStack genericScrollItemStack(Optional<ResourceLocation> pool) {
        ItemStack stack = new ItemStack(SpellEngineItems.SCROLL.get());
        pool.ifPresent(p -> stack.set(SpellDataComponents.ITEM_MODEL, ScrollItem.modelIdForPool(p)));
        return stack;
    }

    // Same idea as genericScrollItemStack, but for the pool's themed book (e.g. "Tome of Frost").
    // modelIdForPool already prefixes the path with "item/" (pool wizards:spell_book/frost -> model id
    // wizards:item/spell_book/frost), and a model id resolves to assets/<ns>/models/<path>.json - so the
    // file to probe is models/<path>.json, not models/item/<path>.json. Falls back to the plain
    // spell_engine book when the content mod shipped no themed model, so a book icon always shows.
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
