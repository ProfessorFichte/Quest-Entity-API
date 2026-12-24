package com.qeapi.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.qeapi.client.ConditionTexts;
import com.qeapi.client.ConditionTooltip;
import com.qeapi.QuestAPI;
import com.qeapi.client.QuestKeybinds;
import com.qeapi.client.RewardIcons;
import com.qeapi.client.gui.widget.CommonGuiTextures;
import com.qeapi.client.gui.widget.ConfirmDialog;
import com.qeapi.client.gui.widget.FilterPanel;
import com.qeapi.client.gui.widget.MarqueeText;
import com.qeapi.client.gui.widget.NineSliceButton;
import com.qeapi.client.gui.widget.QuestListView;
import com.qeapi.client.gui.widget.QuestSearch;
import com.qeapi.client.gui.widget.RewardStrip;
import com.qeapi.client.gui.widget.Scrollbar;
import com.qeapi.client.gui.widget.ShadowlessEditBox;
import com.qeapi.client.compat.SpellEngineClientCompat;
import com.qeapi.compat.ModCompatUtil;
import com.qeapi.network.ClientPacketSender;
import com.qeapi.network.packet.JournalEntry;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.requirement.HasItemRequirement;
import com.qeapi.quest.requirement.QuestRequirement;
import com.qeapi.quest.reward.QuestReward;
import com.qeapi.quest.reward.RewardChoicePool;
import com.qeapi.quest.reward.SkillExperienceReward;
import com.qeapi.quest.reward.SkillLevelReward;
import com.qeapi.quest.reward.SpellBindReward;
import com.qeapi.quest.reward.SpellScrollReward;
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
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

public class QuestJournalScreen extends Screen {

    private enum View { LIST, DESCRIPTION }

    private static final ResourceLocation LIST_TEXTURE = QuestAPI.id("textures/gui/journal/list.png");
    private static final ResourceLocation DESCRIPTION_TEXTURE = QuestAPI.id("textures/gui/journal/description.png");
    private static final ResourceLocation WIDGETS = CommonGuiTextures.JOURNAL_WIDGETS;

    private static final int LIST_WINDOW_WIDTH = 192;
    private static final int LIST_WINDOW_HEIGHT = 209;
    private static final int DESCRIPTION_WINDOW_WIDTH = 228;
    private static final int DESCRIPTION_WINDOW_HEIGHT = 226;
    private static final int TEXTURE_SIZE = QuestScreenLayout.TEXTURE_SIZE;

    private static final int DESCRIPTION_SCROLLBAR_X = 204;
    private static final int DESCRIPTION_SCROLLBAR_Y = 49;
    private static final int DESCRIPTION_SCROLLBAR_HEIGHT = 80;

    private static final int ENTITY_BOX_X = 22;
    private static final int ENTITY_BOX_Y = 56;
    private static final int ENTITY_BOX_WIDTH = 40;
    private static final int ENTITY_BOX_HEIGHT = 51;
    private static final float ENTITY_PREVIEW_CLIP_FRACTION = 0.22f;
    private static final int ENTITY_PREVIEW_TOP_MARGIN = 3;
    private static final float ENTITY_PREVIEW_YAW = 25f;

    private static final int INFO_BUTTONS_X = 12;
    private static final int INFO_BUTTONS_Y = 112;
    private static final int INFO_BUTTONS_WIDTH = 59;
    private static final int INFO_BUTTONS_PER_PAGE = 3;
    private static final int INFO_BUTTON_SIZE = 18;
    private static final int INFO_BUTTON_GAP = 2;

    private static final int INFO_X = 82;
    private static final int INFO_Y = 49;
    private static final int INFO_WIDTH = 120;
    private static final int INFO_HEIGHT = 82;
    private static final int INFO_TEXT_X = INFO_X + 2;
    private static final int INFO_TEXT_Y = INFO_Y + 2;
    private static final int INFO_TEXT_WIDTH = INFO_WIDTH - 4;
    private static final int INFO_TEXT_HEIGHT = INFO_HEIGHT - 4;

    private static final int REWARDS_X = QuestScreenLayout.DIALOGUE_REWARDS_X;
    private static final int REWARDS_Y = QuestScreenLayout.DIALOGUE_REWARDS_Y;
    private static final int REWARDS_WIDTH = 196;

    private static final int DISMISS_BUTTON_WIDTH = 70;

    private static final ResourceLocation WHITE_CHECKMARK = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/white_checkmark.png");
    private static final ResourceLocation GREEN_CHECKMARK = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/green_checkmark.png");
    private static final ResourceLocation FAILED_CROSS = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/failed_cross.png");
    private static final int COMPLETION_BADGE_SIZE = 8;
    private static final ResourceLocation COMPLETED_CHECKMARK_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/completed_checkmark.png");

    private static final ResourceLocation DEFAULT_ICON = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/item/quest_item_default.png");

