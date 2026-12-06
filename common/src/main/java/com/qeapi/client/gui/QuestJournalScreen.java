package com.qeapi.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.qeapi.QuestAPI;
import com.qeapi.client.QuestKeybinds;
import com.qeapi.client.compat.SpellEngineClientCompat;
import com.qeapi.compat.LevelZCompat;
import com.qeapi.compat.ModCompatUtil;
import com.qeapi.network.ClientPacketSender;
import com.qeapi.network.packet.JournalEntry;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.requirement.HasItemRequirement;
import com.qeapi.quest.requirement.QuestRequirement;
import com.qeapi.quest.reward.EnchantRandomlyReward;
import com.qeapi.quest.reward.EnchantSpecificReward;
import com.qeapi.quest.reward.OperationBundleReward;
import com.qeapi.quest.reward.IncreaseEnchantSlotsReward;
import com.qeapi.quest.reward.IncreasePowerLevelReward;
import com.qeapi.quest.reward.LevelZSkillLevelReward;
import com.qeapi.quest.reward.QuestReward;
import com.qeapi.quest.reward.RepairItemReward;
import com.qeapi.quest.reward.RewardChoicePool;
import com.qeapi.quest.reward.SetQuestGroupReward;
import com.qeapi.quest.reward.SkillExperienceReward;
import com.qeapi.quest.reward.SkillLevelReward;
import com.qeapi.quest.reward.SpellBindReward;
import com.qeapi.quest.reward.SpellScrollReward;
import com.qeapi.quest.reward.StatusEffectReward;
import com.qeapi.quest.task.ApplyStatusEffectTask;
import com.qeapi.quest.task.BrewPotionTask;
import com.qeapi.quest.task.BringItemTask;
import com.qeapi.quest.task.ConditionalDropTask;
import com.qeapi.quest.task.DealDamageAmountTask;
import com.qeapi.quest.task.DeliverItemTask;
import com.qeapi.quest.task.DoHealingAmountTask;
import com.qeapi.quest.task.EnchantingTask;
import com.qeapi.quest.task.EntityKillTask;
import com.qeapi.quest.task.FindStructureTask;
import com.qeapi.quest.task.ItemUsedTask;
import com.qeapi.quest.task.MineBlockTask;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.quest.task.RaidCompleteTask;
import com.qeapi.quest.task.SpellBindTask;
import com.qeapi.quest.task.SpellCastTask;
import com.qeapi.quest.task.SpellPoolCompleteTask;
import com.qeapi.quest.task.TrialSpawnerCompleteTask;
import com.qeapi.quest.task.VisitBiomeTask;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class QuestJournalScreen extends Screen {

    private static net.minecraft.core.HolderLookup.Provider displayRegistries() {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null ? level.registryAccess() : null;
    }

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/journal.png");

    private static final int GUI_WIDTH = 256;
    private static final int GUI_HEIGHT = 217;
    private static final int TEXTURE_SIZE = 256;

    private static final int TITLE_X = 8;
    private static final int TITLE_Y = 5;

    private static final int SEARCH_X = 8;
    private static final int SEARCH_Y = 25;
    private static final int SEARCH_WIDTH = 241;
    private static final int SEARCH_HEIGHT = 10;

    // shared scrollbar - switches from list to info-box scrolling once a quest is selected
    private static final int SCROLLBAR_X = 8;
    private static final int SCROLLBAR_Y = 38;
    private static final int SCROLLBAR_WIDTH = 12;
    private static final int SCROLLBAR_HEIGHT = 171;

    private static final int LIST_X = 23;
    private static final int LIST_Y = 38;
    private static final int CHECKBOX_WIDTH = 19;
    private static final int TITLEBOX_X = LIST_X + CHECKBOX_WIDTH;
    private static final int TITLEBOX_WIDTH = 101;
    private static final int ROW_HEIGHT = 19;
    private static final int VISIBLE_ROWS = 9;

    // selected-row highlight swatch, baked into the texture just below the rest of the layout
    private static final int SELECTED_ROW_SRC_X = 0;
    private static final int SELECTED_ROW_SRC_Y = 217;
    private static final int SELECTED_ROW_WIDTH = CHECKBOX_WIDTH + TITLEBOX_WIDTH;

    private static final int INFO_X = 148;
    private static final int INFO_Y = 38;
    private static final int INFO_WIDTH = 101;
    private static final int INFO_HEIGHT = 170;

    private static final int ENTITY_BOX_X = 151;
    private static final int ENTITY_BOX_Y = 41;
    private static final int ENTITY_BOX_WIDTH = 32;
    private static final int ENTITY_BOX_HEIGHT = 43;
    // fraction of entity height clipped off the bottom (legs/feet) - see renderEntityPreview
    private static final float ENTITY_PREVIEW_CLIP_FRACTION = 0.22f;
    private static final int ENTITY_PREVIEW_TOP_MARGIN = 3;
    private static final float ENTITY_PREVIEW_YAW = 25f;

    private static final ResourceLocation POWER_LEVEL_ICON = ResourceLocation.fromNamespaceAndPath(
            "dungeon_difficulty", "textures/symbol/power_level.png");

    private static final int INFO_TEXT_X = 150;
    private static final int INFO_TEXT_Y = 87;
    private static final int INFO_TEXT_WIDTH = 97;
    private static final int INFO_TEXT_HEIGHT = 121;

    private static final ResourceLocation WHITE_CHECKMARK = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/white_checkmark.png");
    private static final ResourceLocation GREEN_CHECKMARK = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/green_checkmark.png");
    private static final int CHECKMARK_SIZE = 16;
    private static final int CHECKMARK_INSET = (CHECKBOX_WIDTH - CHECKMARK_SIZE) / 2;
    private static final int COMPLETION_BADGE_SIZE = 8;
    private static final ResourceLocation COMPLETED_CHECKMARK_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/completed_checkmark.png");

    // generic fallback icon for a task/requirement/reward with no real icon of its own
    private static final ResourceLocation DEFAULT_ICON = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/item/quest_item.png");

    // task/requirement/reward icon grid - wraps to a new row once it runs out of horizontal space
    private static final int GRID_CELL_SIZE = 18;
    private static final int GRID_SPACING = 2;
    private static final int GRID_LEFT_INSET = 5;

    // same back-and-forth hover marquee as QuestScreen's quest-name boxes (see computeMarqueeOffset)
    private static final long SCROLL_DELAY_MS = 0;
    private static final long SCROLL_STEP_MS = 150;
    private static final long SCROLL_PAUSE_MS = 2000;

    private static final ResourceLocation DESCRIPTION_BUTTON_ICON = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/description_button.png");
    private static final int DESCRIPTION_BUTTON_ICON_SIZE = 16;
    private static final int DESCRIPTION_BUTTON_HEIGHT = 14;

    // fixed-position row of icon buttons next to the entity preview, not part of the scrolling
    // content - see infoButtons/renderInfoButtons. Only ever one row for now (favorite/coordinates/
    // teleport comfortably fit), but a future add-on registering more here may need this to wrap.
    private static final int INFO_ICON_X = ENTITY_BOX_X + ENTITY_BOX_WIDTH + 2;
    private static final int INFO_ICON_Y = ENTITY_BOX_Y;
    private static final int INFO_ICON_SIZE = 16;
    private static final int INFO_ICON_SPACING = 2;

    private static final ResourceLocation SHOW_COORDINATES_ENABLED = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/show_coordinates_enabled.png");
    private static final ResourceLocation FAVORITE_ENABLED = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/quest_favorite_enabled.png");
    private static final ResourceLocation FAVORITE_DISABLED = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/quest_favorite_disabled.png");
    private static final ResourceLocation TELEPORT_ENABLED = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/show_teleport_enabled.png");
    // same confirm/cancel popup QuestScreen uses before dismissing a quest - not bundled, texture
    // reference only (see FishingTask.DEFAULT_TEXTURE-style convention)
    private static final ResourceLocation CONFIRM_DIALOG_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/confirm_dialog.png");
    private static final int CONFIRM_DIALOG_ATLAS_SIZE = 256;
    private static final int CONFIRM_DIALOG_WIDTH = 130;
    private static final int CONFIRM_DIALOG_HEIGHT = 60;
    private static final int CONFIRM_DIALOG_TEXT_BOX_X = 5;
    private static final int CONFIRM_DIALOG_TEXT_BOX_Y = 5;
    private static final int CONFIRM_DIALOG_TEXT_BOX_WIDTH = 120;
    private static final int CONFIRM_DIALOG_TEXT_BOX_HEIGHT = 27;
    private static final int CONFIRM_DIALOG_YES_X = 6;
    private static final int CONFIRM_DIALOG_NO_X = 74;
    private static final int CONFIRM_DIALOG_BUTTON_Y = 34;
    private static final int CONFIRM_DIALOG_BUTTON_WIDTH = 50;
    private static final int CONFIRM_DIALOG_BUTTON_HEIGHT = 19;
    private static final int CONFIRM_DIALOG_HOVER_U = 0;
    private static final int CONFIRM_DIALOG_HOVER_V = 60;

    private List<JournalEntry> allEntries;
    private List<JournalEntry> visibleEntries;

    private int guiLeft;
    private int guiTop;

    private EditBox searchBox;

    private int listScrollOffset = 0;
    private int infoScrollOffset = 0;
    private int maxInfoScroll = 0;
    private boolean draggingScrollbar = false;

    private int selectedIndex = -1;

    // which list row's title box the mouse is hovering, and when - drives the marquee in renderList
    private int hoveredNameBoxIndex = -1;
    private long nameBoxHoverStartMs = 0;

    private boolean confirmCancelOpen = false;
    private boolean confirmCancelConfirmHovered = false;
    private boolean confirmCancelCancelHovered = false;
    private JournalEntry pendingCancelEntry = null;

    // bookPoolId, when present, renders a spell book icon before the spell icons themselves - the pool's
    // themed book if the content mod ships a model, otherwise the plain spell_engine book
    private record SpellPoolPreview(Optional<ResourceLocation> bookPoolId, List<ResourceLocation> spellIds) {
        SpellPoolPreview(List<ResourceLocation> spellIds) {
            this(Optional.empty(), spellIds);
        }
    }

    // richEntityKillTask/richSpellPool, when present, mean this area's tooltip is drawn by
    // renderEntityKillTooltip/renderSpellPoolTooltip instead of the plain text tooltip - vanilla's
    // tooltip pipeline can't render a live entity/spell icon inline without a mixin into its component
    // dispatch, so this bypasses it entirely for those cases (see renderTooltips). richIcon is the
    // same idea but for a single static icon (deal_damage_amount/do_healing_amount's spell filter).
    private record HoverArea(int x, int y, int width, int height, List<Component> tooltip,
                              Optional<EntityKillTask> richEntityKillTask, Optional<ResourceLocation> richIcon,
                              Optional<SpellPoolPreview> richSpellPool) {
        HoverArea(int x, int y, int width, int height, List<Component> tooltip) {
            this(x, y, width, height, tooltip, Optional.empty(), Optional.empty(), Optional.empty());
        }

        HoverArea(int x, int y, int width, int height, List<Component> tooltip, Optional<EntityKillTask> richEntityKillTask) {
            this(x, y, width, height, tooltip, richEntityKillTask, Optional.empty(), Optional.empty());
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    @FunctionalInterface
    private interface IconRenderer {
        void render(GuiGraphics graphics, int x, int y);
    }

    private record GridIcon(IconRenderer renderer, List<Component> tooltip, Optional<EntityKillTask> richEntityKillTask,
                             Optional<ResourceLocation> richIcon, Optional<SpellPoolPreview> richSpellPool) {
        GridIcon(IconRenderer renderer, List<Component> tooltip) {
            this(renderer, tooltip, Optional.empty(), Optional.empty(), Optional.empty());
        }

        GridIcon(IconRenderer renderer, List<Component> tooltip, Optional<EntityKillTask> richEntityKillTask) {
            this(renderer, tooltip, richEntityKillTask, Optional.empty(), Optional.empty());
        }

        static GridIcon withIcon(IconRenderer renderer, List<Component> tooltip, ResourceLocation icon) {
            return new GridIcon(renderer, tooltip, Optional.empty(), Optional.of(icon), Optional.empty());
        }

        static GridIcon withSpellPool(IconRenderer renderer, List<Component> tooltip, List<ResourceLocation> spellIds) {
            return new GridIcon(renderer, tooltip, Optional.empty(), Optional.empty(), Optional.of(new SpellPoolPreview(spellIds)));
        }

        static GridIcon withSpellPool(IconRenderer renderer, List<Component> tooltip, ResourceLocation bookPoolId,
                                       List<ResourceLocation> spellIds) {
            return new GridIcon(renderer, tooltip, Optional.empty(), Optional.empty(),
                    Optional.of(new SpellPoolPreview(Optional.of(bookPoolId), spellIds)));
        }
    }

    // the row of icon buttons next to the entity preview - deliberately generic so a future add-on
    // (reputation, lore, etc.) can register more here later without touching this screen's rendering.
    // visible() decides whether it shows at all for this entry (e.g. teleport only once unlocked);
    // onClick is a no-op for a purely informational button like Coordinates.
    private record InfoButton(
            java.util.function.Predicate<JournalEntry> visible,
            java.util.function.Function<JournalEntry, ResourceLocation> icon,
            java.util.function.Function<JournalEntry, List<Component>> tooltip,
            java.util.function.Consumer<JournalEntry> onClick
    ) {}

    // Favorite is always visible and always first, per spec - it's the only one that can ever apply
    // to a COMPLETED entry too (the other two are ACTIVE-only by nature).
    private final List<InfoButton> infoButtons = List.of(
            new InfoButton(
                    entry -> true,
                    entry -> entry.favorited() ? FAVORITE_ENABLED : FAVORITE_DISABLED,
                    entry -> List.of(Component.translatable(entry.favorited()
                            ? "gui.quest_api.favorite_quest_disable" : "gui.quest_api.favorite_quest_enable")),
                    entry -> ClientPacketSender.sendToggleFavoriteQuest(entry.entityUuid(), entry.quest().id())
            ),
            new InfoButton(
                    entry -> entry.location().coordinatesKnown(),
                    entry -> SHOW_COORDINATES_ENABLED,
                    entry -> List.of(
                            Component.translatable("gui.quest_api.coordinates_line",
                                    entry.location().pos().getX(), entry.location().pos().getY(), entry.location().pos().getZ()),
                            Component.translatable("gui.quest_api.dimension_line", formatDimension(entry.location().dimension()))),
                    entry -> {}
            ),
            new InfoButton(
                    entry -> entry.status() == JournalEntry.Status.ACTIVE && entry.teleportAvailable(),
                    entry -> TELEPORT_ENABLED,
                    entry -> List.of(Component.translatable("gui.quest_api.teleport_to_entity")),
                    entry -> ClientPacketSender.sendTeleportToJournalGiver(entry.entityUuid(), entry.location().dimension())
            )
    );

    private final List<HoverArea> hoverAreas = new ArrayList<>();

    // the RPG Hub when opened from there, otherwise null (closing goes back to the game)
    private final Screen parent;

    public QuestJournalScreen(List<JournalEntry> entries) {
        this(entries, null);
    }

    public QuestJournalScreen(List<JournalEntry> entries, Screen parent) {
        super(Component.translatable("gui.quest_api.journal_screen.title"));
        this.parent = parent;
        this.allEntries = sortByFavorite(entries);
        this.visibleEntries = this.allEntries;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    // stable sort - the favorited entry (at most one) moves to the top, everything else keeps the
    // server's original order
    private static List<JournalEntry> sortByFavorite(List<JournalEntry> entries) {
        List<JournalEntry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparing(entry -> !entry.favorited()));
        return sorted;
    }

    // Called instead of replacing the screen outright when the server pushes a fresh Journal (after
    // favoriting/cancelling/etc.) - keeps this same screen instance alive so the search filter, scroll
    // position, and selected row all survive the refresh instead of resetting.
    public void updateEntries(List<JournalEntry> entries) {
        JournalEntry previouslySelected = (selectedIndex >= 0 && selectedIndex < visibleEntries.size())
                ? visibleEntries.get(selectedIndex) : null;

        this.allEntries = sortByFavorite(entries);
        this.visibleEntries = filterEntries(searchBox != null ? searchBox.getValue() : "");

        selectedIndex = -1;
        if (previouslySelected != null) {
            for (int i = 0; i < visibleEntries.size(); i++) {
                JournalEntry candidate = visibleEntries.get(i);
                if (candidate.entityUuid().equals(previouslySelected.entityUuid())
                        && candidate.quest().id().equals(previouslySelected.quest().id())) {
                    selectedIndex = i;
                    break;
                }
            }
        }
    }

    @Override
    protected void init() {
        super.init();
        guiLeft = (width - GUI_WIDTH) / 2;
        int minTop = 5;
        int maxTop = height - GUI_HEIGHT - 45;
        int centeredTop = (height - GUI_HEIGHT) / 2 - 10;
        guiTop = Math.max(minTop, Math.min(centeredTop, maxTop));

        searchBox = new EditBox(font, guiLeft + SEARCH_X + 2, guiTop + SEARCH_Y + 1,
                SEARCH_WIDTH - 4, SEARCH_HEIGHT - 2, Component.translatable("gui.quest_api.journal_search"));
        searchBox.setBordered(false);
        searchBox.setTextColor(0xFFFFFF);
        searchBox.setMaxLength(256);
        searchBox.setResponder(this::onSearchChanged);
        addRenderableWidget(searchBox);
    }

    private void onSearchChanged(String query) {
        visibleEntries = filterEntries(query);
        listScrollOffset = 0;
        if (selectedIndex >= visibleEntries.size()) {
            selectedIndex = -1;
        }
    }

    // no ":" -> substring match on quest name; otherwise "key:[v1,v2];key:[v1]" segments, ANDed together.
    // quest_pool isn't a recognized key - pool membership isn't tracked per journal entry.
    private List<JournalEntry> filterEntries(String query) {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) return allEntries;

        if (!trimmed.contains(":")) {
            String needle = trimmed.toLowerCase(Locale.ROOT);
            return allEntries.stream()
                    .filter(e -> e.quest().getDisplayName(displayName(e)).getString().toLowerCase(Locale.ROOT).contains(needle))
                    .toList();
        }

        Map<String, List<String>> filters = parseFilterSyntax(trimmed);
        return allEntries.stream().filter(e -> matchesFilters(e, filters)).toList();
    }

    private Map<String, List<String>> parseFilterSyntax(String query) {
        Map<String, List<String>> result = new HashMap<>();
        for (String segment : query.split(";")) {
            String trimmedSegment = segment.trim();
            int colon = trimmedSegment.indexOf(':');
            if (colon < 0) continue;

            String key = trimmedSegment.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String valuesPart = trimmedSegment.substring(colon + 1).trim();
            if (valuesPart.startsWith("[") && valuesPart.endsWith("]")) {
                valuesPart = valuesPart.substring(1, valuesPart.length() - 1);
            }

            List<String> values = new ArrayList<>();
            for (String value : valuesPart.split(",")) {
                String trimmedValue = value.trim().toLowerCase(Locale.ROOT);
                if (!trimmedValue.isEmpty()) values.add(trimmedValue);
            }
            if (!values.isEmpty()) {
                result.put(key, values);
            }
        }
        return result;
    }

    private boolean matchesFilters(JournalEntry entry, Map<String, List<String>> filters) {
        for (Map.Entry<String, List<String>> filter : filters.entrySet()) {
            boolean matched = switch (filter.getKey()) {
                case "mod_id" -> filter.getValue().contains(entry.quest().id().getNamespace().toLowerCase(Locale.ROOT));
                case "tier" -> filter.getValue().contains(String.valueOf(entry.quest().tier()));
                case "status" -> filter.getValue().contains(
                        entry.status() == JournalEntry.Status.COMPLETED ? "completed" : "accepted");
                case "entity_id" -> filter.getValue().contains(normalizeId(entry.location().entityType().toString()));
                case "quest_id" -> filter.getValue().contains(entry.quest().id().toString().toLowerCase(Locale.ROOT));
                default -> true; // unknown key (e.g. quest_pool) - ignore rather than fail the whole search
            };
            if (!matched) return false;
        }
        return true;
    }

    private String normalizeId(String raw) {
        String value = raw.trim().toLowerCase(Locale.ROOT);
        return value.contains(":") ? value : "minecraft:" + value;
    }

    private boolean isInfoScrollActive() {
        return selectedIndex >= 0 && selectedIndex < visibleEntries.size();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderTransparentBackground(graphics);
        hoverAreas.clear();

        graphics.blit(TEXTURE, guiLeft, guiTop, 0, 0, GUI_WIDTH, GUI_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.drawString(font, Component.translatable("gui.quest_api.journal_title",
                minecraft.player != null ? minecraft.player.getName().getString() : ""),
                guiLeft + TITLE_X, guiTop + TITLE_Y, 0x000000, false);

        renderList(graphics, mouseX, mouseY);

        if (isInfoScrollActive()) {
            JournalEntry selected = visibleEntries.get(selectedIndex);
            renderDetail(graphics, selected, mouseX, mouseY);
            renderInfoButtons(graphics, selected);
        } else {
            int infoX = guiLeft + INFO_TEXT_X;
            int infoY = guiTop + INFO_TEXT_Y;
            graphics.enableScissor(infoX - 2, infoY, infoX + INFO_TEXT_WIDTH, infoY + INFO_TEXT_HEIGHT);
            int lineY = infoY;
            for (FormattedCharSequence line : font.split(Component.translatable("gui.quest_api.no_active_quests"), INFO_TEXT_WIDTH)) {
                graphics.drawString(font, line, infoX, lineY, 0x000000, false);
                lineY += font.lineHeight;
            }
            graphics.disableScissor();
        }

        renderScrollbar(graphics);

        // not super.render(...) - Screen.render() unconditionally calls renderBackground(), which on
        // this NeoForge build always runs the full-screen blur pass, blurring everything drawn above
        searchBox.render(graphics, mouseX, mouseY, partialTick);
        renderTooltips(graphics, mouseX, mouseY);

        if (confirmCancelOpen) {
            renderConfirmCancelDialog(graphics, mouseX, mouseY);
        }
    }

    private void renderList(GuiGraphics graphics, int mouseX, int mouseY) {
        int maxScroll = Math.max(0, visibleEntries.size() - VISIBLE_ROWS);
        listScrollOffset = Math.max(0, Math.min(listScrollOffset, maxScroll));

        int titleboxX = guiLeft + TITLEBOX_X;
        int hoveredIndexThisFrame = -1;
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int index = listScrollOffset + i;
            if (index >= visibleEntries.size()) continue;
            int slotY = guiTop + LIST_Y + (i * ROW_HEIGHT);
            if (mouseX >= titleboxX && mouseX < titleboxX + TITLEBOX_WIDTH
                    && mouseY >= slotY && mouseY < slotY + ROW_HEIGHT) {
                hoveredIndexThisFrame = index;
            }
        }
        if (hoveredIndexThisFrame != hoveredNameBoxIndex) {
            hoveredNameBoxIndex = hoveredIndexThisFrame;
            nameBoxHoverStartMs = System.currentTimeMillis();
        }

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int index = listScrollOffset + i;
            if (index >= visibleEntries.size()) continue;
            JournalEntry entry = visibleEntries.get(index);

            int slotY = guiTop + LIST_Y + (i * ROW_HEIGHT);
            int checkboxX = guiLeft + LIST_X;

            if (index == selectedIndex) {
                graphics.blit(TEXTURE, checkboxX, slotY, SELECTED_ROW_SRC_X, SELECTED_ROW_SRC_Y,
                        SELECTED_ROW_WIDTH, ROW_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
            }

            ResourceLocation checkmark = entry.status() == JournalEntry.Status.COMPLETED ? GREEN_CHECKMARK : WHITE_CHECKMARK;
            graphics.blit(checkmark, checkboxX + CHECKMARK_INSET, slotY + CHECKMARK_INSET,
                    0, 0, CHECKMARK_SIZE, CHECKMARK_SIZE, CHECKMARK_SIZE, CHECKMARK_SIZE);

            String questName = entry.quest().getDisplayName(displayName(entry)).getString();
            int textStartX = titleboxX + 3;
            int maxTextWidth = TITLEBOX_WIDTH - 6;

            // small badge marking the currently-favorited quest, right before its title
            if (entry.favorited()) {
                int badgeY = slotY + (ROW_HEIGHT - INFO_ICON_SIZE) / 2;
                graphics.blit(FAVORITE_ENABLED, titleboxX + 2, badgeY, 0, 0, INFO_ICON_SIZE, INFO_ICON_SIZE, INFO_ICON_SIZE, INFO_ICON_SIZE);
                textStartX += INFO_ICON_SIZE + 2;
                maxTextWidth -= INFO_ICON_SIZE + 2;
            }

            // left bound is textStartX, not the box edge - a favorited row's badge sits before
            // textStartX, and without this the scrolling marquee slides text back over the badge
            graphics.enableScissor(textStartX, slotY + 1, titleboxX + TITLEBOX_WIDTH - 2, slotY + ROW_HEIGHT - 1);
            if (hoveredNameBoxIndex == index && font.width(questName) > maxTextWidth) {
                int maxScrollOffset = font.width(questName) - maxTextWidth + 10;
                long elapsedMs = System.currentTimeMillis() - nameBoxHoverStartMs;
                int scrollOffset = computeMarqueeOffset(elapsedMs, maxScrollOffset);
                graphics.drawString(font, questName, textStartX - scrollOffset, slotY + 6, 0x000000, false);
            } else {
                String displayText = questName;
                if (font.width(questName) > maxTextWidth) {
                    displayText = font.plainSubstrByWidth(questName, maxTextWidth - 6) + "...";
                }
                graphics.drawString(font, displayText, textStartX, slotY + 6, 0x000000, false);
            }
            graphics.disableScissor();
        }
    }

    // wait, scroll to the end, pause, scroll back, repeat - same timing as QuestScreen's quest-name marquee
    private int computeMarqueeOffset(long elapsedMs, int maxScrollOffset) {
        if (maxScrollOffset <= 0) return 0;
        long scrollDurationMs = maxScrollOffset * SCROLL_STEP_MS;
        long cycleMs = SCROLL_DELAY_MS + scrollDurationMs + SCROLL_PAUSE_MS + scrollDurationMs + SCROLL_PAUSE_MS;
        long t = elapsedMs % cycleMs;

        if (t < SCROLL_DELAY_MS) return 0;
        t -= SCROLL_DELAY_MS;
        if (t < scrollDurationMs) return (int) (t / SCROLL_STEP_MS);
        t -= scrollDurationMs;
        if (t < SCROLL_PAUSE_MS) return maxScrollOffset;
        t -= SCROLL_PAUSE_MS;
        if (t < scrollDurationMs) return (int) (maxScrollOffset - t / SCROLL_STEP_MS);
        return 0;
    }

    // COMPLETED entries carry no real progress - synthesize one at full completion so tasks don't
    // render as "0/5" next to their own checkmark
    private QuestProgress resolvedProgress(JournalEntry entry) {
        if (entry.status() == JournalEntry.Status.ACTIVE) {
            return entry.progress().orElseGet(() -> new QuestProgress(entry.quest().id()));
        }
        QuestProgress synthetic = new QuestProgress(entry.quest().id());
        List<QuestTask> tasks = entry.quest().tasks();
        for (int i = 0; i < tasks.size(); i++) {
            synthetic.setTaskProgress(i, tasks.get(i).getTargetAmount());
        }
        return synthetic;
    }

    private void renderDetail(GuiGraphics graphics, JournalEntry entry, int mouseX, int mouseY) {
        int infoX = guiLeft + INFO_TEXT_X;
        int infoY = guiTop + INFO_TEXT_Y;
        int infoWidth = INFO_TEXT_WIDTH;
        int infoHeight = INFO_TEXT_HEIGHT;

        int contentHeight = calculateDetailHeight(entry, infoWidth);
        maxInfoScroll = Math.max(0, contentHeight - infoHeight);
        infoScrollOffset = Math.max(0, Math.min(infoScrollOffset, maxInfoScroll));

        renderEntityPreview(graphics, entry);

        // scissor starts 2px left of infoX, not at it - every icon below draws at (cellX - 2) to align
        // vanilla item rendering with the flat 16x16 texture icons, and clipping exactly at infoX cut
        // that 2px off
        graphics.enableScissor(guiLeft + INFO_TEXT_X - 2, infoY, guiLeft + INFO_TEXT_X + infoWidth, infoY + infoHeight);

        int currentY = infoY - infoScrollOffset;
        Quest quest = entry.quest();
        String entityName = displayName(entry);
        boolean completed = entry.status() == JournalEntry.Status.COMPLETED;
        QuestProgress progress = resolvedProgress(entry);

        // the giver's name, not the quest's - the quest name is already shown in its own title box
        List<FormattedCharSequence> nameLines = font.split(
                Component.literal(entityName).withStyle(ChatFormatting.BOLD), infoWidth);
        for (var line : nameLines) {
            graphics.drawString(font, line, infoX, currentY, 0x000000, false);
            currentY += 10;
        }
        // no separate "Accepted"/"Completed" line - the row's own checkbox icon already shows that
        currentY += 4 + 6;

        currentY = renderDescriptionButton(graphics, quest, entityName, infoX, currentY, infoWidth, infoY, infoHeight);

        if (!quest.requirements().isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.quest_api.requirements").withStyle(ChatFormatting.UNDERLINE),
                    infoX, currentY, 0x000000, false);
            currentY += 12;

            List<GridIcon> requirementIcons = new ArrayList<>();
            for (QuestRequirement requirement : quest.requirements()) {
                requirementIcons.add(new GridIcon(
                        (g, x, y) -> renderRequirementIcon(g, requirement, x, y),
                        List.of(requirement.getDisplayText())));
            }
            currentY = renderIconGrid(graphics, requirementIcons, infoX + GRID_LEFT_INSET, currentY, infoWidth - GRID_LEFT_INSET, infoY, infoHeight);
            currentY += 6;
        }

        graphics.drawString(font, Component.translatable("gui.quest_api.tasks").withStyle(ChatFormatting.UNDERLINE),
                infoX, currentY, 0x000000, false);
        currentY += 12;

        List<GridIcon> taskIcons = new ArrayList<>();
        for (int i = 0; i < quest.tasks().size(); i++) {
            QuestTask task = quest.tasks().get(i);
            if (task instanceof com.qeapi.quest.task.SkippedTask) continue;
            boolean taskComplete = completed || task.isComplete(progress, i);
            int taskIndex = i;
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(resolvedTaskText(task, progress, taskIndex));
            if (task instanceof EntityKillTask killTask) {
                for (Component info : killTask.getDetailedInfo()) {
                    tooltip.add(info.copy().withStyle(ChatFormatting.GRAY));
                }
                for (Component info : spellFilterTooltipLines("task.quest_api.entity_kill", killTask.filters().inSpellIds(),
                        killTask.filters().inSpellPools(), killTask.filters().inSpellSchools())) {
                    tooltip.add(info.copy().withStyle(ChatFormatting.GRAY));
                }
            } else if (task instanceof DealDamageAmountTask dealDamageTask) {
                for (Component info : spellFilterTooltipLines("task.quest_api.deal_damage_amount", dealDamageTask.filters().inSpellIds(),
                        dealDamageTask.filters().inSpellPools(), dealDamageTask.filters().inSpellSchools())) {
                    tooltip.add(info.copy().withStyle(ChatFormatting.GRAY));
                }
            } else if (task instanceof DoHealingAmountTask healTask) {
                for (Component info : spellFilterTooltipLines("task.quest_api.do_healing_amount", healTask.filters().inSpellIds(),
                        healTask.filters().inSpellPools(), healTask.filters().inSpellSchools())) {
                    tooltip.add(info.copy().withStyle(ChatFormatting.GRAY));
                }
            } else if (task instanceof ApplyStatusEffectTask effectTask) {
                for (Component info : spellFilterTooltipLines("task.quest_api.apply_status_effect", effectTask.filters().inSpellIds(),
                        effectTask.filters().inSpellPools(), effectTask.filters().inSpellSchools())) {
                    tooltip.add(info.copy().withStyle(ChatFormatting.GRAY));
                }
            } else if (task instanceof FindStructureTask findTask && findTask.filters().minPowerLevel().isPresent()
                    && ModCompatUtil.isModLoaded("dungeon_difficulty")) {
                tooltip.add(Component.translatable("task.quest_api.entity_kill.min_power_level",
                        findTask.filters().minPowerLevel().get()).withStyle(ChatFormatting.GRAY));
            } else if (task instanceof VisitBiomeTask visitTask && visitTask.minPowerLevel().isPresent()
                    && ModCompatUtil.isModLoaded("dungeon_difficulty")) {
                tooltip.add(Component.translatable("task.quest_api.entity_kill.min_power_level",
                        visitTask.minPowerLevel().get()).withStyle(ChatFormatting.GRAY));
            }
            if (task.choiceGroup().isPresent()) {
                tooltip.add(Component.translatable("gui.quest_api.task_or_hint")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
            IconRenderer renderer = (g, x, y) -> {
                renderTaskIcon(g, task, x, y);
                if (taskComplete) renderGridCompletionBadge(g, x, y);
            };
            if (task instanceof EntityKillTask killTask) {
                taskIcons.add(new GridIcon(renderer, tooltip, Optional.of(killTask)));
            } else if (task instanceof SpellPoolCompleteTask poolCompleteTask && poolCompleteTask.spellPool().isPresent()
                    && SpellEngineClientCompat.isLoaded() && minecraft.level != null) {
                ResourceLocation pool = poolCompleteTask.spellPool().get();
                List<ResourceLocation> spells = SpellEngineClientCompat.spellsInPool(minecraft.level, pool);
                taskIcons.add(GridIcon.withSpellPool(renderer, tooltip, pool, spells));
            } else if ((task instanceof DealDamageAmountTask || task instanceof DoHealingAmountTask) && SpellEngineClientCompat.isLoaded()) {
                List<ResourceLocation> spellIds = task instanceof DealDamageAmountTask dealDamageTask
                        ? dealDamageTask.filters().inSpellIds() : ((DoHealingAmountTask) task).filters().inSpellIds();
                List<ResourceLocation> spellPools = task instanceof DealDamageAmountTask dealDamageTask
                        ? dealDamageTask.filters().inSpellPools() : ((DoHealingAmountTask) task).filters().inSpellPools();
                List<ResourceLocation> spellSchools = task instanceof DealDamageAmountTask dealDamageTask
                        ? dealDamageTask.filters().inSpellSchools() : ((DoHealingAmountTask) task).filters().inSpellSchools();

                ResourceLocation spellIcon = null;
                if (!spellIds.isEmpty()) {
                    spellIcon = SpellEngineClientCompat.iconTexture(spellIds.get(0));
                } else if (!spellPools.isEmpty() && minecraft.level != null) {
                    List<ResourceLocation> poolSpells = SpellEngineClientCompat.spellsInPool(minecraft.level, spellPools.get(0));
                    if (!poolSpells.isEmpty()) {
                        spellIcon = SpellEngineClientCompat.iconTexture(poolSpells.get(0));
                    }
                }
                if (spellIcon == null && !spellSchools.isEmpty()) {
                    spellIcon = SpellEngineClientCompat.SCHOOL_GENERIC_ICON;
                }

                taskIcons.add(spellIcon != null ? GridIcon.withIcon(renderer, tooltip, spellIcon) : new GridIcon(renderer, tooltip));
            } else if (task instanceof ApplyStatusEffectTask effectTask && SpellEngineClientCompat.isLoaded()) {
                taskIcons.add(spellPoolPreviewGridIcon(renderer, tooltip, effectTask.filters().inSpellIds(),
                        effectTask.filters().inSpellPools(), effectTask.filters().inSpellSchools()));
            } else {
                taskIcons.add(new GridIcon(renderer, tooltip));
            }
        }
        currentY = renderIconGrid(graphics, taskIcons, infoX + GRID_LEFT_INSET, currentY, infoWidth - GRID_LEFT_INSET, infoY, infoHeight);
        currentY += 6;

        graphics.drawString(font, Component.translatable("gui.quest_api.rewards").withStyle(ChatFormatting.UNDERLINE),
                infoX, currentY, 0x000000, false);
        currentY += 12;

        List<GridIcon> rewardIcons = new ArrayList<>();
        for (QuestReward reward : quest.rewards()) {
            rewardIcons.add(rewardGridIcon(reward));
        }
        currentY = renderIconGrid(graphics, rewardIcons, infoX + GRID_LEFT_INSET, currentY, infoWidth - GRID_LEFT_INSET, infoY, infoHeight);

        for (RewardChoicePool pool : quest.rewardChoicePools()) {
            int availableCount = (int) pool.options().stream().filter(RewardChoicePool.Option::isAvailable).count();
            Component header = Component.translatable("gui.quest_api.choose_rewards",
                    pool.pick(), pool.pick(), availableCount);
            graphics.drawString(font, header, infoX, currentY, 0x000000, false);
            currentY += 12;

            List<GridIcon> poolIcons = new ArrayList<>();
            for (RewardChoicePool.Option option : pool.options()) {
                if (!option.isAvailable()) continue;
                poolIcons.add(rewardGridIcon(option.reward()));
            }
            currentY = renderIconGrid(graphics, poolIcons, infoX + GRID_LEFT_INSET, currentY, infoWidth - GRID_LEFT_INSET, infoY, infoHeight);
        }

        graphics.disableScissor();
    }

    // hover-only affordance (no click action) - the whole icon+label row is one HoverArea showing the
    // full description as a tooltip, instead of rendering the whole paragraph inline
    private int renderDescriptionButton(GuiGraphics graphics, Quest quest, String entityName,
                                         int x, int y, int maxWidth, int clipY, int clipHeight) {
        graphics.blit(DESCRIPTION_BUTTON_ICON, x - 2, y, 0, 0,
                DESCRIPTION_BUTTON_ICON_SIZE, DESCRIPTION_BUTTON_ICON_SIZE, DESCRIPTION_BUTTON_ICON_SIZE, DESCRIPTION_BUTTON_ICON_SIZE);

        Component label = Component.translatable("gui.quest_api.show_description");
        graphics.drawString(font, label, x + DESCRIPTION_BUTTON_ICON_SIZE - 2, y + 4, 0x000000, false);

        if (y >= clipY && y + DESCRIPTION_BUTTON_HEIGHT <= clipY + clipHeight) {
            hoverAreas.add(new HoverArea(x - 2, y, maxWidth + 2, DESCRIPTION_BUTTON_HEIGHT,
                    List.of(quest.getDescription(entityName))));
        }

        return y + DESCRIPTION_BUTTON_HEIGHT + 4;
    }

    private void renderRequirementIcon(GuiGraphics graphics, QuestRequirement requirement, int x, int y) {
        if (requirement.textureOverrideId().isPresent()) {
            graphics.blit(requirement.textureOverrideId().get(), x - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        }
        if (requirement instanceof HasItemRequirement hasItemRequirement) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(hasItemRequirement.itemId()));
            if (!stack.isEmpty()) {
                graphics.renderItem(stack, x - 2, y);
                return;
            }
        } else if (requirement.getDisplayTexture().isPresent()) {
            graphics.blit(requirement.getDisplayTexture().get(), x - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        }
        graphics.blit(DEFAULT_ICON, x - 2, y, 0, 0, 16, 16, 16, 16);
    }

    // skill_tree_id is a hover-only extra line (see SkillExperienceReward/SkillLevelReward's
    // getDisplayText); spell_bind's spell_id is resolved to the actual name, same as in QuestScreen
    private List<Component> rewardTooltipLines(QuestReward reward) {
        List<Component> lines = new ArrayList<>();
        if (reward instanceof SpellBindReward spellBind && SpellEngineClientCompat.isLoaded() && minecraft.player != null) {
            lines.add(SpellEngineClientCompat.spellBindText(spellBind, minecraft.player));
        } else {
            lines.add(reward.getDisplayText());
        }
        if (reward instanceof SkillExperienceReward skillExp) {
            lines.add(Component.literal(skillExp.skillTreeId().toString()).withStyle(ChatFormatting.GRAY));
        } else if (reward instanceof SkillLevelReward skillLevel) {
            lines.add(Component.literal(skillLevel.skillTreeId().toString()).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    // spell_scroll gets the same rich spell-icon-row tooltip as spell_pool_complete, previewing every
    // spell its pool/tier range could actually roll instead of just a generic scroll icon
    private GridIcon rewardGridIcon(QuestReward reward) {
        if (reward instanceof SpellScrollReward scrollReward && SpellEngineClientCompat.isLoaded() && minecraft.level != null) {
            List<ResourceLocation> spells = scrollReward.spellId().map(List::of).orElseGet(() ->
                    scrollReward.pool().map(pool -> SpellEngineClientCompat.spellsInPool(minecraft.level, pool,
                            scrollReward.tierMin(), scrollReward.tierMax(), scrollReward.excludedSpells())).orElse(List.of()));
            if (!spells.isEmpty()) {
                return scrollReward.pool().isPresent()
                        ? GridIcon.withSpellPool((g, x, y) -> renderRewardIcon(g, reward, x, y), rewardTooltipLines(reward),
                                scrollReward.pool().get(), spells)
                        : GridIcon.withSpellPool((g, x, y) -> renderRewardIcon(g, reward, x, y), rewardTooltipLines(reward), spells);
            }
        }
        if (reward instanceof SpellBindReward spellBind && spellBind.spellPool().isPresent()
                && SpellEngineClientCompat.isLoaded() && minecraft.level != null) {
            ResourceLocation pool = spellBind.spellPool().get();
            return GridIcon.withSpellPool((g, x, y) -> renderRewardIcon(g, reward, x, y), rewardTooltipLines(reward),
                    pool, SpellEngineClientCompat.spellsInPool(minecraft.level, pool));
        }
        return new GridIcon((g, x, y) -> renderRewardIcon(g, reward, x, y), rewardTooltipLines(reward));
    }

    // always shows the first candidate, unlike QuestScreen's rotating icons - no rotation state here.
    // Falls back to DEFAULT_ICON instead of a bullet+text line - every reward always gets a grid icon.
    private void renderRewardIcon(GuiGraphics graphics, QuestReward reward, int x, int y) {
        if (reward.textureOverrideId().isPresent()) {
            graphics.blit(reward.textureOverrideId().get(), x - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        }
        if (reward instanceof StatusEffectReward effectReward) {
            MobEffect effect = effectReward.getEffect();
            if (effect != null) {
                TextureAtlasSprite sprite = minecraft.getMobEffectTextures().get(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect));
                graphics.blit(x - 2, y, 0, 16, 16, sprite);
                return;
            }
        } else if (reward instanceof SpellScrollReward spellScrollReward && SpellEngineClientCompat.isLoaded()) {
            graphics.renderItem(SpellEngineClientCompat.genericScrollItemStack(spellScrollReward.pool()), x - 2, y);
            return;
        } else if (reward instanceof LevelZSkillLevelReward levelZSkillLevel && LevelZCompat.isLoaded()) {
            graphics.blit(LevelZCompat.skillIcon(levelZSkillLevel.skillId()), x - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        } else if (reward instanceof RepairItemReward) {
            graphics.blit(RepairItemReward.DEFAULT_TEXTURE, x - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        } else if (reward instanceof IncreaseEnchantSlotsReward) {
            graphics.blit(IncreaseEnchantSlotsReward.DEFAULT_TEXTURE, x - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        } else if (reward instanceof IncreasePowerLevelReward && ModCompatUtil.isModLoaded("dungeon_difficulty")) {
            graphics.blit(POWER_LEVEL_ICON, x - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        } else if (reward instanceof EnchantRandomlyReward || reward instanceof EnchantSpecificReward) {
            graphics.renderItem(new ItemStack(Items.ENCHANTED_BOOK), x - 2, y);
            return;
        } else if (reward instanceof SpellBindReward spellBindReward && SpellEngineClientCompat.isLoaded()) {
            if (spellBindReward.spellId().isPresent()) {
                graphics.blit(SpellEngineClientCompat.iconTexture(spellBindReward.spellId().get()), x - 2, y, 0, 0, 16, 16, 16, 16);
            } else {
                graphics.renderItem(SpellEngineClientCompat.genericSpellBookItemStack(spellBindReward.spellPool().orElseThrow()), x - 2, y);
            }
            return;
        } else if (reward instanceof SkillExperienceReward || reward instanceof SkillLevelReward || reward instanceof SetQuestGroupReward) {
            graphics.renderItem(new ItemStack(Items.EXPERIENCE_BOTTLE), x - 2, y);
            return;
        } else if (reward instanceof OperationBundleReward enhanceReward && !enhanceReward.operations().isEmpty()) {
            renderRewardIcon(graphics, (QuestReward) enhanceReward.operations().get(0), x, y);
            return;
        }

        Optional<ItemStack> displayItem = reward.getDisplayItem(displayRegistries()).filter(stack -> !stack.isEmpty());
        if (displayItem.isPresent()) {
            graphics.renderItem(displayItem.get(), x - 2, y);
        } else if (reward.getDisplayTexture().isPresent()) {
            graphics.blit(reward.getDisplayTexture().get(), x - 2, y, 0, 0, 16, 16, 16, 16);
        } else {
            graphics.blit(DEFAULT_ICON, x - 2, y, 0, 0, 16, 16, 16, 16);
        }
    }

    // resolves raw spell/pool/school ids to real names via SpellEngineClientCompat when it's loaded;
    // falls back to the task's own raw-id text otherwise
    private Component resolvedTaskText(QuestTask task, QuestProgress progress, int taskIndex) {
        if (!SpellEngineClientCompat.isLoaded() || minecraft.player == null) {
            return task.getDisplayText(progress, taskIndex);
        }

        if (task instanceof SpellCastTask spellCastTask) {
            Optional<String> resolvedName = Optional.empty();
            if (!spellCastTask.spellIds().isEmpty()) {
                resolvedName = Optional.of(SpellEngineClientCompat.spellName(spellCastTask.spellIds().get(0), minecraft.player));
            } else if (!spellCastTask.spellPools().isEmpty()) {
                resolvedName = firstSpellInPool(spellCastTask.spellPools().get(0));
            } else if (!spellCastTask.spellSchools().isEmpty()) {
                // "spell of school Arcane" reads awkwardly as a task name - "Arcane Spell" instead
                resolvedName = Optional.of(SpellEngineClientCompat.schoolDisplayName(spellCastTask.spellSchools().get(0)).getString() + " Spell");
            }
            if (resolvedName.isPresent()) {
                int current = Math.min(progress.getTaskProgress(taskIndex), spellCastTask.amount());
                return Component.translatable("task.quest_api.spell_cast_dynamic",
                        spellCastTask.amount(), resolvedName.get(), current, spellCastTask.amount());
            }
        } else if (task instanceof SpellBindTask spellBindTask
                && (spellBindTask.spellPool().isPresent() || !spellBindTask.spellIds().isEmpty())) {
            Optional<String> resolvedName = !spellBindTask.spellIds().isEmpty()
                    ? Optional.of(spellBindTask.spellIds().stream()
                            .map(id -> SpellEngineClientCompat.spellName(id, minecraft.player))
                            .collect(java.util.stream.Collectors.joining(", ")))
                    : firstSpellInPool(spellBindTask.spellPool().get());
            if (resolvedName.isPresent()) {
                int current = Math.min(progress.getTaskProgress(taskIndex), spellBindTask.amount());
                return Component.translatable("task.quest_api.spell_bind_dynamic",
                        spellBindTask.amount(), resolvedName.get(), current, spellBindTask.amount());
            }
        } else if (task instanceof SpellPoolCompleteTask poolCompleteTask && poolCompleteTask.spellPool().isPresent()) {
            // named after the pool as a whole, not one representative spell like spell_bind/spell_cast
            String resolvedName = SpellEngineClientCompat.poolDisplayName(poolCompleteTask.spellPool().get());
            int current = Math.min(progress.getTaskProgress(taskIndex), poolCompleteTask.amount());
            return Component.translatable("task.quest_api.spell_pool_complete_dynamic",
                    poolCompleteTask.amount(), resolvedName, current, poolCompleteTask.amount());
        }

        return task.getDisplayText(progress, taskIndex);
    }

    private Optional<String> firstSpellInPool(ResourceLocation poolId) {
        if (minecraft.level == null) return Optional.empty();
        List<ResourceLocation> spells = SpellEngineClientCompat.spellsInPool(minecraft.level, poolId);
        return spells.isEmpty() ? Optional.empty() : Optional.of(SpellEngineClientCompat.spellName(spells.get(0), minecraft.player));
    }

    // spell id/pool/school filter lines shared by entity_kill/deal_damage_amount/do_healing_amount -
    // keyPrefix picks the task-appropriate wording, resolved the same way as resolvedTaskText
    private List<Component> spellFilterTooltipLines(String keyPrefix, List<ResourceLocation> spellIds,
                                                      List<ResourceLocation> spellPools, List<ResourceLocation> spellSchools) {
        List<Component> lines = new ArrayList<>();
        boolean resolvable = SpellEngineClientCompat.isLoaded() && minecraft.player != null;

        for (ResourceLocation spellId : spellIds) {
            String name = resolvable ? SpellEngineClientCompat.spellName(spellId, minecraft.player) : spellId.toString();
            lines.add(Component.translatable(keyPrefix + ".in_spell_id", name));
        }
        for (ResourceLocation pool : spellPools) {
            String name = resolvable ? SpellEngineClientCompat.poolDisplayName(pool) : "#" + pool;
            lines.add(Component.translatable(keyPrefix + ".in_spell_pool", name));
        }
        for (ResourceLocation school : spellSchools) {
            String name = resolvable ? SpellEngineClientCompat.schoolDisplayName(school).getString() : school.toString();
            lines.add(Component.translatable(keyPrefix + ".in_spell_school", name));
        }
        return lines;
    }

    // builds a GridIcon previewing whatever a spell filter selects: the pool's full spell list plus
    // its book icon if it names a pool, every named spell's own icon if it names ids, or the generic
    // school icon as a last resort - falls back to the plain (icon-less) GridIcon if unresolvable
    private GridIcon spellPoolPreviewGridIcon(IconRenderer renderer, List<Component> tooltip, List<ResourceLocation> spellIds,
                                               List<ResourceLocation> spellPools, List<ResourceLocation> spellSchools) {
        if (minecraft.level != null) {
            if (!spellPools.isEmpty()) {
                ResourceLocation pool = spellPools.get(0);
                List<ResourceLocation> spells = SpellEngineClientCompat.spellsInPool(minecraft.level, pool);
                if (!spells.isEmpty()) {
                    return GridIcon.withSpellPool(renderer, tooltip, pool, spells);
                }
            } else if (!spellIds.isEmpty()) {
                return GridIcon.withSpellPool(renderer, tooltip, spellIds);
            } else if (!spellSchools.isEmpty()) {
                return GridIcon.withIcon(renderer, tooltip, SpellEngineClientCompat.SCHOOL_GENERIC_ICON);
            }
        }
        return new GridIcon(renderer, tooltip);
    }

    private void renderTaskIcon(GuiGraphics graphics, QuestTask task, int iconX, int y) {
        if (task.textureOverrideId().isPresent()) {
            graphics.blit(task.textureOverrideId().get(), iconX - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        }
        if (task instanceof BringItemTask bringTask) {
            renderTaskItemIcon(graphics, bringTask.getDisplayStack(), iconX, y);
            return;
        }
        if (task instanceof ItemUsedTask itemUsedTask) {
            renderTaskItemIcon(graphics, new ItemStack(BuiltInRegistries.ITEM.get(itemUsedTask.itemId())), iconX, y);
            return;
        }
        if (task instanceof BrewPotionTask brewTask) {
            renderTaskItemIcon(graphics, brewTask.getDisplayStack(), iconX, y);
            return;
        }
        if (task instanceof MineBlockTask) {
            graphics.renderItem(new ItemStack(Items.IRON_PICKAXE), iconX - 2, y);
            return;
        }
        if (task instanceof EnchantingTask) {
            graphics.renderItem(new ItemStack(Items.ENCHANTING_TABLE), iconX - 2, y);
            return;
        }
        if (task instanceof ConditionalDropTask dropTask) {
            renderTaskItemIcon(graphics, dropTask.getDisplayStack(), iconX, y);
            return;
        }
        if (task instanceof DeliverItemTask deliverTask) {
            renderTaskItemIcon(graphics, deliverTask.getDisplayStack(), iconX, y);
            return;
        }
        if (task instanceof SpellBindTask || task instanceof SpellPoolCompleteTask) {
            ItemStack stack = SpellEngineClientCompat.isLoaded()
                    ? SpellEngineClientCompat.spellBindingTableItemStack() : new ItemStack(Items.BOOK);
            graphics.renderItem(stack, iconX - 2, y);
            return;
        }
        if (task instanceof RaidCompleteTask) {
            renderTaskEffectIcon(graphics, MobEffects.RAID_OMEN, iconX, y);
            return;
        }
        if (task instanceof TrialSpawnerCompleteTask) {
            renderTaskEffectIcon(graphics, MobEffects.TRIAL_OMEN, iconX, y);
            return;
        }
        if (task instanceof ApplyStatusEffectTask effectTask && !effectTask.effectIds().isEmpty()) {
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(effectTask.effectIds().get(0));
            if (effect != null) {
                renderTaskEffectIcon(graphics, BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect), iconX, y);
                return;
            }
            graphics.blit(DEFAULT_ICON, iconX - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        }
        if (task instanceof SpellCastTask spellCastTask && SpellEngineClientCompat.isLoaded()) {
            ResourceLocation spellId = !spellCastTask.spellIds().isEmpty() ? spellCastTask.spellIds().get(0) : null;
            if (spellId == null && !spellCastTask.spellPools().isEmpty() && minecraft.level != null) {
                List<ResourceLocation> spells = SpellEngineClientCompat.spellsInPool(minecraft.level, spellCastTask.spellPools().get(0));
                if (!spells.isEmpty()) spellId = spells.get(0);
            }
            if (spellId != null) {
                graphics.blit(SpellEngineClientCompat.iconTexture(spellId), iconX, y, 0, 0, 16, 16, 16, 16);
                return;
            }
            if (!spellCastTask.spellSchools().isEmpty()) {
                graphics.blit(SpellEngineClientCompat.SCHOOL_GENERIC_ICON, iconX, y, 0, 0, 16, 16, 16, 16);
                return;
            }
            graphics.blit(DEFAULT_ICON, iconX - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        }
        if (task.getDisplayTexture().isPresent()) {
            graphics.blit(task.getDisplayTexture().get(), iconX - 2, y, 0, 0, 16, 16, 16, 16);
            return;
        }
        graphics.blit(DEFAULT_ICON, iconX - 2, y, 0, 0, 16, 16, 16, 16);
    }

    private void renderTaskItemIcon(GuiGraphics graphics, ItemStack stack, int iconX, int y) {
        if (!stack.isEmpty()) {
            graphics.renderItem(stack, iconX - 2, y);
        } else {
            graphics.blit(DEFAULT_ICON, iconX - 2, y, 0, 0, 16, 16, 16, 16);
        }
    }

    private void renderTaskEffectIcon(GuiGraphics graphics, Holder<MobEffect> effect, int iconX, int y) {
        TextureAtlasSprite sprite = minecraft.getMobEffectTextures().get(effect);
        graphics.blit(iconX - 2, y, 0, 16, 16, sprite);
    }

    // lays out icons left to right, wrapping to a new row once it runs out of horizontal space -
    // returns the y to continue at, mirrored by iconGridHeight for calculateDetailHeight
    private int renderIconGrid(GuiGraphics graphics, List<GridIcon> icons, int x, int y, int maxWidth, int clipY, int clipHeight) {
        if (icons.isEmpty()) return y;
        int cols = Math.max(1, (maxWidth + GRID_SPACING) / (GRID_CELL_SIZE + GRID_SPACING));
        int cursorX = x;
        int cursorY = y;
        int col = 0;
        for (GridIcon icon : icons) {
            if (col >= cols) {
                col = 0;
                cursorX = x;
                cursorY += GRID_CELL_SIZE + GRID_SPACING;
            }
            icon.renderer().render(graphics, cursorX, cursorY);
            if (cursorY >= clipY && cursorY + GRID_CELL_SIZE <= clipY + clipHeight) {
                hoverAreas.add(new HoverArea(cursorX, cursorY, GRID_CELL_SIZE, GRID_CELL_SIZE,
                        icon.tooltip(), icon.richEntityKillTask(), icon.richIcon(), icon.richSpellPool()));
            }
            cursorX += GRID_CELL_SIZE + GRID_SPACING;
            col++;
        }
        return cursorY + GRID_CELL_SIZE + GRID_SPACING;
    }

    // Z-pushed since item/entity icons depth-test and a plain blit would render behind them
    private void renderGridCompletionBadge(GuiGraphics graphics, int cellX, int cellY) {
        graphics.pose().pushPose();
        graphics.pose().translate(cellX + GRID_CELL_SIZE - COMPLETION_BADGE_SIZE - 2, cellY, 200);
        graphics.blit(COMPLETED_CHECKMARK_TEXTURE, 0, 0, 0, 0,
                COMPLETION_BADGE_SIZE, COMPLETION_BADGE_SIZE, COMPLETION_BADGE_SIZE, COMPLETION_BADGE_SIZE);
        graphics.pose().popPose();
    }

    private int calculateDetailHeight(JournalEntry entry, int infoWidth) {
        Quest quest = entry.quest();

        // must match the entity-name line count actually rendered in renderDetail - a flat guess here
        // desyncs from a long giver name and quietly cuts the bottom of the scrollable content off
        int nameLines = font.split(Component.literal(displayName(entry)).withStyle(ChatFormatting.BOLD), infoWidth).size();
        int height = nameLines * 10 + 4; // name
        height += 4 + 6; // spacing (no separate status line - see renderDetail)
        height += DESCRIPTION_BUTTON_HEIGHT + 4;

        if (!quest.requirements().isEmpty()) {
            height += 12;
            height += iconGridHeight(quest.requirements().size(), infoWidth - GRID_LEFT_INSET);
            height += 6;
        }

        height += 12;
        height += iconGridHeight((int) quest.tasks().stream()
                .filter(t -> !(t instanceof com.qeapi.quest.task.SkippedTask)).count(), infoWidth - GRID_LEFT_INSET);
        height += 6;

        height += 12;
        height += iconGridHeight(quest.rewards().size(), infoWidth - GRID_LEFT_INSET);

        for (RewardChoicePool pool : quest.rewardChoicePools()) {
            height += 12;
            int availableCount = (int) pool.options().stream().filter(RewardChoicePool.Option::isAvailable).count();
            height += iconGridHeight(availableCount, infoWidth - GRID_LEFT_INSET);
        }
        return height;
    }

    private int iconGridHeight(int itemCount, int maxWidth) {
        if (itemCount == 0) return 0;
        int cols = Math.max(1, (maxWidth + GRID_SPACING) / (GRID_CELL_SIZE + GRID_SPACING));
        int rows = (itemCount + cols - 1) / cols;
        return rows * (GRID_CELL_SIZE + GRID_SPACING);
    }

    private String displayName(JournalEntry entry) {
        String stored = entry.location().displayName();
        if (stored != null && !stored.isEmpty()) {
            return stored;
        }
        return Component.translatable(entry.location().entityType().toLanguageKey("entity")).getString();
    }

    private String formatDimension(ResourceLocation dimension) {
        return com.qeapi.util.TextFormatting.titleCaseWords(dimension.getPath());
    }

    // a freshly-spawned preview entity starts with no profession/outfit of its own, so a villager
    // giver would otherwise always render as the plain unemployed look regardless of its real
    // profession - apply the snapshotted villagerProfession (see QuestGiverLocation.of) if there is one
    private Entity createPreviewEntity(JournalEntry.GiverLocation location) {
        if (minecraft == null || minecraft.level == null) return null;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(location.entityType());
        try {
            Entity entity = type.create(minecraft.level);
            if (entity instanceof Villager villager) {
                location.villagerProfession().ifPresent(professionId -> {
                    VillagerProfession profession = BuiltInRegistries.VILLAGER_PROFESSION.get(professionId);
                    if (profession != null) {
                        villager.setVillagerData(villager.getVillagerData().setProfession(profession));
                    }
                });
            }
            return entity;
        } catch (Exception e) {
            return null;
        }
    }

    private void renderEntityPreview(GuiGraphics graphics, JournalEntry entry) {
        Entity previewEntity = createPreviewEntity(entry.location());
        if (previewEntity == null) return;

        int boxX = guiLeft + ENTITY_BOX_X;
        int boxY = guiTop + ENTITY_BOX_Y;

        graphics.enableScissor(boxX, boxY, boxX + ENTITY_BOX_WIDTH, boxY + ENTITY_BOX_HEIGHT);

        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();

        float bbHeight = previewEntity.getBbHeight();
        float visibleHeight = bbHeight * (1f - ENTITY_PREVIEW_CLIP_FRACTION);
        float scale = (ENTITY_BOX_HEIGHT - ENTITY_PREVIEW_TOP_MARGIN) / visibleHeight;
        float feetY = boxY + ENTITY_BOX_HEIGHT + bbHeight * ENTITY_PREVIEW_CLIP_FRACTION * scale;

        poseStack.translate(boxX + ENTITY_BOX_WIDTH / 2f, feetY, 50);
        poseStack.scale(scale, -scale, scale);

        if (previewEntity instanceof LivingEntity living) {
            living.yBodyRot = ENTITY_PREVIEW_YAW;
            living.yBodyRotO = ENTITY_PREVIEW_YAW;
            living.yHeadRot = ENTITY_PREVIEW_YAW;
            living.yHeadRotO = ENTITY_PREVIEW_YAW;
            living.setYRot(ENTITY_PREVIEW_YAW);
            living.setXRot(0);
        }

        var dispatcher = minecraft.getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        dispatcher.render(previewEntity, 0, 0, 0, 0, 1.0f, poseStack, graphics.bufferSource(), 0xF000F0);
        dispatcher.setRenderShadow(true);
        graphics.flush();

        poseStack.popPose();
        graphics.disableScissor();
    }

    private void renderScrollbar(GuiGraphics graphics) {
        boolean infoActive = isInfoScrollActive();
        int maxScroll = infoActive ? maxInfoScroll : Math.max(0, visibleEntries.size() - VISIBLE_ROWS);
        if (maxScroll <= 0) return;

        int scrollOffset = infoActive ? infoScrollOffset : listScrollOffset;
        int trackHeight = SCROLLBAR_HEIGHT - CommonGuiTextures.SCROLLER_HEIGHT;
        float scrollPercent = (float) scrollOffset / maxScroll;
        int thumbY = guiTop + SCROLLBAR_Y + (int) (scrollPercent * trackHeight);

        graphics.blit(CommonGuiTextures.SCROLLER, guiLeft + SCROLLBAR_X, thumbY,
                CommonGuiTextures.SCROLLER_U, CommonGuiTextures.SCROLLER_V,
                CommonGuiTextures.SCROLLER_WIDTH, CommonGuiTextures.SCROLLER_HEIGHT,
                CommonGuiTextures.SCROLLER_ATLAS_SIZE, CommonGuiTextures.SCROLLER_ATLAS_SIZE);
    }

    // manually pre-wrapped instead of handed to renderComponentTooltip directly - NeoForge's
    // gatherTooltipComponentsFromElements only wraps a long unsplit line when it's too wide to fit
    // on EITHER side of the cursor, so a merely-long paragraph (a quest description, say) could
    // render as one oversized line that runs off-screen instead of wrapping, silently losing the rest
    private void renderTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        for (HoverArea area : hoverAreas) {
            if (area.contains(mouseX, mouseY)) {
                if (area.richEntityKillTask().isPresent()) {
                    renderEntityKillTooltip(graphics, area.richEntityKillTask().get(), area.tooltip(), mouseX, mouseY);
                } else if (area.richIcon().isPresent()) {
                    renderIconTooltip(graphics, area.richIcon().get(), area.tooltip(), mouseX, mouseY);
                } else if (area.richSpellPool().isPresent()) {
                    renderSpellPoolTooltip(graphics, area.richSpellPool().get(), area.tooltip(), mouseX, mouseY);
                } else {
                    int wrapWidth = Math.max(width / 2, 200);
                    List<FormattedCharSequence> lines = new ArrayList<>();
                    for (Component line : area.tooltip()) {
                        lines.addAll(font.split(line, wrapWidth));
                    }
                    graphics.renderTooltip(font, lines, mouseX, mouseY);
                }
                break;
            }
        }
    }

    // Custom-drawn instead of going through vanilla's tooltip pipeline, since rendering a live entity
    // (or a spell icon) inline requires a custom ClientTooltipComponent, and wiring one in means
    // mixing into ClientTooltipComponent.create's hardcoded dispatch - this sidesteps that entirely by
    // drawing its own small box, styled like vanilla's own tooltip but not pixel-identical to it.
    private void renderEntityKillTooltip(GuiGraphics graphics, EntityKillTask killTask, List<Component> textLines,
                                          int mouseX, int mouseY) {
        int wrapWidth = Math.max(width / 2, 200);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component line : textLines) {
            lines.addAll(font.split(line, wrapWidth));
        }

        EntityType<?> displayEntity = firstEntityType(killTask.entityIds(), killTask.entityTags());

        ItemStack bookIcon = null;
        ResourceLocation spellIcon = null;
        if (SpellEngineClientCompat.isLoaded()) {
            if (!killTask.filters().inSpellIds().isEmpty()) {
                spellIcon = SpellEngineClientCompat.iconTexture(killTask.filters().inSpellIds().get(0));
            } else if (!killTask.filters().inSpellPools().isEmpty() && minecraft.level != null) {
                bookIcon = SpellEngineClientCompat.genericSpellBookItemStack(killTask.filters().inSpellPools().get(0));
                List<ResourceLocation> spells = SpellEngineClientCompat.spellsInPool(minecraft.level, killTask.filters().inSpellPools().get(0));
                if (!spells.isEmpty()) {
                    spellIcon = SpellEngineClientCompat.iconTexture(spells.get(0));
                }
            }
            if (spellIcon == null && bookIcon == null && !killTask.filters().inSpellSchools().isEmpty()) {
                spellIcon = SpellEngineClientCompat.SCHOOL_GENERIC_ICON;
            }
        }

        boolean hasIconRow = displayEntity != null || bookIcon != null || spellIcon != null;
        int iconRowHeight = hasIconRow ? 20 : 0;

        int textWidth = 0;
        for (FormattedCharSequence line : lines) {
            textWidth = Math.max(textWidth, font.width(line));
        }
        int iconRowWidth = (displayEntity != null ? 20 : 0) + (bookIcon != null ? 20 : 0) + (spellIcon != null ? 16 : 0);
        int boxWidth = Math.max(textWidth, iconRowWidth) + 8;
        int boxHeight = iconRowHeight + lines.size() * 10 + 8;

        int boxX = mouseX + 12;
        if (boxX + boxWidth + 4 > this.width) {
            boxX = mouseX - 12 - boxWidth;
        }
        boxX = Math.max(4, Math.min(boxX, this.width - boxWidth - 4));
        int boxY = Math.max(4, Math.min(mouseY - 12, this.height - boxHeight - 4));

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);

        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xF0100010);
        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + 1, 0x505000FF);
        graphics.fill(boxX, boxY + boxHeight - 1, boxX + boxWidth, boxY + boxHeight, 0x5028007F);
        graphics.fill(boxX, boxY, boxX + 1, boxY + boxHeight, 0x505000FF);
        graphics.fill(boxX + boxWidth - 1, boxY, boxX + boxWidth, boxY + boxHeight, 0x5028007F);

        int cursorY = boxY + 4;
        if (hasIconRow) {
            int iconX = boxX + 4;
            if (displayEntity != null && minecraft.level != null) {
                try {
                    Entity previewEntity = displayEntity.create(minecraft.level);
                    if (previewEntity != null) {
                        renderTooltipEntityIcon(graphics, iconX + 8, cursorY + 16, previewEntity);
                    }
                } catch (Exception ignored) {}
                iconX += 20;
            }
            if (bookIcon != null) {
                graphics.renderItem(bookIcon, iconX, cursorY);
                iconX += 20;
            }
            if (spellIcon != null) {
                graphics.blit(spellIcon, iconX, cursorY, 0, 0, 16, 16, 16, 16);
            }
            cursorY += iconRowHeight;
        }

        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, boxX + 4, cursorY, 0xF0F0F0, true);
            cursorY += 10;
        }

        graphics.pose().popPose();
    }

    // same styled box as renderEntityKillTooltip, but with one static icon instead of a live entity/spell
    private void renderIconTooltip(GuiGraphics graphics, ResourceLocation icon, List<Component> textLines, int mouseX, int mouseY) {
        int wrapWidth = Math.max(width / 2, 200);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component line : textLines) {
            lines.addAll(font.split(line, wrapWidth));
        }

        int textWidth = 0;
        for (FormattedCharSequence line : lines) {
            textWidth = Math.max(textWidth, font.width(line));
        }
        int boxWidth = Math.max(textWidth, 16) + 8;
        int boxHeight = 20 + lines.size() * 10 + 8;

        int boxX = mouseX + 12;
        if (boxX + boxWidth + 4 > this.width) {
            boxX = mouseX - 12 - boxWidth;
        }
        boxX = Math.max(4, Math.min(boxX, this.width - boxWidth - 4));
        int boxY = Math.max(4, Math.min(mouseY - 12, this.height - boxHeight - 4));

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);

        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xF0100010);
        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + 1, 0x505000FF);
        graphics.fill(boxX, boxY + boxHeight - 1, boxX + boxWidth, boxY + boxHeight, 0x5028007F);
        graphics.fill(boxX, boxY, boxX + 1, boxY + boxHeight, 0x505000FF);
        graphics.fill(boxX + boxWidth - 1, boxY, boxX + boxWidth, boxY + boxHeight, 0x5028007F);

        int cursorY = boxY + 4;
        graphics.blit(icon, boxX + 4, cursorY, 0, 0, 16, 16, 16, 16);
        cursorY += 20;

        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, boxX + 4, cursorY, 0xF0F0F0, true);
            cursorY += 10;
        }

        graphics.pose().popPose();
    }

    // same styled box as renderEntityKillTooltip, but with a row of every spell icon in the pool (plus
    // the pool's own book icon in front, if one exists) - spell_pool_complete needs all of them bound,
    // not just one, unlike spell_bind/spell_cast
    private void renderSpellPoolTooltip(GuiGraphics graphics, SpellPoolPreview preview, List<Component> textLines,
                                         int mouseX, int mouseY) {
        int wrapWidth = Math.max(width / 2, 200);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component line : textLines) {
            lines.addAll(font.split(line, wrapWidth));
        }

        Optional<ItemStack> bookIcon = preview.bookPoolId().map(SpellEngineClientCompat::genericSpellBookItemStack);
        int iconCount = preview.spellIds().size() + (bookIcon.isPresent() ? 1 : 0);
        int iconRowWidth = iconCount == 0 ? 0 : iconCount * 18 - 2;
        int iconRowHeight = iconCount == 0 ? 0 : 20;

        int textWidth = 0;
        for (FormattedCharSequence line : lines) {
            textWidth = Math.max(textWidth, font.width(line));
        }
        int boxWidth = Math.max(textWidth, iconRowWidth) + 8;
        int boxHeight = iconRowHeight + lines.size() * 10 + 8;

        int boxX = mouseX + 12;
        if (boxX + boxWidth + 4 > this.width) {
            boxX = mouseX - 12 - boxWidth;
        }
        boxX = Math.max(4, Math.min(boxX, this.width - boxWidth - 4));
        int boxY = Math.max(4, Math.min(mouseY - 12, this.height - boxHeight - 4));

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);

        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xF0100010);
        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + 1, 0x505000FF);
        graphics.fill(boxX, boxY + boxHeight - 1, boxX + boxWidth, boxY + boxHeight, 0x5028007F);
        graphics.fill(boxX, boxY, boxX + 1, boxY + boxHeight, 0x505000FF);
        graphics.fill(boxX + boxWidth - 1, boxY, boxX + boxWidth, boxY + boxHeight, 0x5028007F);

        int cursorY = boxY + 4;
        if (iconCount > 0) {
            int iconX = boxX + 4;
            if (bookIcon.isPresent()) {
                graphics.renderItem(bookIcon.get(), iconX, cursorY);
                iconX += 18;
            }
            for (ResourceLocation spellId : preview.spellIds()) {
                graphics.blit(SpellEngineClientCompat.iconTexture(spellId), iconX, cursorY, 0, 0, 16, 16, 16, 16);
                iconX += 18;
            }
            cursorY += iconRowHeight;
        }

        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, boxX + 4, cursorY, 0xF0F0F0, true);
            cursorY += 10;
        }

        graphics.pose().popPose();
    }

    private EntityType<?> firstEntityType(List<ResourceLocation> entityIds, List<TagKey<EntityType<?>>> entityTags) {
        for (ResourceLocation id : entityIds) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
            if (type != null) return type;
        }
        for (TagKey<EntityType<?>> tagKey : entityTags) {
            var tagOptional = BuiltInRegistries.ENTITY_TYPE.getTag(tagKey);
            if (tagOptional.isPresent()) {
                var iterator = tagOptional.get().iterator();
                if (iterator.hasNext()) return iterator.next().value();
            }
        }
        return null;
    }

    // used only inside renderEntityKillTooltip - a flat front-facing render, no crop/zoom math needed
    // since it's just a small icon shrunk to fit
    private void renderTooltipEntityIcon(GuiGraphics graphics, int x, int y, Entity entity) {
        // (x,y) is the entity's feet, not its center - the model draws upward from there
        graphics.fill(x - 9, y - 16, x + 9, y + 2, 0xFFC0C0C0);

        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();
        poseStack.translate(x, y, 50);
        float scale = 14f / Math.max(entity.getBbWidth(), entity.getBbHeight());
        poseStack.scale(scale, -scale, scale);

        if (entity instanceof LivingEntity living) {
            living.yBodyRot = 0;
            living.yBodyRotO = 0;
            living.yHeadRot = 0;
            living.yHeadRotO = 0;
            living.setYRot(0);
            living.setXRot(0);
        }

        var dispatcher = minecraft.getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        dispatcher.render(entity, 0, 0, 0, 0, 1.0f, poseStack, graphics.bufferSource(), 0xF000F0);
        graphics.flush();
        dispatcher.setRenderShadow(true);

        poseStack.popPose();
    }

    // "intelligent" per the spec: a button that isn't visible() for this entry (config disabled,
    // coordinates hidden, quest not yet unlocked for teleport, ...) is skipped entirely rather than
    // shown disabled, so the row never has gaps for features that don't apply right now
    private void renderInfoButtons(GuiGraphics graphics, JournalEntry entry) {
        int x = guiLeft + INFO_ICON_X;
        int y = guiTop + INFO_ICON_Y;
        for (InfoButton button : infoButtons) {
            if (!button.visible().test(entry)) continue;
            graphics.blit(button.icon().apply(entry), x, y, 0, 0, INFO_ICON_SIZE, INFO_ICON_SIZE, INFO_ICON_SIZE, INFO_ICON_SIZE);
            hoverAreas.add(new HoverArea(x, y, INFO_ICON_SIZE, INFO_ICON_SIZE, button.tooltip().apply(entry)));
            x += INFO_ICON_SIZE + INFO_ICON_SPACING;
        }
    }

    // same confirm/cancel popup as QuestScreen's dismiss flow, reusing its lang keys and texture.
    // Pushed well above the entity preview's own Z (see renderEntityPreview/renderTaskEntityIcon,
    // both translate to z=50) so the dialog isn't clipped by whatever the preview left in the depth
    // buffer at the pixels the two happen to overlap.
    private void renderConfirmCancelDialog(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 500);

        graphics.fill(0, 0, width, height, 0x80000000);

        int dialogX = guiLeft + (GUI_WIDTH - CONFIRM_DIALOG_WIDTH) / 2;
        int dialogY = guiTop + (GUI_HEIGHT - CONFIRM_DIALOG_HEIGHT) / 2;

        graphics.blit(CONFIRM_DIALOG_TEXTURE, dialogX, dialogY, 0, 0,
                CONFIRM_DIALOG_WIDTH, CONFIRM_DIALOG_HEIGHT, CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);

        int yesX = dialogX + CONFIRM_DIALOG_YES_X;
        int noX = dialogX + CONFIRM_DIALOG_NO_X;
        int buttonY = dialogY + CONFIRM_DIALOG_BUTTON_Y;

        confirmCancelConfirmHovered = mouseX >= yesX && mouseX < yesX + CONFIRM_DIALOG_BUTTON_WIDTH
                && mouseY >= buttonY && mouseY < buttonY + CONFIRM_DIALOG_BUTTON_HEIGHT;
        confirmCancelCancelHovered = mouseX >= noX && mouseX < noX + CONFIRM_DIALOG_BUTTON_WIDTH
                && mouseY >= buttonY && mouseY < buttonY + CONFIRM_DIALOG_BUTTON_HEIGHT;

        graphics.blit(CONFIRM_DIALOG_TEXTURE, yesX, buttonY, CONFIRM_DIALOG_YES_X, CONFIRM_DIALOG_BUTTON_Y,
                CONFIRM_DIALOG_BUTTON_WIDTH, CONFIRM_DIALOG_BUTTON_HEIGHT, CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);
        graphics.blit(CONFIRM_DIALOG_TEXTURE, noX, buttonY, CONFIRM_DIALOG_NO_X, CONFIRM_DIALOG_BUTTON_Y,
                CONFIRM_DIALOG_BUTTON_WIDTH, CONFIRM_DIALOG_BUTTON_HEIGHT, CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);

        if (confirmCancelConfirmHovered) {
            graphics.blit(CONFIRM_DIALOG_TEXTURE, yesX, buttonY, CONFIRM_DIALOG_HOVER_U, CONFIRM_DIALOG_HOVER_V,
                    CONFIRM_DIALOG_BUTTON_WIDTH, CONFIRM_DIALOG_BUTTON_HEIGHT, CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);
        }
        if (confirmCancelCancelHovered) {
            graphics.blit(CONFIRM_DIALOG_TEXTURE, noX, buttonY, CONFIRM_DIALOG_HOVER_U, CONFIRM_DIALOG_HOVER_V,
                    CONFIRM_DIALOG_BUTTON_WIDTH, CONFIRM_DIALOG_BUTTON_HEIGHT, CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);
        }

        Component message = Component.translatable("gui.quest_api.confirm_dismiss_message");
        drawWrappedCenteredText(graphics, message, dialogX + CONFIRM_DIALOG_TEXT_BOX_X,
                dialogY + CONFIRM_DIALOG_TEXT_BOX_Y, CONFIRM_DIALOG_TEXT_BOX_WIDTH, CONFIRM_DIALOG_TEXT_BOX_HEIGHT, 0x404040);

        Component confirmText = Component.translatable("gui.quest_api.confirm_dismiss");
        Component cancelText = Component.translatable("gui.quest_api.cancel_dismiss");
        graphics.drawString(font, confirmText,
                yesX + (CONFIRM_DIALOG_BUTTON_WIDTH - font.width(confirmText)) / 2,
                buttonY + (CONFIRM_DIALOG_BUTTON_HEIGHT - 8) / 2, 0x404040, false);
        graphics.drawString(font, cancelText,
                noX + (CONFIRM_DIALOG_BUTTON_WIDTH - font.width(cancelText)) / 2,
                buttonY + (CONFIRM_DIALOG_BUTTON_HEIGHT - 8) / 2, 0x404040, false);

        graphics.pose().popPose();
    }

    private void drawWrappedCenteredText(GuiGraphics graphics, Component text, int boxX, int boxY,
                                          int boxWidth, int boxHeight, int color) {
        List<FormattedCharSequence> lines = font.split(text, boxWidth);
        int totalHeight = lines.size() * font.lineHeight;
        int startY = boxY + Math.max(0, (boxHeight - totalHeight) / 2);
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            int lineX = boxX + (boxWidth - font.width(line)) / 2;
            graphics.drawString(font, line, lineX, startY + i * font.lineHeight, color, false);
        }
    }

    // Vanilla only feeds key clicks into KeyMapping.consumeClick() while no Screen is open, so
    // toggling closed with the same key has to be caught here instead of QuestKeybinds.tick().
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!searchBox.isFocused() && QuestKeybinds.OPEN_ACTIVE_QUESTS.matches(keyCode, scanCode)) {
            minecraft.setScreen(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (confirmCancelOpen) {
                int dialogX = guiLeft + (GUI_WIDTH - CONFIRM_DIALOG_WIDTH) / 2;
                int dialogY = guiTop + (GUI_HEIGHT - CONFIRM_DIALOG_HEIGHT) / 2;
                int buttonY = dialogY + CONFIRM_DIALOG_BUTTON_Y;
                int confirmX = dialogX + CONFIRM_DIALOG_YES_X;
                int cancelX = dialogX + CONFIRM_DIALOG_NO_X;

                if (mouseX >= confirmX && mouseX < confirmX + CONFIRM_DIALOG_BUTTON_WIDTH
                        && mouseY >= buttonY && mouseY < buttonY + CONFIRM_DIALOG_BUTTON_HEIGHT) {
                    confirmCancelOpen = false;
                    if (pendingCancelEntry != null) {
                        ClientPacketSender.sendDismissJournalQuest(
                                pendingCancelEntry.entityUuid(), pendingCancelEntry.location().dimension());
                    }
                    pendingCancelEntry = null;
                    return true;
                }
                if (mouseX >= cancelX && mouseX < cancelX + CONFIRM_DIALOG_BUTTON_WIDTH
                        && mouseY >= buttonY && mouseY < buttonY + CONFIRM_DIALOG_BUTTON_HEIGHT) {
                    confirmCancelOpen = false;
                    pendingCancelEntry = null;
                    return true;
                }
                return true; // swallow clicks elsewhere while the dialog is open
            }

            if (isInfoScrollActive()) {
                JournalEntry selected = visibleEntries.get(selectedIndex);
                int bx = guiLeft + INFO_ICON_X;
                int by = guiTop + INFO_ICON_Y;
                for (InfoButton infoButton : infoButtons) {
                    if (!infoButton.visible().test(selected)) continue;
                    if (mouseX >= bx && mouseX < bx + INFO_ICON_SIZE && mouseY >= by && mouseY < by + INFO_ICON_SIZE) {
                        infoButton.onClick().accept(selected);
                        return true;
                    }
                    bx += INFO_ICON_SIZE + INFO_ICON_SPACING;
                }
            }

            for (int i = 0; i < VISIBLE_ROWS; i++) {
                int index = listScrollOffset + i;
                if (index >= visibleEntries.size()) continue;
                int slotY = guiTop + LIST_Y + (i * ROW_HEIGHT);
                int checkboxX = guiLeft + LIST_X;
                int titleboxX = guiLeft + TITLEBOX_X;

                // same convention as QuestScreen's checkbox: first click just opens the row, same as
                // clicking the title box - only a SECOND click, once it's already selected and active,
                // raises the confirm-cancel dialog (completed entries have nothing left to cancel)
                if (mouseX >= checkboxX && mouseX < checkboxX + CHECKBOX_WIDTH
                        && mouseY >= slotY && mouseY < slotY + ROW_HEIGHT) {
                    if (index != selectedIndex) {
                        selectedIndex = index;
                        infoScrollOffset = 0;
                        return true;
                    }
                    JournalEntry entry = visibleEntries.get(index);
                    if (entry.status() == JournalEntry.Status.ACTIVE) {
                        confirmCancelOpen = true;
                        pendingCancelEntry = entry;
                    }
                    return true;
                }

                if (mouseX >= titleboxX && mouseX < titleboxX + TITLEBOX_WIDTH
                        && mouseY >= slotY && mouseY < slotY + ROW_HEIGHT) {
                    selectedIndex = (selectedIndex == index) ? -1 : index;
                    infoScrollOffset = 0;
                    return true;
                }
            }

            int scrollbarX = guiLeft + SCROLLBAR_X;
            boolean infoActive = isInfoScrollActive();
            int maxScroll = infoActive ? maxInfoScroll : Math.max(0, visibleEntries.size() - VISIBLE_ROWS);
            if (maxScroll > 0 && mouseX >= scrollbarX && mouseX < scrollbarX + SCROLLBAR_WIDTH
                    && mouseY >= guiTop + SCROLLBAR_Y && mouseY < guiTop + SCROLLBAR_Y + SCROLLBAR_HEIGHT) {
                draggingScrollbar = true;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (confirmCancelOpen) {
            return true;
        }
        if (draggingScrollbar) {
            boolean infoActive = isInfoScrollActive();
            int maxScroll = infoActive ? maxInfoScroll : Math.max(0, visibleEntries.size() - VISIBLE_ROWS);
            if (maxScroll <= 0) return true;

            float percent = (float) (mouseY - (guiTop + SCROLLBAR_Y)) / (SCROLLBAR_HEIGHT - CommonGuiTextures.SCROLLER_HEIGHT);
            int newOffset = Math.round(percent * maxScroll);
            newOffset = Math.max(0, Math.min(newOffset, maxScroll));
            if (infoActive) {
                infoScrollOffset = newOffset;
            } else {
                listScrollOffset = newOffset;
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScrollbar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (confirmCancelOpen) {
            return true;
        }
        int listX = guiLeft + LIST_X;
        if (mouseX >= listX && mouseX < listX + CHECKBOX_WIDTH + TITLEBOX_WIDTH
                && mouseY >= guiTop + LIST_Y && mouseY < guiTop + LIST_Y + VISIBLE_ROWS * ROW_HEIGHT) {
            int maxScroll = Math.max(0, visibleEntries.size() - VISIBLE_ROWS);
            listScrollOffset = Math.max(0, Math.min(listScrollOffset - (int) Math.signum(scrollY), maxScroll));
            return true;
        }
        if (isInfoScrollActive() && maxInfoScroll > 0) {
            int infoX = guiLeft + INFO_X;
            if (mouseX >= infoX && mouseX < infoX + INFO_WIDTH
                    && mouseY >= guiTop + INFO_Y && mouseY < guiTop + INFO_Y + INFO_HEIGHT) {
                infoScrollOffset = Math.max(0, Math.min(infoScrollOffset - (int) (Math.signum(scrollY) * 10), maxInfoScroll));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
