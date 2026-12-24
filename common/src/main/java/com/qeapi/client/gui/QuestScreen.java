package com.qeapi.client.gui;

import com.qeapi.client.ConditionTexts;
import com.qeapi.client.ConditionTooltip;
import com.qeapi.QuestAPI;
import com.qeapi.client.ClientQuestCache;
import com.qeapi.client.RewardIcons;
import com.qeapi.client.gui.widget.CommonGuiTextures;
import com.qeapi.client.gui.widget.ConfirmDialog;
import com.qeapi.client.gui.widget.FilterPanel;
import com.qeapi.client.gui.widget.MarqueeText;
import com.qeapi.client.gui.widget.NineSliceButton;
import com.qeapi.client.gui.widget.NineSlicePanel;
import com.qeapi.client.gui.widget.QuestListView;
import com.qeapi.client.gui.widget.QuestSearch;
import com.qeapi.client.gui.widget.RewardStrip;
import com.qeapi.client.gui.widget.ScreenTab;
import com.qeapi.client.gui.widget.ShadowlessEditBox;
import com.qeapi.client.gui.widget.SlotTextures;
import com.qeapi.client.gui.widget.Scrollbar;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.config.QuestAPIVisualConfig;
import com.qeapi.network.ClientPacketSender;
import com.qeapi.network.packet.OpenQuestMenuPacket;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.requirement.HasItemRequirement;
import com.qeapi.quest.requirement.QuestRequirement;
import com.qeapi.quest.reward.OperationBundleReward;
import com.qeapi.quest.reward.EnhanceOperation;
import com.qeapi.quest.reward.ExperienceReward;
import com.qeapi.quest.reward.LootTableReward;
import com.qeapi.quest.reward.QuestReward;
import com.qeapi.quest.reward.RewardChoicePool;
import com.qeapi.quest.reward.SkillExperienceReward;
import com.qeapi.quest.reward.SkillLevelReward;
import com.qeapi.quest.reward.SpellBindReward;
import com.qeapi.quest.reward.SpellScrollReward;
import com.qeapi.quest.reward.StatusEffectReward;
import com.qeapi.quest.reward.TargetItemReward;
import com.qeapi.compat.DungeonDifficultyCompat;
import com.qeapi.client.compat.SpellEngineClientCompat;
import com.qeapi.quest.task.ApplyStatusEffectTask;
import com.qeapi.quest.task.BrewPotionTask;
import com.qeapi.quest.task.BringItemTask;
import com.qeapi.quest.task.ConditionalDropTask;
import com.qeapi.quest.task.DealDamageAmountTask;
import com.qeapi.quest.task.DoHealingAmountTask;
import com.qeapi.quest.task.MineBlockTask;
import com.qeapi.quest.task.SpellCastTask;
import com.qeapi.quest.task.EntityKillTask;
import com.qeapi.quest.task.FindStructureTask;
import com.qeapi.quest.task.ItemUsedTask;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.quest.task.FishingTask;
import com.qeapi.quest.task.HarvestCropsTask;
import com.qeapi.quest.task.AnvilTask;
import com.qeapi.quest.task.SmithingTask;
import com.qeapi.quest.task.CraftingTask;
import com.qeapi.quest.task.EnchantingTask;
import com.qeapi.quest.task.SpellBindTask;
import com.qeapi.quest.task.SpellPoolCompleteTask;
import com.qeapi.quest.task.RaidCompleteTask;
import com.qeapi.quest.task.TrialSpawnerCompleteTask;
import com.qeapi.quest.task.DeliverItemTask;
import com.qeapi.quest.task.QuestLineChoiceTask;
import com.qeapi.quest.task.VisitBiomeTask;
import net.minecraft.world.item.Items;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

public class QuestScreen extends Screen {

    private enum View { LIST, DIALOGUE }

    private enum ListStatus { OPEN, ACCEPTED, COMPLETED, FAILED, LOCKED }

    private static final ResourceLocation WIDGETS = CommonGuiTextures.QUEST_SCREEN_WIDGETS;
    private static final int TEXTURE_SIZE = QuestScreenLayout.TEXTURE_SIZE;
    private static final int WINDOW_WIDTH = Math.max(QuestScreenLayout.QUEST_LIST_WIDTH, QuestScreenLayout.QUEST_DIALOGUE_WIDTH);
    private static final int WINDOW_HEIGHT = Math.max(QuestScreenLayout.QUEST_LIST_HEIGHT, QuestScreenLayout.QUEST_DIALOGUE_HEIGHT);
    private static final int BAR_BUTTON_MIN_WIDTH = 60;

    private static final ResourceLocation WHITE_CHECKMARK_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/white_checkmark.png");
    private static final ResourceLocation GREEN_CHECKMARK_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/green_checkmark.png");
    private static final ResourceLocation COMPLETED_CHECKMARK_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/completed_checkmark.png");
    private static final ResourceLocation FAILED_CROSS_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/failed_cross.png");
    private static final ResourceLocation QUEST_LOCKED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/quest_locked.png");
    private static final int COMPLETION_BADGE_SIZE = 8;

    private static final ResourceLocation POWER_LEVEL_ICON = ResourceLocation.fromNamespaceAndPath(
            "dungeon_difficulty", "textures/symbol/power_level.png");
    private static final ResourceLocation LOCATION_DIFFICULTY_ICON = ResourceLocation.fromNamespaceAndPath(
            "dungeon_difficulty", "textures/symbol/skull_1.png");

    private static final int SELECTION_SIZE = SlotTextures.LARGE_SIZE;
    private static final int SELECTION_INSET = SlotTextures.LARGE_INSET;

    private static final int SELECTION_ICON_X_OFFSET = 5;
    private static final int SELECTION_TEXT_X_OFFSET = 10;

    private static final int PICKER_MAX_COLUMNS = 10;
    private static final int PICKER_MAX_VISIBLE_ROWS = 5;
    private static final int PICKER_BACK_WIDTH = 42;
    private static final int PICKER_GAP = 4;

    private static final int INFO_BOX_X = QuestScreenLayout.DIALOGUE_CONTENT_X - 1;
    private static final int INFO_BOX_Y = QuestScreenLayout.DIALOGUE_CONTENT_Y - 1;
    private static final int INFO_BOX_WIDTH = QuestScreenLayout.DIALOGUE_CONTENT_WIDTH + 2;
    private static final int INFO_BOX_HEIGHT = QuestScreenLayout.DIALOGUE_CONTENT_HEIGHT + 2;

    private static final ConfirmDialog CONFIRM_DIALOG = new ConfirmDialog(CommonGuiTextures.QUEST_SCREEN_PANEL, WIDGETS);

    private final int entityId;
    private final List<Quest> availableQuests;
    private final Set<ResourceLocation> lockedQuests;
    private final Set<ResourceLocation> notOfferedQuests;
    private final Set<ResourceLocation> failedQuests;
    private final Set<String> metRequirements;
    private final EntityQuestComponent questComponent;
    private final UUID playerId;
    private final Optional<String> activeLine;
    private final Set<String> resolvedLines;
    private final Set<ResourceLocation> claimedRoots;
    private final Set<ResourceLocation> acceptedRoots;

    private final Component questGiverName;

    private int guiLeft;
    private int guiTop;

    private final int infoBoxWidth = INFO_BOX_WIDTH;

    private View view = View.LIST;
    private final QuestListView listView = new QuestListView(WIDGETS);
    private final List<Integer> visibleQuestIndices = new ArrayList<>();
    private final Scrollbar infoScrollbar = new Scrollbar(WIDGETS);
    private final Scrollbar pickerScrollbar = new Scrollbar(WIDGETS);
    private final RewardStrip rewardStrip = new RewardStrip();
    private final MarqueeText.Hover titleHover = new MarqueeText.Hover();
    private final FilterPanel<ListStatus> filterPanel = new FilterPanel<>(WIDGETS,
            CommonGuiTextures.QUEST_SCREEN_PANEL, List.of(
            new FilterPanel.Option<>(ListStatus.OPEN, Component.translatable("gui.quest_api.filter.open")),
            new FilterPanel.Option<>(ListStatus.ACCEPTED, Component.translatable("gui.quest_api.filter.accepted")),
            new FilterPanel.Option<>(ListStatus.COMPLETED, Component.translatable("gui.quest_api.filter.completed")),
            new FilterPanel.Option<>(ListStatus.FAILED, Component.translatable("gui.quest_api.filter.failed")),
            new FilterPanel.Option<>(ListStatus.LOCKED, Component.translatable("gui.quest_api.filter.locked"))), false,
            () -> listView.setScrollOffset(0));
    private EditBox searchBox;
    private String searchText = "";

    private int infoScrollOffset = 0;
    private int maxInfoScroll = 0;
    private Quest measuredInfoQuest = null;
    private int measuredInfoHeight = 0;

    private int selectedQuestIndex = -1;
    private Quest selectedQuest = null;
    private QuestProgress currentProgress;
    private final long progressReceivedAt = com.qeapi.client.ConditionTexts.gameTime();

    // Static so an in-progress reveal survives the screen being recreated.
    private static final Set<ResourceLocation> shownDescriptions = new HashSet<>();
    private static final Map<ResourceLocation, Long> typewriterStartTimes = new HashMap<>();

    private int lastSelectedIndex = -1;

    private final List<HoverArea> hoverAreas = new ArrayList<>();
    private final ConditionTooltip conditionTooltip = new ConditionTooltip();

    private final Map<Integer, List<Integer>> selectedPoolChoices = new HashMap<>();
    private final List<LineOptionArea> lineOptionAreas = new ArrayList<>();

    private Integer activePickerRewardIndex = null;
    private Integer activePickerTaskIndex = null;
    private final Map<String, Integer> selectedChoiceGroupTask = new HashMap<>();
    private final Map<Integer, Integer> selectedTargetSlots = new HashMap<>();
    private final Map<Integer, List<Integer>> selectedBringItemSlots = new HashMap<>();
    private final List<PickerCandidateArea> pickerCandidateAreas = new ArrayList<>();
    private final List<PickerOpenArea> pickerOpenAreas = new ArrayList<>();
    private int[] pickerBackButtonBounds = null;

    private boolean confirmDismissOpen = false;
    private Runnable confirmDismissAction;

    private static final int ENTITY_ROTATION_TICKS = 60;
    private int entityRotationTicks = 0;
    private final Map<Integer, Integer> taskEntityIndices = new HashMap<>();
    private final Map<Integer, List<EntityType<?>>> taskEntityLists = new HashMap<>();

    private final Map<Integer, Integer> taskSpellIndices = new HashMap<>();
    private final Map<Integer, List<ResourceLocation>> taskSpellLists = new HashMap<>();
    private final Map<Integer, int[]> taskSpellIconBounds = new HashMap<>();
    private int lastMouseX = -1;
    private int lastMouseY = -1;

    private final Map<Integer, Integer> taskEffectIndices = new HashMap<>();
    private final Map<Integer, List<ResourceLocation>> taskEffectLists = new HashMap<>();
    private final Map<Integer, int[]> taskEffectIconBounds = new HashMap<>();

    private final Map<Integer, Integer> enhanceOperationIndices = new HashMap<>();
    private final Map<Integer, int[]> enhanceIconBounds = new HashMap<>();

    private final boolean openedFromMerchant;

    private record RichEntityKillTooltip(EntityKillTask killTask, int taskIndex) {}

    private record SpellPoolPreview(Optional<ResourceLocation> bookPoolId, List<ResourceLocation> spellIds) {
        SpellPoolPreview(List<ResourceLocation> spellIds) {
            this(Optional.empty(), spellIds);
        }
    }