    private static final int GRID_CELL_SIZE = 18;
    private static final int GRID_SPACING = 2;
    private static final int GRID_LEFT_INSET = 5;

    private static final ResourceLocation FAVORITE_ENABLED = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/journal/buttons/favorite_enabled.png");
    private static final ResourceLocation FAVORITE_DISABLED = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/journal/buttons/favorite_disabled.png");
    private static final ResourceLocation TRACK_ENABLED = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/journal/buttons/track_enabled.png");
    private static final ResourceLocation TRACK_DISABLED = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/journal/buttons/track_disabled.png");
    private static final ResourceLocation TELEPORT_ENABLED = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/journal/buttons/teleport_enabled.png");
    private static final ConfirmDialog CONFIRM_DIALOG = new ConfirmDialog(CommonGuiTextures.JOURNAL_PANEL, WIDGETS);

    private List<JournalEntry> allEntries;
    private List<JournalEntry> visibleEntries;

    private int guiLeft;
    private int guiTop;

    private EditBox searchBox;
    private String searchText = "";

    private View view = View.LIST;
    private final QuestListView listView = new QuestListView(WIDGETS);
    private final Scrollbar infoScrollbar = new Scrollbar(WIDGETS);
    private final RewardStrip rewardStrip = new RewardStrip();
    private final MarqueeText.Hover titleHover = new MarqueeText.Hover();
    private final FilterPanel<JournalEntry.Status> filterPanel = new FilterPanel<>(WIDGETS,
            CommonGuiTextures.JOURNAL_PANEL, List.of(
            new FilterPanel.Option<>(JournalEntry.Status.ACTIVE, Component.translatable("gui.quest_api.filter.accepted")),
            new FilterPanel.Option<>(JournalEntry.Status.COMPLETED, Component.translatable("gui.quest_api.filter.completed")),
            new FilterPanel.Option<>(JournalEntry.Status.FAILED, Component.translatable("gui.quest_api.filter.failed"))), true,
            this::refreshVisibleEntries);
    private int infoButtonPage = 0;

    private int infoScrollOffset = 0;
    private int maxInfoScroll = 0;

    private UUID selectedEntityUuid;
    private ResourceLocation selectedQuestId;

    private boolean confirmCancelOpen = false;
    private JournalEntry pendingCancelEntry = null;

    private record SpellPoolPreview(Optional<ResourceLocation> bookPoolId, List<ResourceLocation> spellIds) {
        SpellPoolPreview(List<ResourceLocation> spellIds) {
            this(Optional.empty(), spellIds);
        }
    }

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

    private record InfoButton(
            java.util.function.Predicate<JournalEntry> visible,
            java.util.function.Predicate<JournalEntry> active,
            java.util.function.Function<JournalEntry, ResourceLocation> icon,
            java.util.function.Function<JournalEntry, List<Component>> tooltip,
            java.util.function.Consumer<JournalEntry> onClick
    ) {}

    private final List<InfoButton> infoButtons = List.of(
            new InfoButton(
                    entry -> true,
                    JournalEntry::favorited,
                    entry -> entry.favorited() ? FAVORITE_ENABLED : FAVORITE_DISABLED,
                    entry -> List.of(Component.translatable(entry.favorited()
                            ? "gui.quest_api.favorite_quest_disable" : "gui.quest_api.favorite_quest_enable")),
                    entry -> ClientPacketSender.sendToggleFavoriteQuest(entry.entityUuid(), entry.quest().id())
            ),
            new InfoButton(
                    entry -> entry.status() == JournalEntry.Status.ACTIVE,
                    JournalEntry::tracked,
                    entry -> entry.tracked() ? TRACK_ENABLED : TRACK_DISABLED,
                    entry -> List.of(Component.translatable(entry.tracked()
                            ? "gui.quest_api.track_quest_disable" : "gui.quest_api.track_quest_enable")),
                    entry -> ClientPacketSender.sendToggleTrackQuest(entry.entityUuid(), entry.quest().id())
            ),
            new InfoButton(
                    entry -> entry.status() == JournalEntry.Status.ACTIVE && entry.teleportAvailable(),
                    entry -> false,
                    entry -> TELEPORT_ENABLED,
                    entry -> List.of(Component.translatable("gui.quest_api.teleport_to_entity")),
                    entry -> ClientPacketSender.sendTeleportToJournalGiver(entry.entityUuid(), entry.location().dimension())
            )
    );

    private final List<HoverArea> hoverAreas = new ArrayList<>();
    private final ConditionTooltip conditionTooltip = new ConditionTooltip();

    private final Screen parent;

    private long entriesReceivedAt;

    public QuestJournalScreen(List<JournalEntry> entries) {
        this(entries, null);
    }

