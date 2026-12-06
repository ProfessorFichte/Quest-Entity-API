package com.qeapi.block;

import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.component.EntityQuestComponent;
import com.qeapi.data.BlockQuestAssignment;
import com.qeapi.data.BlockQuestAssignmentManager;
import com.qeapi.registry.QEDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Block-world equivalent of an entity carrying an EntityQuestComponent - the component has no
// entity-specific fields (see its own javadoc), so it's reused verbatim here, just persisted as
// normal BlockEntity NBT instead of through the entity attachment API.
public class QuestBlockEntity extends BlockEntity {

    private static final String NBT_KEY = "quest_api_component";

    private EntityQuestComponent questComponent;

    // 0 = unassigned; real ids are negative, see QuestBlockGiverRegistry. Not persisted - reassigned
    // lazily whenever a player next interacts with this block after a reload/restart.
    private int giverId = 0;

    public QuestBlockEntity(BlockPos pos, BlockState state) {
        super(QuestBlockEntities.QUEST_BLOCK_ENTITY, pos, state);
    }

    public EntityQuestComponent getQuestComponent() {
        return questComponent;
    }

    public void setQuestComponent(EntityQuestComponent component) {
        this.questComponent = component;
        setChanged();
    }

    // Component on the placement ItemStack wins outright; otherwise falls back to whatever
    // block_quest_assignment matches this block's registry id, picking randomly among several.
    public void assignPoolFromPlacement(ItemStack stack) {
        ResourceLocation componentPool = stack.get(QEDataComponents.QUEST_POOL);
        if (componentPool != null) {
            this.questComponent = EntityQuestComponent.create(componentPool);
            setChanged();
            return;
        }

        if (level == null) {
            return;
        }

        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock());
        List<BlockQuestAssignment> assignments = BlockQuestAssignmentManager.getAssignmentsForBlock(blockId);
        if (assignments.isEmpty()) {
            return;
        }

        BlockQuestAssignment assignment = assignments.size() == 1
                ? assignments.get(0)
                : assignments.get(level.getRandom().nextInt(assignments.size()));
        String poolRef = assignment.pickQuestPool(level.getRandom());

        this.questComponent = EntityQuestComponent.create(ResourceLocation.parse(poolRef),
                assignment.acceptQuestSoundOverride(), assignment.finishQuestSoundOverride(),
                Optional.empty(), Optional.empty(), Optional.empty(), assignment.markerTextureOverride(), assignment.poolBehavior());
        setChanged();
    }

    // Deterministic so PlayerQuestData (keyed by giver UUID) stays consistent across the throwaway
    // proxy entities created per packet - see createGiverProxy.
    public UUID getGiverUuid() {
        String dimension = level != null ? level.dimension().location().toString() : "unknown";
        String key = "quest_api:block:" + dimension + ":" + worldPosition.asLong();
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    public int getGiverId() {
        if (giverId == 0 && level instanceof ServerLevel serverLevel) {
            giverId = QuestBlockGiverRegistry.assign(GlobalPos.of(serverLevel.dimension(), worldPosition));
        }
        return giverId;
    }

    // A throwaway Marker, never added to the level, that carries this block's component through the
    // existing entity-shaped QuestEntityAccess/network-handler pipeline for the duration of one
    // packet - see QuestBlockGiverAccess. Reward-granting code that positions effects/drops off the
    // "entity" ends up using this block's own position, which is the desired behavior anyway.
    public Entity createGiverProxy() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        Entity proxy = new Marker(EntityType.MARKER, serverLevel);
        proxy.setUUID(getGiverUuid());
        proxy.moveTo(Vec3.atCenterOf(worldPosition));
        if (questComponent != null) {
            QuestEntityAccess.setEntityQuestComponent(proxy, questComponent);
        }
        return proxy;
    }

    public void flushGiverProxy(Entity proxy) {
        if (proxy == null) {
            return;
        }
        EntityQuestComponent updated = QuestEntityAccess.getEntityQuestComponent(proxy);
        if (updated != null) {
            this.questComponent = updated;
            setChanged();
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (giverId != 0) {
            QuestBlockGiverRegistry.release(giverId);
            giverId = 0;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (questComponent != null) {
            EntityQuestComponent.CODEC.encodeStart(NbtOps.INSTANCE, questComponent)
                    .resultOrPartial(error -> QuestAPI.LOGGER.warn("Failed to save quest block component: {}", error))
                    .ifPresent(encoded -> tag.put(NBT_KEY, encoded));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(NBT_KEY)) {
            EntityQuestComponent.CODEC.parse(NbtOps.INSTANCE, tag.get(NBT_KEY))
                    .resultOrPartial(error -> QuestAPI.LOGGER.warn("Failed to load quest block component: {}", error))
                    .ifPresent(component -> this.questComponent = component);
        }
    }
}