    private record HoverArea(int x, int y, int width, int height, List<Component> tooltip,
                              Optional<RichEntityKillTooltip> richEntityKill, Optional<ResourceLocation> richIcon,
                              Optional<SpellPoolPreview> richSpellPool) {
        HoverArea(int x, int y, int width, int height, List<Component> tooltip) {
            this(x, y, width, height, tooltip, Optional.empty(), Optional.empty(), Optional.empty());
        }

        HoverArea(int x, int y, int width, int height, List<Component> tooltip, Optional<RichEntityKillTooltip> richEntityKill) {
            this(x, y, width, height, tooltip, richEntityKill, Optional.empty(), Optional.empty());
        }

        static HoverArea withIcon(int x, int y, int width, int height, List<Component> tooltip, ResourceLocation icon) {
            return new HoverArea(x, y, width, height, tooltip, Optional.empty(), Optional.of(icon), Optional.empty());
        }

        static HoverArea withSpellPool(int x, int y, int width, int height, List<Component> tooltip, List<ResourceLocation> spellIds) {
            return new HoverArea(x, y, width, height, tooltip, Optional.empty(), Optional.empty(),
                    Optional.of(new SpellPoolPreview(spellIds)));
        }

        static HoverArea withSpellPool(int x, int y, int width, int height, List<Component> tooltip,
                                       ResourceLocation bookPoolId, List<ResourceLocation> spellIds) {
            return new HoverArea(x, y, width, height, tooltip, Optional.empty(), Optional.empty(),
                    Optional.of(new SpellPoolPreview(Optional.of(bookPoolId), spellIds)));
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record LineOptionArea(String lineId, int x, int y, int width, int height) {
        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record PickerCandidateArea(int inventorySlot, int x, int y, int width, int height) {
        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record PickerOpenArea(int taskIndex, int x, int y, int width, int height) {
        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    public QuestScreen(int entityId, List<Quest> quests, EntityQuestComponent component, UUID playerId,
                        List<String> activeLine, List<String> resolvedLines, List<ResourceLocation> claimedRoots,
                        List<ResourceLocation> acceptedRoots, List<ResourceLocation> lockedQuests,
                        List<ResourceLocation> notOfferedQuests, List<ResourceLocation> failedQuests,
                        List<String> metRequirements, Component questGiverName) {
        super(Component.translatable("gui.quest_api.quest_screen.title", questGiverName));
        this.entityId = entityId;
        this.lockedQuests = Set.copyOf(lockedQuests);
        this.notOfferedQuests = Set.copyOf(notOfferedQuests);
        this.failedQuests = Set.copyOf(failedQuests);
        this.metRequirements = Set.copyOf(metRequirements);
        this.availableQuests = quests;
        this.questComponent = component;
        this.playerId = playerId;
        this.activeLine = activeLine.isEmpty() ? Optional.empty() : Optional.of(activeLine.get(0));
        this.resolvedLines = new HashSet<>(resolvedLines);
        this.claimedRoots = new HashSet<>(claimedRoots);
        this.acceptedRoots = new HashSet<>(acceptedRoots);
        this.questGiverName = questGiverName;

        this.openedFromMerchant = ClientQuestCache.wasOpenedFromMerchant();
        ClientQuestCache.setOpenedFromMerchant(false);

        if (component.hasActiveQuest(playerId)) {
            this.currentProgress = component.getActiveQuest(playerId)
                    .map(EntityQuestComponent.ActiveQuestData::progress)
                    .orElse(null);
        }
    }

    public static void closeFor(int giverId) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.screen instanceof QuestScreen open && open.entityId == giverId) mc.setScreen(null);
    }

    @Override
    public void added() {
        super.added();
        // The server already closed the trade menu, but sent no close packet so the screens switch without a gap.
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null) player.containerMenu = player.inventoryMenu;
    }

    @Override
    public void removed() {
        super.removed();
        ClientQuestCache.saveScrollPositions(entityId, new ClientQuestCache.ScrollPositions(
                listView.scrollOffset(), infoScrollOffset, selectedQuestIndex,
                selectedQuest != null ? selectedQuest.id() : null, view == View.DIALOGUE,
                searchBox != null ? searchBox.getValue() : searchText, rewardStrip.offset(),
                filterPanel.selected().stream().map(Enum::name).collect(java.util.stream.Collectors.toSet()),
                filterPanel.sortOrder()));
        // Queued so it runs after setScreen finished.
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        int closedEntityId = entityId;
        mc.tell(() -> {
            if (mc.getConnection() == null) return;
            if (!(mc.screen instanceof QuestScreen next) || next.entityId != closedEntityId) {
                ClientPacketSender.sendCloseQuestMenu(closedEntityId);
                ClientQuestCache.closeQuestDialogue(closedEntityId);
            }
        });
    }

    @Override
    protected void init() {
        super.init();
        guiLeft = (width - WINDOW_WIDTH) / 2;
        int minTop = openedFromMerchant ? 10 : 5;
        int maxTop = height - WINDOW_HEIGHT - 20;
        int centeredTop = (height - WINDOW_HEIGHT) / 2;
        guiTop = Math.max(minTop, Math.min(centeredTop, maxTop));

        boolean firstInit = searchBox == null;
        // Has to happen here, after the old screen's removed() saved them.
        ClientQuestCache.ScrollPositions savedPositions = firstInit ? ClientQuestCache.getScrollPositions(entityId) : null;
        if (savedPositions != null) {
            this.infoScrollOffset = savedPositions.infoScrollOffset();
            this.searchText = savedPositions.search() != null ? savedPositions.search() : "";
            Set<ListStatus> statuses = new HashSet<>();
            for (String name : savedPositions.filterStatuses()) {
                try {
                    statuses.add(ListStatus.valueOf(name));
                } catch (IllegalArgumentException ignored) {}
            }
            filterPanel.setSelected(statuses);
            filterPanel.setSortOrder(savedPositions.sortOrder());

            int savedIndex = -1;
            if (savedPositions.selectedQuestId() != null) {
                for (int i = 0; i < availableQuests.size(); i++) {
                    if (availableQuests.get(i).id().equals(savedPositions.selectedQuestId())) {
                        savedIndex = i;
                        break;
                    }
                }
            }
            if (savedIndex < 0 && savedPositions.selectedQuestId() == null
                    && savedPositions.selectedQuestIndex() >= 0 && savedPositions.selectedQuestIndex() < availableQuests.size()) {
                savedIndex = savedPositions.selectedQuestIndex();
            }
            if (savedIndex >= 0) {
                this.selectedQuestIndex = savedIndex;
                this.selectedQuest = availableQuests.get(savedIndex);
                this.view = savedPositions.dialogueOpen() ? View.DIALOGUE : View.LIST;
            } else {
                this.infoScrollOffset = 0;
            }
        }

        if (firstInit && selectedQuest == null && questComponent.hasActiveQuest(playerId)) {
            questComponent.getActiveQuest(playerId).ifPresent(activeData -> {
                for (int i = 0; i < availableQuests.size(); i++) {
                    if (availableQuests.get(i).id().equals(activeData.questId())) {
                        this.selectedQuestIndex = i;
                        this.selectedQuest = availableQuests.get(i);
                        break;
                    }
                }
            });
        }

        if (firstInit && availableQuests.size() == 1) {
            this.selectedQuestIndex = 0;
            this.selectedQuest = availableQuests.get(0);
            this.view = View.DIALOGUE;
        }

        if (searchBox != null) searchText = searchBox.getValue();
        searchBox = new ShadowlessEditBox(font, guiLeft + QuestScreenLayout.SEARCH_X + 2, guiTop + QuestScreenLayout.SEARCH_Y + 2,
                QuestScreenLayout.SEARCH_WIDTH - 4, QuestScreenLayout.SEARCH_HEIGHT - 2,
                Component.translatable("gui.quest_api.journal_search"));
        searchBox.setBordered(false);
        searchBox.setTextColor(0x000000);
        searchBox.setMaxLength(256);
        searchBox.setHint(Component.translatable("gui.quest_api.journal_search"));
        searchBox.setValue(searchText);
        searchBox.setResponder(query -> {
            searchText = query;
            listView.setScrollOffset(0);
        });
        addRenderableWidget(searchBox);

        listView.setBounds(guiLeft + QuestScreenLayout.LIST_X, guiTop + QuestScreenLayout.LIST_Y, QuestScreenLayout.LIST_WIDTH,
                guiLeft + QuestScreenLayout.LIST_SCROLLBAR_X, guiTop + QuestScreenLayout.LIST_SCROLLBAR_Y,
                QuestScreenLayout.LIST_SCROLLBAR_HEIGHT);
        infoScrollbar.setBounds(guiLeft + QuestScreenLayout.DIALOGUE_SCROLLBAR_X, guiTop + QuestScreenLayout.DIALOGUE_SCROLLBAR_Y,
                QuestScreenLayout.DIALOGUE_SCROLLBAR_HEIGHT);
        rewardStrip.setBounds(guiLeft + QuestScreenLayout.DIALOGUE_REWARDS_X, guiTop + QuestScreenLayout.DIALOGUE_REWARDS_Y,
                QuestScreenLayout.DIALOGUE_REWARDS_WIDTH);
        filterPanel.setPosition(guiLeft + QuestScreenLayout.FILTER_PANEL_X, guiTop + QuestScreenLayout.FILTER_PANEL_Y);

        if (savedPositions != null) {
            refreshVisibleQuests();
            listView.setRows(buildListRows());
            listView.setScrollOffset(savedPositions.questScrollOffset());
            rewardStrip.setOffset(savedPositions.rewardStripOffset());
            lastSelectedIndex = selectedQuestIndex;
            pendingRewardStripOffset = savedPositions.rewardStripOffset();
        }
        applyView();
    }

    private int pendingRewardStripOffset = -1;

    private void applyView() {
        boolean list = view == View.LIST;
        searchBox.setVisible(list);
        searchBox.active = list;
        if (!list) {
            searchBox.setFocused(false);
            if (getFocused() == searchBox) setFocused(null);
            filterPanel.close();
        }
    }

    private void openList() {
        view = View.LIST;
        activePickerRewardIndex = null;
        activePickerTaskIndex = null;
        applyView();
    }

    private void openDialogue(int questIndex) {
        if (questIndex != selectedQuestIndex) {
            selectedQuestIndex = questIndex;
            selectedQuest = availableQuests.get(questIndex);
            infoScrollOffset = 0;
            rewardStrip.setOffset(0);
        }
        view = View.DIALOGUE;
        applyView();
    }

    private int windowWidth() {
        return view == View.LIST ? QuestScreenLayout.QUEST_LIST_WIDTH : QuestScreenLayout.QUEST_DIALOGUE_WIDTH;
    }

    private int windowHeight() {
        return view == View.LIST ? QuestScreenLayout.QUEST_LIST_HEIGHT : QuestScreenLayout.QUEST_DIALOGUE_HEIGHT;
    }

    private boolean isQuestActive(Quest quest) {
        return isLineRootQuest(quest)
                ? acceptedRoots.contains(quest.id()) && !claimedRoots.contains(quest.id())
                : questComponent.getActiveQuest(playerId).map(data -> data.questId().equals(quest.id())).orElse(false);
    }

    private ListStatus listStatus(Quest quest) {
        if (isQuestActive(quest)) return ListStatus.ACCEPTED;
        if (failedQuests.contains(quest.id())) return ListStatus.FAILED;
        if (isFinished(quest)) return ListStatus.COMPLETED;
        if (isQuestLocked(quest) || isQuestNotOffered(quest)) return ListStatus.LOCKED;
        return ListStatus.OPEN;
    }

    private String searchValue(Quest quest, String key) {
        return switch (key) {
            case "mod_id" -> quest.id().getNamespace();
            case "tier" -> String.valueOf(quest.tier());
            case "quest_id" -> quest.id().toString();
            case "status" -> listStatus(quest).name().toLowerCase(java.util.Locale.ROOT);
            default -> null;
        };
    }

    private void refreshVisibleQuests() {
        List<Integer> statusFiltered = new ArrayList<>();
        for (int i = 0; i < availableQuests.size(); i++) {
            if (filterPanel.accepts(listStatus(availableQuests.get(i)))) statusFiltered.add(i);
        }
        visibleQuestIndices.clear();
        Function<Integer, String> name = i -> availableQuests.get(i).getDisplayName().getString();
        visibleQuestIndices.addAll(filterPanel.sortOrder().sort(QuestSearch.filter(statusFiltered, searchText, name,
                (i, key) -> searchValue(availableQuests.get(i), key)), name));
    }

    private List<QuestListView.Row> buildListRows() {
        List<QuestListView.Row> rows = new ArrayList<>();
        for (int questIndex : visibleQuestIndices) {
            Quest quest = availableQuests.get(questIndex);
            ListStatus status = listStatus(quest);
            Optional<ResourceLocation> icon = Optional.empty();
            List<Component> iconTooltip = List.of();
            NineSliceButton.State state = NineSliceButton.State.DISABLED;
            switch (status) {
                case OPEN -> state = NineSliceButton.State.NORMAL;
                case ACCEPTED -> {
                    state = NineSliceButton.State.ACTIVE;
                    icon = Optional.of(WHITE_CHECKMARK_TEXTURE);
                }
                case COMPLETED -> icon = Optional.of(GREEN_CHECKMARK_TEXTURE);
                case FAILED -> {
                    icon = Optional.of(FAILED_CROSS_TEXTURE);
                    iconTooltip = List.of(Component.translatable("gui.quest_api.quest_failed"));
                }
                case LOCKED -> {
                    if (isQuestLocked(quest)) {
                        icon = Optional.of(QUEST_LOCKED_TEXTURE);
                        iconTooltip = List.of(Component.translatable("gui.quest_api.quest_locked"));
                    }
                }
            }
            rows.add(new QuestListView.Row(quest.getDisplayName(), state, icon, iconTooltip));
        }
        return rows;
    }

    @Override
    public void tick() {
        super.tick();

        if (selectedQuestIndex != lastSelectedIndex) {
            lastSelectedIndex = selectedQuestIndex;
            taskEntityIndices.clear();
            taskEntityLists.clear();
            taskSpellIndices.clear();
            taskSpellLists.clear();
            taskSpellIconBounds.clear();
            taskEffectIndices.clear();
            taskEffectLists.clear();
            taskEffectIconBounds.clear();
            enhanceOperationIndices.clear();
            enhanceIconBounds.clear();
            selectedPoolChoices.clear();
            selectedTargetSlots.clear();
            selectedBringItemSlots.clear();
            selectedChoiceGroupTask.clear();
            activePickerRewardIndex = null;
            activePickerTaskIndex = null;
        }

        entityRotationTicks++;
        if (entityRotationTicks >= ENTITY_ROTATION_TICKS) {
            entityRotationTicks = 0;
            for (Map.Entry<Integer, List<EntityType<?>>> entry : taskEntityLists.entrySet()) {
                int taskIndex = entry.getKey();
                List<EntityType<?>> entities = entry.getValue();
                if (entities.size() > 1) {
                    int currentIndex = taskEntityIndices.getOrDefault(taskIndex, 0);
                    taskEntityIndices.put(taskIndex, (currentIndex + 1) % entities.size());
                }
            }

            for (Map.Entry<Integer, List<ResourceLocation>> entry : taskSpellLists.entrySet()) {
                int taskIndex = entry.getKey();
                List<ResourceLocation> spells = entry.getValue();
                if (spells.size() <= 1) continue;

                int[] bounds = taskSpellIconBounds.get(taskIndex);
                boolean hovered = bounds != null
                        && lastMouseX >= bounds[0] && lastMouseX < bounds[0] + 16
                        && lastMouseY >= bounds[1] && lastMouseY < bounds[1] + 16;
                if (hovered) continue;

                int currentIndex = taskSpellIndices.getOrDefault(taskIndex, 0);
                taskSpellIndices.put(taskIndex, (currentIndex + 1) % spells.size());
            }

            for (Map.Entry<Integer, List<ResourceLocation>> entry : taskEffectLists.entrySet()) {
                int taskIndex = entry.getKey();
                List<ResourceLocation> effects = entry.getValue();
                if (effects.size() <= 1) continue;

                int[] bounds = taskEffectIconBounds.get(taskIndex);
                boolean hovered = bounds != null
                        && lastMouseX >= bounds[0] && lastMouseX < bounds[0] + 16
                        && lastMouseY >= bounds[1] && lastMouseY < bounds[1] + 16;
                if (hovered) continue;

                int currentIndex = taskEffectIndices.getOrDefault(taskIndex, 0);
                taskEffectIndices.put(taskIndex, (currentIndex + 1) % effects.size());
            }

            if (selectedQuest != null) {
                List<QuestReward> rewards = selectedQuest.rewards();
                for (int i = 0; i < rewards.size(); i++) {
                    if (!(rewards.get(i) instanceof OperationBundleReward enhanceReward)) continue;
                    int opCount = enhanceReward.operations().size();
                    if (opCount <= 1) continue;

                    int[] bounds = enhanceIconBounds.get(i);
                    boolean hovered = bounds != null
                            && lastMouseX >= bounds[0] && lastMouseX < bounds[0] + 16
                            && lastMouseY >= bounds[1] && lastMouseY < bounds[1] + 16;
                    if (hovered) continue;

                    int currentIndex = enhanceOperationIndices.getOrDefault(i, 0);
                    enhanceOperationIndices.put(i, (currentIndex + 1) % opCount);
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderTransparentBackground(graphics);

        this.lastMouseX = mouseX;

        this.lastMouseY = mouseY;

        hoverAreas.clear();
        conditionTooltip.clear();
        pickerOpenAreas.clear();
        lineOptionAreas.clear();

        if (view == View.DIALOGUE && selectedQuest == null) {
            openList();
        }

        boolean pickerOpen = activePickerRewardIndex != null || activePickerTaskIndex != null;
        boolean overlayOpen = confirmDismissOpen || pickerOpen || filterPanel.isOpen();
        int baseMouseX = overlayOpen ? -1 : mouseX;
        int baseMouseY = overlayOpen ? -1 : mouseY;

        if (view == View.LIST) {
            graphics.blit(QuestScreenLayout.QUEST_LIST_TEXTURE, guiLeft, guiTop, 0, 0,
                    QuestScreenLayout.QUEST_LIST_WIDTH, QuestScreenLayout.QUEST_LIST_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
            renderListView(graphics, baseMouseX, baseMouseY);
            // Not super.render(): on this NeoForge build it always runs the full-screen blur pass.
            searchBox.render(graphics, mouseX, mouseY, partialTick);
        } else {
            graphics.blit(QuestScreenLayout.QUEST_DIALOGUE_TEXTURE, guiLeft, guiTop, 0, 0,
                    QuestScreenLayout.QUEST_DIALOGUE_WIDTH, QuestScreenLayout.QUEST_DIALOGUE_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
            renderDialogueView(graphics, baseMouseX, baseMouseY);
        }

        if (openedFromMerchant) {
            renderScreenTabs(graphics, baseMouseX, baseMouseY);
        }

        if (pickerOpen && selectedQuest != null) {
            hoverAreas.clear();
            conditionTooltip.clear();
            renderItemPicker(graphics, mouseX, mouseY);
        }

        if (!filterPanel.isOpen() && !confirmDismissOpen) {
            // The picker overlay sits at z 400, so its tooltips have to be lifted above it.
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, pickerOpen ? 400 : 0);
            renderTooltips(graphics, mouseX, mouseY);
            conditionTooltip.render(graphics, font, mouseX, mouseY, guiTop + INFO_BOX_Y, guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT);
            graphics.pose().popPose();
        }
        filterPanel.render(graphics, font, mouseX, mouseY);

        if (confirmDismissOpen) {
            CONFIRM_DIALOG.render(graphics, font, windowCenterX(), windowCenterY(), mouseX, mouseY);
        }
    }

    private void renderListView(GuiGraphics graphics, int mouseX, int mouseY) {
        NineSliceButton.draw(graphics, font, WIDGETS, guiLeft + QuestScreenLayout.FILTER_BUTTON_X,
                guiTop + QuestScreenLayout.FILTER_BUTTON_Y, QuestScreenLayout.FILTER_BUTTON_WIDTH,
                Component.translatable("gui.quest_api.filter"), Optional.empty(), true, filterPanel.isFiltering(),
                mouseX, mouseY);

        refreshVisibleQuests();
        listView.setRows(buildListRows());
        listView.render(graphics, font, mouseX, mouseY,
                (x, y, w, h, tooltip) -> hoverAreas.add(new HoverArea(x, y, w, h, tooltip)));
    }

    private void renderDialogueView(GuiGraphics graphics, int mouseX, int mouseY) {
        NineSliceButton.draw(graphics, font, WIDGETS, guiLeft + QuestScreenLayout.BACK_BUTTON_X,
                guiTop + QuestScreenLayout.BACK_BUTTON_Y, QuestScreenLayout.BACK_BUTTON_WIDTH,
                Component.translatable("gui.quest_api.quest_list"), Optional.empty(), availableQuests.size() > 1, false,
                mouseX, mouseY);

        Component questName = selectedQuest.getDisplayName();
        int titleX = guiLeft + QuestScreenLayout.TITLE_X;
        int titleY = guiTop + QuestScreenLayout.TITLE_Y;
        boolean titleHovered = mouseX >= titleX && mouseX < titleX + QuestScreenLayout.TITLE_WIDTH
                && mouseY >= titleY && mouseY < titleY + QuestScreenLayout.TITLE_HEIGHT;
        MarqueeText.render(graphics, font, questName, titleX + 2, titleY + 2, QuestScreenLayout.TITLE_WIDTH - 4, 0x404040,
                false, titleHovered, titleHover.since(titleHovered ? questName.getString() : null));

        renderQuestInfo(graphics, mouseX, mouseY);
        renderRewardStrip(graphics, mouseX, mouseY);
        renderBottomBar(graphics, mouseX, mouseY);
    }

    private Component acceptButtonLabel() {
        return Component.translatable(selectedQuest != null && isQuestActive(selectedQuest)
                ? "gui.quest_api.abandon" : "gui.quest_api.accept");
    }

    private Optional<Component> acceptBlockedReason() {
        Quest quest = selectedQuest;
        if (quest == null) return Optional.of(Component.empty());
        if (failedQuests.contains(quest.id())) return Optional.of(Component.translatable("gui.quest_api.quest_failed"));
        if (isFinished(quest)) return Optional.of(Component.translatable("gui.quest_api.quest_already_completed"));
        if (isQuestLocked(quest)) return Optional.of(Component.translatable("gui.quest_api.quest_locked"));
        if (isQuestNotOffered(quest)) return Optional.of(Component.translatable("gui.quest_api.quest_screen.not_offered"));
        if (isLineRootQuest(quest)) {
            return acceptedRoots.contains(quest.id()) && claimedRoots.contains(quest.id())
                    ? Optional.of(Component.translatable("gui.quest_api.quest_already_completed")) : Optional.empty();
        }
        if (!isQuestActive(quest) && questComponent.hasActiveQuest(playerId)) {
            return Optional.of(Component.translatable("gui.quest_api.quest_blocked_other_active"));
        }
        return Optional.empty();
    }

    private int barButtonWidth(Component label) {
        return Math.max(BAR_BUTTON_MIN_WIDTH, font.width(label) + 16);
    }

    private int acceptButtonX() {
        return guiLeft + QuestScreenLayout.BAR_X;
    }

    private int claimButtonX() {
        return guiLeft + QuestScreenLayout.BAR_X + QuestScreenLayout.BAR_WIDTH
                - barButtonWidth(Component.translatable("gui.quest_api.claim"));
    }

    private void renderBottomBar(GuiGraphics graphics, int mouseX, int mouseY) {
        int barY = guiTop + QuestScreenLayout.BAR_Y;
        Component acceptLabel = acceptButtonLabel();
        Optional<Component> blocked = acceptBlockedReason();
        boolean acceptHovered = NineSliceButton.draw(graphics, font, WIDGETS, acceptButtonX(), barY, barButtonWidth(acceptLabel),
                acceptLabel, Optional.empty(), blocked.isEmpty(), false, mouseX, mouseY);
        if (acceptHovered && blocked.isPresent() && !blocked.get().getString().isEmpty()) {
            hoverAreas.add(new HoverArea(acceptButtonX(), barY, barButtonWidth(acceptLabel), CommonGuiTextures.BUTTON_HEIGHT,
                    List.of(blocked.get())));
        }

        Component claimLabel = Component.translatable("gui.quest_api.claim");
        NineSliceButton.draw(graphics, font, WIDGETS, claimButtonX(), barY, barButtonWidth(claimLabel),
                claimLabel, Optional.empty(), canClaimReward(), false, mouseX, mouseY);
    }

    private void onAcceptButton() {
        Quest quest = selectedQuest;
        if (quest == null || acceptBlockedReason().isPresent()) return;

        if (isLineRootQuest(quest)) {
            if (!acceptedRoots.contains(quest.id())) {
                sendAcceptPacket(quest.id());
            } else if (!claimedRoots.contains(quest.id())) {
                ResourceLocation rootId = quest.id();
                confirmDismissOpen = true;
                confirmDismissAction = () -> ClientPacketSender.sendDismissQuestLineRoot(entityId, rootId);
            }
        } else {
            boolean isActive = questComponent.getActiveQuest(playerId)
                    .map(data -> data.questId().equals(quest.id()))
                    .orElse(false);

            if (isActive) {
                confirmDismissOpen = true;
                confirmDismissAction = this::sendDismissPacket;
            } else if (!questComponent.hasActiveQuest(playerId)) {
                sendAcceptPacket(quest.id());
            }
        }
    }

    private int tradeTabX() {
        return guiLeft + QuestScreenLayout.TRADE_TAB_X;
    }

    private int tradeTabY() {
        return guiTop + QuestScreenLayout.TRADE_TAB_Y;
    }

    private boolean overTradeTab(double mouseX, double mouseY) {
        return ScreenTab.contains(tradeTabX(), tradeTabY(), mouseX, mouseY);
    }

    private void renderScreenTabs(GuiGraphics graphics, int mouseX, int mouseY) {
        renderScreenTab(graphics, tradeTabX(), ScreenTab.TRADE_ICON, "gui.quest_api.trade", false, mouseX, mouseY);
        renderScreenTab(graphics, tradeTabX() + ScreenTab.STEP, ScreenTab.QUESTS_ICON, "gui.quest_api.quests", true, mouseX, mouseY);
    }

    private void renderScreenTab(GuiGraphics graphics, int x, ResourceLocation icon, String labelKey, boolean selected, int mouseX, int mouseY) {
        boolean hovered = ScreenTab.contains(x, tradeTabY(), mouseX, mouseY);
        ScreenTab.render(graphics, CommonGuiTextures.QUEST_SCREEN_TABS, x, tradeTabY(), icon, selected, hovered);
        if (hovered) {
            hoverAreas.add(new HoverArea(x, tradeTabY(), ScreenTab.WIDTH, ScreenTab.HEIGHT - ScreenTab.WINDOW_OVERLAP,
                    List.of(Component.translatable(labelKey))));
        }
    }

    private boolean isQuestLocked(Quest quest) {
        return lockedQuests.contains(quest.id());
    }

    private boolean isQuestNotOffered(Quest quest) {
        return notOfferedQuests.contains(quest.id());
    }

    private boolean isFinished(Quest quest) {
        if (!questComponent.hasCompletedQuest(playerId, quest.id())) return false;
        if (quest.repeatAfterDays().isEmpty() || minecraft == null || minecraft.level == null) return true;
        long completedAt = questComponent.getCompletionDayTime(playerId, quest.id());
        return !quest.isDueForRepeat(completedAt, minecraft.level.getDayTime());
    }

    private String getRefreshTimerText() {
        if (selectedQuest == null || selectedQuest.repeatAfterDays().isEmpty() || failedQuests.contains(selectedQuest.id())) return null;
        if (!questComponent.hasCompletedQuest(playerId, selectedQuest.id())) return null;
        if (minecraft.level == null) return null;

        long completedAt = questComponent.getCompletionDayTime(playerId, selectedQuest.id());
        long currentDayTime = minecraft.level.getDayTime();
        long remainingTicks = selectedQuest.remainingRepeatTicks(completedAt, currentDayTime);
        if (remainingTicks <= 0) return null;

        int minutes = (int) Math.max(1, Math.ceil(remainingTicks / 1200.0));
        return Component.translatable("gui.quest_api.refresh_timer", minutes).getString();
    }

    private void renderQuestInfo(GuiGraphics graphics, int mouseX, int mouseY) {
        int infoX = guiLeft + INFO_BOX_X + 4;
        int infoY = guiTop + INFO_BOX_Y + 4;
        int infoWidth = infoBoxWidth - 8;
        int infoHeight = INFO_BOX_HEIGHT - 8;

        int contentHeight = calculateInfoContentHeight();
        if (measuredInfoQuest == selectedQuest) {
            contentHeight = Math.max(contentHeight, measuredInfoHeight);
        }
        maxInfoScroll = Math.max(0, contentHeight - infoHeight);
        infoScrollOffset = Math.max(0, Math.min(infoScrollOffset, maxInfoScroll));

        graphics.enableScissor(guiLeft + INFO_BOX_X + 1, guiTop + INFO_BOX_Y + 1,
                guiLeft + INFO_BOX_X + infoBoxWidth - 1, guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT - 1);

        int currentY = infoY - infoScrollOffset;

        Component description = selectedQuest.getDescription(getGivingEntity());
        int remainingChars = getRevealedCharacters(description.getString());
        for (FormattedText line : font.getSplitter().splitLines(description, infoWidth, Style.EMPTY)) {
            int length = line.getString().length();
            FormattedText shown = remainingChars >= length ? line
                    : FormattedText.of(line.getString().substring(0, Math.max(0, remainingChars)));
            graphics.drawString(font, Language.getInstance().getVisualOrder(shown), infoX, currentY, 0x606060, false);
            remainingChars -= length + 1;
            currentY += 10;
        }
        currentY += 6;

        String refreshTimerText = getRefreshTimerText();
        if (refreshTimerText != null) {
            graphics.drawString(font, refreshTimerText, infoX, currentY, 0x606060, false);
            currentY += 10;
            currentY += 6;
        }

        if (isQuestNotOffered(selectedQuest)) {
            graphics.drawString(font, Component.translatable("gui.quest_api.quest_screen.not_offered"),
                    infoX, currentY, 0x808080, false);
            currentY += 10;
            currentY += 6;
        }

        if (!selectedQuest.requirements().isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.quest_api.requirements")
                    .withStyle(ChatFormatting.UNDERLINE), infoX, currentY, 0x000000, false);
            currentY += 11;

            for (int reqIndex = 0; reqIndex < selectedQuest.requirements().size(); reqIndex++) {
                QuestRequirement requirement = selectedQuest.requirements().get(reqIndex);
                Component reqText = requirement.getDisplayText();
                boolean isMet = requirement.canCheckClientSide()
                        ? requirement.isMetClientSide(minecraft.player)
                        : metRequirements.contains(OpenQuestMenuPacket.requirementKey(selectedQuest.id(), reqIndex));
                int rowStartY = currentY;

                int iconX = infoX + SELECTION_ICON_X_OFFSET - 2;
                int textX = infoX;
                int textColor = 0x404040;
                boolean iconRendered = false;

                if (requirement instanceof HasItemRequirement hasItemRequirement) {
                    ItemStack itemStack = new ItemStack(BuiltInRegistries.ITEM.get(hasItemRequirement.itemId()));
                    if (!itemStack.isEmpty()) {
                        if (!renderTextureOverride(graphics, hasItemRequirement.textureOverrideId(), iconX, currentY - 2, isMet)) {
                            graphics.renderItem(itemStack, iconX, currentY - 2);
                            if (isMet) {
                                renderCompletionBadge(graphics, iconX, currentY - 2);
                            }
                            if (currentY - 2 >= guiTop + INFO_BOX_Y && currentY - 2 + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                                hoverAreas.add(new HoverArea(iconX, currentY - 2, 16, 16,
                                        Screen.getTooltipFromItem(minecraft, itemStack)));
                            }
                        }
                        textX = iconX + 18;
                        iconRendered = true;
                    }
                } else if (requirement.getDisplayTexture().isPresent()) {
                    if (!renderTextureOverride(graphics, requirement.textureOverrideId(), iconX, currentY - 2, isMet)) {
                        ResourceLocation texture = requirement.getDisplayTexture().get();
                        graphics.blit(texture, iconX, currentY - 2, 0, 0, 16, 16, 16, 16);
                        if (isMet) {
                            renderCompletionBadge(graphics, iconX, currentY - 2);
                        }
                    }
                    textX = iconX + 18;
                    iconRendered = true;
                }

                if (iconRendered) {
                    List<FormattedCharSequence> reqLines = font.split(reqText, infoWidth - 18);
                    for (var line : reqLines) {
                        graphics.drawString(font, line, textX, currentY, textColor, false);
                        currentY += 10;
                    }
                    currentY = Math.max(currentY, rowStartY + 18);
                } else {
                    List<FormattedCharSequence> reqLines = font.split(
                            Component.literal("\u2022 ").append(reqText), infoWidth);
                    for (var line : reqLines) {
                        graphics.drawString(font, line, infoX, currentY, textColor, false);
                        currentY += 10;
                    }
                }
            }
            currentY += 6;
        }

        if (!selectedQuest.conditions().isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.quest_api.conditions")
                    .withStyle(ChatFormatting.UNDERLINE), infoX, currentY, 0x000000, false);
            currentY += 11;
            currentY = ConditionTexts.render(graphics, font, conditionRows(), infoX, currentY, infoBoxWidth - 8, conditionTooltip) + 6;
        }

        Optional<Quest.TaskChoiceInfo> fullTaskChoice = selectedQuest.singleChoiceGroupCoveringAllTasks();
        Component tasksHeader = fullTaskChoice.isPresent()
                ? Component.translatable("gui.quest_api.choose_tasks",
                        fullTaskChoice.get().requiredCount(), fullTaskChoice.get().totalMembers())
                : Component.translatable("gui.quest_api.tasks");
        graphics.drawString(font, tasksHeader.copy().withStyle(ChatFormatting.UNDERLINE), infoX, currentY, 0x000000, false);
        currentY += 14;

        QuestProgress progress = getProgressForQuest(selectedQuest);
        if (selectedQuest.stageCount() > 1) {
            graphics.drawString(font, Component.translatable("gui.quest_api.stage",
                    selectedQuest.currentStage(progress), selectedQuest.stageCount()), infoX, currentY - 4, 0x606060, false);
            currentY += 10;
        }
        for (int i = 0; i < selectedQuest.tasks().size(); i++) {
            QuestTask task = selectedQuest.tasks().get(i);
            if (task instanceof com.qeapi.quest.task.SkippedTask) continue;
            boolean complete = task.isComplete(progress, i);
            boolean taskLocked = !selectedQuest.isTaskUnlocked(progress, i);
            boolean showOrHint = fullTaskChoice.isEmpty() && task.choiceGroup().isPresent() && selectedQuest.tasks().stream()
                    .skip(i + 1)
                    .anyMatch(other -> other.choiceGroup().equals(task.choiceGroup()));
            // BringItemTask completion is live and can flip back to false,
            // so the text color stays neutral even when complete.
            int color = taskLocked ? 0x808080 : 0x404040;

            int iconX = infoX;
            int textX = iconX + 2;

            Component taskText;
            if (task instanceof EntityKillTask killTask) {
                EntityType<?> displayEntity = getDisplayEntityForTask(i, killTask);
                if (displayEntity != null && (!killTask.entityTags().isEmpty() || killTask.entityIds().size() > 1)) {
                    int current = Math.min(progress.getTaskProgress(i), killTask.amount());
                    taskText = Component.translatable("task.quest_api.entity_kill_dynamic",
                            killTask.amount(), displayEntity.getDescription().getString(), current, killTask.amount());
                } else {
                    taskText = task.getDisplayText(progress, i);
                }
            } else if (task instanceof SpellCastTask spellCastTask && SpellEngineClientCompat.isLoaded()
                    && minecraft.player != null) {
                Optional<String> resolvedName = Optional.empty();
                if (!spellCastTask.spellIds().isEmpty()) {
                    resolvedName = Optional.of(SpellEngineClientCompat.spellName(spellCastTask.spellIds().get(0), minecraft.player));
                } else if (!spellCastTask.spellPools().isEmpty()) {
                    ResourceLocation currentSpell = getDisplaySpellForPool(i, spellCastTask.spellPools().get(0));
                    if (currentSpell != null) {
                        resolvedName = Optional.of(SpellEngineClientCompat.spellName(currentSpell, minecraft.player));
                    }
                } else if (!spellCastTask.spellSchools().isEmpty()) {
                    resolvedName = Optional.of(SpellEngineClientCompat.schoolDisplayName(spellCastTask.spellSchools().get(0)).getString() + " Spell");
                }

                if (resolvedName.isPresent()) {
                    int current = Math.min(progress.getTaskProgress(i), spellCastTask.amount());
                    taskText = Component.translatable("task.quest_api.spell_cast_dynamic",
                            spellCastTask.amount(), resolvedName.get(), current, spellCastTask.amount());
                } else {
                    taskText = task.getDisplayText(progress, i);
                }
            } else if (task instanceof SpellBindTask spellBindTask
                    && (spellBindTask.spellPool().isPresent() || !spellBindTask.spellIds().isEmpty())
                    && SpellEngineClientCompat.isLoaded() && minecraft.player != null) {
                String resolvedName = !spellBindTask.spellIds().isEmpty()
                        ? spellNames(spellBindTask.spellIds())
                        : resolvedPoolSpellName(i, spellBindTask.spellPool().get());
                if (resolvedName != null) {
                    int current = Math.min(progress.getTaskProgress(i), spellBindTask.amount());
                    taskText = Component.translatable("task.quest_api.spell_bind_dynamic",
                            spellBindTask.amount(), resolvedName, current, spellBindTask.amount());
                } else {
                    taskText = task.getDisplayText(progress, i);
                }
            } else if (task instanceof SpellPoolCompleteTask poolCompleteTask && poolCompleteTask.spellPool().isPresent()
                    && SpellEngineClientCompat.isLoaded()) {
                String resolvedName = SpellEngineClientCompat.poolDisplayName(poolCompleteTask.spellPool().get());
                int current = Math.min(progress.getTaskProgress(i), poolCompleteTask.amount());
                taskText = Component.translatable("task.quest_api.spell_pool_complete_dynamic",
                        poolCompleteTask.amount(), resolvedName, current, poolCompleteTask.amount());
            } else {
                taskText = task.getDisplayText(progress, i);
            }

            if (task instanceof EntityKillTask killTask) {
                if (!renderTextureOverride(graphics, killTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    graphics.blit(killTask.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                    if (complete) {
                        renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;

                if (currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                    List<Component> entityTooltip = new ArrayList<>();
                    entityTooltip.add(taskText.copy().withStyle(ChatFormatting.WHITE));

                    for (Component info : killTask.getDetailedInfo()) {
                        entityTooltip.add(info.copy().withStyle(ChatFormatting.GRAY));
                    }
                    for (Component info : spellFilterTooltipLines("task.quest_api.entity_kill", killTask.filters().inSpellIds(),
                            killTask.filters().inSpellPools(), killTask.filters().inSpellSchools())) {
                        entityTooltip.add(info.copy().withStyle(ChatFormatting.GRAY));
                    }

                    List<EntityType<?>> entityList = taskEntityLists.get(i);
                    if (entityList != null && entityList.size() > 1) {
                        entityTooltip.add(Component.translatable("gui.quest_api.entity_rotating",
                                taskEntityIndices.getOrDefault(i, 0) + 1, entityList.size())
                                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                    }

                    hoverAreas.add(new HoverArea(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 18, 16, entityTooltip,
                            Optional.of(new RichEntityKillTooltip(killTask, i))));
                }
            } else if (task instanceof BringItemTask bringTask) {
                ItemStack itemStack = bringTask.getDisplayStack();
                int taskIndex = i;
                boolean isChosenAlternative = task.choiceGroup()
                        .map(groupId -> selectedChoiceGroupTask.getOrDefault(groupId, -1) == taskIndex)
                        .orElse(true);
                if (!itemStack.isEmpty()) {
                    int pickerIconX = iconX + SELECTION_ICON_X_OFFSET;
                    // Always offer the picker, even with one matching stack, otherwise the server consumes whichever it hits first.
                    // A locked task or a choice_group member skips the "has matching items" check.
                    boolean pickable = minecraft.player != null && isSelectedQuestActive() && !taskLocked
                            && (task.choiceGroup().isPresent() || bringTask.countMatchingItems(minecraft.player.getInventory().items) > 0)
                            && currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT;
                    if (pickable) {
                        boolean picked = task.choiceGroup().isPresent() ? isChosenAlternative
                                : !selectedBringItemSlots.getOrDefault(taskIndex, List.of()).isEmpty();
                        SlotTextures.renderLarge(graphics, pickerIconX - 2, currentY, SlotTextures.State.of(picked,
                                SlotTextures.overLarge(pickerIconX - 2, currentY, mouseX, mouseY)));
                    }
                    if (!renderTextureOverride(graphics, bringTask.textureOverrideId(), pickerIconX - 2, currentY, complete)) {
                        graphics.renderItem(itemStack, pickerIconX - 2, currentY);
                        if (complete && isChosenAlternative) {
                            renderCompletionBadge(graphics, pickerIconX - 2, currentY);
                        }

                        if (currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                            hoverAreas.add(new HoverArea(pickerIconX - 2, currentY, 16, 16,
                                    Screen.getTooltipFromItem(minecraft, itemStack)));
                        }
                    }
                    textX = iconX + 18 + SELECTION_TEXT_X_OFFSET;

                    if (pickable) {
                        pickerOpenAreas.add(new PickerOpenArea(i,
                                pickerIconX - 2 - SELECTION_INSET, currentY - SELECTION_INSET, SELECTION_SIZE, SELECTION_SIZE));
                    }
                }
            } else if (task instanceof ItemUsedTask itemUsedTask) {
                ItemStack itemStack = new ItemStack(BuiltInRegistries.ITEM.get(itemUsedTask.itemId()));
                if (!itemStack.isEmpty()) {
                    if (!renderTextureOverride(graphics, itemUsedTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                        graphics.renderItem(itemStack, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        if (complete) {
                            renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        }

                        if (currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                            hoverAreas.add(new HoverArea(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16,
                                    Screen.getTooltipFromItem(minecraft, itemStack)));
                        }
                    }
                    textX = iconX + SELECTION_ICON_X_OFFSET + 16;
                }
            } else if (task instanceof BrewPotionTask brewTask) {
                ItemStack potionStack = brewTask.getDisplayStack();
                if (!potionStack.isEmpty()) {
                    if (!renderTextureOverride(graphics, brewTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                        graphics.renderItem(potionStack, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        if (complete) {
                            renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        }

                        if (currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                            hoverAreas.add(new HoverArea(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16,
                                    Screen.getTooltipFromItem(minecraft, potionStack)));
                        }
                    }
                    textX = iconX + SELECTION_ICON_X_OFFSET + 16;
                }
            } else if (task instanceof MineBlockTask mineBlockTask) {
                if (!renderTextureOverride(graphics, mineBlockTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    graphics.renderItem(new ItemStack(Items.IRON_PICKAXE), iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    if (complete) {
                        renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof FishingTask fishingTask) {
                graphics.blit(fishingTask.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                if (complete) {
                    renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof HarvestCropsTask harvestTask) {
                graphics.blit(harvestTask.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                if (complete) {
                    renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof AnvilTask anvilTask) {
                graphics.blit(anvilTask.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                if (complete) {
                    renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof SmithingTask smithingTask) {
                graphics.blit(smithingTask.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                if (complete) {
                    renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof CraftingTask craftingTask) {
                graphics.blit(craftingTask.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                if (complete) {
                    renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof EnchantingTask enchantingTask) {
                if (!renderTextureOverride(graphics, enchantingTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    graphics.renderItem(new ItemStack(Items.ENCHANTING_TABLE), iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    if (complete) {
                        renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof ConditionalDropTask dropTask) {
                ItemStack dropStack = dropTask.getDisplayStack();
                if (!dropStack.isEmpty()) {
                    if (!renderTextureOverride(graphics, dropTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                        graphics.renderItem(dropStack, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        if (complete) {
                            renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        }

                        if (currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                            hoverAreas.add(new HoverArea(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16,
                                    Screen.getTooltipFromItem(minecraft, dropStack)));
                        }
                    }
                    textX = iconX + SELECTION_ICON_X_OFFSET + 16;
                }
            } else if (task instanceof DeliverItemTask deliverItemTask) {
                ItemStack deliverStack = deliverItemTask.getDisplayStack();
                if (!deliverStack.isEmpty()) {
                    if (!renderTextureOverride(graphics, deliverItemTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                        graphics.renderItem(deliverStack, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        if (complete) {
                            renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        }

                        if (currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                            hoverAreas.add(new HoverArea(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16,
                                    Screen.getTooltipFromItem(minecraft, deliverStack)));
                        }
                    }
                    textX = iconX + SELECTION_ICON_X_OFFSET + 16;
                }
            } else if (task instanceof SpellBindTask || task instanceof SpellPoolCompleteTask) {
                Optional<ResourceLocation> override = task instanceof SpellBindTask spellBindTask
                        ? spellBindTask.textureOverrideId() : ((SpellPoolCompleteTask) task).textureOverrideId();
                if (!renderTextureOverride(graphics, override, iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    ItemStack spellBindingStack = SpellEngineClientCompat.isLoaded()
                            ? SpellEngineClientCompat.spellBindingTableItemStack()
                            : new ItemStack(Items.BOOK);
                    graphics.renderItem(spellBindingStack, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    if (complete) {
                        renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;

                Optional<ResourceLocation> poolFilter = task instanceof SpellPoolCompleteTask poolCompleteTask
                        ? poolCompleteTask.spellPool()
                        : ((SpellBindTask) task).spellPool();
                if (poolFilter.isPresent() && SpellEngineClientCompat.isLoaded() && minecraft.level != null
                        && currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                    List<ResourceLocation> spells = SpellEngineClientCompat.spellsInPool(minecraft.level, poolFilter.get());
                    hoverAreas.add(HoverArea.withSpellPool(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16,
                            List.of(taskText.copy().withStyle(ChatFormatting.WHITE)), poolFilter.get(), spells));
                }
            } else if (task instanceof SpellCastTask spellCastTask && SpellEngineClientCompat.isLoaded()) {
                if (renderTextureOverride(graphics, spellCastTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    textX = iconX + SELECTION_ICON_X_OFFSET + 16;
                } else {
                    ResourceLocation displaySpellId = null;
                    if (!spellCastTask.spellIds().isEmpty()) {
                        displaySpellId = spellCastTask.spellIds().get(0);
                    } else if (!spellCastTask.spellPools().isEmpty()) {
                        displaySpellId = getDisplaySpellForPool(i, spellCastTask.spellPools().get(0));
                        taskSpellIconBounds.put(i, new int[]{iconX + SELECTION_ICON_X_OFFSET - 2, currentY});
                    }

                    if (displaySpellId != null) {
                        graphics.blit(SpellEngineClientCompat.iconTexture(displaySpellId), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                        if (complete) {
                            renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        }
                        textX = iconX + SELECTION_ICON_X_OFFSET + 16;

                        if (currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                            List<Component> spellTooltip = SpellEngineClientCompat.tooltipLines(displaySpellId, minecraft.player);
                            if (!spellCastTask.spellPools().isEmpty() && minecraft.level != null) {
                                ResourceLocation pool = spellCastTask.spellPools().get(0);
                                hoverAreas.add(HoverArea.withSpellPool(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16,
                                        spellTooltip, pool, SpellEngineClientCompat.spellsInPool(minecraft.level, pool)));
                            } else {
                                hoverAreas.add(new HoverArea(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16, spellTooltip));
                            }
                        }
                    } else if (!spellCastTask.spellSchools().isEmpty()) {
                        graphics.blit(SpellEngineClientCompat.SCHOOL_GENERIC_ICON, iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                        if (complete) {
                            renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        }
                        textX = iconX + SELECTION_ICON_X_OFFSET + 16;
                    }
                }
            } else if (task instanceof RaidCompleteTask raidTask) {
                if (!renderTextureOverride(graphics, raidTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    TextureAtlasSprite sprite = minecraft.getMobEffectTextures().get(MobEffects.RAID_OMEN);
                    graphics.blit(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 16, 16, sprite);
                    if (complete) {
                        renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof TrialSpawnerCompleteTask trialTask) {
                if (!renderTextureOverride(graphics, trialTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    TextureAtlasSprite sprite = minecraft.getMobEffectTextures().get(MobEffects.TRIAL_OMEN);
                    graphics.blit(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 16, 16, sprite);
                    if (complete) {
                        renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof ApplyStatusEffectTask effectTask) {
                if (!renderTextureOverride(graphics, effectTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    ResourceLocation displayEffectId = getDisplayEffectForTask(i, effectTask);
                    MobEffect effect = displayEffectId != null ? BuiltInRegistries.MOB_EFFECT.get(displayEffectId) : null;

                    if (effect != null) {
                        TextureAtlasSprite sprite = minecraft.getMobEffectTextures().get(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect));
                        graphics.blit(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 16, 16, sprite);
                        if (complete) {
                            renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                        }

                        taskEffectIconBounds.put(i, new int[]{iconX + SELECTION_ICON_X_OFFSET - 2, currentY});

                        if (currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                            List<Component> effectTooltip = new ArrayList<>();
                            effectTooltip.add(effect.getDisplayName().copy().withStyle(ChatFormatting.WHITE));

                            List<ResourceLocation> effectList = taskEffectLists.get(i);
                            if (effectList != null && effectList.size() > 1) {
                                effectTooltip.add(Component.translatable("gui.quest_api.entity_rotating",
                                        taskEffectIndices.getOrDefault(i, 0) + 1, effectList.size())
                                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                            }
                            for (Component info : spellFilterTooltipLines("task.quest_api.apply_status_effect",
                                    effectTask.filters().inSpellIds(), effectTask.filters().inSpellPools(), effectTask.filters().inSpellSchools())) {
                                effectTooltip.add(info.copy().withStyle(ChatFormatting.GRAY));
                            }

                            hoverAreas.add(spellPoolPreviewHoverArea(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, effectTooltip,
                                    effectTask.filters().inSpellIds(), effectTask.filters().inSpellPools(), effectTask.filters().inSpellSchools()));
                        }
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof QuestLineChoiceTask lineChoiceTask) {
                graphics.blit(lineChoiceTask.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                if (lineRowState(lineChoiceTask) == LineRowState.RESOLVED) {
                    renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof FindStructureTask findTask) {
                if (!renderTextureOverride(graphics, findTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    graphics.blit(findTask.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                    if (complete) {
                        renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    }
                    if (findTask.filters().minPowerLevel().isPresent() && DungeonDifficultyCompat.isLoaded()
                            && currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                        hoverAreas.add(HoverArea.withIcon(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16, List.of(
                                Component.translatable("task.quest_api.entity_kill.min_power_level",
                                        findTask.filters().minPowerLevel().get())), LOCATION_DIFFICULTY_ICON));
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof VisitBiomeTask visitTask) {
                if (!renderTextureOverride(graphics, visitTask.textureOverrideId(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, complete)) {
                    graphics.blit(visitTask.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                    if (complete) {
                        renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                    }
                    if (visitTask.minPowerLevel().isPresent() && DungeonDifficultyCompat.isLoaded()
                            && currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                        hoverAreas.add(HoverArea.withIcon(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16, List.of(
                                Component.translatable("task.quest_api.entity_kill.min_power_level",
                                        visitTask.minPowerLevel().get())), LOCATION_DIFFICULTY_ICON));
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof DealDamageAmountTask || task instanceof DoHealingAmountTask) {
                graphics.blit(task.getDisplayTexture().get(), iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                if (complete) {
                    renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                }
                String keyPrefix = task instanceof DealDamageAmountTask
                        ? "task.quest_api.deal_damage_amount" : "task.quest_api.do_healing_amount";
                List<ResourceLocation> spellIds = task instanceof DealDamageAmountTask dealDamageTask
                        ? dealDamageTask.filters().inSpellIds() : ((DoHealingAmountTask) task).filters().inSpellIds();
                List<ResourceLocation> spellPools = task instanceof DealDamageAmountTask dealDamageTask
                        ? dealDamageTask.filters().inSpellPools() : ((DoHealingAmountTask) task).filters().inSpellPools();
                List<ResourceLocation> spellSchools = task instanceof DealDamageAmountTask dealDamageTask
                        ? dealDamageTask.filters().inSpellSchools() : ((DoHealingAmountTask) task).filters().inSpellSchools();
                if (currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                    List<Component> filterTooltip = new ArrayList<>();
                    filterTooltip.add(taskText.copy().withStyle(ChatFormatting.WHITE));
                    for (Component info : spellFilterTooltipLines(keyPrefix, spellIds, spellPools, spellSchools)) {
                        filterTooltip.add(info.copy().withStyle(ChatFormatting.GRAY));
                    }

                    if (SpellEngineClientCompat.isLoaded() && !spellPools.isEmpty()) {
                        hoverAreas.add(spellPoolPreviewHoverArea(iconX + SELECTION_ICON_X_OFFSET - 2, currentY,
                                filterTooltip, spellIds, spellPools, spellSchools));
                    } else {
                        ResourceLocation spellIcon = null;
                        if (SpellEngineClientCompat.isLoaded()) {
                            if (!spellIds.isEmpty()) {
                                spellIcon = SpellEngineClientCompat.iconTexture(spellIds.get(0));
                            }
                            if (spellIcon == null && !spellSchools.isEmpty()) {
                                spellIcon = SpellEngineClientCompat.SCHOOL_GENERIC_ICON;
                            }
                        }
                        hoverAreas.add(spellIcon != null
                                ? HoverArea.withIcon(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16, filterTooltip, spellIcon)
                                : new HoverArea(iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 16, 16, filterTooltip));
                    }
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            } else if (task.getDisplayTexture().isPresent()) {
                ResourceLocation texture = task.getDisplayTexture().get();
                graphics.blit(texture, iconX + SELECTION_ICON_X_OFFSET - 2, currentY, 0, 0, 16, 16, 16, 16);
                if (complete) {
                    renderCompletionBadge(graphics, iconX + SELECTION_ICON_X_OFFSET - 2, currentY);
                }
                textX = iconX + SELECTION_ICON_X_OFFSET + 16;
            }
            String prefix = (textX == iconX + 2) ? "\u2022 " : "";
            String taskStr = prefix + taskText.getString()
                    + (taskLocked ? " " + Component.translatable("gui.quest_api.task_locked").getString() : "")
                    + (showOrHint ? " " + Component.translatable("gui.quest_api.task_or_hint").getString() : "");
            int availableWidth = infoWidth - (textX - infoX);
            List<FormattedCharSequence> taskLines = font.split(Component.literal(taskStr), availableWidth);

            for (int lineIdx = 0; lineIdx < taskLines.size(); lineIdx++) {
                graphics.drawString(font, taskLines.get(lineIdx), textX, currentY + 4, color, false);
                if (lineIdx < taskLines.size() - 1) {
                    currentY += 10;
                }
            }
            currentY += (task instanceof BringItemTask) ? SELECTION_SIZE + 3 : Math.max(18, 16 + SELECTION_INSET + 3);

            if (task instanceof QuestLineChoiceTask lineChoiceTask) {
                LineRowState rowState = lineRowState(lineChoiceTask);
                if (rowState == LineRowState.NOT_ACCEPTED) {
                    currentY = drawWrappedLine(graphics, Component.translatable("gui.quest_api.quest_line_not_accepted"),
                            infoX, currentY, infoWidth, 0x606060);
                } else if (rowState == LineRowState.RESOLVED) {
                    currentY = drawWrappedLine(graphics, Component.translatable("gui.quest_api.quest_line_finished"),
                            infoX, currentY, infoWidth, 0x606060);
                } else {
                    currentY = renderLineOptionsRow(graphics, lineChoiceTask, infoX, currentY, infoWidth, mouseX, mouseY);
                }
            }
        }

        measuredInfoQuest = selectedQuest;
        measuredInfoHeight = currentY - (infoY - infoScrollOffset);

        graphics.disableScissor();

        infoScrollbar.setMax(maxInfoScroll);
        infoScrollbar.setValue(infoScrollOffset);
        infoScrollbar.render(graphics);
    }

    private static final int LINE_OPTION_ICON_SIZE = 16;
    private static final int LINE_OPTION_SPACING = 4;
    private static final int LINE_OPTION_STEP = LINE_OPTION_ICON_SIZE + LINE_OPTION_SPACING;

    private int renderLineOptionsRow(GuiGraphics graphics, QuestLineChoiceTask task, int x, int startY, int maxWidth, int mouseX, int mouseY) {
        List<QuestLineChoiceTask.LineOption> options = task.availableLineOptions();
        int startX = x + SELECTION_ICON_X_OFFSET - 2;
        int usableWidth = maxWidth - (SELECTION_ICON_X_OFFSET - 2);
        int offset = 0;
        int rowY = startY;

        for (QuestLineChoiceTask.LineOption option : options) {
            if (offset + LINE_OPTION_ICON_SIZE > usableWidth) {
                offset = 0;
                rowY += LINE_OPTION_STEP;
            }
            int iconX = startX + offset;
            boolean isResolved = resolvedLines.contains(option.id());
            SlotTextures.renderSmall(graphics, iconX, rowY, SlotTextures.State.of(
                    !isResolved && activeLine.equals(Optional.of(option.id())),
                    !isResolved && SlotTextures.overSmall(iconX, rowY, mouseX, mouseY)));
            graphics.blit(option.iconTextureId(), iconX, rowY, 0, 0,
                    LINE_OPTION_ICON_SIZE, LINE_OPTION_ICON_SIZE, LINE_OPTION_ICON_SIZE, LINE_OPTION_ICON_SIZE);
            if (isResolved) {
                renderCompletionBadge(graphics, iconX, rowY);
            }

            if (rowY >= guiTop + INFO_BOX_Y && rowY + LINE_OPTION_ICON_SIZE <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(option.displayName().copy().withStyle(ChatFormatting.WHITE));
                option.description().ifPresent(desc -> tooltip.add(desc.copy().withStyle(ChatFormatting.GRAY)));
                hoverAreas.add(new HoverArea(iconX, rowY, LINE_OPTION_ICON_SIZE, LINE_OPTION_ICON_SIZE, tooltip));
                if (!isResolved) {
                    lineOptionAreas.add(new LineOptionArea(option.id(), iconX, rowY, LINE_OPTION_ICON_SIZE, LINE_OPTION_ICON_SIZE));
                }
            }

            offset += LINE_OPTION_STEP;
        }

        return rowY + LINE_OPTION_STEP;
    }

    private static int lineOptionsRowHeight(List<QuestLineChoiceTask.LineOption> options, int maxWidth) {
        if (options.isEmpty()) return 0;

        int usableWidth = maxWidth - (SELECTION_ICON_X_OFFSET - 2);
        int offset = 0;
        int rows = 1;
        for (QuestLineChoiceTask.LineOption ignored : options) {
            if (offset + LINE_OPTION_ICON_SIZE > usableWidth) {
                offset = 0;
                rows++;
            }
            offset += LINE_OPTION_STEP;
        }
        return rows * LINE_OPTION_STEP;
    }

    private Entity getGivingEntity() {
        return minecraft.level != null ? minecraft.level.getEntity(entityId) : null;
    }

    private int getRevealedCharacters(String text) {
        ResourceLocation questId = selectedQuest.id();
        if (!QuestAPIVisualConfig.get().text_typewriter_enabled || shownDescriptions.contains(questId)) return text.length();

        long startMs = typewriterStartTimes.computeIfAbsent(questId, id -> System.currentTimeMillis());
        int revealed = (int) ((System.currentTimeMillis() - startMs) / Math.max(1, QuestAPIVisualConfig.get().text_typewriter_speed_ms));
        if (revealed >= text.length()) {
            shownDescriptions.add(questId);
            typewriterStartTimes.remove(questId);
        }
        return Math.min(revealed, text.length());
    }

    private List<ConditionTexts.Row> conditionRows() {
        Optional<QuestProgress> active = isSelectedQuestActive() ? Optional.of(getProgressForQuest(selectedQuest)) : Optional.empty();
        return ConditionTexts.rows(selectedQuest, active, progressReceivedAt);
    }

    private int calculateInfoContentHeight() {
        if (selectedQuest == null) return 0;

        int height = 0;

        List<FormattedCharSequence> descLines = font.split(selectedQuest.getDescription(getGivingEntity()), infoBoxWidth - 8);
        height += descLines.size() * 10 + 6;

        if (getRefreshTimerText() != null) {
            height += 10 + 6;
        }

        if (isQuestNotOffered(selectedQuest)) {
            height += 10 + 6;
        }

        if (!selectedQuest.requirements().isEmpty()) {
            height += 11;
            for (QuestRequirement requirement : selectedQuest.requirements()) {
                boolean hasIcon = requirement instanceof HasItemRequirement || requirement.getDisplayTexture().isPresent();
                List<FormattedCharSequence> reqLines = hasIcon
                        ? font.split(requirement.getDisplayText(), infoBoxWidth - 8 - 18)
                        : font.split(Component.literal("\u2022 ").append(requirement.getDisplayText()), infoBoxWidth - 8);
                height += hasIcon ? Math.max(reqLines.size() * 10, 18) : reqLines.size() * 10;
            }
            height += 6;
        }

        if (!selectedQuest.conditions().isEmpty()) {
            height += 11 + ConditionTexts.height(font, conditionRows(), infoBoxWidth - 8) + 6;
        }

        height += 14;

        QuestProgress progress = getProgressForQuest(selectedQuest);
        if (selectedQuest.stageCount() > 1) height += 10;
        for (int i = 0; i < selectedQuest.tasks().size(); i++) {
            QuestTask task = selectedQuest.tasks().get(i);
            if (task instanceof com.qeapi.quest.task.SkippedTask) continue;
            String prefix = task.isComplete(progress, i) ? "\u2713 " : "\u2022 ";
            String taskStr = prefix + task.getDisplayText(progress, i).getString();

            int textX = 2;
            if (task instanceof BringItemTask) {
                textX = 18 + SELECTION_TEXT_X_OFFSET;
            } else if (task.textureOverrideId().isPresent()) {
                textX = SELECTION_ICON_X_OFFSET + 16;
            } else if (task instanceof EntityKillTask || task instanceof ItemUsedTask
                    || task instanceof BrewPotionTask || task instanceof MineBlockTask
                    || task instanceof FishingTask || task instanceof HarvestCropsTask
                    || task instanceof AnvilTask || task instanceof SmithingTask
                    || task instanceof CraftingTask || task instanceof EnchantingTask
                    || task instanceof SpellBindTask || task instanceof SpellPoolCompleteTask
                    || task instanceof ConditionalDropTask || task instanceof DeliverItemTask
                    || task instanceof RaidCompleteTask || task instanceof TrialSpawnerCompleteTask
                    || (task instanceof SpellCastTask sct && !sct.spellIds().isEmpty() && SpellEngineClientCompat.isLoaded())
                    || task.getDisplayTexture().isPresent()) {
                textX = SELECTION_ICON_X_OFFSET + 16;
            }

            int availableWidth = (infoBoxWidth - 8) - textX;
            List<FormattedCharSequence> taskLines = font.split(Component.literal(taskStr), availableWidth);
            height += (task instanceof BringItemTask ? SELECTION_SIZE + 3 : Math.max(18, 16 + SELECTION_INSET + 3)) + (taskLines.size() - 1) * 10;

            if (task instanceof QuestLineChoiceTask lineChoiceTask) {
                LineRowState rowState = lineRowState(lineChoiceTask);
                if (rowState == LineRowState.PICKABLE) {
                    height += lineOptionsRowHeight(lineChoiceTask.availableLineOptions(), infoBoxWidth - 8);
                } else if (rowState == LineRowState.NOT_ACCEPTED) {
                    height += wrappedLineHeight(Component.translatable("gui.quest_api.quest_line_not_accepted"), infoBoxWidth - 8);
                } else {
                    height += wrappedLineHeight(Component.translatable("gui.quest_api.quest_line_finished"), infoBoxWidth - 8);
                }
            }
        }

        return height;
    }

    private EnhanceOperation getCurrentEnhanceOperation(int rewardIndex, OperationBundleReward reward) {
        List<EnhanceOperation> operations = reward.operations();
        if (operations.isEmpty()) return null;
        int index = enhanceOperationIndices.getOrDefault(rewardIndex, 0);
        return operations.get(index % operations.size());
    }

    private HoverArea spellBindHoverArea(SpellBindReward spellBind, int x, int y) {
        if (spellBind.spellId().isPresent()) {
            return new HoverArea(x, y, 16, 16, SpellEngineClientCompat.tooltipLines(spellBind.spellId().get(), minecraft.player));
        }
        ResourceLocation pool = spellBind.spellPool().orElseThrow();
        List<Component> tooltip = List.of(SpellEngineClientCompat.spellBindText(spellBind, minecraft.player).copy().withStyle(ChatFormatting.WHITE));
        return HoverArea.withSpellPool(x, y, 16, 16, tooltip, pool, SpellEngineClientCompat.spellsInPool(minecraft.level, pool));
    }

    private boolean hasAnyValidCandidate(QuestTask task) {
        if (!(task instanceof BringItemTask bringTask) || minecraft.player == null) return false;
        for (ItemStack stack : minecraft.player.getInventory().items) {
            if (bringTask.matches(stack)) return true;
        }
        return false;
    }

    private boolean hasAnyValidCandidate(QuestReward reward) {
        TargetItemReward targeted = TargetItemReward.picker(reward);
        if (targeted == null || minecraft.player == null || minecraft.level == null) return false;
        for (int slot = 0; slot < TargetItemReward.slotCount(minecraft.player); slot++) {
            if (TargetItemReward.isCandidate(targeted, minecraft.player, slot)) return true;
        }
        return false;
    }

    private void renderItemPicker(GuiGraphics graphics, int mouseX, int mouseY) {
        pickerCandidateAreas.clear();
        pickerBackButtonBounds = null;
        if (minecraft.player == null || minecraft.level == null) return;

        List<ItemStack> allItems = minecraft.player.getInventory().items;
        List<Integer> candidateSlots = new ArrayList<>();

        if (activePickerRewardIndex != null) {
            QuestReward reward = rewardForKey(activePickerRewardIndex);
            TargetItemReward targeted = TargetItemReward.picker(reward);
            if (targeted != null) {
                for (int slot = 0; slot < TargetItemReward.slotCount(minecraft.player); slot++) {
                    if (TargetItemReward.isCandidate(targeted, minecraft.player, slot)) {
                        candidateSlots.add(slot);
                    }
                }
            }
        } else if (activePickerTaskIndex != null) {
            QuestTask task = selectedQuest.tasks().get(activePickerTaskIndex);
            if (task instanceof BringItemTask bringTask) {
                for (int slot = 0; slot < allItems.size(); slot++) {
                    if (bringTask.matches(allItems.get(slot))) {
                        candidateSlots.add(slot);
                    }
                }
            }
        }

        Component title = Component.translatable("gui.quest_api.pick_item");
        Component emptyText = Component.translatable("gui.quest_api.no_matching_items");
        int columns = Math.max(1, Math.min(PICKER_MAX_COLUMNS, candidateSlots.size()));
        int rows = Math.max(1, (candidateSlots.size() + columns - 1) / columns);
        int visibleRows = Math.min(rows, PICKER_MAX_VISIBLE_ROWS);
        int gridWidth = columns * SlotTextures.SMALL_SIZE;
        int gridHeight = visibleRows * SlotTextures.SMALL_SIZE;
        int scrollbarSpace = rows > visibleRows ? Scrollbar.WIDTH + 2 : 0;
        int innerWidth = Math.max(gridWidth + scrollbarSpace, font.width(title) + PICKER_GAP + PICKER_BACK_WIDTH);
        if (candidateSlots.isEmpty()) innerWidth = Math.max(innerWidth, font.width(emptyText));
        int panelWidth = innerWidth + 2 * NineSlicePanel.CORNER;
        int headerHeight = CommonGuiTextures.BUTTON_HEIGHT + PICKER_GAP;
        int panelHeight = headerHeight + gridHeight + 2 * NineSlicePanel.CORNER;
        int panelX = guiLeft + (windowWidth() - panelWidth) / 2;
        int panelY = guiTop + (windowHeight() - panelHeight) / 2;
        int innerX = panelX + NineSlicePanel.CORNER;
        int innerY = panelY + NineSlicePanel.CORNER;

        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        graphics.fill(0, 0, width, height, 0x80000000);

        NineSlicePanel.render(graphics, CommonGuiTextures.QUEST_SCREEN_PANEL, panelX, panelY, panelWidth, panelHeight);
        graphics.drawString(font, title, innerX, innerY + (CommonGuiTextures.BUTTON_HEIGHT - 8) / 2, 0x000000, false);

        int backX = innerX + innerWidth - PICKER_BACK_WIDTH;
        NineSliceButton.draw(graphics, font, WIDGETS, backX, innerY, PICKER_BACK_WIDTH,
                Component.translatable("gui.quest_api.back"), Optional.empty(), true, false, mouseX, mouseY);
        pickerBackButtonBounds = new int[]{backX, innerY, PICKER_BACK_WIDTH, CommonGuiTextures.BUTTON_HEIGHT};

        int gridX = innerX + (innerWidth - gridWidth - scrollbarSpace) / 2;
        int gridY = innerY + headerHeight;
        pickerScrollbar.setBounds(gridX + gridWidth + 2, gridY, gridHeight);
        pickerScrollbar.setMax((rows - visibleRows) * SlotTextures.SMALL_SIZE);

        if (candidateSlots.isEmpty()) {
            graphics.drawString(font, emptyText, innerX, gridY + (gridHeight - 8) / 2, 0x404040, false);
        }

        Integer currentRewardSelection = activePickerRewardIndex != null
                ? selectedTargetSlots.get(activePickerRewardIndex) : null;
        List<Integer> currentBringSelection = activePickerTaskIndex != null
                ? selectedBringItemSlots.getOrDefault(activePickerTaskIndex, List.of()) : List.of();

        graphics.enableScissor(gridX, gridY, gridX + gridWidth, gridY + gridHeight);
        for (int i = 0; i < candidateSlots.size(); i++) {
            int slot = candidateSlots.get(i);
            int cellX = gridX + i % columns * SlotTextures.SMALL_SIZE;
            int cellY = gridY + i / columns * SlotTextures.SMALL_SIZE - pickerScrollbar.value();
            int visibleTop = Math.max(cellY, gridY);
            int visibleBottom = Math.min(cellY + SlotTextures.SMALL_SIZE, gridY + gridHeight);
            if (visibleTop >= visibleBottom) continue;

            PickerCandidateArea area = new PickerCandidateArea(slot, cellX, visibleTop,
                    SlotTextures.SMALL_SIZE, visibleBottom - visibleTop);
            pickerCandidateAreas.add(area);
            boolean hovered = area.contains(mouseX, mouseY);
            boolean isSelected = activePickerRewardIndex != null
                    ? Integer.valueOf(slot).equals(currentRewardSelection)
                    : currentBringSelection.contains(slot);

            int iconX = cellX + SlotTextures.SMALL_INSET;
            int iconY = cellY + SlotTextures.SMALL_INSET;
            ItemStack stack = TargetItemReward.stackAt(minecraft.player, slot);
            SlotTextures.renderSmall(graphics, iconX, iconY, SlotTextures.State.of(isSelected, hovered));
            graphics.renderItem(stack, iconX, iconY);
            graphics.renderItemDecorations(font, stack, iconX, iconY);

            if (hovered) {
                hoverAreas.add(new HoverArea(area.x(), area.y(), area.width(), area.height(),
                        Screen.getTooltipFromItem(minecraft, stack)));
            }
        }
        graphics.disableScissor();

        if (rows > visibleRows) pickerScrollbar.render(graphics);
        graphics.flush();
        graphics.pose().popPose();
    }

    private boolean isPickerOpen() {
        return activePickerRewardIndex != null || activePickerTaskIndex != null;
    }

    private void closePicker() {
        activePickerRewardIndex = null;
        activePickerTaskIndex = null;
    }

    private void openRewardPicker(int key) {
        activePickerRewardIndex = key;
        pickerScrollbar.setValue(0);
    }

    private void renderRewardStrip(GuiGraphics graphics, int mouseX, int mouseY) {
        boolean claimable = isSelectedQuestActive() && selectedQuest.isComplete(getProgressForQuest(selectedQuest));

        List<RewardStrip.Cell> fixed = new ArrayList<>();
        List<QuestReward> rewards = selectedQuest.rewards();
        for (int i = 0; i < rewards.size(); i++) {
            fixed.add(rewardCell(rewards.get(i), i, !chosenPickerStack(i, rewards.get(i)).isEmpty()));
        }

        List<RewardStrip.Group> groups = new ArrayList<>();
        List<RewardChoicePool> pools = selectedQuest.rewardChoicePools();
        for (int poolIndex = 0; poolIndex < pools.size(); poolIndex++) {
            RewardChoicePool pool = pools.get(poolIndex);
            List<Integer> selected = selectedPoolChoices.computeIfAbsent(poolIndex, k -> new ArrayList<>());
            List<RewardStrip.Cell> options = new ArrayList<>();
            for (int optionIndex = 0; optionIndex < pool.options().size(); optionIndex++) {
                if (!pool.options().get(optionIndex).isAvailable()) continue;
                options.add(rewardCell(pool.options().get(optionIndex).reward(), poolOptionKey(poolIndex, optionIndex),
                        selected.contains(optionIndex)));
            }
            int labelColor = claimable && selected.size() < pool.pick() ? 0xC02020 : 0x404040;
            groups.add(new RewardStrip.Group(Component.literal(selected.size() + "/" + pool.pick()), labelColor, options));
        }

        rewardStrip.setContent(font, fixed, groups);
        if (pendingRewardStripOffset >= 0) {
            rewardStrip.setOffset(pendingRewardStripOffset);
            pendingRewardStripOffset = -1;
        }
        QuestScreenLayout.renderRewardsLabel(graphics, font, guiLeft, guiTop, selectedQuest);
        boolean selectable = isSelectedQuestActive();
        rewardStrip.render(graphics, font, selectable ? mouseX : -1, selectable ? mouseY : -1);
    }

    private RewardStrip.Cell rewardCell(QuestReward reward, int key, boolean selected) {
        boolean framed = isPoolOptionKey(key) || TargetItemReward.picker(reward) != null;
        return new RewardStrip.Cell(key, (g, x, y) -> paintReward(g, reward, key, x, y),
                (x, y) -> hoverAreas.add(rewardHoverArea(reward, key, x, y)), framed, selected);
    }

    private ItemStack chosenPickerStack(int key, QuestReward reward) {
        TargetItemReward targeted = TargetItemReward.picker(reward);
        Integer slot = selectedTargetSlots.get(key);
        if (targeted == null || slot == null || minecraft.player == null
                || !TargetItemReward.isCandidate(targeted, minecraft.player, slot)) {
            return ItemStack.EMPTY;
        }
        return TargetItemReward.stackAt(minecraft.player, slot);
    }

    private void paintReward(GuiGraphics graphics, QuestReward reward, int key, int x, int y) {
        ItemStack chosen = chosenPickerStack(key, reward);
        if (chosen.isEmpty() && reward.textureOverrideId().isEmpty() && reward instanceof OperationBundleReward bundle) {
            if (!isPoolOptionKey(key)) {
                enhanceIconBounds.put(key, new int[]{x, y});
            }
            EnhanceOperation current = getCurrentEnhanceOperation(key, bundle);
            if (current != null) {
                RewardIcons.render(graphics, (QuestReward) current, x, y, null);
                return;
            }
        }
        RewardIcons.render(graphics, reward, x, y, chosen);
    }

    private HoverArea rewardHoverArea(QuestReward reward, int key, int x, int y) {
        List<Component> tooltip = new ArrayList<>();
        ItemStack chosen = chosenPickerStack(key, reward);
        HoverArea area = null;

        if (!chosen.isEmpty()) {
            tooltip.add(RewardTexts.text(reward).copy().withStyle(ChatFormatting.WHITE));
            tooltip.addAll(Screen.getTooltipFromItem(minecraft, chosen));
        } else if (reward instanceof SpellBindReward spellBind && SpellEngineClientCompat.isLoaded()
                && minecraft.player != null && minecraft.level != null) {
            area = spellBindHoverArea(spellBind, x, y);
        } else if (reward instanceof SpellScrollReward scroll && !scroll.picksFromBook()
                && SpellEngineClientCompat.isLoaded() && minecraft.level != null) {
            List<ResourceLocation> spells = scroll.spellId().map(List::of).orElseGet(() ->
                    scroll.pool().map(pool -> SpellEngineClientCompat.spellsInPool(minecraft.level, pool,
                            scroll.tierMin(), scroll.tierMax(), scroll.excludedSpells())).orElse(List.of()));
            List<Component> text = new ArrayList<>(List.of(RewardTexts.text(reward).copy().withStyle(ChatFormatting.WHITE)));
            if (!spells.isEmpty()) {
                area = scroll.pool().isPresent()
                        ? HoverArea.withSpellPool(x, y, 16, 16, text, scroll.pool().get(), spells)
                        : HoverArea.withSpellPool(x, y, 16, 16, text, spells);
            } else {
                tooltip.addAll(text);
            }
        } else if (reward instanceof StatusEffectReward effectReward && effectReward.getEffect() != null) {
            MobEffect effect = effectReward.getEffect();
            String levelText = effectReward.amplifier() > 0
                    ? " " + com.qeapi.util.TextFormatting.toRomanNumeral(effectReward.amplifier() + 1) : "";
            tooltip.add(effect.getDisplayName().copy().append(levelText).withStyle(ChatFormatting.WHITE));
            tooltip.add(Component.translatable("gui.quest_api.effect_duration", formatDuration(effectReward.duration()))
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("gui.quest_api.effect_level", effectReward.amplifier() + 1)
                    .withStyle(ChatFormatting.GRAY));
            effectReward.getEffectDescription().ifPresent(desc ->
                    tooltip.add(desc.copy().withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));
        } else if (reward instanceof LootTableReward lootReward) {
            tooltip.add(Component.translatable("reward.quest_api.loot_table_formatted",
                    formatLootTableName(lootReward.lootTableId())).withStyle(ChatFormatting.WHITE));
            tooltip.add(Component.translatable("gui.quest_api.loot_table_reward").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal(lootReward.lootTableId().toString()).withStyle(ChatFormatting.GRAY));
        } else if (RewardIcons.isItemReward(reward) && !(reward instanceof ExperienceReward)) {
            tooltip.addAll(Screen.getTooltipFromItem(minecraft, RewardIcons.displayItem(reward)));
        } else {
            tooltip.add(RewardTexts.text(reward).copy().withStyle(ChatFormatting.WHITE));
            if (reward instanceof SkillExperienceReward skillExp) {
                tooltip.add(Component.literal(skillExp.skillTreeId().toString()).withStyle(ChatFormatting.GRAY));
            } else if (reward instanceof SkillLevelReward skillLevel) {
                tooltip.add(Component.literal(skillLevel.skillTreeId().toString()).withStyle(ChatFormatting.GRAY));
            }
        }

        if (area == null) {
            area = new HoverArea(x, y, 16, 16, tooltip);
        }
        if (isPoolOptionKey(key) && isPickerOptionLocked(reward)) {
            List<Component> lines = new ArrayList<>(area.tooltip());
            lines.add(Component.translatable("gui.quest_api.no_valid_target_item").withStyle(ChatFormatting.RED));
            area = new HoverArea(area.x(), area.y(), area.width(), area.height(), lines, area.richEntityKill(),
                    area.richIcon(), area.richSpellPool());
        }
        return area;
    }

    private void onRewardCellClicked(int key, int button) {
        if (!isSelectedQuestActive() || !isValidRewardKey(key)) return;
        QuestReward reward = rewardForKey(key);
        boolean picker = TargetItemReward.picker(reward) != null;
        boolean canPick = picker && hasAnyValidCandidate(reward);

        if (!isPoolOptionKey(key)) {
            if (canPick) openRewardPicker(key);
            return;
        }

        int offset = key - POOL_KEY_BASE;
        if (button == 0 && canPick && isPoolOptionSelected(key)) {
            openRewardPicker(key);
            return;
        }
        toggleRewardChoice(offset / 256, offset % 256);
    }

    private String formatLootTableName(ResourceLocation lootTableId) {
        String path = lootTableId.getPath();
        if (path.contains("/")) {
            path = path.substring(path.lastIndexOf('/') + 1);
        }
        return com.qeapi.util.TextFormatting.titleCaseWords(path);
    }

    private String formatDuration(int seconds) {
        if (seconds >= 60) {
            int minutes = seconds / 60;
            int secs = seconds % 60;
            if (secs > 0) {
                return String.format("%d:%02d", minutes, secs);
            } else {
                return minutes + " min";
            }
        } else {
            return seconds + "s";
        }
    }

    private int windowCenterX() {
        return guiLeft + windowWidth() / 2;
    }

    private int windowCenterY() {
        return guiTop + windowHeight() / 2;
    }

    private int drawWrappedLine(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        List<FormattedCharSequence> lines = font.split(text, maxWidth);
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    private int wrappedLineHeight(Component text, int maxWidth) {
        return font.split(text, maxWidth).size() * 10;
    }

    private boolean isSelectedQuestActive() {
        if (selectedQuest == null) return false;
        return questComponent.getActiveQuest(playerId)
                .map(data -> data.questId().equals(selectedQuest.id()))
                .orElse(false);
    }

    private static boolean isLineRootQuest(Quest quest) {
        return quest.tasks().size() == 1 && quest.tasks().get(0) instanceof QuestLineChoiceTask;
    }

    private enum LineRowState { NOT_ACCEPTED, PICKABLE, RESOLVED }

    private LineRowState lineRowState(QuestLineChoiceTask task) {
        if (!acceptedRoots.contains(selectedQuest.id())) return LineRowState.NOT_ACCEPTED;
        if (task.isResolved(resolvedLines)) return LineRowState.RESOLVED;
        return LineRowState.PICKABLE;
    }

    private boolean canClaimReward() {
        if (selectedQuest == null) return false;

        if (isLineRootQuest(selectedQuest)) {
            QuestLineChoiceTask lineChoiceTask = (QuestLineChoiceTask) selectedQuest.tasks().get(0);
            return lineChoiceTask.isResolved(resolvedLines) && !claimedRoots.contains(selectedQuest.id());
        }

        if (!isSelectedQuestActive() || !selectedQuest.isComplete(getProgressForQuest(selectedQuest))) {
            return false;
        }

        List<RewardChoicePool> pools = selectedQuest.rewardChoicePools();
        for (int i = 0; i < pools.size(); i++) {
            List<Integer> selected = selectedPoolChoices.getOrDefault(i, List.of());
            if (selected.size() != pools.get(i).pick()) {
                return false;
            }
        }

        List<QuestReward> rewards = selectedQuest.rewards();
        for (int i = 0; i < rewards.size(); i++) {
            if (!isTargetResolved(i, rewards.get(i))) return false;
        }
        for (int i = 0; i < pools.size(); i++) {
            for (int optionIndex : selectedPoolChoices.getOrDefault(i, List.of())) {
                if (!isTargetResolved(poolOptionKey(i, optionIndex), pools.get(i).options().get(optionIndex).reward())) return false;
            }
        }

        return true;
    }

    private boolean isTargetResolved(int key, QuestReward reward) {
        TargetItemReward targeted = TargetItemReward.picker(reward);
        return targeted == null || resolveTargetSlot(key, targeted) >= 0
                || (targeted.targetOptional() && !hasAnyValidCandidate(reward));
    }

    private static final int POOL_KEY_BASE = 1 << 20;

    private static int poolOptionKey(int poolIndex, int optionIndex) {
        return POOL_KEY_BASE + poolIndex * 256 + optionIndex;
    }

    private static boolean isPoolOptionKey(int key) {
        return key >= POOL_KEY_BASE;
    }

    private boolean isPoolOptionSelected(int key) {
        int offset = key - POOL_KEY_BASE;
        return selectedPoolChoices.getOrDefault(offset / 256, List.of()).contains(offset % 256);
    }

    private QuestReward rewardForKey(int key) {
        if (!isPoolOptionKey(key)) return selectedQuest.rewards().get(key);
        int offset = key - POOL_KEY_BASE;
        return selectedQuest.rewardChoicePools().get(offset / 256).options().get(offset % 256).reward();
    }

    private boolean isValidRewardKey(int key) {
        if (!isPoolOptionKey(key)) return key < selectedQuest.rewards().size();
        int offset = key - POOL_KEY_BASE;
        List<RewardChoicePool> pools = selectedQuest.rewardChoicePools();
        return offset / 256 < pools.size() && offset % 256 < pools.get(offset / 256).options().size();
    }

    private boolean isPickerOptionLocked(QuestReward option) {
        TargetItemReward targeted = TargetItemReward.picker(option);
        return targeted != null && !targeted.targetOptional() && !hasAnyValidCandidate(option);
    }

    private int resolveTargetSlot(int rewardIndex, TargetItemReward targeted) {
        Integer manual = selectedTargetSlots.get(rewardIndex);
        if (manual != null) return manual;
        if (minecraft.player == null || minecraft.level == null) return -1;

        int found = -1;
        for (int slot = 0; slot < TargetItemReward.slotCount(minecraft.player); slot++) {
            if (TargetItemReward.isCandidate(targeted, minecraft.player, slot)) {
                if (found != -1) return -1;
                found = slot;
            }
        }
        return found;
    }

    private void toggleRewardChoice(int poolIndex, int optionIndex) {
        if (selectedQuest == null || poolIndex >= selectedQuest.rewardChoicePools().size()) return;

        RewardChoicePool pool = selectedQuest.rewardChoicePools().get(poolIndex);
        List<Integer> selected = selectedPoolChoices.computeIfAbsent(poolIndex, k -> new ArrayList<>());
        QuestReward option = pool.options().get(optionIndex).reward();

        boolean added = false;
        if (selected.contains(optionIndex)) {
            selected.remove(Integer.valueOf(optionIndex));
        } else if (isPickerOptionLocked(option)) {
            return;
        } else if (pool.pick() == 1) {
            selected.clear();
            selected.add(optionIndex);
            added = true;
        } else if (selected.size() < pool.pick()) {
            selected.add(optionIndex);
            added = true;
        }

        for (int i = 0; i < pool.options().size(); i++) {
            if (!selected.contains(i)) selectedTargetSlots.remove(poolOptionKey(poolIndex, i));
        }

        TargetItemReward targeted = TargetItemReward.picker(option);
        if (added && targeted != null && isSelectedQuestActive()
                && resolveTargetSlot(poolOptionKey(poolIndex, optionIndex), targeted) < 0 && hasAnyValidCandidate(option)) {
            openRewardPicker(poolOptionKey(poolIndex, optionIndex));
        }
    }

    // Pre-wrapped because NeoForge only wraps a long unsplit line when it fits on neither side of the cursor,
    // so a long paragraph would run off-screen.
    private void renderTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        for (HoverArea area : hoverAreas) {
            if (area.contains(mouseX, mouseY)) {
                if (area.richEntityKill().isPresent()) {
                    RichEntityKillTooltip rich = area.richEntityKill().get();
                    renderEntityKillTooltip(graphics, rich.killTask(), rich.taskIndex(), area.tooltip(), mouseX, mouseY);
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
                return;
            }
        }
    }

    // Custom-drawn, an inline live entity icon would need a mixin into ClientTooltipComponent.create.
    private void renderEntityKillTooltip(GuiGraphics graphics, EntityKillTask killTask, int taskIndex,
                                          List<Component> textLines, int mouseX, int mouseY) {
        int wrapWidth = Math.max(width / 2, 200);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component line : textLines) {
            lines.addAll(font.split(line, wrapWidth));
        }

        EntityType<?> displayEntity = getDisplayEntityForTask(taskIndex, killTask);

        ItemStack bookIcon = null;
        ResourceLocation spellIcon = null;
        if (SpellEngineClientCompat.isLoaded()) {
            if (!killTask.filters().inSpellIds().isEmpty()) {
                spellIcon = SpellEngineClientCompat.iconTexture(killTask.filters().inSpellIds().get(0));
            } else if (!killTask.filters().inSpellPools().isEmpty()) {
                bookIcon = SpellEngineClientCompat.genericSpellBookItemStack(killTask.filters().inSpellPools().get(0));
                ResourceLocation currentSpell = getDisplaySpellForPool(taskIndex, killTask.filters().inSpellPools().get(0));
                if (currentSpell != null) {
                    spellIcon = SpellEngineClientCompat.iconTexture(currentSpell);
                }
            }
            if (spellIcon == null && bookIcon == null && !killTask.filters().inSpellSchools().isEmpty()) {
                spellIcon = SpellEngineClientCompat.SCHOOL_GENERIC_ICON;
            }
        }

        ResourceLocation powerIcon = (DungeonDifficultyCompat.isLoaded() && killTask.filters().minPowerLevel().isPresent())
                ? POWER_LEVEL_ICON : null;

        int iconCount = (displayEntity != null ? 1 : 0) + (bookIcon != null ? 1 : 0) + (spellIcon != null ? 1 : 0) + (powerIcon != null ? 1 : 0);
        boolean hasIconRow = iconCount > 0;
        int iconRowHeight = hasIconRow ? 20 : 0;

        int textWidth = 0;
        for (FormattedCharSequence line : lines) {
            textWidth = Math.max(textWidth, font.width(line));
        }
        int iconRowWidth = iconCount > 0 ? (iconCount - 1) * 20 + 16 : 0;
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
                iconX += 20;
            }
            if (powerIcon != null) {
                graphics.blit(powerIcon, iconX, cursorY, 0, 0, 16, 16, 16, 16);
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

    private EntityType<?> getDisplayEntityForTask(int taskIndex, EntityKillTask killTask) {
        if (!taskEntityLists.containsKey(taskIndex)) {
            List<EntityType<?>> entities = new ArrayList<>();

            if (!killTask.entityIds().isEmpty()) {
                for (ResourceLocation id : killTask.entityIds()) {
                    EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
                    if (type != null && !entities.contains(type)) {
                        entities.add(type);
                    }
                }
            }

            for (var tagKey : killTask.entityTags()) {
                var tagOptional = BuiltInRegistries.ENTITY_TYPE.getTag(tagKey);
                if (tagOptional.isPresent()) {
                    for (var holder : tagOptional.get()) {
                        EntityType<?> type = holder.value();
                        if (!entities.contains(type)) {
                            entities.add(type);
                        }
                    }
                }
            }

            taskEntityLists.put(taskIndex, entities);
            taskEntityIndices.put(taskIndex, 0);
        }

        List<EntityType<?>> entities = taskEntityLists.get(taskIndex);
        if (entities.isEmpty()) {
            return null;
        }

        int currentIndex = taskEntityIndices.getOrDefault(taskIndex, 0);
        return entities.get(currentIndex % entities.size());
    }

    private ResourceLocation getDisplaySpellForPool(int taskIndex, ResourceLocation poolId) {
        if (!taskSpellLists.containsKey(taskIndex)) {
            List<ResourceLocation> spells = new ArrayList<>();
            if (minecraft.level != null) {
                spells.addAll(SpellEngineClientCompat.spellsInPool(minecraft.level, poolId));
            }
            taskSpellLists.put(taskIndex, spells);
            taskSpellIndices.put(taskIndex, 0);
        }

        List<ResourceLocation> spells = taskSpellLists.get(taskIndex);
        if (spells.isEmpty()) {
            return null;
        }

        int currentIndex = taskSpellIndices.getOrDefault(taskIndex, 0);
        return spells.get(currentIndex % spells.size());
    }

    private String spellNames(java.util.List<ResourceLocation> spellIds) {
        return spellIds.stream()
                .map(id -> SpellEngineClientCompat.spellName(id, minecraft.player))
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private String resolvedPoolSpellName(int taskIndex, ResourceLocation poolId) {
        ResourceLocation currentSpell = getDisplaySpellForPool(taskIndex, poolId);
        return currentSpell != null ? SpellEngineClientCompat.spellName(currentSpell, minecraft.player) : null;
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

    private HoverArea spellPoolPreviewHoverArea(int x, int y, List<Component> tooltip, List<ResourceLocation> spellIds,
                                                 List<ResourceLocation> spellPools, List<ResourceLocation> spellSchools) {
        if (SpellEngineClientCompat.isLoaded() && minecraft.level != null) {
            if (!spellPools.isEmpty()) {
                ResourceLocation pool = spellPools.get(0);
                List<ResourceLocation> spells = SpellEngineClientCompat.spellsInPool(minecraft.level, pool);
                if (!spells.isEmpty()) {
                    return HoverArea.withSpellPool(x, y, 16, 16, tooltip, pool, spells);
                }
            } else if (!spellIds.isEmpty()) {
                return HoverArea.withSpellPool(x, y, 16, 16, tooltip, spellIds);
            } else if (!spellSchools.isEmpty()) {
                return HoverArea.withIcon(x, y, 16, 16, tooltip, SpellEngineClientCompat.SCHOOL_GENERIC_ICON);
            }
        }
        return new HoverArea(x, y, 16, 16, tooltip);
    }

    private ResourceLocation getDisplayEffectForTask(int taskIndex, ApplyStatusEffectTask effectTask) {
        if (!taskEffectLists.containsKey(taskIndex)) {
            List<ResourceLocation> effects = new ArrayList<>();
            for (ResourceLocation id : effectTask.effectIds()) {
                if (!effects.contains(id)) {
                    effects.add(id);
                }
            }
            taskEffectLists.put(taskIndex, effects);
            taskEffectIndices.put(taskIndex, 0);
        }

        List<ResourceLocation> effects = taskEffectLists.get(taskIndex);
        if (effects.isEmpty()) {
            return null;
        }

        int currentIndex = taskEffectIndices.getOrDefault(taskIndex, 0);
        return effects.get(currentIndex % effects.size());
    }

    private boolean renderTextureOverride(GuiGraphics graphics, Optional<ResourceLocation> override, int x, int y, boolean complete) {
        if (override.isEmpty()) return false;
        graphics.blit(override.get(), x, y, 0, 0, 16, 16, 16, 16);
        if (complete) renderCompletionBadge(graphics, x, y);
        return true;
    }

    // Z-translated since GUI icons depth-test and a plain blit() would render behind it.
    private void renderCompletionBadge(GuiGraphics graphics, int iconX, int iconY) {
        graphics.pose().pushPose();
        graphics.pose().translate(iconX + 16 - COMPLETION_BADGE_SIZE, iconY, 200);
        graphics.blit(COMPLETED_CHECKMARK_TEXTURE, 0, 0, 0, 0,
                COMPLETION_BADGE_SIZE, COMPLETION_BADGE_SIZE, COMPLETION_BADGE_SIZE, COMPLETION_BADGE_SIZE);
        graphics.pose().popPose();
    }

    private QuestProgress getProgressForQuest(Quest quest) {
        if (currentProgress != null && currentProgress.getQuestId().equals(quest.id())) {
            return currentProgress;
        }
        return new QuestProgress(quest.id());
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (confirmDismissOpen) {
                confirmDismissOpen = false;
                return true;
            }
            if (isPickerOpen()) {
                closePicker();
                return true;
            }
            if (filterPanel.isOpen()) {
                filterPanel.close();
                return true;
            }
            if (view == View.DIALOGUE && availableQuests.size() > 1) {
                openList();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (confirmDismissOpen) {
            if (button != 0) return true;
            ConfirmDialog.Choice choice = CONFIRM_DIALOG.choiceAt(font, windowCenterX(), windowCenterY(), mouseX, mouseY);
            if (choice == ConfirmDialog.Choice.CONFIRM) {
                confirmDismissOpen = false;
                if (confirmDismissAction != null) {
                    confirmDismissAction.run();
                }
                return true;
            }
            if (choice == ConfirmDialog.Choice.CANCEL) {
                confirmDismissOpen = false;
            }
            return true;
        }

        if (isPickerOpen()) {
            if (button != 0) return true;
            if (pickerBackButtonBounds != null) {
                int[] b = pickerBackButtonBounds;
                if (mouseX >= b[0] && mouseX < b[0] + b[2] && mouseY >= b[1] && mouseY < b[1] + b[3]) {
                    closePicker();
                    return true;
                }
            }
            for (PickerCandidateArea area : pickerCandidateAreas) {
                if (area.contains((int) mouseX, (int) mouseY)) {
                    if (activePickerRewardIndex != null) {
                        selectedTargetSlots.put(activePickerRewardIndex, area.inventorySlot());
                        activePickerRewardIndex = null;
                    } else {
                        List<Integer> slots = selectedBringItemSlots.computeIfAbsent(activePickerTaskIndex, k -> new ArrayList<>());
                        if (slots.contains(area.inventorySlot())) {
                            slots.remove(Integer.valueOf(area.inventorySlot()));
                        } else {
                            slots.add(area.inventorySlot());
                        }
                    }
                    return true;
                }
            }
            pickerScrollbar.clicked(mouseX, mouseY);
            return true;
        }

        if (openedFromMerchant && button == 0 && overTradeTab(mouseX, mouseY)) {
            ClientPacketSender.sendRequestMerchantMenu(entityId);
            return true;
        }

        if (view == View.LIST) {
            if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
            if (NineSliceButton.contains(guiLeft + QuestScreenLayout.FILTER_BUTTON_X, guiTop + QuestScreenLayout.FILTER_BUTTON_Y,
                    QuestScreenLayout.FILTER_BUTTON_WIDTH, mouseX, mouseY)) {
                filterPanel.toggle();
                return true;
            }
            if (filterPanel.isOpen()) {
                filterPanel.mouseClicked(mouseX, mouseY);
                return true;
            }
            if (listView.scrollbarClicked(mouseX, mouseY)) return true;
            int row = listView.rowAt(mouseX, mouseY);
            if (row >= 0 && row < visibleQuestIndices.size()) {
                openDialogue(visibleQuestIndices.get(row));
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        if (selectedQuest == null) return super.mouseClicked(mouseX, mouseY, button);

        int stripHit = rewardStrip.clicked(mouseX, mouseY);
        if (stripHit >= 0) {
            onRewardCellClicked(stripHit, button);
            return true;
        }
        if (stripHit == RewardStrip.CONSUMED) return true;

        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        if (availableQuests.size() > 1 && NineSliceButton.contains(guiLeft + QuestScreenLayout.BACK_BUTTON_X,
                guiTop + QuestScreenLayout.BACK_BUTTON_Y, QuestScreenLayout.BACK_BUTTON_WIDTH, mouseX, mouseY)) {
            openList();
            return true;
        }

        int barY = guiTop + QuestScreenLayout.BAR_Y;
        if (NineSliceButton.contains(acceptButtonX(), barY, barButtonWidth(acceptButtonLabel()), mouseX, mouseY)) {
            onAcceptButton();
            return true;
        }
        if (NineSliceButton.contains(claimButtonX(), barY, barButtonWidth(Component.translatable("gui.quest_api.claim")),
                mouseX, mouseY)) {
            if (canClaimReward()) {
                sendClaimPacket();
            }
            return true;
        }

        if (handlePickerOpenClick(mouseX, mouseY)) return true;

        for (LineOptionArea area : lineOptionAreas) {
            if (area.contains((int) mouseX, (int) mouseY)) {
                if (activeLine.equals(Optional.of(area.lineId()))) {
                    ResourceLocation rootId = selectedQuest.id();
                    String lineId = area.lineId();
                    confirmDismissOpen = true;
                    confirmDismissAction = () -> ClientPacketSender.sendCancelQuestLine(entityId, rootId, lineId);
                } else if (activeLine.isEmpty()) {
                    ClientPacketSender.sendChooseQuestLine(entityId, selectedQuest.id(), area.lineId());
                }
                return true;
            }
        }

        if (infoScrollbar.clicked(mouseX, mouseY)) {
            infoScrollOffset = infoScrollbar.value();
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            listView.released();
            infoScrollbar.released();
            pickerScrollbar.released();
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (confirmDismissOpen || filterPanel.isOpen()) return true;
        if (button == 0) {
            if (isPickerOpen()) {
                pickerScrollbar.dragged(mouseY);
                return true;
            }
            if (view == View.LIST && listView.dragged(mouseY)) return true;
            if (view == View.DIALOGUE && infoScrollbar.dragged(mouseY)) {
                infoScrollOffset = infoScrollbar.value();
                return true;
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (confirmDismissOpen || filterPanel.isOpen()) {
            return true;
        }
        if (isPickerOpen()) {
            pickerScrollbar.scrolled(scrollY, SlotTextures.SMALL_SIZE);
            return true;
        }
        if (view == View.LIST) {
            if (listView.scrolled(mouseX, mouseY, scrollY)) return true;
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        if (rewardStrip.scrolled(mouseX, mouseY, scrollY)) return true;

        boolean overInfo = mouseX >= guiLeft + INFO_BOX_X && mouseX < guiLeft + INFO_BOX_X + infoBoxWidth
                && mouseY >= guiTop + INFO_BOX_Y && mouseY < guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT;
        if (overInfo || infoScrollbar.contains(mouseX, mouseY)) {
            infoScrollOffset -= (int) (scrollY * 16);
            infoScrollOffset = Math.max(0, Math.min(infoScrollOffset, maxInfoScroll));
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void sendAcceptPacket(ResourceLocation questId) {
        QuestAPI.LOGGER.debug("Sending accept quest packet: {}", questId);
        ClientPacketSender.sendAcceptQuest(entityId, questId);
    }

    private void sendDismissPacket() {
        QuestAPI.LOGGER.debug("Sending dismiss quest packet");
        ClientPacketSender.sendDismissQuest(entityId);
    }

    private void sendClaimPacket() {
        if (selectedQuest != null && isLineRootQuest(selectedQuest)) {
            QuestAPI.LOGGER.debug("Sending claim quest line root packet");
            ClientPacketSender.sendClaimQuestLineRoot(entityId, selectedQuest.id());
            return;
        }

        QuestAPI.LOGGER.debug("Sending claim rewards packet");
        List<List<Integer>> poolChoices = new ArrayList<>();
        List<Integer> rewardTargetSlots = new ArrayList<>();
        List<List<Integer>> bringItemSlots = new ArrayList<>();
        List<List<Integer>> poolTargetSlots = new ArrayList<>();
        if (selectedQuest != null) {
            for (int i = 0; i < selectedQuest.rewardChoicePools().size(); i++) {
                poolChoices.add(List.copyOf(selectedPoolChoices.getOrDefault(i, List.of())));
            }
            List<QuestReward> rewards = selectedQuest.rewards();
            for (int i = 0; i < rewards.size(); i++) {
                TargetItemReward targeted = TargetItemReward.picker(rewards.get(i));
                if (targeted != null) {
                    rewardTargetSlots.add(resolveTargetSlot(i, targeted));
                } else {
                    rewardTargetSlots.add(-1);
                }
            }
            for (int i = 0; i < poolChoices.size(); i++) {
                List<Integer> slots = new ArrayList<>();
                for (int optionIndex : poolChoices.get(i)) {
                    TargetItemReward targeted = TargetItemReward.picker(
                            selectedQuest.rewardChoicePools().get(i).options().get(optionIndex).reward());
                    slots.add(targeted != null ? resolveTargetSlot(poolOptionKey(i, optionIndex), targeted) : -1);
                }
                poolTargetSlots.add(slots);
            }
            for (int i = 0; i < selectedQuest.tasks().size(); i++) {
                bringItemSlots.add(List.copyOf(selectedBringItemSlots.getOrDefault(i, List.of())));
            }
        }
        ClientPacketSender.sendClaimRewards(entityId, poolChoices, rewardTargetSlots, bringItemSlots, poolTargetSlots);
    }

    private boolean handlePickerOpenClick(double mouseX, double mouseY) {
        for (PickerOpenArea area : pickerOpenAreas) {
            if (!area.contains((int) mouseX, (int) mouseY)) continue;
            if (selectedQuest == null) return true;

            if (area.taskIndex() >= selectedQuest.tasks().size()
                    || !hasAnyValidCandidate(selectedQuest.tasks().get(area.taskIndex()))) {
                return true;
            }
            activePickerTaskIndex = area.taskIndex();
            selectedQuest.tasks().get(area.taskIndex()).choiceGroup()
                    .ifPresent(groupId -> selectedChoiceGroupTask.put(groupId, area.taskIndex()));
            pickerScrollbar.setValue(0);
            return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
