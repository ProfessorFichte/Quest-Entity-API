package com.qeapi.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.qeapi.QuestAPI;
import com.qeapi.client.ClientQuestCache;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.config.QuestAPIVisualConfig;
import com.qeapi.network.ClientPacketSender;
import com.qeapi.network.packet.OpenQuestMenuPacket;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.requirement.HasItemRequirement;
import com.qeapi.quest.requirement.QuestRequirement;
import com.qeapi.quest.reward.EnchantRandomlyReward;
import com.qeapi.quest.reward.EnchantSpecificReward;
import com.qeapi.quest.reward.EnhanceItemReward;
import com.qeapi.quest.reward.OperationBundleReward;
import com.qeapi.quest.reward.EnhanceOperation;
import com.qeapi.quest.reward.ExperienceReward;
import com.qeapi.quest.reward.IncreaseEnchantSlotsReward;
import com.qeapi.quest.reward.IncreasePowerLevelReward;
import com.qeapi.quest.reward.RepairItemReward;
import com.qeapi.compat.LevelZCompat;
import com.qeapi.quest.reward.LevelZSkillLevelReward;
import com.qeapi.quest.reward.LootTableReward;
import com.qeapi.quest.reward.QuestReward;
import com.qeapi.quest.reward.RewardChoicePool;
import com.qeapi.quest.reward.SetQuestGroupReward;
import com.qeapi.quest.reward.SkillExperienceReward;
import com.qeapi.quest.reward.SkillLevelReward;
import com.qeapi.quest.reward.SpellBindReward;
import com.qeapi.quest.reward.SpellScrollReward;
import com.qeapi.quest.reward.StatusEffectReward;
import com.qeapi.quest.reward.TargetItemReward;
import com.qeapi.quest.reward.ItemReward;
import com.qeapi.compat.DungeonDifficultyCompat;
import com.qeapi.compat.ModCompatUtil;
import com.qeapi.client.compat.SpellEngineClientCompat;
import com.qeapi.quest.task.ApplyStatusEffectTask;
import com.qeapi.quest.task.BlocksTraveledTask;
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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.MobEffectTextureManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class QuestScreen extends Screen {

    private static net.minecraft.core.HolderLookup.Provider displayRegistries() {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null ? level.registryAccess() : null;
    }

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/quests.png");

    // width is configurable, rest is fixed to the texture
    private static final int DEFAULT_GUI_WIDTH = 240;
    private static final int GUI_HEIGHT = 222;
    private static final int TEXTURE_SIZE = 256;

    private final int guiWidth;

    private static final int QUEST_LIST_X = 8;
    private static final int QUEST_LIST_Y = 15;
    private static final int CHECKBOX_SIZE = 19;
    private static final int DEFAULT_QUEST_BOX_WIDTH = 190;
    private static final int QUEST_BOX_HEIGHT = 19;
    private static final int VISIBLE_QUESTS = 3;

    // quests.png bakes 3 box styles at these rows (accepted/finished-or-locked/open), picked per quest
    // state below, not by which of the 3 visible slots it's in. Checkbox and titlebox are one
    // contiguous strip in the source art - drawn as a single blit so there's no seam between them.
    private static final int STATE_BOX_U = 8;
    private static final int STATE_BOX_ACCEPTED_V = 15;
    private static final int STATE_BOX_FINISHED_OR_LOCKED_V = 34;
    private static final int STATE_BOX_OPEN_V = 53;

    // quest list scrollbar, position relative to right edge - track sits at (219, 14), 14x59 on the 240x222 texture
    private static final int SCROLLBAR_RIGHT_OFFSET = 21; // GUI_WIDTH - QUEST_SCROLLBAR_X
    private static final int QUEST_SCROLLBAR_Y = 14;
    private static final int QUEST_SCROLLBAR_WIDTH = 14;
    private static final int QUEST_SCROLLBAR_HEIGHT = 59;

    // standalone 16x16 checkmarks, centered in the 19x19 checkbox slot instead of stretched, so the pixel art stays crisp
    private static final ResourceLocation WHITE_CHECKMARK_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/white_checkmark.png");
    private static final ResourceLocation GREEN_CHECKMARK_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/green_checkmark.png");
    private static final ResourceLocation COMPLETED_CHECKMARK_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/completed_checkmark.png");
    private static final ResourceLocation QUEST_LOCKED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/marker/quest_locked.png");
    private static final int CHECK_SIZE = 19;
    private static final int CHECKMARK_SOURCE_SIZE = 16;
    private static final int CHECKMARK_INSET = (CHECK_SIZE - CHECKMARK_SOURCE_SIZE) / 2;

    // size of the green checkmark when overlaid as a "completed" badge (see renderCompletionBadge)
    private static final int COMPLETION_BADGE_SIZE = 8;

    // Dungeon Difficulty's power-level symbol
    private static final ResourceLocation POWER_LEVEL_ICON = ResourceLocation.fromNamespaceAndPath(
            "dungeon_difficulty", "textures/symbol/power_level.png");
    // Dungeon Difficulty's location-scaling symbol, used for find_structure/visit_biome instead of power_level.png
    private static final ResourceLocation LOCATION_DIFFICULTY_ICON = ResourceLocation.fromNamespaceAndPath(
            "dungeon_difficulty", "textures/symbol/skull_1.png");

    // 22x22 border with a transparent 16x16 center, offset -3,-3 so it lines up over a 16x16 icon.
    // Used for reward-choice-pool selection and the item-picker overlay's chosen/hovered slot.
    private static final ResourceLocation SELECTION_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/selection.png");
    private static final int SELECTION_SIZE = 22;
    private static final int SELECTION_INSET = (SELECTION_SIZE - 16) / 2;

    // selection.png's border is wider than the 16x16 icon it wraps, so a BringItemTask/TargetItemReward icon
    // shifts right by this much to clear the info box's left edge. Text shifts further to clear the
    // border's own overhang - calculateInfoContentHeight has the matching wrap-width math.
    private static final int SELECTION_ICON_X_OFFSET = 5;
    private static final int SELECTION_TEXT_X_OFFSET = 10;

    // shown in a TargetItemReward's slot before an item is picked - same as vanilla's empty loom/slot convention
    private static final ItemStack PICKER_PLACEHOLDER_STACK = new ItemStack(Items.BARRIER);

    // item-picker overlay background, 210x109, drawn over the info box at INFO_BOX_X/Y. Back arrow and
    // grid frame are baked into the art; only the strings and item icons/borders get drawn on top.
    private static final ResourceLocation ITEM_SELECTION_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            QuestAPI.MOD_ID, "textures/gui/item_selection.png");
    private static final int ITEM_SELECTION_WIDTH = 210;
    private static final int ITEM_SELECTION_HEIGHT = 109;

    private static final int PICKER_TITLE_X = 13;
    private static final int PICKER_BACK_ARROW_X = 160;
    private static final int PICKER_BACK_ARROW_Y = 1;
    private static final int PICKER_BACK_ARROW_WIDTH = 22;
    private static final int PICKER_BACK_ARROW_HEIGHT = 16;
    private static final int PICKER_BACK_TEXT_X = PICKER_BACK_ARROW_X + PICKER_BACK_ARROW_WIDTH + 2;
    private static final int PICKER_BACK_TEXT_Y = PICKER_BACK_ARROW_Y + 4;
    private static final int PICKER_TITLE_Y = PICKER_BACK_TEXT_Y;

    private static final int PICKER_GRID_FRAME_X = 15;
    private static final int PICKER_GRID_FRAME_Y = 18;
    private static final int PICKER_GRID_FRAME_WIDTH = 180;
    private static final int PICKER_GRID_FRAME_HEIGHT = 90;
    private static final int PICKER_GRID_ICON_X = PICKER_GRID_FRAME_X + 1;
    private static final int PICKER_GRID_ICON_Y = PICKER_GRID_FRAME_Y + 1;
    private static final int PICKER_GRID_CELL_SIZE = 18;
    private static final int PICKER_GRID_COLUMNS = 10;

    // widths below get recalculated dynamically from the actual GUI width
    private static final int INFO_BOX_X = 8;
    private static final int INFO_BOX_Y = 82;
    private static final int DEFAULT_INFO_BOX_WIDTH = 210;
    private static final int INFO_BOX_HEIGHT = 109;

    // info scrollbar, position relative to right edge - track at (219, 81), 14x110
    private static final int INFO_SCROLLBAR_RIGHT_OFFSET = 20; // GUI_WIDTH - INFO_SCROLLBAR_X
    private static final int INFO_SCROLLBAR_Y = 81;
    private static final int INFO_SCROLLBAR_WIDTH = 14;
    private static final int INFO_SCROLLBAR_HEIGHT = 110;

    // claim button - (43, 196), 154x19 on the texture
    private static final int CLAIM_BUTTON_X = 43;
    private static final int CLAIM_BUTTON_Y = 196;
    private static final int CLAIM_BUTTON_WIDTH = 154;
    private static final int CLAIM_BUTTON_HEIGHT = 19;

    // trade button, shown when opened from a merchant - top right corner, relative to right edge
    private static final int TRADE_BUTTON_RIGHT_OFFSET = 19; // GUI_WIDTH - TRADE_BUTTON_X
    private static final int TRADE_BUTTON_Y = 2;
    private static final int TRADE_BUTTON_SIZE = 12;

    // Shown before a dismiss checkbox click actually fires. Same bundled-but-unsupplied-texture
    // convention as every other DEFAULT_TEXTURE in this mod (see FishingTask.DEFAULT_TEXTURE) - the PNG itself isn't included, only the reference to it.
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

    // Quest-name marquee timing (see computeMarqueeOffset) - wait, scroll to the end, pause, scroll back, repeat.
    private static final long SCROLL_DELAY_MS = 0;
    private static final long SCROLL_STEP_MS = 150;
    private static final long SCROLL_PAUSE_MS = 2000;

    private final int entityId;
    private final List<Quest> availableQuests;
    private final Set<ResourceLocation> lockedQuests;
    private final Set<ResourceLocation> notOfferedQuests;
    private final Set<String> metRequirements;
    private final EntityQuestComponent questComponent;
    private final UUID playerId;
    // Giver-scoped LineSelectionState fields (see PlayerQuestData) for whichever quest_line_choice root(s)
    // are in availableQuests: acceptedRoots gates the picker row, resolvedLines/claimedRoots gate the
    // Claim button. Deliberately not questComponent.hasCompletedQuest - that only flips once the reward
    // is claimed, so a sibling root's follow_quest_order gate isn't unlocked early.
    private final Optional<String> activeLine;
    private final Set<String> resolvedLines;
    private final Set<ResourceLocation> claimedRoots;
    private final Set<ResourceLocation> acceptedRoots;

    private int guiLeft;
    private int guiTop;

    private int questBoxWidth;
    private int questScrollbarX;
    private int infoBoxWidth;
    private int infoScrollbarX;
    private int tradeButtonX;

    private int questScrollOffset = 0;
    private boolean isDraggingQuestScrollbar = false;

    // infoScrollOffset is reused for the item-picker grid too (see renderItemPicker), since the two are
    // never shown at once. descriptionScrollOffset stashes the description's position across a picker visit.
    private int infoScrollOffset = 0;
    private int descriptionScrollOffset = 0;
    private int maxInfoScroll = 0;
    private boolean isDraggingInfoScrollbar = false;
    private Quest measuredInfoQuest = null;
    private int measuredInfoHeight = 0;

    private int selectedQuestIndex = -1;
    private Quest selectedQuest = null;
    private QuestProgress currentProgress;

    // session-lifetime (survives screen close/reopen, not client restart) - a quest's description
    // only ever animates the first time its detail pane is opened per client session. Both maps are
    // static rather than instance fields so an in-progress reveal survives the screen being
    // recreated mid-typewriter (e.g. accepting the quest refreshes the screen).
    private static final Set<ResourceLocation> shownDescriptions = new HashSet<>();
    private static final Map<ResourceLocation, Long> typewriterStartTimes = new HashMap<>();

    private int lastSelectedIndex = -1;

    // which name box the mouse is hovering, and when - same elapsed-time style as typewriterStartMs
    private int hoveredNameBoxIndex = -1;
    private long nameBoxHoverStartMs = 0;

    private final List<HoverArea> hoverAreas = new ArrayList<>();

    private final Map<Integer, List<Integer>> selectedPoolChoices = new HashMap<>();
    private final List<ChoiceArea> choiceAreas = new ArrayList<>();
    private final List<LineOptionArea> lineOptionAreas = new ArrayList<>();

    // Which TargetItemReward (index into rewards()) or ambiguous BringItemTask (index into tasks()) the
    // player is picking an inventory item for. Only one of the two is ever non-null.
    private Integer activePickerRewardIndex = null;
    private Integer activePickerTaskIndex = null;
    // groupId -> chosen task index; unlike activePickerTaskIndex this persists after the picker closes
    private final Map<String, Integer> selectedChoiceGroupTask = new HashMap<>();
    private final Map<Integer, Integer> selectedTargetSlots = new HashMap<>(); // reward key (see poolOptionKey) -> chosen inventory slot
    private final Map<Integer, List<Integer>> selectedBringItemSlots = new HashMap<>(); // taskIndex -> chosen slots
    private final List<PickerCandidateArea> pickerCandidateAreas = new ArrayList<>();
    private final List<PickerOpenArea> pickerOpenAreas = new ArrayList<>();
    private int[] pickerBackButtonBounds = null;
    // cached each renderItemPicker() call so mouseClicked's drag-start can find the right track without redoing the layout math
    private int pickerGridY;
    private int pickerGridVisibleHeight;
    // whichever scrollbar was actually clicked - reused by mouseDragged for the rest of that drag
    private int dragTrackY;
    private int dragTrackHeight;

    private boolean claimButtonHovered = false;

    // True while the confirm-dismiss overlay is showing, intercepting the dismiss checkbox click it
    // was opened from until the player picks Confirm or Cancel. Covers both a normal quest and a
    // quest-line step, since both dismiss through the same DismissQuestPacket path.
    private boolean confirmDismissOpen = false;
    private boolean confirmDismissConfirmHovered = false;
    private boolean confirmDismissCancelHovered = false;
    // What Yes actually does - set alongside confirmDismissOpen at each trigger site, since the
    // same dialog is shared by both a normal quest dismiss and a quest-line cancel.
    private Runnable confirmDismissAction;

    private static final int ENTITY_ROTATION_TICKS = 60; // 3 seconds at 20 ticks/second
    private int entityRotationTicks = 0;
    private final Map<Integer, Integer> taskEntityIndices = new HashMap<>();
    private final Map<Integer, List<EntityType<?>>> taskEntityLists = new HashMap<>();

    // same 3-second cadence as entity rotation, but pauses while the mouse hovers the icon so a
    // player reading a spell's tooltip doesn't have it swap to a different spell mid-read
    private final Map<Integer, Integer> taskSpellIndices = new HashMap<>();
    private final Map<Integer, List<ResourceLocation>> taskSpellLists = new HashMap<>();
    private final Map<Integer, int[]> taskSpellIconBounds = new HashMap<>(); // last-rendered 16x16 icon bounds
    private int lastMouseX = -1;
    private int lastMouseY = -1;

    // apply_status_effect's effect_ids rotation - same pause-while-hovering mechanism as
    // taskSpellIndices above, just keyed to a list of mob effect ids instead of spells
    private final Map<Integer, Integer> taskEffectIndices = new HashMap<>();
    private final Map<Integer, List<ResourceLocation>> taskEffectLists = new HashMap<>();
    private final Map<Integer, int[]> taskEffectIconBounds = new HashMap<>();

    // Some reward functions (Dungeon Difficulty's SetPowerLevelFunction) roll randomized attribute
    // values on every call, so this caches the display stack per quest selection instead of re-rolling (and flickering) every frame.
    private final Map<QuestReward, ItemStack> rewardDisplayItemCache = new HashMap<>();

    private int lootTableRotationTicks = 0;
    private final Map<Integer, Integer> rewardItemIndices = new HashMap<>();
    private final Map<Integer, List<ItemStack>> rewardItemLists = new HashMap<>();

    // enhance_item cycles through each of its bundled operations' own icon - same 3-second/pause-
    // while-hovering cadence as taskSpellIndices above, keyed by reward index instead of task index
    private final Map<Integer, Integer> enhanceOperationIndices = new HashMap<>();
    private final Map<Integer, int[]> enhanceIconBounds = new HashMap<>();

    private boolean tradeButtonHovered = false;
    private final boolean openedFromMerchant;

    // carries the task index alongside the task itself so renderEntityKillTooltip can reuse the same
    // rotation-aware getDisplayEntityForTask/getDisplaySpellForPool the row icon's own text already
    // used, instead of re-deriving a possibly-different "first candidate"
    private record RichEntityKillTooltip(EntityKillTask killTask, int taskIndex) {}

    // bookPoolId, when present, renders a spell book icon before the spell icons themselves - the pool's
    // themed book if the content mod ships a model, otherwise the plain spell_engine book
    private record SpellPoolPreview(Optional<ResourceLocation> bookPoolId, List<ResourceLocation> spellIds) {
        SpellPoolPreview(List<ResourceLocation> spellIds) {
            this(Optional.empty(), spellIds);
        }
    }

    // richEntityKill, when present, means this area's tooltip is drawn by renderEntityKillTooltip
    // instead of the plain text tooltip - vanilla's tooltip pipeline can't render a live entity/spell
    // icon inline without a mixin into its component dispatch, so this bypasses it entirely for that
    // one case (see renderTooltips). richIcon is the same idea but for a single static icon (used by
    // find_structure/visit_biome's location-scaling icon); richSpellPool for a whole row of spell icons
    // (spell_pool_complete - completing it needs every spell in the pool, not just one).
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

    private record ChoiceArea(int poolIndex, int optionIndex, int x, int y, int width, int height) {
        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record LineOptionArea(String lineId, int x, int y, int width, int height) {
        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record PickerCandidateArea(int inventorySlot, int x, int y, int size) {
        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
        }
    }

    // isReward: true if index is a reward key (see poolOptionKey), false if it's into selectedQuest.tasks() (BringItemTask)
    private record PickerOpenArea(boolean isReward, int index, int x, int y, int width, int height) {
        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    public QuestScreen(int entityId, List<Quest> quests, EntityQuestComponent component, UUID playerId,
                        List<String> activeLine, List<String> resolvedLines, List<ResourceLocation> claimedRoots,
                        List<ResourceLocation> acceptedRoots, List<ResourceLocation> lockedQuests,
                        List<ResourceLocation> notOfferedQuests, List<String> metRequirements, Component questGiverName) {
        super(Component.translatable("gui.quest_api.quest_screen.title", questGiverName));
        this.entityId = entityId;
        this.lockedQuests = Set.copyOf(lockedQuests);
        this.notOfferedQuests = Set.copyOf(notOfferedQuests);
        this.metRequirements = Set.copyOf(metRequirements);
        this.availableQuests = quests;
        this.questComponent = component;
        this.playerId = playerId;
        this.activeLine = activeLine.isEmpty() ? Optional.empty() : Optional.of(activeLine.get(0));
        this.resolvedLines = new HashSet<>(resolvedLines);
        this.claimedRoots = new HashSet<>(claimedRoots);
        this.acceptedRoots = new HashSet<>(acceptedRoots);

        this.guiWidth = DEFAULT_GUI_WIDTH;

        this.openedFromMerchant = ClientQuestCache.wasOpenedFromMerchant();
        ClientQuestCache.setOpenedFromMerchant(false);

        if (component.hasActiveQuest(playerId)) {
            this.currentProgress = component.getActiveQuest(playerId)
                    .map(EntityQuestComponent.ActiveQuestData::progress)
                    .orElse(null);
        }
        // scroll position is restored in init(), after the old screen's removed() runs
    }

    @Override
    public void removed() {
        super.removed();
        ClientQuestCache.saveScrollPositions(entityId, questScrollOffset, infoScrollOffset, selectedQuestIndex);
        // checked after setScreen finished: a refresh replaces this screen with one for the same giver
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        int closedEntityId = entityId;
        mc.execute(() -> {
            if (mc.getConnection() == null) return;
            if (!(mc.screen instanceof QuestScreen next) || next.entityId != closedEntityId) {
                ClientPacketSender.sendCloseQuestMenu(closedEntityId);
            }
        });
    }

    @Override
    protected void init() {
        super.init();
        guiLeft = (width - guiWidth) / 2;
        int minTop = 5;
        int maxTop = height - GUI_HEIGHT - 45; // leaves room for the hotbar
        int centeredTop = (height - GUI_HEIGHT) / 2 - 10; // sits a bit above dead center
        guiTop = Math.max(minTop, Math.min(centeredTop, maxTop));

        int widthDiff = guiWidth - DEFAULT_GUI_WIDTH;
        questBoxWidth = DEFAULT_QUEST_BOX_WIDTH + widthDiff;
        questScrollbarX = guiWidth - SCROLLBAR_RIGHT_OFFSET;
        infoBoxWidth = DEFAULT_INFO_BOX_WIDTH + widthDiff;
        infoScrollbarX = guiWidth - INFO_SCROLLBAR_RIGHT_OFFSET;
        tradeButtonX = guiWidth - TRADE_BUTTON_RIGHT_OFFSET;

        // has to happen here, after the old screen's removed() saved them
        ClientQuestCache.ScrollPositions savedPositions = ClientQuestCache.getScrollPositions(entityId);
        if (savedPositions != null) {
            this.questScrollOffset = savedPositions.questScrollOffset();
            this.infoScrollOffset = savedPositions.infoScrollOffset();
            if (savedPositions.selectedQuestIndex() >= 0 && savedPositions.selectedQuestIndex() < availableQuests.size()) {
                this.selectedQuestIndex = savedPositions.selectedQuestIndex();
                this.selectedQuest = availableQuests.get(savedPositions.selectedQuestIndex());
            }
        }

        // active quest wins over a restored saved selection
        if (questComponent.hasActiveQuest(playerId)) {
            questComponent.getActiveQuest(playerId).ifPresent(activeData -> {
                for (int i = 0; i < availableQuests.size(); i++) {
                    if (availableQuests.get(i).id().equals(activeData.questId())) {
                        this.selectedQuestIndex = i;
                        this.selectedQuest = availableQuests.get(i);
                        // only auto-scroll if we didn't restore a saved position - the player may have scrolled manually
                        if (savedPositions == null && i >= VISIBLE_QUESTS) {
                            this.questScrollOffset = Math.min(i, availableQuests.size() - VISIBLE_QUESTS);
                        }
                        break;
                    }
                }
            });
        }
    }

    @Override
    public void tick() {
        super.tick();

        // selection changed - reset per-quest caches (marquee is hover-driven, resets separately)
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
            rewardItemIndices.clear();
            rewardItemLists.clear();
            rewardDisplayItemCache.clear();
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

            // skip rotating while the player's hovering the icon, so the tooltip doesn't change mid-read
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

            // same pause-while-hovering rule, applied to apply_status_effect's rotating effect_ids icon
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

            // same pause-while-hovering rule, applied to enhance_item's rotating operation icon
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

        lootTableRotationTicks++;
        if (lootTableRotationTicks >= ENTITY_ROTATION_TICKS) {
            lootTableRotationTicks = 0;
            for (Map.Entry<Integer, List<ItemStack>> entry : rewardItemLists.entrySet()) {
                int rewardIndex = entry.getKey();
                List<ItemStack> items = entry.getValue();
                if (items.size() > 1) {
                    int currentIndex = rewardItemIndices.getOrDefault(rewardIndex, 0);
                    rewardItemIndices.put(rewardIndex, (currentIndex + 1) % items.size());
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // this screen fully overrides render() instead of delegating to Screen's background dispatch,
        // so we have to dim the world manually to match vanilla inventory/container screens
        this.renderTransparentBackground(graphics);

        this.lastMouseX = mouseX; // for tick()'s spell-rotation pause-on-hover check

        this.lastMouseY = mouseY;

        hoverAreas.clear();
        choiceAreas.clear();
        pickerOpenAreas.clear();
        lineOptionAreas.clear();

        graphics.blit(TEXTURE, guiLeft, guiTop, 0, 0, guiWidth, GUI_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.drawString(font, title, guiLeft + 8, guiTop + 4, 0x404040, false);

        renderQuestList(graphics, mouseX, mouseY);

        if (selectedQuest != null) {
            if (activePickerRewardIndex != null || activePickerTaskIndex != null) {
                renderItemPicker(graphics, mouseX, mouseY);
            } else {
                renderQuestInfo(graphics, mouseX, mouseY);
            }
        }

        renderClaimButton(graphics, mouseX, mouseY);

        if (openedFromMerchant) {
            renderTradeButton(graphics, mouseX, mouseY);
        }

        renderTooltips(graphics, mouseX, mouseY);

        if (confirmDismissOpen) {
            renderConfirmDismissDialog(graphics, mouseX, mouseY);
        }
    }

    // Locks come from the server (giver's tier_gating). Only shows up with show_all_quests on,
    // otherwise locked quests aren't sent at all.
    private boolean isQuestLocked(Quest quest) {
        return lockedQuests.contains(quest.id());
    }

    // Listed for OPs but the giver isn't offering it right now.
    private boolean isQuestNotOffered(Quest quest) {
        return notOfferedQuests.contains(quest.id());
    }

    private void renderQuestList(GuiGraphics graphics, int mouseX, int mouseY) {
        int maxScroll = Math.max(0, availableQuests.size() - VISIBLE_QUESTS);
        questScrollOffset = Math.max(0, Math.min(questScrollOffset, maxScroll));

        int hoveredIndexThisFrame = -1;
        for (int i = 0; i < VISIBLE_QUESTS; i++) {
            int questIndex = questScrollOffset + i;
            if (questIndex >= availableQuests.size()) continue;
            int slotY = guiTop + QUEST_LIST_Y + (i * CHECKBOX_SIZE);
            int nameBoxX = guiLeft + 28;
            if (mouseX >= nameBoxX && mouseX < nameBoxX + questBoxWidth
                    && mouseY >= slotY && mouseY < slotY + QUEST_BOX_HEIGHT) {
                hoveredIndexThisFrame = questIndex;
            }
        }
        if (hoveredIndexThisFrame != hoveredNameBoxIndex) {
            hoveredNameBoxIndex = hoveredIndexThisFrame;
            nameBoxHoverStartMs = System.currentTimeMillis();
        }

        for (int i = 0; i < VISIBLE_QUESTS; i++) {
            int questIndex = questScrollOffset + i;
            int slotY = guiTop + QUEST_LIST_Y + (i * CHECKBOX_SIZE);
            int checkboxX = guiLeft + QUEST_LIST_X;
            int nameBoxX = guiLeft + 28;

            if (questIndex < availableQuests.size()) {
                Quest quest = availableQuests.get(questIndex);
                // a line-root never enters questComponent's active-quest map (see isLineRootQuest's
                // javadoc), so its checkbox state is driven by acceptedRoots/claimedRoots instead
                boolean isActive = isLineRootQuest(quest)
                        ? acceptedRoots.contains(quest.id()) && !claimedRoots.contains(quest.id())
                        : questComponent.getActiveQuest(playerId)
                                .map(data -> data.questId().equals(quest.id()))
                                .orElse(false);
                boolean isCompleted = isFinished(quest);
                boolean isLocked = !isCompleted && isQuestLocked(quest);
                boolean isNotOffered = !isCompleted && !isLocked && isQuestNotOffered(quest);

                // isActive wins over isCompleted here and below - a repeatable quest being re-run is
                // technically both, but should read as active, not "already done"
                int stateBoxV = isActive ? STATE_BOX_ACCEPTED_V
                        : (isCompleted || isLocked || isNotOffered) ?STATE_BOX_FINISHED_OR_LOCKED_V
                        : STATE_BOX_OPEN_V;
                graphics.blit(TEXTURE, checkboxX, slotY, STATE_BOX_U, stateBoxV,
                        (nameBoxX - checkboxX) + questBoxWidth, QUEST_BOX_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);

                if (isActive) {
                    graphics.blit(WHITE_CHECKMARK_TEXTURE, checkboxX + CHECKMARK_INSET, slotY + CHECKMARK_INSET,
                            0, 0, CHECKMARK_SOURCE_SIZE, CHECKMARK_SOURCE_SIZE, CHECKMARK_SOURCE_SIZE, CHECKMARK_SOURCE_SIZE);
                } else if (isCompleted) {
                    graphics.blit(GREEN_CHECKMARK_TEXTURE, checkboxX + CHECKMARK_INSET, slotY + CHECKMARK_INSET,
                            0, 0, CHECKMARK_SOURCE_SIZE, CHECKMARK_SOURCE_SIZE, CHECKMARK_SOURCE_SIZE, CHECKMARK_SOURCE_SIZE);
                } else if (isLocked) {
                    graphics.blit(QUEST_LOCKED_TEXTURE, checkboxX + CHECKMARK_INSET, slotY + CHECKMARK_INSET,
                            0, 0, CHECKMARK_SOURCE_SIZE, CHECKMARK_SOURCE_SIZE, CHECKMARK_SOURCE_SIZE, CHECKMARK_SOURCE_SIZE);
                    hoverAreas.add(new HoverArea(checkboxX, slotY, CHECKBOX_SIZE, CHECKBOX_SIZE,
                            List.of(Component.translatable("gui.quest_api.quest_locked"))));
                }

                String questName = quest.getDisplayName().getString();
                int maxTextWidth = questBoxWidth - 6;
                int textColor = isActive ? 0xFFFFFF : (isCompleted ? 0x808080 : 0x000000);

                graphics.enableScissor(nameBoxX + 2, slotY + 1, nameBoxX + questBoxWidth - 2, slotY + QUEST_BOX_HEIGHT - 1);

                if (hoveredNameBoxIndex == questIndex && font.width(questName) > maxTextWidth) {
                    int maxScrollOffset = font.width(questName) - maxTextWidth + 10; // extra padding
                    long elapsedMs = System.currentTimeMillis() - nameBoxHoverStartMs;
                    int scrollOffset = computeMarqueeOffset(elapsedMs, maxScrollOffset);
                    graphics.drawString(font, questName, nameBoxX + 3 - scrollOffset, slotY + 6, textColor, false);
                } else {
                    String displayName = questName;
                    if (font.width(questName) > maxTextWidth) {
                        displayName = font.plainSubstrByWidth(questName, maxTextWidth - 6) + "...";
                    }
                    graphics.drawString(font, displayName, nameBoxX + 3, slotY + 6, textColor, false);
                }

                graphics.disableScissor();
            } else {
                // no quest in this slot - default to the Finished/Locked box style rather than
                // whatever was baked into that row's spot in the background texture
                graphics.blit(TEXTURE, checkboxX, slotY, STATE_BOX_U, STATE_BOX_FINISHED_OR_LOCKED_V,
                        (nameBoxX - checkboxX) + questBoxWidth, QUEST_BOX_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
            }
        }

        if (availableQuests.size() > VISIBLE_QUESTS) {
            renderScrollbar(graphics, guiLeft + questScrollbarX, guiTop + QUEST_SCROLLBAR_Y,
                    QUEST_SCROLLBAR_WIDTH, QUEST_SCROLLBAR_HEIGHT,
                    questScrollOffset, maxScroll);
        }
    }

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

    // Completed and not due again. A repeatable quest whose timer ran out counts as open,
    // so it can be accepted again.
    private boolean isFinished(Quest quest) {
        if (!questComponent.hasCompletedQuest(playerId, quest.id())) return false;
        if (quest.repeatAfterDays().isEmpty() || minecraft == null || minecraft.level == null) return true;
        long completedAt = questComponent.getCompletionDayTime(playerId, quest.id());
        return !quest.isDueForRepeat(completedAt, minecraft.level.getDayTime());
    }

    // null unless selectedQuest is a completed, still-cooling-down repeatable quest. Minutes assume
    // normal tick speed, same as Quest.remainingRepeatTicks/isDueForRepeat.
    private String getRefreshTimerText() {
        if (selectedQuest == null || selectedQuest.repeatAfterDays().isEmpty()) return null;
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

        List<FormattedCharSequence> nameLines = font.split(
                selectedQuest.getDisplayName().copy().withStyle(ChatFormatting.BOLD), infoWidth);
        for (var line : nameLines) {
            graphics.drawString(font, line, infoX, currentY, 0x000000, false);
            currentY += 10;
        }
        currentY += 4;

        List<FormattedCharSequence> descLines = font.split(getAnimatedDescription(), infoWidth);
        for (var line : descLines) {
            graphics.drawString(font, line, infoX, currentY, 0x606060, false);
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
                    // always show the actual icon, with a green checkmark badge overlaid when met, rather than swapping it out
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
                    currentY = Math.max(currentY, rowStartY + 18); // reserve the icon's height so short requirements don't overlap the next one
                } else {
                    // nothing to badge, so just color the bullet text green when met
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

        Optional<Quest.TaskChoiceInfo> fullTaskChoice = selectedQuest.singleChoiceGroupCoveringAllTasks();
        Component tasksHeader = fullTaskChoice.isPresent()
                ? Component.translatable("gui.quest_api.choose_tasks",
                        fullTaskChoice.get().requiredCount(), fullTaskChoice.get().totalMembers())
                : Component.translatable("gui.quest_api.tasks");
        graphics.drawString(font, tasksHeader.copy().withStyle(ChatFormatting.UNDERLINE), infoX, currentY, 0x000000, false);
        currentY += 14; // extra spacing so icons don't overlap the header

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
            // "(OR)" hint on every choice_group member except the group's own last one in list order (see
            // QuestTask.choiceGroup/Quest.isComplete). Suppressed when the whole quest is one group, since
            // the header already says "Choose Tasks: (X/Y)".
            boolean showOrHint = fullTaskChoice.isEmpty() && task.choiceGroup().isPresent() && selectedQuest.tasks().stream()
                    .skip(i + 1)
                    .anyMatch(other -> other.choiceGroup().equals(task.choiceGroup()));
            // BringItemTask completion is recomputed live off current inventory count, so unlike every
            // other task it isn't a permanent "done" signal - the text color stays neutral even when
            // complete, since it can flip back to false the moment the item's spent elsewhere.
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
                // resolve to the actual translated spell/school name instead of the raw id/tag
                Optional<String> resolvedName = Optional.empty();
                if (!spellCastTask.spellIds().isEmpty()) {
                    resolvedName = Optional.of(SpellEngineClientCompat.spellName(spellCastTask.spellIds().get(0), minecraft.player));
                } else if (!spellCastTask.spellPools().isEmpty()) {
                    ResourceLocation currentSpell = getDisplaySpellForPool(i, spellCastTask.spellPools().get(0));
                    if (currentSpell != null) {
                        resolvedName = Optional.of(SpellEngineClientCompat.spellName(currentSpell, minecraft.player));
                    }
                } else if (!spellCastTask.spellSchools().isEmpty()) {
                    // "spell of school Arcane" reads awkwardly as a task name - "Arcane Spell" instead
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
                // named after the pool as a whole, not one representative spell like spell_bind/spell_cast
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

                // the entity/entity-list, its spell/power-level/biome/etc. filters, and the current
                // rotation index all used to be split across the live-rendered entity icon and a
                // separate adjacent spell icon - now it's one static icon with everything in its tooltip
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
                // ungrouped tasks are always "chosen"; a choice_group alternative only counts once
                // actually clicked (see the PickerOpenArea handler), so holding both doesn't light up both
                int taskIndex = i;
                boolean isChosenAlternative = task.choiceGroup()
                        .map(groupId -> selectedChoiceGroupTask.getOrDefault(groupId, -1) == taskIndex)
                        .orElse(true);
                if (!itemStack.isEmpty()) {
                    int pickerIconX = iconX + SELECTION_ICON_X_OFFSET; // clears the info box's left edge, same as TargetItemReward's picker icon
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

                    // Always offer the picker, even with only one matching stack - otherwise the server just
                    // consumes whichever it hits first in slot order (see ClaimRewardsHelper's greedy fallback).
                    // Gated on !taskLocked since a locked task's progress reads 0 regardless of what's held.
                    // A choice_group member skips the "has matching items" check too, so switching to an
                    // alternative you're not currently holding stays possible.
                    if (minecraft.player != null && isSelectedQuestActive() && !taskLocked
                            && (task.choiceGroup().isPresent() || bringTask.countMatchingItems(minecraft.player.getInventory().items) > 0)
                            && currentY >= guiTop + INFO_BOX_Y && currentY + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                        if (isChosenAlternative) {
                            renderSelectionBorder(graphics, pickerIconX - 2, currentY);
                        }
                        pickerOpenAreas.add(new PickerOpenArea(false, i,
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
                    // generic icon, not the specific block being mined - same idea as the other action-counting tasks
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
                    // no bundled default texture for this one (unlike anvil/smithing/crafting) - the
                    // vanilla enchanting table item reads clearly enough on its own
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
            // no special icon - textX stays at its default (iconX + 2), rendered as a colored bullet below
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
            // BringItemTask's border is 22px tall and needs its own +3 breathing room below it (same as
            // between two bordered rewards); every other task reserves at least 16 + SELECTION_INSET + 3
            // regardless of its own icon, since the next task could be a BringItemTask whose border
            // overhangs upward by SELECTION_INSET past its own row start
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

        currentY += 6;

        graphics.drawString(font, Component.translatable("gui.quest_api.rewards")
                .withStyle(ChatFormatting.UNDERLINE), infoX, currentY, 0x000000, false);
        currentY += 14;

        List<QuestReward> rewards = selectedQuest.rewards();
        for (int i = 0; i < rewards.size(); i++) {
            int rowStartY = currentY;
            currentY = renderReward(graphics, rewards.get(i), i, infoX, currentY, infoWidth, mouseX, mouseY);
            // any reward can be followed by a bordered TargetItemReward, whose border overhangs
            // upward by SELECTION_INSET past its own y - reserve that clearance (plus the same +3
            // breathing room used between two bordered rows) regardless of what this row actually was,
            // or a short row lets the next border crowd right up against its icon
            currentY = Math.max(currentY, rowStartY + 16 + SELECTION_INSET + 3);
        }

        // Reward choice pools - player must pick exactly `pick` options per pool before claiming
        if (!selectedQuest.rewardChoicePools().isEmpty()) {
            currentY = renderRewardChoicePools(graphics, infoX, currentY, infoWidth, mouseX, mouseY);
        }

        measuredInfoQuest = selectedQuest;
        measuredInfoHeight = currentY - (infoY - infoScrollOffset);

        graphics.disableScissor();

        if (maxInfoScroll > 0) {
            renderScrollbar(graphics, guiLeft + infoScrollbarX, guiTop + INFO_SCROLLBAR_Y,
                    INFO_SCROLLBAR_WIDTH, INFO_SCROLLBAR_HEIGHT,
                    infoScrollOffset, maxInfoScroll);
        }
    }

    private static final int LINE_OPTION_ICON_SIZE = 16;
    private static final int LINE_OPTION_SPACING = 4;
    private static final int LINE_OPTION_STEP = LINE_OPTION_ICON_SIZE + LINE_OPTION_SPACING;

    // Wraps every available LineOption's icon into a row within maxWidth, bordering whichever matches
    // activeLine or badging it if already in resolvedLines (and skipping its click area). Mirrors
    // lineOptionsRowHeight's wrap math exactly, since that one predicts this method's total height
    // without actually rendering. See mouseClicked's lineOptionAreas handling for what a click does.
    private int renderLineOptionsRow(GuiGraphics graphics, QuestLineChoiceTask task, int x, int startY, int maxWidth, int mouseX, int mouseY) {
        List<QuestLineChoiceTask.LineOption> options = task.availableLineOptions();
        int startX = x + SELECTION_ICON_X_OFFSET - 2; // lines up with the task/reward icon column above
        int usableWidth = maxWidth - (SELECTION_ICON_X_OFFSET - 2);
        int offset = 0;
        int rowY = startY;

        for (QuestLineChoiceTask.LineOption option : options) {
            if (offset + LINE_OPTION_ICON_SIZE > usableWidth) {
                offset = 0;
                rowY += LINE_OPTION_STEP;
            }
            int iconX = startX + offset;

            graphics.blit(option.iconTextureId(), iconX, rowY, 0, 0,
                    LINE_OPTION_ICON_SIZE, LINE_OPTION_ICON_SIZE, LINE_OPTION_ICON_SIZE, LINE_OPTION_ICON_SIZE);

            boolean isResolved = resolvedLines.contains(option.id());
            if (isResolved) {
                renderCompletionBadge(graphics, iconX, rowY);
            } else if (activeLine.equals(Optional.of(option.id()))) {
                renderSelectionBorder(graphics, iconX, rowY);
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

    // non-rendering counterpart of renderLineOptionsRow, for calculateInfoContentHeight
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

    private Component getAnimatedDescription() {
        Component fullDescription = selectedQuest.getDescription(getGivingEntity());

        if (!QuestAPIVisualConfig.get().text_typewriter_enabled) {
            return fullDescription;
        }

        ResourceLocation questId = selectedQuest.id();
        if (shownDescriptions.contains(questId)) {
            return fullDescription;
        }

        long startMs = typewriterStartTimes.computeIfAbsent(questId, id -> System.currentTimeMillis());

        String fullText = fullDescription.getString();
        int speedMs = Math.max(1, QuestAPIVisualConfig.get().text_typewriter_speed_ms);
        long elapsedMs = System.currentTimeMillis() - startMs;
        int charsToShow = (int) (elapsedMs / speedMs);

        if (charsToShow >= fullText.length()) {
            shownDescriptions.add(questId);
            typewriterStartTimes.remove(questId);
            return fullDescription;
        }

        return Component.literal(fullText.substring(0, Math.max(0, charsToShow)));
    }

    private int calculateInfoContentHeight() {
        if (selectedQuest == null) return 0;

        int height = 0;

        List<FormattedCharSequence> nameLines = font.split(
                selectedQuest.getDisplayName().copy().withStyle(ChatFormatting.BOLD), infoBoxWidth - 8);
        height += nameLines.size() * 10 + 4;

        List<FormattedCharSequence> descLines = font.split(getAnimatedDescription(), infoBoxWidth - 8);
        height += descLines.size() * 10 + 6;

        if (getRefreshTimerText() != null) {
            height += 10 + 6;
        }

        if (isQuestNotOffered(selectedQuest)) {
            height += 10 + 6;
        }

        if (!selectedQuest.requirements().isEmpty()) {
            height += 11; // requirements header
            for (QuestRequirement requirement : selectedQuest.requirements()) {
                boolean hasIcon = requirement instanceof HasItemRequirement || requirement.getDisplayTexture().isPresent();
                List<FormattedCharSequence> reqLines = hasIcon
                        ? font.split(requirement.getDisplayText(), infoBoxWidth - 8 - 18)
                        : font.split(Component.literal("\u2022 ").append(requirement.getDisplayText()), infoBoxWidth - 8);
                height += hasIcon ? Math.max(reqLines.size() * 10, 18) : reqLines.size() * 10;
            }
            height += 6;
        }

        height += 14; // tasks header, with extra spacing

        QuestProgress progress = getProgressForQuest(selectedQuest);
        if (selectedQuest.stageCount() > 1) height += 10;
        for (int i = 0; i < selectedQuest.tasks().size(); i++) {
            QuestTask task = selectedQuest.tasks().get(i);
            if (task instanceof com.qeapi.quest.task.SkippedTask) continue;
            String prefix = task.isComplete(progress, i) ? "\u2713 " : "\u2022 ";
            String taskStr = prefix + task.getDisplayText(progress, i).getString();

            int textX = 2;
            if (task instanceof BringItemTask) {
                // selection.png-bordered icon, shifted right - always the case for this task once it
                // renders an icon at all, whether that's the live item or a texture_override_id
                textX = 18 + SELECTION_TEXT_X_OFFSET;
            } else if (task.textureOverrideId().isPresent()) {
                // an override always wins and always renders as a single 16x16 icon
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

        height += 6;
        height += 14; // rewards header, with extra spacing

        // has to match the width/prefix conventions renderReward actually uses per reward type
        for (QuestReward reward : selectedQuest.rewards()) {
            // every row reserves this minimum regardless of its own type, since the next reward could
            // be a bordered TargetItemReward whose border overhangs upward by SELECTION_INSET past y
            height += Math.max(rewardRowHeight(reward, false), 16 + SELECTION_INSET + 3);
        }

        for (RewardChoicePool pool : selectedQuest.rewardChoicePools()) {
            height += 12; // "Choose X/Y of Z:" header
            for (RewardChoicePool.Option option : pool.options()) {
                if (option.isAvailable()) {
                    height += rewardRowHeight(option.reward(), true);
                }
            }
            height += 4;
        }

        return height;
    }

    // has to match the width/prefix conventions renderReward actually uses per reward type
    private int rewardRowHeight(QuestReward reward, boolean inPool) {
        boolean hasIcon = rewardHasIcon(reward);
        int textWidth = hasIcon ? (infoBoxWidth - 8 - 20 - SELECTION_TEXT_X_OFFSET) : (infoBoxWidth - 8);
        String displayText;
        if (reward instanceof SpellBindReward spellBind && SpellEngineClientCompat.isLoaded() && minecraft.player != null) {
            displayText = SpellEngineClientCompat.spellBindText(spellBind, minecraft.player).getString();
        } else {
            displayText = reward.getDisplayText().getString();
        }
        String rewardStr = hasIcon ? displayText : "• " + displayText;
        List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), textWidth);
        int lineHeight = 4 + rewardLines.size() * 10 + 4;
        TargetItemReward targeted = TargetItemReward.picker(reward);
        return targeted != null ? Math.max(lineHeight, SELECTION_SIZE + 3) : lineHeight;
    }

    // rewardIndex is a reward key: the index into selectedQuest.rewards(), or poolOptionKey(...) for a pool option
    private int renderReward(GuiGraphics graphics, QuestReward reward, int rewardIndex, int x, int y, int maxWidth, int mouseX, int mouseY) {
        if (reward instanceof LootTableReward lootReward) {
            return renderLootTableReward(graphics, lootReward, x, y, maxWidth, mouseX, mouseY);
        }

        // handled first (before the texture-override shortcut below) since its own render method
        // applies the override internally while still preserving the item-picker interaction
        TargetItemReward targeted = TargetItemReward.picker(reward);
        if (targeted != null && rewardIndex >= 0) {
            return renderTargetItemReward(graphics, reward, targeted, rewardIndex, x, y, maxWidth);
        }

        // every icon below aligns to this exact x/text/wrap math so a plain icon lines up with a
        // TargetItemReward's bordered one (see renderTargetItemReward) instead of sitting ~5px left of it
        int iconX = x + SELECTION_ICON_X_OFFSET - 2;
        int textX = x + 18 + SELECTION_TEXT_X_OFFSET;
        int wrapWidth = maxWidth - 20 - SELECTION_TEXT_X_OFFSET;

        // bundle rewards without a picker (enhance_equipment) rotate through their operations' icons
        if (reward instanceof OperationBundleReward bundle && reward.textureOverrideId().isEmpty()) {
            EnhanceOperation current = getCurrentEnhanceOperation(Math.max(rewardIndex, 0), bundle);
            if (rewardIndex >= 0) {
                enhanceIconBounds.put(rewardIndex, new int[]{iconX, y});
            }
            if (current == null || !renderTargetItemPlaceholderIcon(graphics, current, iconX, y)) {
                graphics.blit(RepairItemReward.DEFAULT_TEXTURE, iconX, y, 0, 0, 16, 16, 16, 16);
            }

            List<FormattedCharSequence> bundleLines = font.split(Component.literal(reward.getDisplayText().getString()), wrapWidth);
            for (int lineIdx = 0; lineIdx < bundleLines.size(); lineIdx++) {
                graphics.drawString(font, bundleLines.get(lineIdx), textX, y + 4 + (lineIdx * 10), 0x404040, false);
            }
            return y + 4 + bundleLines.size() * 10 + 4;
        }

        if (reward.textureOverrideId().isPresent()) {
            graphics.blit(reward.textureOverrideId().get(), iconX, y, 0, 0, 16, 16, 16, 16);

            // Pufferfish's Skills rewards keep skill_tree_id out of the always-visible text (see
            // SkillExperienceReward/SkillLevelReward's getDisplayText) - this shortcut bypasses
            // renderSkillTreeReward's own tooltip, so it needs to add it independently here too
            Optional<ResourceLocation> skillTreeId = reward instanceof SkillExperienceReward skillExp
                    ? Optional.of(skillExp.skillTreeId())
                    : reward instanceof SkillLevelReward skillLevel ? Optional.of(skillLevel.skillTreeId()) : Optional.empty();
            if (skillTreeId.isPresent() && y >= guiTop + INFO_BOX_Y && y + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                hoverAreas.add(new HoverArea(iconX, y, 16, 16,
                        List.of(Component.literal(skillTreeId.get().toString()).withStyle(ChatFormatting.GRAY))));
            }

            String rewardStr = reward.getDisplayText().getString();
            List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), wrapWidth);
            for (int lineIdx = 0; lineIdx < rewardLines.size(); lineIdx++) {
                graphics.drawString(font, rewardLines.get(lineIdx), textX, y + 4 + (lineIdx * 10), 0x404040, false);
            }
            return y + 4 + rewardLines.size() * 10 + 4;
        }

        ItemStack cachedDisplayItem = rewardDisplayItemCache.computeIfAbsent(reward,
                r -> r.getDisplayItem(displayRegistries()).orElse(ItemStack.EMPTY));
        boolean isExperienceReward = reward instanceof ExperienceReward;

        if (!cachedDisplayItem.isEmpty()) {
            ItemStack stack = cachedDisplayItem;
            graphics.renderItem(stack, iconX, y);

            // no tooltip for experience rewards (bottle of enchanting)
            if (!isExperienceReward && y >= guiTop + INFO_BOX_Y && y + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                hoverAreas.add(new HoverArea(iconX, y, 16, 16,
                        Screen.getTooltipFromItem(minecraft, stack)));
            }

            String rewardStr = reward.getDisplayText().getString();
            List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), wrapWidth);

            for (int lineIdx = 0; lineIdx < rewardLines.size(); lineIdx++) {
                graphics.drawString(font, rewardLines.get(lineIdx), textX, y + 4 + (lineIdx * 10), 0x404040, false);
            }

            return y + 4 + rewardLines.size() * 10 + 4;

        } else if (reward instanceof StatusEffectReward effectReward) {
            MobEffect effect = effectReward.getEffect();
            if (effect != null) {
                MobEffectTextureManager textureManager = minecraft.getMobEffectTextures();
                TextureAtlasSprite sprite = textureManager.get(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect));
                graphics.blit(iconX, y, 0, 16, 16, sprite);

                if (y >= guiTop + INFO_BOX_Y && y + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                    List<Component> effectTooltip = new ArrayList<>();

                    String levelText = effectReward.amplifier() > 0 ? " " + com.qeapi.util.TextFormatting.toRomanNumeral(effectReward.amplifier() + 1) : "";
                    effectTooltip.add(effect.getDisplayName().copy().append(levelText).withStyle(ChatFormatting.WHITE));

                    String durationText = formatDuration(effectReward.duration());
                    effectTooltip.add(Component.translatable("gui.quest_api.effect_duration", durationText)
                            .withStyle(ChatFormatting.GRAY));

                    effectTooltip.add(Component.translatable("gui.quest_api.effect_level", effectReward.amplifier() + 1)
                            .withStyle(ChatFormatting.GRAY));

                    effectReward.getEffectDescription().ifPresent(desc ->
                            effectTooltip.add(desc.copy().withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));

                    hoverAreas.add(new HoverArea(iconX, y, 16, 16, effectTooltip));
                }

                String rewardStr = reward.getDisplayText().getString();
                List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), wrapWidth);

                for (int lineIdx = 0; lineIdx < rewardLines.size(); lineIdx++) {
                    graphics.drawString(font, rewardLines.get(lineIdx), textX, y + 4 + (lineIdx * 10), 0x404040, false);
                }
                return y + 4 + rewardLines.size() * 10 + 4;
            } else {
                String rewardStr = "\u2022 " + reward.getDisplayText().getString();
                List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), maxWidth);

                for (int lineIdx = 0; lineIdx < rewardLines.size(); lineIdx++) {
                    graphics.drawString(font, rewardLines.get(lineIdx), x, y + 4 + (lineIdx * 10), 0x404040, false);
                }
                return y + 4 + rewardLines.size() * 10 + 4;
            }
        } else if (reward instanceof SkillExperienceReward || reward instanceof SkillLevelReward
                || reward instanceof SetQuestGroupReward) {
            // texture_override_id (this type's only icon concept) is handled by the top-of-method
            // shortcut - reaching here means it was absent, so this is always the generic fallback.
            Optional<ResourceLocation> skillTreeId = reward instanceof SkillExperienceReward skillExp
                    ? Optional.of(skillExp.skillTreeId())
                    : reward instanceof SkillLevelReward skillLevel ? Optional.of(skillLevel.skillTreeId()) : Optional.empty();
            return renderSkillTreeReward(graphics, Optional.empty(), reward.getDisplayText().getString(), x, y, maxWidth, skillTreeId);
        } else if (reward instanceof LevelZSkillLevelReward levelZSkillLevel) {
            Optional<ResourceLocation> icon = LevelZCompat.isLoaded()
                    ? Optional.of(LevelZCompat.skillIcon(levelZSkillLevel.skillId())) : Optional.empty();
            return renderSkillTreeReward(graphics, icon, reward.getDisplayText().getString(), x, y, maxWidth, Optional.empty());
        } else if (reward instanceof SpellScrollReward spellScrollReward && SpellEngineClientCompat.isLoaded()) {
            return renderSpellScrollReward(graphics, spellScrollReward, x, y, maxWidth);
        } else {
            String rewardStr = "\u2022 " + reward.getDisplayText().getString();
            List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), maxWidth);

            for (int lineIdx = 0; lineIdx < rewardLines.size(); lineIdx++) {
                graphics.drawString(font, rewardLines.get(lineIdx), x, y + 4 + (lineIdx * 10), 0x404040, false);
            }

            return y + 4 + rewardLines.size() * 10 + 4;
        }
    }

    // Generic icon+text row: the quest author's own icon if given, else a generic experience-bottle icon -
    // shared by Pufferfish's Skills rewards (category icon isn't queryable via its stable API) and SetQuestGroupReward.
    // tooltipId, when present, is shown as an extra hover-only line - used by Pufferfish's Skills rewards
    // to surface the raw skill_tree_id without cluttering the always-visible reward text with it.
    private int renderSkillTreeReward(GuiGraphics graphics, Optional<ResourceLocation> icon, String rewardStr,
                                       int x, int y, int maxWidth, Optional<ResourceLocation> tooltipId) {
        int iconX = x + SELECTION_ICON_X_OFFSET - 2;
        int textX = x + 18 + SELECTION_TEXT_X_OFFSET;
        int wrapWidth = maxWidth - 20 - SELECTION_TEXT_X_OFFSET;

        if (icon.isPresent()) {
            graphics.blit(icon.get(), iconX, y, 0, 0, 16, 16, 16, 16);
        } else {
            graphics.renderItem(new ItemStack(Items.EXPERIENCE_BOTTLE), iconX, y);
        }

        if (tooltipId.isPresent() && y >= guiTop + INFO_BOX_Y && y + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
            hoverAreas.add(new HoverArea(iconX, y, 16, 16,
                    List.of(Component.literal(tooltipId.get().toString()).withStyle(ChatFormatting.GRAY))));
        }

        List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), wrapWidth);
        for (int lineIdx = 0; lineIdx < rewardLines.size(); lineIdx++) {
            graphics.drawString(font, rewardLines.get(lineIdx), textX, y + 4 + (lineIdx * 10), 0x404040, false);
        }

        return y + 4 + rewardLines.size() * 10 + 4;
    }

    // generic scroll icon - the actual spell is only rolled server-side at claim time, nothing specific to preview
    private int renderSpellScrollReward(GuiGraphics graphics, SpellScrollReward reward, int x, int y, int maxWidth) {
        int iconX = x + SELECTION_ICON_X_OFFSET - 2;
        int textX = x + 18 + SELECTION_TEXT_X_OFFSET;
        int wrapWidth = maxWidth - 20 - SELECTION_TEXT_X_OFFSET;

        graphics.renderItem(SpellEngineClientCompat.genericScrollItemStack(reward.pool()), iconX, y);

        if (minecraft.level != null && y >= guiTop + INFO_BOX_Y && y + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
            List<ResourceLocation> spells = reward.spellId().map(List::of).orElseGet(() ->
                    reward.pool().map(pool -> SpellEngineClientCompat.spellsInPool(minecraft.level, pool,
                            reward.tierMin(), reward.tierMax(), reward.excludedSpells())).orElse(List.of()));
            if (!spells.isEmpty()) {
                List<Component> tooltip = List.of(reward.getDisplayText().copy().withStyle(ChatFormatting.WHITE));
                hoverAreas.add(reward.pool().isPresent()
                        ? HoverArea.withSpellPool(iconX, y, 16, 16, tooltip, reward.pool().get(), spells)
                        : HoverArea.withSpellPool(iconX, y, 16, 16, tooltip, spells));
            }
        }

        String rewardStr = reward.getDisplayText().getString();
        List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), wrapWidth);
        for (int lineIdx = 0; lineIdx < rewardLines.size(); lineIdx++) {
            graphics.drawString(font, rewardLines.get(lineIdx), textX, y + 4 + (lineIdx * 10), 0x404040, false);
        }

        return y + 4 + rewardLines.size() * 10 + 4;
    }

    // renders each pool as a header + its options, tracking clickable regions in choiceAreas
    private int renderRewardChoicePools(GuiGraphics graphics, int x, int y, int maxWidth, int mouseX, int mouseY) {
        List<RewardChoicePool> pools = selectedQuest.rewardChoicePools();
        int currentY = y;

        for (int poolIndex = 0; poolIndex < pools.size(); poolIndex++) {
            RewardChoicePool pool = pools.get(poolIndex);
            List<Integer> selected = selectedPoolChoices.computeIfAbsent(poolIndex, k -> new ArrayList<>());

            boolean isPathChoice = !pool.options().isEmpty()
                    && pool.options().stream().allMatch(option -> option.reward() instanceof SetQuestGroupReward);
            int availableCount = (int) pool.options().stream().filter(RewardChoicePool.Option::isAvailable).count();
            Component header = isPathChoice
                    ? Component.translatable("gui.quest_api.choose_quest_path")
                    : Component.translatable("gui.quest_api.choose_rewards",
                            selected.size(), pool.pick(), availableCount);

            graphics.drawString(font, header, x, currentY, 0x000000, false);
            currentY += 12;

            for (int optionIndex = 0; optionIndex < pool.options().size(); optionIndex++) {
                if (!pool.options().get(optionIndex).isAvailable()) continue; // required_mod not loaded
                QuestReward option = pool.options().get(optionIndex).reward();
                boolean isSelected = selected.contains(optionIndex);
                int optionStartY = currentY;

                currentY = renderReward(graphics, option, poolOptionKey(poolIndex, optionIndex), x, currentY, maxWidth, mouseX, mouseY);

                // border goes around the option's own icon (which renderReward placed at
                // x + SELECTION_ICON_X_OFFSET - 2), not the whole row; picker options draw their own
                boolean picker = TargetItemReward.picker(option) != null;
                if (isSelected && rewardHasIcon(option) && !picker) {
                    renderSelectionBorder(graphics, x + SELECTION_ICON_X_OFFSET - 2, optionStartY);
                }
                if (isPickerOptionLocked(option) && optionStartY >= guiTop + INFO_BOX_Y
                        && currentY <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                    hoverAreas.add(new HoverArea(x - 2, optionStartY, maxWidth + 2, currentY - optionStartY,
                            List.of(Component.translatable("gui.quest_api.no_valid_target_item").withStyle(ChatFormatting.RED))));
                }

                int boxTop = guiTop + INFO_BOX_Y;
                int boxBottom = guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT;
                int areaTop = Math.max(optionStartY - 1, boxTop);
                int areaBottom = Math.min(currentY, boxBottom);
                if (areaBottom > areaTop) {
                    choiceAreas.add(new ChoiceArea(poolIndex, optionIndex, x - 2, areaTop,
                            maxWidth + 2, areaBottom - areaTop));
                }
            }

            currentY += 4;
        }

        return currentY;
    }

    private int renderLootTableReward(GuiGraphics graphics, LootTableReward lootReward, int x, int y, int maxWidth, int mouseX, int mouseY) {
        int iconX = x + SELECTION_ICON_X_OFFSET - 2;
        int textX = x + 18 + SELECTION_TEXT_X_OFFSET;
        int wrapWidth = maxWidth - 20 - SELECTION_TEXT_X_OFFSET;

        if (!renderTextureOverride(graphics, lootReward.textureOverrideId(), iconX, y, false)) {
            ItemStack displayItem = lootReward.getDisplayItem(displayRegistries()).orElse(ItemStack.EMPTY);
            if (!displayItem.isEmpty()) {
                graphics.renderItem(displayItem, iconX, y);
            }

            if (y >= guiTop + INFO_BOX_Y && y + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                List<Component> lootTooltip = new ArrayList<>();
                lootTooltip.add(Component.translatable("gui.quest_api.loot_table_reward")
                        .withStyle(ChatFormatting.GOLD));
                lootTooltip.add(Component.literal(lootReward.lootTableId().toString())
                        .withStyle(ChatFormatting.GRAY));
                hoverAreas.add(new HoverArea(iconX, y, 16, 16, lootTooltip));
            }
        }

        String formattedName = formatLootTableName(lootReward.lootTableId());
        String rewardStr = Component.translatable("reward.quest_api.loot_table_formatted", formattedName).getString();
        List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), wrapWidth);

        for (int lineIdx = 0; lineIdx < rewardLines.size(); lineIdx++) {
            graphics.drawString(font, rewardLines.get(lineIdx), textX, y + 4 + (lineIdx * 10), 0x404040, false);
        }

        return y + 18;
    }

    private EnhanceOperation getCurrentEnhanceOperation(int rewardIndex, OperationBundleReward reward) {
        List<EnhanceOperation> operations = reward.operations();
        if (operations.isEmpty()) return null;
        int index = enhanceOperationIndices.getOrDefault(rewardIndex, 0);
        return operations.get(index % operations.size());
    }

    // "nothing picked yet" placeholder icon for a TargetItemReward, dispatched by concrete type - works
    // the same whether it's a standalone reward or one of enhance_item's own operations, since every
    // permitted EnhanceOperation type is also one of these records. Returns false for a type with no
    // special icon, so the caller falls back to PICKER_PLACEHOLDER_STACK (BARRIER).
    private boolean renderTargetItemPlaceholderIcon(GuiGraphics graphics, TargetItemReward targetItemReward, int x, int y) {
        if (targetItemReward instanceof EnchantRandomlyReward || targetItemReward instanceof EnchantSpecificReward) {
            graphics.renderItem(new ItemStack(Items.ENCHANTED_BOOK), x, y);
            return true;
        }
        if (targetItemReward instanceof RepairItemReward) {
            graphics.blit(RepairItemReward.DEFAULT_TEXTURE, x, y, 0, 0, 16, 16, 16, 16);
            return true;
        }
        if (targetItemReward instanceof IncreasePowerLevelReward) {
            if (!ModCompatUtil.isModLoaded("dungeon_difficulty")) return false;
            graphics.blit(POWER_LEVEL_ICON, x, y, 0, 0, 16, 16, 16, 16);
            return true;
        }
        if (targetItemReward instanceof IncreaseEnchantSlotsReward) {
            graphics.blit(IncreaseEnchantSlotsReward.DEFAULT_TEXTURE, x, y, 0, 0, 16, 16, 16, 16);
            return true;
        }
        if (targetItemReward instanceof SpellBindReward spellBind && SpellEngineClientCompat.isLoaded() && minecraft.player != null) {
            renderSpellBindIcon(graphics, spellBind, x, y);
            return true;
        }
        return false;
    }

    private void renderSpellBindIcon(GuiGraphics graphics, SpellBindReward spellBind, int x, int y) {
        if (spellBind.spellId().isPresent()) {
            graphics.blit(SpellEngineClientCompat.iconTexture(spellBind.spellId().get()), x, y, 0, 0, 16, 16, 16, 16);
        } else {
            graphics.renderItem(SpellEngineClientCompat.genericSpellBookItemStack(spellBind.spellPool().orElseThrow()), x, y);
        }
    }

    private HoverArea spellBindHoverArea(SpellBindReward spellBind, int x, int y) {
        if (spellBind.spellId().isPresent()) {
            return new HoverArea(x, y, 16, 16, SpellEngineClientCompat.tooltipLines(spellBind.spellId().get(), minecraft.player));
        }
        ResourceLocation pool = spellBind.spellPool().orElseThrow();
        List<Component> tooltip = List.of(SpellEngineClientCompat.spellBindText(spellBind, minecraft.player).copy().withStyle(ChatFormatting.WHITE));
        return HoverArea.withSpellPool(x, y, 16, 16, tooltip, pool, SpellEngineClientCompat.spellsInPool(minecraft.level, pool));
    }

    // renders a TargetItemReward's row: the chosen item's icon once picked, or a placeholder before
    // that, always bordered, plus a click area that opens the item-picker overlay for this reward
    private int renderTargetItemReward(GuiGraphics graphics, QuestReward reward, TargetItemReward targeted,
                                        int rewardIndex, int x, int y, int maxWidth) {
        Integer slot = rewardIndex >= 0 ? selectedTargetSlots.get(rewardIndex) : null;
        ItemStack chosen = ItemStack.EMPTY;
        if (slot != null && minecraft.player != null && TargetItemReward.isCandidate(targeted, minecraft.player, slot)) {
            chosen = TargetItemReward.stackAt(minecraft.player, slot);
        }

        int pickerIconX = x + SELECTION_ICON_X_OFFSET; // shifted right so the wider border clears the info box's left edge

        // an override always wins over both the picked-item and placeholder states - the item-picker
        // interaction below is unaffected either way, only the icon shown changes
        if (!renderTextureOverride(graphics, reward.textureOverrideId(), pickerIconX - 2, y, false)) {
            boolean showSpellIcon = chosen.isEmpty() && reward instanceof SpellBindReward spellBind
                    && SpellEngineClientCompat.isLoaded() && minecraft.player != null;

            if (!chosen.isEmpty()) {
                graphics.renderItem(chosen, pickerIconX - 2, y);
                if (y >= guiTop + INFO_BOX_Y && y + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                    hoverAreas.add(new HoverArea(pickerIconX - 2, y, 16, 16, Screen.getTooltipFromItem(minecraft, chosen)));
                }
            } else if (showSpellIcon) {
                renderSpellBindIcon(graphics, (SpellBindReward) reward, pickerIconX - 2, y);
                if (minecraft.level != null && y >= guiTop + INFO_BOX_Y && y + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                    hoverAreas.add(spellBindHoverArea((SpellBindReward) reward, pickerIconX - 2, y));
                }
            } else {
                TargetItemReward placeholderSource = targeted;
                if (targeted instanceof OperationBundleReward enhanceReward && rewardIndex >= 0) {
                    enhanceIconBounds.put(rewardIndex, new int[]{pickerIconX - 2, y});
                    placeholderSource = getCurrentEnhanceOperation(rewardIndex, enhanceReward);
                }

                if (placeholderSource == null || !renderTargetItemPlaceholderIcon(graphics, placeholderSource, pickerIconX - 2, y)) {
                    graphics.renderItem(PICKER_PLACEHOLDER_STACK, pickerIconX - 2, y); // signals "click to pick an item"
                }
            }
        }

        // a pool option only gets its border and picker once it's the chosen one
        boolean active = !isPoolOptionKey(rewardIndex) || isPoolOptionSelected(rewardIndex);
        if (active) {
            renderSelectionBorder(graphics, pickerIconX - 2, y);
        }

        // only interactive once the quest is accepted (see isSelectedQuestActive) and at least one
        // valid target exists - no point opening an overlay just to say "nothing valid here"
        boolean hasValidTarget = hasAnyValidCandidate(reward);
        if (active && isSelectedQuestActive() && hasValidTarget
                && y >= guiTop + INFO_BOX_Y && y + 16 <= guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
            pickerOpenAreas.add(new PickerOpenArea(true, rewardIndex,
                    pickerIconX - 2 - SELECTION_INSET, y - SELECTION_INSET, SELECTION_SIZE, SELECTION_SIZE));
        }

        String rewardStr;
        if (reward instanceof SpellBindReward spellBind && SpellEngineClientCompat.isLoaded() && minecraft.player != null) {
            rewardStr = SpellEngineClientCompat.spellBindText(spellBind, minecraft.player).getString();
        } else {
            rewardStr = reward.getDisplayText().getString();
        }
        List<FormattedCharSequence> rewardLines = font.split(Component.literal(rewardStr), maxWidth - 20 - SELECTION_TEXT_X_OFFSET);
        for (int lineIdx = 0; lineIdx < rewardLines.size(); lineIdx++) {
            graphics.drawString(font, rewardLines.get(lineIdx), x + 18 + SELECTION_TEXT_X_OFFSET, y + 4 + (lineIdx * 10), 0x404040, false);
        }
        // border is 22px tall (SELECTION_SIZE) starting SELECTION_INSET above y, so the next row's own
        // border (which overhangs upward by SELECTION_INSET too) would otherwise touch this one exactly
        // at y + SELECTION_SIZE - SELECTION_INSET with zero gap - the +3 pushes past that to a real gap.
        return Math.max(y + 4 + rewardLines.size() * 10 + 4, y + SELECTION_SIZE + 3);
    }

    // whether renderReward draws an icon for this reward vs. bullet+text only - shared source of
    // truth for calculateInfoContentHeight's layout math and the reward-choice-pool border check
    private static boolean rewardHasIcon(QuestReward reward) {
        return reward.textureOverrideId().isPresent()
                || reward.getDisplayItem().isPresent()
                || reward instanceof LootTableReward
                || (reward instanceof StatusEffectReward statusEffectReward && statusEffectReward.getEffect() != null)
                || reward instanceof SkillExperienceReward || reward instanceof SkillLevelReward
                || (reward instanceof LevelZSkillLevelReward && LevelZCompat.isLoaded())
                || reward instanceof SetQuestGroupReward
                || (reward instanceof SpellScrollReward && SpellEngineClientCompat.isLoaded())
                || reward instanceof TargetItemReward
                || reward instanceof OperationBundleReward;
    }

    // lines up over a 16x16 icon at (iconX, iconY); pushes Z like the power-level badge does since
    // it's drawn after graphics.renderItem's own depth-tested geometry
    private void renderSelectionBorder(GuiGraphics graphics, int iconX, int iconY) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        graphics.blit(SELECTION_TEXTURE, iconX - SELECTION_INSET, iconY - SELECTION_INSET,
                0, 0, SELECTION_SIZE, SELECTION_SIZE, SELECTION_SIZE, SELECTION_SIZE);
        graphics.pose().popPose();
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

    // full-panel overlay that replaces the quest info box while the player picks an inventory item
    // for a TargetItemReward or ambiguous BringItemTask (see activePickerRewardIndex/TaskIndex)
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

        int panelX = guiLeft + INFO_BOX_X;
        int panelY = guiTop + INFO_BOX_Y;

        graphics.blit(ITEM_SELECTION_TEXTURE, panelX, panelY, 0, 0,
                ITEM_SELECTION_WIDTH, ITEM_SELECTION_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);

        graphics.drawString(font, Component.translatable("gui.quest_api.pick_item"),
                panelX + PICKER_TITLE_X, panelY + PICKER_TITLE_Y, 0x000000, false);

        Component backLabel = Component.translatable("gui.quest_api.back");
        int backTextX = panelX + PICKER_BACK_TEXT_X;
        int backTextY = panelY + PICKER_BACK_TEXT_Y;
        graphics.drawString(font, backLabel, backTextX, backTextY, 0x000000, false);

        int backAreaX = panelX + PICKER_BACK_ARROW_X;
        int backAreaY = panelY + PICKER_BACK_ARROW_Y;
        int backAreaWidth = backTextX + font.width(backLabel) - backAreaX;
        pickerBackButtonBounds = new int[]{backAreaX, backAreaY, backAreaWidth, PICKER_BACK_ARROW_HEIGHT};

        int gridX = panelX + PICKER_GRID_FRAME_X;
        int gridY = panelY + PICKER_GRID_FRAME_Y;
        pickerGridY = gridY;
        pickerGridVisibleHeight = PICKER_GRID_FRAME_HEIGHT;

        // candidateSlots is never empty here - opening the picker already requires at least one
        // valid item, see hasAnyValidCandidate in mouseClicked's PickerOpenArea handling
        int rows = (candidateSlots.size() + PICKER_GRID_COLUMNS - 1) / PICKER_GRID_COLUMNS;
        int contentHeight = rows * PICKER_GRID_CELL_SIZE;
        maxInfoScroll = Math.max(0, contentHeight - PICKER_GRID_FRAME_HEIGHT);
        infoScrollOffset = Math.max(0, Math.min(infoScrollOffset, maxInfoScroll));

        Integer currentRewardSelection = activePickerRewardIndex != null
                ? selectedTargetSlots.get(activePickerRewardIndex) : null;
        List<Integer> currentBringSelection = activePickerTaskIndex != null
                ? selectedBringItemSlots.getOrDefault(activePickerTaskIndex, List.of()) : List.of();

        graphics.enableScissor(gridX, gridY, gridX + PICKER_GRID_FRAME_WIDTH, gridY + PICKER_GRID_FRAME_HEIGHT);

        int iconOriginX = panelX + PICKER_GRID_ICON_X;
        int iconOriginY = panelY + PICKER_GRID_ICON_Y;

        for (int i = 0; i < candidateSlots.size(); i++) {
            int slot = candidateSlots.get(i);
            int col = i % PICKER_GRID_COLUMNS;
            int row = i / PICKER_GRID_COLUMNS;
            int iconX = iconOriginX + col * PICKER_GRID_CELL_SIZE;
            int iconY = iconOriginY + row * PICKER_GRID_CELL_SIZE - infoScrollOffset;

            if (iconY + 16 < gridY || iconY > gridY + PICKER_GRID_FRAME_HEIGHT) {
                continue;
            }

            ItemStack stack = TargetItemReward.stackAt(minecraft.player, slot);
            graphics.renderItem(stack, iconX, iconY);
            graphics.renderItemDecorations(font, stack, iconX, iconY);

            boolean isSelected = activePickerRewardIndex != null
                    ? slot == (currentRewardSelection != null ? currentRewardSelection : -1)
                    : currentBringSelection.contains(slot);

            if (isSelected) {
                renderSelectionBorder(graphics, iconX, iconY);
            }

            if (mouseX >= iconX - 1 && mouseX < iconX + PICKER_GRID_CELL_SIZE - 1
                    && mouseY >= iconY - 1 && mouseY < iconY + PICKER_GRID_CELL_SIZE - 1) {
                hoverAreas.add(new HoverArea(iconX - 1, iconY - 1, PICKER_GRID_CELL_SIZE, PICKER_GRID_CELL_SIZE,
                        Screen.getTooltipFromItem(minecraft, stack)));
            }

            pickerCandidateAreas.add(new PickerCandidateArea(slot,
                    iconX - 1, iconY - 1, PICKER_GRID_CELL_SIZE));
        }

        graphics.disableScissor();

        if (maxInfoScroll > 0) {
            renderScrollbar(graphics, guiLeft + infoScrollbarX, gridY, INFO_SCROLLBAR_WIDTH, PICKER_GRID_FRAME_HEIGHT,
                    infoScrollOffset, maxInfoScroll);
        }
    }

    // e.g. "minecraft:chests/simple_dungeon" -> "Simple Dungeon Loot Table"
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

    private void renderScrollbar(GuiGraphics graphics, int x, int y, int width, int height, int scrollOffset, int maxScroll) {
        if (maxScroll <= 0) return;

        int trackHeight = height - CommonGuiTextures.SCROLLER_HEIGHT;
        float scrollPercent = (float) scrollOffset / maxScroll;
        int thumbY = y + (int) (scrollPercent * trackHeight);

        graphics.blit(CommonGuiTextures.SCROLLER, x, thumbY, CommonGuiTextures.SCROLLER_U, CommonGuiTextures.SCROLLER_V,
                CommonGuiTextures.SCROLLER_WIDTH, CommonGuiTextures.SCROLLER_HEIGHT,
                CommonGuiTextures.SCROLLER_ATLAS_SIZE, CommonGuiTextures.SCROLLER_ATLAS_SIZE);
    }

    private void renderClaimButton(GuiGraphics graphics, int mouseX, int mouseY) {
        int buttonX = guiLeft + CLAIM_BUTTON_X;
        int buttonY = guiTop + CLAIM_BUTTON_Y;

        claimButtonHovered = mouseX >= buttonX && mouseX < buttonX + CLAIM_BUTTON_WIDTH
                && mouseY >= buttonY && mouseY < buttonY + CLAIM_BUTTON_HEIGHT;

        boolean canClaim = canClaimReward();

        if (canClaim) {
            graphics.blit(TEXTURE, buttonX, buttonY, 0, 222,
                    CLAIM_BUTTON_WIDTH, CLAIM_BUTTON_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
        }

        if (claimButtonHovered && canClaim) {
            graphics.fill(buttonX + 1, buttonY + 1, buttonX + CLAIM_BUTTON_WIDTH - 1,
                    buttonY + CLAIM_BUTTON_HEIGHT - 1, 0x40FFFFFF);
        }

        Component buttonText = Component.translatable("gui.quest_api.claim");
        int textWidth = font.width(buttonText);
        int textX = buttonX + (CLAIM_BUTTON_WIDTH - textWidth) / 2;
        int textY = buttonY + (CLAIM_BUTTON_HEIGHT - 8) / 2;
        int textColor = canClaim ? 0x404040 : 0xFFFFFF;
        graphics.drawString(font, buttonText, textX, textY, textColor, false);
    }

    private void renderTradeButton(GuiGraphics graphics, int mouseX, int mouseY) {
        int buttonX = guiLeft + tradeButtonX;
        int buttonY = guiTop + TRADE_BUTTON_Y;

        tradeButtonHovered = mouseX >= buttonX && mouseX < buttonX + TRADE_BUTTON_SIZE
                && mouseY >= buttonY && mouseY < buttonY + TRADE_BUTTON_SIZE;

        // matches vanilla button styling
        graphics.fill(buttonX, buttonY, buttonX + TRADE_BUTTON_SIZE, buttonY + TRADE_BUTTON_SIZE, 0xFF8B8B8B);
        graphics.fill(buttonX + 1, buttonY + 1, buttonX + TRADE_BUTTON_SIZE - 1, buttonY + TRADE_BUTTON_SIZE - 1, 0xFFC6C6C6);

        if (tradeButtonHovered) {
            graphics.fill(buttonX + 1, buttonY + 1, buttonX + TRADE_BUTTON_SIZE - 1,
                    buttonY + TRADE_BUTTON_SIZE - 1, 0x40FFFFFF);
        }

        Component buttonText = Component.literal("T");
        int textWidth = font.width(buttonText);
        int textX = buttonX + (TRADE_BUTTON_SIZE - textWidth) / 2;
        int textY = buttonY + (TRADE_BUTTON_SIZE - 8) / 2;
        graphics.drawString(font, buttonText, textX, textY, 0x404040, false);
    }

    // Button UV coordinates in the atlas double as their draw offset from the dialog's top-left,
    // since the art is laid out 1:1 with where each piece renders.
    private void renderConfirmDismissDialog(GuiGraphics graphics, int mouseX, int mouseY) {
        // drawString buffers glyphs and only flushes at the very end of the screen's render() -
        // without this, text drawn earlier (e.g. the tasks header's underline) would still render
        // on top of this dialog's blit/fill calls despite being drawn first in code
        graphics.flush();

        graphics.fill(0, 0, width, height, 0x80000000);

        int dialogX = guiLeft + (guiWidth - CONFIRM_DIALOG_WIDTH) / 2;
        int dialogY = guiTop + (GUI_HEIGHT - CONFIRM_DIALOG_HEIGHT) / 2;

        graphics.blit(CONFIRM_DIALOG_TEXTURE, dialogX, dialogY, 0, 0,
                CONFIRM_DIALOG_WIDTH, CONFIRM_DIALOG_HEIGHT,
                CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);

        int yesX = dialogX + CONFIRM_DIALOG_YES_X;
        int noX = dialogX + CONFIRM_DIALOG_NO_X;
        int buttonY = dialogY + CONFIRM_DIALOG_BUTTON_Y;

        confirmDismissConfirmHovered = mouseX >= yesX && mouseX < yesX + CONFIRM_DIALOG_BUTTON_WIDTH
                && mouseY >= buttonY && mouseY < buttonY + CONFIRM_DIALOG_BUTTON_HEIGHT;
        confirmDismissCancelHovered = mouseX >= noX && mouseX < noX + CONFIRM_DIALOG_BUTTON_WIDTH
                && mouseY >= buttonY && mouseY < buttonY + CONFIRM_DIALOG_BUTTON_HEIGHT;

        graphics.blit(CONFIRM_DIALOG_TEXTURE, yesX, buttonY, CONFIRM_DIALOG_YES_X, CONFIRM_DIALOG_BUTTON_Y,
                CONFIRM_DIALOG_BUTTON_WIDTH, CONFIRM_DIALOG_BUTTON_HEIGHT,
                CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);
        graphics.blit(CONFIRM_DIALOG_TEXTURE, noX, buttonY, CONFIRM_DIALOG_NO_X, CONFIRM_DIALOG_BUTTON_Y,
                CONFIRM_DIALOG_BUTTON_WIDTH, CONFIRM_DIALOG_BUTTON_HEIGHT,
                CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);

        if (confirmDismissConfirmHovered) {
            graphics.blit(CONFIRM_DIALOG_TEXTURE, yesX, buttonY, CONFIRM_DIALOG_HOVER_U, CONFIRM_DIALOG_HOVER_V,
                    CONFIRM_DIALOG_BUTTON_WIDTH, CONFIRM_DIALOG_BUTTON_HEIGHT,
                    CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);
        }
        if (confirmDismissCancelHovered) {
            graphics.blit(CONFIRM_DIALOG_TEXTURE, noX, buttonY, CONFIRM_DIALOG_HOVER_U, CONFIRM_DIALOG_HOVER_V,
                    CONFIRM_DIALOG_BUTTON_WIDTH, CONFIRM_DIALOG_BUTTON_HEIGHT,
                    CONFIRM_DIALOG_ATLAS_SIZE, CONFIRM_DIALOG_ATLAS_SIZE);
        }

        Component message = Component.translatable("gui.quest_api.confirm_dismiss_message");
        drawWrappedCenteredText(graphics, message, dialogX + CONFIRM_DIALOG_TEXT_BOX_X,
                dialogY + CONFIRM_DIALOG_TEXT_BOX_Y, CONFIRM_DIALOG_TEXT_BOX_WIDTH,
                CONFIRM_DIALOG_TEXT_BOX_HEIGHT, 0x404040);

        Component confirmText = Component.translatable("gui.quest_api.confirm_dismiss");
        Component cancelText = Component.translatable("gui.quest_api.cancel_dismiss");
        graphics.drawString(font, confirmText,
                yesX + (CONFIRM_DIALOG_BUTTON_WIDTH - font.width(confirmText)) / 2,
                buttonY + (CONFIRM_DIALOG_BUTTON_HEIGHT - 8) / 2, 0x404040, false);
        graphics.drawString(font, cancelText,
                noX + (CONFIRM_DIALOG_BUTTON_WIDTH - font.width(cancelText)) / 2,
                buttonY + (CONFIRM_DIALOG_BUTTON_HEIGHT - 8) / 2, 0x404040, false);
    }

    // left-aligned wrap for a single task-list status line - returns the y to continue at, mirrored
    // by wrappedLineHeight for calculateInfoContentHeight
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

    // wraps text to boxWidth and centers the resulting block both ways within the box, so
    // translations longer or shorter than English still land centered instead of overflowing.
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

    // whether the player has actually accepted the selected quest - needed both to claim rewards and
    // to use the item-picker overlay, since picking a target item before accepting doesn't mean anything
    private boolean isSelectedQuestActive() {
        if (selectedQuest == null) return false;
        return questComponent.getActiveQuest(playerId)
                .map(data -> data.questId().equals(selectedQuest.id()))
                .orElse(false);
    }

    // true for a quest whose sole task is quest_line_choice - the root of a quest line, which never
    // goes through the normal accept/entityProgress pipeline (see QuestLineChoiceTask's javadoc)
    private static boolean isLineRootQuest(Quest quest) {
        return quest.tasks().size() == 1 && quest.tasks().get(0) instanceof QuestLineChoiceTask;
    }

    // the three states a quest_line_choice root's task row can be in - drives both
    // renderQuestInfo/calculateInfoContentHeight's branching for that row
    private enum LineRowState { NOT_ACCEPTED, PICKABLE, RESOLVED }

    // always called with a task belonging to selectedQuest, so selectedQuest.id() is the right root
    // to check acceptedRoots against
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

        // every TargetItemReward has to resolve to exactly one valid item, picked manually or the only
        // candidate available (see resolveTargetSlot). BringItemTask doesn't need this - unresolved just
        // falls back to greedy slot-order consumption.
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

    // Pool options share the reward-key space with flat rewards, offset so they never collide.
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

    // a picker option with nothing valid in the inventory can't be chosen, the claim would never go through
    private boolean isPickerOptionLocked(QuestReward option) {
        TargetItemReward targeted = TargetItemReward.picker(option);
        return targeted != null && !targeted.targetOptional() && !hasAnyValidCandidate(option);
    }

    // the slot a TargetItemReward gets claimed against: the manual pick if there is one, else the
    // sole valid candidate if exactly one exists, else -1 (ambiguous or none - player has to pick)
    private int resolveTargetSlot(int rewardIndex, TargetItemReward targeted) {
        Integer manual = selectedTargetSlots.get(rewardIndex);
        if (manual != null) return manual;
        if (minecraft.player == null || minecraft.level == null) return -1;

        int found = -1;
        for (int slot = 0; slot < TargetItemReward.slotCount(minecraft.player); slot++) {
            if (TargetItemReward.isCandidate(targeted, minecraft.player, slot)) {
                if (found != -1) return -1; // more than one candidate - must pick manually
                found = slot;
            }
        }
        return found;
    }

    // pick == 1 behaves like radio buttons (replaces selection); otherwise clicks beyond the
    // pick count are ignored until a slot is freed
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

        // switching options drops the item picked for the ones no longer chosen
        for (int i = 0; i < pool.options().size(); i++) {
            if (!selected.contains(i)) selectedTargetSlots.remove(poolOptionKey(poolIndex, i));
        }

        // more than one candidate means the player has to pick, so open the picker right away
        TargetItemReward targeted = TargetItemReward.picker(option);
        if (added && targeted != null && isSelectedQuestActive()
                && resolveTargetSlot(poolOptionKey(poolIndex, optionIndex), targeted) < 0 && hasAnyValidCandidate(option)) {
            activePickerRewardIndex = poolOptionKey(poolIndex, optionIndex);
            descriptionScrollOffset = infoScrollOffset;
            infoScrollOffset = 0;
        }
    }

    // manually pre-wrapped rather than handed to renderTooltip directly - NeoForge's tooltip gathering
    // only wraps a long unsplit line when it's too wide to fit on either side of the cursor, so a
    // merely-long line (several detailed-info entries, say) can render as one oversized line that
    // runs off-screen instead of wrapping, silently losing the rest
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

    // Custom-drawn instead of going through vanilla's tooltip pipeline, since rendering a live entity
    // (or a spell icon) inline requires a custom ClientTooltipComponent, and wiring one in means
    // mixing into ClientTooltipComponent.create's hardcoded dispatch - this sidesteps that entirely by
    // drawing its own small box, styled like vanilla's own tooltip but not pixel-identical to it.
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

    // same styled box as renderIconTooltip, but with a row of every spell icon in the pool -
    // spell_pool_complete needs all of them bound, not just one, unlike spell_bind/spell_cast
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

    // rotates through every matching entity type for a tag/multi-id EntityKillTask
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

    // same rotation idea as getDisplayEntityForTask, but for a spell_pool filter's spells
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

    // spell_bind/spell_pool_complete's task text - same rotating representative-spell idea as
    // getDisplaySpellForPool, just already turned into a display name; null if unresolvable
    private String spellNames(java.util.List<ResourceLocation> spellIds) {
        return spellIds.stream()
                .map(id -> SpellEngineClientCompat.spellName(id, minecraft.player))
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private String resolvedPoolSpellName(int taskIndex, ResourceLocation poolId) {
        ResourceLocation currentSpell = getDisplaySpellForPool(taskIndex, poolId);
        return currentSpell != null ? SpellEngineClientCompat.spellName(currentSpell, minecraft.player) : null;
    }

    // spell id/pool/school filter lines shared by entity_kill/deal_damage_amount/do_healing_amount -
    // keyPrefix picks the task-appropriate wording ("killed with"/"damage must be dealt"/"healed with"),
    // resolved to actual spell/school names via SpellEngineClientCompat when it's loaded, else the raw id/tag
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

    // builds a hoverArea previewing whatever a spell filter selects: the pool's full spell list plus
    // its book icon if it names a pool, every named spell's own icon if it names ids, or the generic
    // school icon as a last resort - falls back to a plain (icon-less) hoverArea if unresolvable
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

    // same rotation idea as getDisplaySpellForPool, but for apply_status_effect's effect_ids list -
    // effect_id (or a single-entry effect_ids) is just that one effect, no rotation needed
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

    // returns false without rendering when no override is set, so callers fall through to that
    // type's own icon logic - see QuestTask.textureOverrideId for the override-priority contract
    private boolean renderTextureOverride(GuiGraphics graphics, Optional<ResourceLocation> override, int x, int y, boolean complete) {
        if (override.isEmpty()) return false;
        graphics.blit(override.get(), x, y, 0, 0, 16, 16, 16, 16);
        if (complete) renderCompletionBadge(graphics, x, y);
        return true;
    }

    // Z-translated to 200 like the power-level badge, since GUI icons depth-test and a plain blit() would render behind it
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
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            // Modal while the confirm-dismiss overlay is open - takes priority over the item-picker modal
            // below too, since the checkbox that opened it is only reachable when the picker isn't open.
            if (confirmDismissOpen) {
                int dialogX = guiLeft + (guiWidth - CONFIRM_DIALOG_WIDTH) / 2;
                int dialogY = guiTop + (GUI_HEIGHT - CONFIRM_DIALOG_HEIGHT) / 2;
                int buttonY = dialogY + CONFIRM_DIALOG_BUTTON_Y;
                int confirmX = dialogX + CONFIRM_DIALOG_YES_X;
                int cancelX = dialogX + CONFIRM_DIALOG_NO_X;

                if (mouseX >= confirmX && mouseX < confirmX + CONFIRM_DIALOG_BUTTON_WIDTH
                        && mouseY >= buttonY && mouseY < buttonY + CONFIRM_DIALOG_BUTTON_HEIGHT) {
                    confirmDismissOpen = false;
                    if (confirmDismissAction != null) {
                        confirmDismissAction.run();
                    }
                    return true;
                }
                if (mouseX >= cancelX && mouseX < cancelX + CONFIRM_DIALOG_BUTTON_WIDTH
                        && mouseY >= buttonY && mouseY < buttonY + CONFIRM_DIALOG_BUTTON_HEIGHT) {
                    confirmDismissOpen = false;
                    return true;
                }
                return true; // swallow clicks elsewhere while the dialog is open
            }

            // Modal while the item-picker overlay is open - only picker clicks are handled, so a
            // stale reward-choice/quest-switch/claim click can't slip through mid-pick.
            if (activePickerRewardIndex != null || activePickerTaskIndex != null) {
                if (pickerBackButtonBounds != null) {
                    int[] b = pickerBackButtonBounds;
                    if (mouseX >= b[0] && mouseX < b[0] + b[2] && mouseY >= b[1] && mouseY < b[1] + b[3]) {
                        activePickerRewardIndex = null;
                        activePickerTaskIndex = null;
                        infoScrollOffset = descriptionScrollOffset;
                        return true;
                    }
                }
                for (PickerCandidateArea area : pickerCandidateAreas) {
                    if (area.contains((int) mouseX, (int) mouseY)) {
                        if (activePickerRewardIndex != null) {
                            // single-select - picking a target item closes the overlay
                            selectedTargetSlots.put(activePickerRewardIndex, area.inventorySlot());
                            activePickerRewardIndex = null;
                            infoScrollOffset = descriptionScrollOffset;
                        } else {
                            // multi-select (a BringItemTask can need more than one stack) - stays
                            // open until the player hits Back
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

                // Picker grid scrollbar - reuses infoScrollOffset/maxInfoScroll/isDraggingInfoScrollbar,
                // since the picker and the normal info content are never shown at the same time.
                if (maxInfoScroll > 0) {
                    int scrollX = guiLeft + infoScrollbarX;
                    if (mouseX >= scrollX && mouseX < scrollX + INFO_SCROLLBAR_WIDTH
                            && mouseY >= guiTop + INFO_BOX_Y && mouseY < guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
                        isDraggingInfoScrollbar = true;
                        dragTrackY = pickerGridY;
                        dragTrackHeight = pickerGridVisibleHeight;
                        updateInfoScrollFromMouse(mouseY, dragTrackY, dragTrackHeight);
                        return true;
                    }
                }

                return true; // swallow clicks elsewhere in the overlay
            }

            for (int i = 0; i < VISIBLE_QUESTS; i++) {
                int questIndex = questScrollOffset + i;
                if (questIndex >= availableQuests.size()) continue;

                int slotY = guiTop + QUEST_LIST_Y + (i * CHECKBOX_SIZE);
                int checkboxX = guiLeft + QUEST_LIST_X;

                if (mouseX >= checkboxX && mouseX < checkboxX + CHECKBOX_SIZE
                        && mouseY >= slotY && mouseY < slotY + CHECKBOX_SIZE) {

                    // require the quest to already be open (selected) before its checkbox can
                    // accept/dismiss it - first click just opens it, same as clicking the title box
                    if (questIndex != selectedQuestIndex) {
                        selectedQuestIndex = questIndex;
                        selectedQuest = availableQuests.get(questIndex);
                        infoScrollOffset = 0;
                        return true;
                    }

                    Quest quest = availableQuests.get(questIndex);
                    if (isQuestLocked(quest) || isQuestNotOffered(quest)) {
                        return true;
                    }
                    boolean isCompleted = isFinished(quest);

                    if (!isCompleted) {
                        if (isLineRootQuest(quest)) {
                            // Requires the same accept step as any other quest before its line picker
                            // becomes usable. Once accepted-and-not-yet-claimed, re-clicking opens the
                            // same confirm-dismiss dialog a line's own icon uses, un-accepting the whole
                            // root. Once claimed, there's nothing left to dismiss.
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
                    return true;
                }

                int nameBoxX = guiLeft + 28;
                if (mouseX >= nameBoxX && mouseX < nameBoxX + questBoxWidth
                        && mouseY >= slotY && mouseY < slotY + QUEST_BOX_HEIGHT) {
                    selectedQuestIndex = questIndex;
                    selectedQuest = availableQuests.get(questIndex);
                    infoScrollOffset = 0;
                    return true;
                }
            }

            // checked before choiceAreas: a chosen picker option's icon sits inside its choice row
            if (handlePickerOpenClick(mouseX, mouseY)) return true;

            for (ChoiceArea area : choiceAreas) {
                if (area.contains((int) mouseX, (int) mouseY)) {
                    toggleRewardChoice(area.poolIndex(), area.optionIndex());
                    return true;
                }
            }

            for (LineOptionArea area : lineOptionAreas) {
                if (area.contains((int) mouseX, (int) mouseY) && selectedQuest != null) {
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


            int buttonX = guiLeft + CLAIM_BUTTON_X;
            int buttonY = guiTop + CLAIM_BUTTON_Y;
            if (mouseX >= buttonX && mouseX < buttonX + CLAIM_BUTTON_WIDTH
                    && mouseY >= buttonY && mouseY < buttonY + CLAIM_BUTTON_HEIGHT) {
                if (canClaimReward()) {
                    sendClaimPacket();
                    return true;
                }
            }

            if (openedFromMerchant) {
                int tradeX = guiLeft + tradeButtonX;
                int tradeY = guiTop + TRADE_BUTTON_Y;
                if (mouseX >= tradeX && mouseX < tradeX + TRADE_BUTTON_SIZE
                        && mouseY >= tradeY && mouseY < tradeY + TRADE_BUTTON_SIZE) {
                    ClientPacketSender.sendRequestMerchantMenu(entityId);
                    return true;
                }
            }

            if (availableQuests.size() > VISIBLE_QUESTS) {
                int scrollX = guiLeft + questScrollbarX;
                int scrollY = guiTop + QUEST_SCROLLBAR_Y;
                if (mouseX >= scrollX && mouseX < scrollX + QUEST_SCROLLBAR_WIDTH
                        && mouseY >= scrollY && mouseY < scrollY + QUEST_SCROLLBAR_HEIGHT) {
                    isDraggingQuestScrollbar = true;
                    updateQuestScrollFromMouse(mouseY);
                    return true;
                }
            }

            if (maxInfoScroll > 0) {
                int scrollX = guiLeft + infoScrollbarX;
                int scrollY = guiTop + INFO_SCROLLBAR_Y;
                if (mouseX >= scrollX && mouseX < scrollX + INFO_SCROLLBAR_WIDTH
                        && mouseY >= scrollY && mouseY < scrollY + INFO_SCROLLBAR_HEIGHT) {
                    isDraggingInfoScrollbar = true;
                    dragTrackY = scrollY;
                    dragTrackHeight = INFO_SCROLLBAR_HEIGHT;
                    updateInfoScrollFromMouse(mouseY, dragTrackY, dragTrackHeight);
                    return true;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            isDraggingQuestScrollbar = false;
            isDraggingInfoScrollbar = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && !confirmDismissOpen) {
            if (isDraggingQuestScrollbar) {
                updateQuestScrollFromMouse(mouseY);
                return true;
            }
            if (isDraggingInfoScrollbar) {
                updateInfoScrollFromMouse(mouseY, dragTrackY, dragTrackHeight);
                return true;
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private void updateQuestScrollFromMouse(double mouseY) {
        int maxScroll = Math.max(0, availableQuests.size() - VISIBLE_QUESTS);
        if (maxScroll <= 0) return;

        int scrollY = guiTop + QUEST_SCROLLBAR_Y;
        int trackHeight = QUEST_SCROLLBAR_HEIGHT - CommonGuiTextures.SCROLLER_HEIGHT;

        float percent = (float) (mouseY - scrollY - CommonGuiTextures.SCROLLER_HEIGHT / 2) / trackHeight;
        percent = Math.max(0, Math.min(1, percent));

        questScrollOffset = Math.round(percent * maxScroll);
    }

    // trackY/trackHeight: either INFO_SCROLLBAR_Y/HEIGHT for the normal info content, or the picker
    // grid's own bounds when reused for the item-picker overlay - safe to share since the two never show at once
    private void updateInfoScrollFromMouse(double mouseY, int trackY, int trackHeight) {
        if (maxInfoScroll <= 0) return;

        int scrollY = trackY;
        int trackHeightPx = trackHeight - CommonGuiTextures.SCROLLER_HEIGHT;

        float percent = (float) (mouseY - scrollY - CommonGuiTextures.SCROLLER_HEIGHT / 2) / trackHeightPx;
        percent = Math.max(0, Math.min(1, percent));

        infoScrollOffset = Math.round(percent * maxInfoScroll);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (confirmDismissOpen) {
            return true; // modal - swallow scrolling over whatever's behind the dialog
        }

        if (mouseX >= guiLeft + QUEST_LIST_X && mouseX < guiLeft + QUEST_LIST_X + questBoxWidth + CHECKBOX_SIZE + 20
                && mouseY >= guiTop + QUEST_LIST_Y && mouseY < guiTop + QUEST_LIST_Y + (VISIBLE_QUESTS * CHECKBOX_SIZE)) {
            int maxScroll = Math.max(0, availableQuests.size() - VISIBLE_QUESTS);
            questScrollOffset -= (int) scrollY;
            questScrollOffset = Math.max(0, Math.min(questScrollOffset, maxScroll));
            return true;
        }

        if (mouseX >= guiLeft + INFO_BOX_X && mouseX < guiLeft + INFO_BOX_X + infoBoxWidth
                && mouseY >= guiTop + INFO_BOX_Y && mouseY < guiTop + INFO_BOX_Y + INFO_BOX_HEIGHT) {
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

            // nothing to pick from inventory - don't open the picker or mark this a chosen
            // choice_group alternative, since there'd be no valid slot to choose there anyway
            if (area.isReward()) {
                if (!isValidRewardKey(area.index()) || !hasAnyValidCandidate(rewardForKey(area.index()))) {
                    return true;
                }
                activePickerRewardIndex = area.index();
            } else {
                if (area.index() >= selectedQuest.tasks().size()
                        || !hasAnyValidCandidate(selectedQuest.tasks().get(area.index()))) {
                    return true;
                }
                activePickerTaskIndex = area.index();
                selectedQuest.tasks().get(area.index()).choiceGroup()
                        .ifPresent(groupId -> selectedChoiceGroupTask.put(groupId, area.index()));
            }
            descriptionScrollOffset = infoScrollOffset;
            infoScrollOffset = 0; // fresh picker context - don't inherit a stale scroll position
            return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