    public QuestJournalScreen(List<JournalEntry> entries, Screen parent) {
        super(Component.translatable("gui.quest_api.journal_screen.title"));
        this.parent = parent;
        this.allEntries = sortByFavorite(entries);
        this.entriesReceivedAt = com.qeapi.client.ConditionTexts.gameTime();
        this.visibleEntries = this.allEntries;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private List<JournalEntry> sortByFavorite(List<JournalEntry> entries) {
        List<JournalEntry> sorted = new ArrayList<>(entries);
        sorted.sort((a, b) -> {
            if (a.favorited() != b.favorited()) return a.favorited() ? -1 : 1;
            if (!a.favorited()) return 0;
            return a.quest().getDisplayName(displayName(a)).getString()
                    .compareToIgnoreCase(b.quest().getDisplayName(displayName(b)).getString());
        });
        return sorted;
    }

    public void updateEntries(List<JournalEntry> entries) {
        this.allEntries = sortByFavorite(entries);
        this.entriesReceivedAt = com.qeapi.client.ConditionTexts.gameTime();
        refreshVisibleEntries();
        if (view == View.DESCRIPTION && selectedEntry() == null) {
            view = View.LIST;
        }
    }

    @Override
    protected void init() {
        super.init();
        guiLeft = (width - DESCRIPTION_WINDOW_WIDTH) / 2;
        int minTop = 5;
        int maxTop = height - DESCRIPTION_WINDOW_HEIGHT - 20;
        int centeredTop = (height - DESCRIPTION_WINDOW_HEIGHT) / 2;
        guiTop = Math.max(minTop, Math.min(centeredTop, maxTop));

        if (searchBox != null) searchText = searchBox.getValue();
        searchBox = new ShadowlessEditBox(font, guiLeft + QuestScreenLayout.SEARCH_X + 2, guiTop + QuestScreenLayout.SEARCH_Y + 2,
                QuestScreenLayout.SEARCH_WIDTH - 4, QuestScreenLayout.SEARCH_HEIGHT - 2,
                Component.translatable("gui.quest_api.journal_search"));
        searchBox.setBordered(false);
        searchBox.setTextColor(0x000000);
        searchBox.setMaxLength(256);
        searchBox.setHint(Component.translatable("gui.quest_api.journal_search"));
        searchBox.setValue(searchText);
        searchBox.setResponder(this::onSearchChanged);
        addRenderableWidget(searchBox);

        listView.setBounds(guiLeft + QuestScreenLayout.LIST_X, guiTop + QuestScreenLayout.LIST_Y, QuestScreenLayout.LIST_WIDTH,
                guiLeft + QuestScreenLayout.LIST_SCROLLBAR_X, guiTop + QuestScreenLayout.LIST_SCROLLBAR_Y,
                QuestScreenLayout.LIST_SCROLLBAR_HEIGHT);
        infoScrollbar.setBounds(guiLeft + DESCRIPTION_SCROLLBAR_X, guiTop + DESCRIPTION_SCROLLBAR_Y, DESCRIPTION_SCROLLBAR_HEIGHT);
        rewardStrip.setBounds(guiLeft + REWARDS_X, guiTop + REWARDS_Y, REWARDS_WIDTH);
        filterPanel.setPosition(guiLeft + QuestScreenLayout.FILTER_PANEL_X, guiTop + QuestScreenLayout.FILTER_PANEL_Y);
        refreshVisibleEntries();
        applyView();
    }

    private void onSearchChanged(String query) {
        searchText = query;
        refreshVisibleEntries();
        listView.setScrollOffset(0);
    }

    private void refreshVisibleEntries() {
        List<JournalEntry> filtered = allEntries.stream()
                .filter(e -> filterPanel.accepts(e.status()) && (!filterPanel.favoritesOnly() || e.favorited())).toList();
        Function<JournalEntry, String> name = e -> e.quest().getDisplayName(displayName(e)).getString();
        List<JournalEntry> sorted = new ArrayList<>(filterPanel.sortOrder().sort(
                QuestSearch.filter(filtered, searchText, name, this::searchValue), name));
        sorted.sort(Comparator.comparing(e -> !e.favorited()));
        visibleEntries = sorted;
    }

    private String searchValue(JournalEntry entry, String key) {
        return switch (key) {
            case "mod_id" -> entry.quest().id().getNamespace();
            case "tier" -> String.valueOf(entry.quest().tier());
            case "status" -> switch (entry.status()) {
                case ACTIVE -> "accepted";
                case COMPLETED -> "completed";
                case FAILED -> "failed";
            };
            case "entity_id" -> normalizeId(entry.location().entityType().toString());
            case "quest_id" -> entry.quest().id().toString();
            default -> null;
        };
    }

    private String normalizeId(String raw) {
        String value = raw.trim().toLowerCase(Locale.ROOT);
        return value.contains(":") ? value : "minecraft:" + value;
    }

    private JournalEntry selectedEntry() {
        if (selectedEntityUuid == null || selectedQuestId == null) return null;
        for (JournalEntry entry : allEntries) {
            if (entry.entityUuid().equals(selectedEntityUuid) && entry.quest().id().equals(selectedQuestId)) return entry;
        }
        return null;
    }

    private void openDescription(JournalEntry entry) {
        if (!entry.entityUuid().equals(selectedEntityUuid) || !entry.quest().id().equals(selectedQuestId)) {
            infoScrollOffset = 0;
            rewardStrip.setOffset(0);
            infoButtonPage = 0;
        }
        selectedEntityUuid = entry.entityUuid();
        selectedQuestId = entry.quest().id();
        view = View.DESCRIPTION;
        filterPanel.close();
        applyView();
    }

    private void openList() {
        view = View.LIST;
        applyView();
    }

    private void applyView() {
        boolean list = view == View.LIST;
        searchBox.setVisible(list);
        searchBox.active = list;
        if (!list) {
            searchBox.setFocused(false);
            if (getFocused() == searchBox) setFocused(null);
        }
    }

    private int windowWidth() {
        return view == View.LIST ? LIST_WINDOW_WIDTH : DESCRIPTION_WINDOW_WIDTH;
    }

    private int windowHeight() {
        return view == View.LIST ? LIST_WINDOW_HEIGHT : DESCRIPTION_WINDOW_HEIGHT;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderTransparentBackground(graphics);
        hoverAreas.clear();
        conditionTooltip.clear();

        JournalEntry selected = view == View.DESCRIPTION ? selectedEntry() : null;
        if (view == View.DESCRIPTION && selected == null) {
            openList();
        }

        if (view == View.LIST) {
            graphics.blit(LIST_TEXTURE, guiLeft, guiTop, 0, 0, LIST_WINDOW_WIDTH, LIST_WINDOW_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
            renderListView(graphics, mouseX, mouseY);
            // Not super.render(): on this NeoForge build it always runs the full-screen blur pass.
            searchBox.render(graphics, mouseX, mouseY, partialTick);
        } else {
            graphics.blit(DESCRIPTION_TEXTURE, guiLeft, guiTop, 0, 0, DESCRIPTION_WINDOW_WIDTH, DESCRIPTION_WINDOW_HEIGHT,
                    TEXTURE_SIZE, TEXTURE_SIZE);
            renderDescriptionView(graphics, selected, mouseX, mouseY);
        }

        if (!filterPanel.isOpen()) {
            renderTooltips(graphics, mouseX, mouseY);
            conditionTooltip.render(graphics, font, mouseX, mouseY, guiTop + INFO_TEXT_Y, guiTop + INFO_TEXT_Y + INFO_TEXT_HEIGHT);
        }
        filterPanel.render(graphics, font, mouseX, mouseY);

        if (confirmCancelOpen) {
            CONFIRM_DIALOG.render(graphics, font, windowCenterX(), windowCenterY(), mouseX, mouseY);
        }
    }

    private void renderListView(GuiGraphics graphics, int mouseX, int mouseY) {
        NineSliceButton.draw(graphics, font, WIDGETS, guiLeft + QuestScreenLayout.FILTER_BUTTON_X,
                guiTop + QuestScreenLayout.FILTER_BUTTON_Y, QuestScreenLayout.FILTER_BUTTON_WIDTH,
                Component.translatable("gui.quest_api.filter"), Optional.empty(), true, filterPanel.isFiltering(),
                mouseX, mouseY);

        List<QuestListView.Row> rows = new ArrayList<>();
        for (JournalEntry entry : visibleEntries) {
            ResourceLocation icon = entry.favorited() ? FAVORITE_ENABLED : switch (entry.status()) {
                case ACTIVE -> WHITE_CHECKMARK;
                case COMPLETED -> GREEN_CHECKMARK;
                case FAILED -> FAILED_CROSS;
            };
            rows.add(new QuestListView.Row(entry.quest().getDisplayName(displayName(entry)),
                    entry.status() == JournalEntry.Status.ACTIVE ? NineSliceButton.State.ACTIVE : NineSliceButton.State.DISABLED,
                    Optional.of(icon), List.of()));
        }
        if (rows.isEmpty()) {
            int textX = guiLeft + QuestScreenLayout.LIST_X + 2;
            int lineY = guiTop + QuestScreenLayout.LIST_Y + 2;
            for (FormattedCharSequence line : font.split(Component.translatable("gui.quest_api.no_active_quests"),
                    QuestScreenLayout.LIST_WIDTH - 4)) {
                graphics.drawString(font, line, textX, lineY, 0x606060, false);
                lineY += font.lineHeight;
            }
        }
        listView.setRows(rows);
        listView.render(graphics, font, filterPanel.isOpen() ? -1 : mouseX, mouseY,
                (x, y, w, h, tooltip) -> hoverAreas.add(new HoverArea(x, y, w, h, tooltip)));
    }

    private void renderDescriptionView(GuiGraphics graphics, JournalEntry entry, int mouseX, int mouseY) {
        NineSliceButton.draw(graphics, font, WIDGETS, guiLeft + QuestScreenLayout.BACK_BUTTON_X,
                guiTop + QuestScreenLayout.BACK_BUTTON_Y, QuestScreenLayout.BACK_BUTTON_WIDTH,
                Component.translatable("gui.quest_api.quest_list"), Optional.empty(), true, false, mouseX, mouseY);

        Component questName = entry.quest().getDisplayName(displayName(entry));
        int titleX = guiLeft + QuestScreenLayout.TITLE_X;
        int titleY = guiTop + QuestScreenLayout.TITLE_Y;
        boolean titleHovered = mouseX >= titleX && mouseX < titleX + QuestScreenLayout.TITLE_WIDTH
                && mouseY >= titleY && mouseY < titleY + QuestScreenLayout.TITLE_HEIGHT;
        MarqueeText.render(graphics, font, questName, titleX + 2, titleY + 2, QuestScreenLayout.TITLE_WIDTH - 4, 0x404040,
                false, titleHovered, titleHover.since(titleHovered ? questName.getString() : null));

        renderDetail(graphics, entry, mouseX, mouseY);
        infoScrollbar.setMax(maxInfoScroll);
        infoScrollbar.setValue(infoScrollOffset);
        infoScrollbar.render(graphics);

        renderInfoButtons(graphics, entry, mouseX, mouseY);
        renderRewardStrip(graphics, entry, mouseX, mouseY);

        int dismissX = guiLeft + QuestScreenLayout.BAR_X + (QuestScreenLayout.BAR_WIDTH - DISMISS_BUTTON_WIDTH) / 2;
        NineSliceButton.draw(graphics, font, WIDGETS, dismissX, guiTop + QuestScreenLayout.BAR_Y, DISMISS_BUTTON_WIDTH,
                Component.translatable("gui.quest_api.dismiss"), Optional.empty(),
                entry.status() == JournalEntry.Status.ACTIVE, false, mouseX, mouseY);
    }

    private void renderRewardStrip(GuiGraphics graphics, JournalEntry entry, int mouseX, int mouseY) {
        Quest quest = entry.quest();
        List<RewardStrip.Cell> fixed = new ArrayList<>();
        for (QuestReward reward : quest.rewards()) {
            fixed.add(rewardCell(reward));
        }
        List<RewardStrip.Group> groups = new ArrayList<>();
        for (RewardChoicePool pool : quest.rewardChoicePools()) {
            List<RewardStrip.Cell> options = new ArrayList<>();
            for (RewardChoicePool.Option option : pool.options()) {
                if (option.isAvailable()) options.add(rewardCell(option.reward()));
            }
            groups.add(new RewardStrip.Group(Component.literal(pool.pick() + "/" + options.size()), 0x404040, options));
        }
        rewardStrip.setContent(font, fixed, groups);
        QuestScreenLayout.renderRewardsLabel(graphics, font, guiLeft, guiTop, quest);
        rewardStrip.render(graphics, font, mouseX, mouseY);
    }

    private RewardStrip.Cell rewardCell(QuestReward reward) {
        GridIcon icon = rewardGridIcon(reward);
        return new RewardStrip.Cell(-1, (g, x, y) -> RewardIcons.render(g, reward, x, y, null),
                (x, y) -> hoverAreas.add(new HoverArea(x, y, 16, 16, icon.tooltip(), icon.richEntityKillTask(),
                        icon.richIcon(), icon.richSpellPool())),
                false, false);
    }

    private String coordinatesText(JournalEntry entry) {
        return Component.translatable("gui.quest_api.coordinates_line",
                entry.location().pos().getX(), entry.location().pos().getY(), entry.location().pos().getZ()).getString();
    }

    private QuestProgress resolvedProgress(JournalEntry entry) {
        if (entry.status() == JournalEntry.Status.ACTIVE) {
            return entry.progress().orElseGet(() -> new QuestProgress(entry.quest().id()));
        }
        QuestProgress synthetic = new QuestProgress(entry.quest().id());
        if (entry.status() == JournalEntry.Status.FAILED) return synthetic;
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

        graphics.enableScissor(guiLeft + INFO_TEXT_X - 2, infoY, guiLeft + INFO_TEXT_X + infoWidth, infoY + infoHeight);

        int currentY = infoY - infoScrollOffset;
        Quest quest = entry.quest();
        boolean completed = entry.status() == JournalEntry.Status.COMPLETED;
        QuestProgress progress = resolvedProgress(entry);

        for (Component line : detailHeaderLines(entry)) {
            for (FormattedCharSequence part : font.split(line, infoWidth)) {
                graphics.drawString(font, part, infoX, currentY, 0x404040, false);
                currentY += 10;
            }
            currentY += 4;
        }
        currentY += 2;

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

        if (!quest.conditions().isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.quest_api.conditions").withStyle(ChatFormatting.UNDERLINE),
                    infoX, currentY, 0x000000, false);
            currentY += 12;
            currentY = ConditionTexts.render(graphics, font, conditionRows(entry), infoX, currentY, infoWidth, conditionTooltip) + 6;
        }

        graphics.drawString(font, Component.translatable("gui.quest_api.tasks").withStyle(ChatFormatting.UNDERLINE),
                infoX, currentY, 0x000000, false);
        currentY += 12;

        if (showsStage(entry)) {
            graphics.drawString(font, Component.translatable("gui.quest_api.stage",
                    quest.currentStage(progress), quest.stageCount()), infoX, currentY, 0x606060, false);
            currentY += 10;
        }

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
        renderIconGrid(graphics, taskIcons, infoX + GRID_LEFT_INSET, currentY, infoWidth - GRID_LEFT_INSET, infoY, infoHeight);

        graphics.disableScissor();
    }

    private List<Component> detailHeaderLines(JournalEntry entry) {
        String entityName = displayName(entry);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(entityName).withStyle(ChatFormatting.BOLD));
        lines.add(entry.quest().getDescription(entityName));
        if (entry.location().coordinatesKnown()) {
            lines.add(Component.literal(coordinatesText(entry)));
            lines.add(Component.translatable("gui.quest_api.dimension_line", formatDimension(entry.location().dimension())));
        }
        return lines;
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

    private List<Component> rewardTooltipLines(QuestReward reward) {
        List<Component> lines = new ArrayList<>();
        lines.add(RewardTexts.text(reward));
        if (reward instanceof SkillExperienceReward skillExp) {
            lines.add(Component.literal(skillExp.skillTreeId().toString()).withStyle(ChatFormatting.GRAY));
        } else if (reward instanceof SkillLevelReward skillLevel) {
            lines.add(Component.literal(skillLevel.skillTreeId().toString()).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private GridIcon rewardGridIcon(QuestReward reward) {
        if (reward instanceof SpellScrollReward scrollReward && !scrollReward.picksFromBook()
                && SpellEngineClientCompat.isLoaded() && minecraft.level != null) {
            List<ResourceLocation> spells = scrollReward.spellId().map(List::of).orElseGet(() ->
                    scrollReward.pool().map(pool -> SpellEngineClientCompat.spellsInPool(minecraft.level, pool,
                            scrollReward.tierMin(), scrollReward.tierMax(), scrollReward.excludedSpells())).orElse(List.of()));
            if (!spells.isEmpty()) {
                return scrollReward.pool().isPresent()
                        ? GridIcon.withSpellPool((g, x, y) -> RewardIcons.render(g, reward, x, y, null), rewardTooltipLines(reward),
                                scrollReward.pool().get(), spells)
                        : GridIcon.withSpellPool((g, x, y) -> RewardIcons.render(g, reward, x, y, null), rewardTooltipLines(reward), spells);
            }
        }
        if (reward instanceof SpellBindReward spellBind && spellBind.spellPool().isPresent()
                && SpellEngineClientCompat.isLoaded() && minecraft.level != null) {
            ResourceLocation pool = spellBind.spellPool().get();
            return GridIcon.withSpellPool((g, x, y) -> RewardIcons.render(g, reward, x, y, null), rewardTooltipLines(reward),
                    pool, SpellEngineClientCompat.spellsInPool(minecraft.level, pool));
        }
        return new GridIcon((g, x, y) -> RewardIcons.render(g, reward, x, y, null), rewardTooltipLines(reward));
    }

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

    // Z-pushed since item/entity icons depth-test.
    private void renderGridCompletionBadge(GuiGraphics graphics, int cellX, int cellY) {
        graphics.pose().pushPose();
        graphics.pose().translate(cellX + GRID_CELL_SIZE - COMPLETION_BADGE_SIZE - 2, cellY, 200);
        graphics.blit(COMPLETED_CHECKMARK_TEXTURE, 0, 0, 0, 0,
                COMPLETION_BADGE_SIZE, COMPLETION_BADGE_SIZE, COMPLETION_BADGE_SIZE, COMPLETION_BADGE_SIZE);
        graphics.pose().popPose();
    }

    private boolean showsStage(JournalEntry entry) {
        return entry.status() == JournalEntry.Status.ACTIVE && entry.quest().stageCount() > 1;
    }

    private List<ConditionTexts.Row> conditionRows(JournalEntry entry) {
        Optional<QuestProgress> active = entry.status() == JournalEntry.Status.ACTIVE
                ? Optional.of(resolvedProgress(entry)) : Optional.empty();
        return ConditionTexts.rows(entry.quest(), active, entriesReceivedAt);
    }

    private int calculateDetailHeight(JournalEntry entry, int infoWidth) {
        Quest quest = entry.quest();

        int height = 2;
        for (Component line : detailHeaderLines(entry)) {
            height += font.split(line, infoWidth).size() * 10 + 4;
        }

        if (!quest.requirements().isEmpty()) {
            height += 12;
            height += iconGridHeight(quest.requirements().size(), infoWidth - GRID_LEFT_INSET);
            height += 6;
        }

        if (!quest.conditions().isEmpty()) {
            height += 12 + ConditionTexts.height(font, conditionRows(entry), infoWidth) + 6;
        }

        height += 12;
        if (showsStage(entry)) height += 10;
        height += iconGridHeight((int) quest.tasks().stream()
                .filter(t -> !(t instanceof com.qeapi.quest.task.SkippedTask)).count(), infoWidth - GRID_LEFT_INSET);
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

    // A fresh preview entity has no profession, so apply the snapshotted one (see QuestGiverLocation.of).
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

    // Pre-wrapped because NeoForge only wraps a long unsplit line when it fits on neither side of the cursor,
    // so a long paragraph would run off-screen.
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

    // Custom-drawn, an inline live entity icon would need a mixin into ClientTooltipComponent.create.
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
                        EntityIconRenderer.render(graphics, iconX + 8, cursorY + 16, previewEntity);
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

    private List<InfoButton> visibleInfoButtons(JournalEntry entry) {
        return infoButtons.stream().filter(button -> button.visible().test(entry)).toList();
    }

    private int infoButtonPageCount(JournalEntry entry) {
        return Math.max(1, (visibleInfoButtons(entry).size() + INFO_BUTTONS_PER_PAGE - 1) / INFO_BUTTONS_PER_PAGE);
    }

    private int infoButtonX(int slot) {
        int rowWidth = INFO_BUTTONS_PER_PAGE * INFO_BUTTON_SIZE + (INFO_BUTTONS_PER_PAGE - 1) * INFO_BUTTON_GAP;
        return guiLeft + INFO_BUTTONS_X + (INFO_BUTTONS_WIDTH - rowWidth) / 2 + slot * (INFO_BUTTON_SIZE + INFO_BUTTON_GAP);
    }

    private void renderInfoButtons(GuiGraphics graphics, JournalEntry entry, int mouseX, int mouseY) {
        List<InfoButton> buttons = visibleInfoButtons(entry);
        int pages = infoButtonPageCount(entry);
        infoButtonPage = Math.max(0, Math.min(infoButtonPage, pages - 1));
        int y = guiTop + INFO_BUTTONS_Y + 1;

        for (int slot = 0; slot < INFO_BUTTONS_PER_PAGE; slot++) {
            int index = infoButtonPage * INFO_BUTTONS_PER_PAGE + slot;
            if (index >= buttons.size()) break;
            InfoButton button = buttons.get(index);
            int x = infoButtonX(slot);
            graphics.blit(button.icon().apply(entry), x + 1, y + 1, 0, 0, 16, 16, 16, 16);
            hoverAreas.add(new HoverArea(x, y, INFO_BUTTON_SIZE, INFO_BUTTON_SIZE, button.tooltip().apply(entry)));
        }

        if (pages > 1) {
            int dotsWidth = pages * 4 - 2;
            int dotX = guiLeft + INFO_BUTTONS_X + (INFO_BUTTONS_WIDTH - dotsWidth) / 2;
            int dotY = y + INFO_BUTTON_SIZE + 2;
            for (int page = 0; page < pages; page++) {
                graphics.fill(dotX, dotY, dotX + 2, dotY + 2, page == infoButtonPage ? 0xFF404040 : 0x60404040);
                dotX += 4;
            }
        }
    }

    private boolean overInfoButtons(double mouseX, double mouseY) {
        return mouseX >= guiLeft + INFO_BUTTONS_X && mouseX < guiLeft + INFO_BUTTONS_X + INFO_BUTTONS_WIDTH
                && mouseY >= guiTop + INFO_BUTTONS_Y && mouseY < guiTop + INFO_BUTTONS_Y + 26;
    }

    private int windowCenterX() {
        return guiLeft + windowWidth() / 2;
    }

    private int windowCenterY() {
        return guiTop + windowHeight() / 2;
    }

    // Vanilla only feeds key clicks to KeyMapping.consumeClick() while no screen is open, so toggling closed is caught here.
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!searchBox.isFocused() && QuestKeybinds.OPEN_ACTIVE_QUESTS.matches(keyCode, scanCode)) {
            minecraft.setScreen(null);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (confirmCancelOpen) {
                confirmCancelOpen = false;
                pendingCancelEntry = null;
                return true;
            }
            if (filterPanel.isOpen()) {
                filterPanel.close();
                return true;
            }
            if (view == View.DESCRIPTION) {
                openList();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        if (confirmCancelOpen) {
            ConfirmDialog.Choice choice = CONFIRM_DIALOG.choiceAt(font, windowCenterX(), windowCenterY(), mouseX, mouseY);
            if (choice == ConfirmDialog.Choice.CONFIRM) {
                confirmCancelOpen = false;
                if (pendingCancelEntry != null) {
                    ClientPacketSender.sendDismissJournalQuest(
                            pendingCancelEntry.entityUuid(), pendingCancelEntry.location().dimension());
                }
                pendingCancelEntry = null;
                return true;
            }
            if (choice == ConfirmDialog.Choice.CANCEL) {
                confirmCancelOpen = false;
                pendingCancelEntry = null;
            }
            return true;
        }

        if (view == View.LIST) {
            boolean onFilterButton = NineSliceButton.contains(guiLeft + QuestScreenLayout.FILTER_BUTTON_X,
                    guiTop + QuestScreenLayout.FILTER_BUTTON_Y, QuestScreenLayout.FILTER_BUTTON_WIDTH, mouseX, mouseY);
            if (onFilterButton) {
                filterPanel.toggle();
                return true;
            }
            if (filterPanel.isOpen()) {
                filterPanel.mouseClicked(mouseX, mouseY);
                return true;
            }
            if (listView.scrollbarClicked(mouseX, mouseY)) return true;
            int row = listView.rowAt(mouseX, mouseY);
            if (row >= 0 && row < visibleEntries.size()) {
                openDescription(visibleEntries.get(row));
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        JournalEntry selected = selectedEntry();
        if (selected == null) return true;

        if (NineSliceButton.contains(guiLeft + QuestScreenLayout.BACK_BUTTON_X, guiTop + QuestScreenLayout.BACK_BUTTON_Y,
                QuestScreenLayout.BACK_BUTTON_WIDTH, mouseX, mouseY)) {
            openList();
            return true;
        }

        int dismissX = guiLeft + QuestScreenLayout.BAR_X + (QuestScreenLayout.BAR_WIDTH - DISMISS_BUTTON_WIDTH) / 2;
        if (NineSliceButton.contains(dismissX, guiTop + QuestScreenLayout.BAR_Y, DISMISS_BUTTON_WIDTH, mouseX, mouseY)) {
            if (selected.status() == JournalEntry.Status.ACTIVE) {
                confirmCancelOpen = true;
                pendingCancelEntry = selected;
            }
            return true;
        }

        List<InfoButton> buttons = visibleInfoButtons(selected);
        int buttonY = guiTop + INFO_BUTTONS_Y + 1;
        for (int slot = 0; slot < INFO_BUTTONS_PER_PAGE; slot++) {
            int index = infoButtonPage * INFO_BUTTONS_PER_PAGE + slot;
            if (index >= buttons.size()) break;
            int x = infoButtonX(slot);
            if (mouseX >= x && mouseX < x + INFO_BUTTON_SIZE && mouseY >= buttonY && mouseY < buttonY + INFO_BUTTON_SIZE) {
                buttons.get(index).onClick().accept(selected);
                return true;
            }
        }

        if (infoScrollbar.clicked(mouseX, mouseY)) {
            infoScrollOffset = infoScrollbar.value();
            return true;
        }
        if (rewardStrip.clicked(mouseX, mouseY) != RewardStrip.NONE) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (confirmCancelOpen || filterPanel.isOpen()) {
            return true;
        }
        if (view == View.LIST && listView.dragged(mouseY)) return true;
        if (view == View.DESCRIPTION && infoScrollbar.dragged(mouseY)) {
            infoScrollOffset = infoScrollbar.value();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        listView.released();
        infoScrollbar.released();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (confirmCancelOpen || filterPanel.isOpen()) {
            return true;
        }
        if (view == View.LIST) {
            if (listView.scrolled(mouseX, mouseY, scrollY)) return true;
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        JournalEntry selected = selectedEntry();
        if (selected != null && overInfoButtons(mouseX, mouseY)) {
            int pages = infoButtonPageCount(selected);
            infoButtonPage = Math.max(0, Math.min(infoButtonPage - (int) Math.signum(scrollY), pages - 1));
            return true;
        }
        if (rewardStrip.scrolled(mouseX, mouseY, scrollY)) return true;
        boolean overInfo = mouseX >= guiLeft + INFO_X && mouseX < guiLeft + INFO_X + INFO_WIDTH
                && mouseY >= guiTop + INFO_Y && mouseY < guiTop + INFO_Y + INFO_HEIGHT;
        if (maxInfoScroll > 0 && (overInfo || infoScrollbar.contains(mouseX, mouseY))) {
            infoScrollOffset = Math.max(0, Math.min(infoScrollOffset - (int) (Math.signum(scrollY) * 10), maxInfoScroll));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
