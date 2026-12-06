package com.qeapi.event;

import com.qeapi.QuestAPI;
import com.qeapi.api.QuestEntityAccess;
import com.qeapi.component.PlayerQuestData;
import com.qeapi.data.PlacedStructureData;
import com.qeapi.data.PlacedStructureData.Placed;
import com.qeapi.data.QuestManager;
import com.qeapi.quest.Quest;
import com.qeapi.quest.QuestProgress;
import com.qeapi.quest.task.FindStructureTask;
import com.qeapi.quest.task.QuestTask;
import com.qeapi.util.StructureDistanceUtil;
import com.qeapi.util.StructureMapUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

// find_structure's place_structure: builds the structure near the quest giver when none is close enough.
// Chunks are loaded through a ticket and the build waits for them, so nothing here generates terrain on the server thread.
public final class QuestStructurePlacer {

    private QuestStructurePlacer() {}

    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("quest_api_place_structure", Comparator.comparingLong(ChunkPos::toLong), 600);

    private static final int PLACE_RADIUS = 2;
    private static final int LOAD_RADIUS = PLACE_RADIUS + 1;
    private static final int MAX_ATTEMPTS = 10;
    private static final int RELAXED_ATTEMPTS = MAX_ATTEMPTS - 3;
    private static final int MAX_WAIT_SECONDS = 20;
    private static final int CANDIDATE_SAMPLES = 48;
    private static final int MIN_DISTANCE = 48;
    private static final int MAX_TEMPLATE_SIZE = 48;
    private static final int MAX_SLOPE = 6;
    private static final int REACHED_MARGIN = 6;
    // a chunk players have spent more than three minutes around is treated as somebody's build
    private static final long MAX_INHABITED_TICKS = 3600;

    private record SiteKey(ResourceKey<Level> dimension, ResourceLocation structureId, long originChunk) {}

    private static final class Pending {
        final SiteKey key;
        final BlockPos origin;
        final FindStructureTask.PlaceStructure config;
        final List<Consumer<Optional<Placed>>> callbacks = new ArrayList<>();
        ChunkPos candidate;
        int attempts;
        int waited;

        Pending(SiteKey key, BlockPos origin, FindStructureTask.PlaceStructure config) {
            this.key = key;
            this.origin = origin;
            this.config = config;
        }
    }

    private static final Map<SiteKey, Pending> PENDING = new HashMap<>();
    private static final Set<SiteKey> FAILED = new HashSet<>();

    public static void reset() {
        PENDING.clear();
        FAILED.clear();
    }

    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            scanPlayer(server, player);
        }
        for (Pending pending : new ArrayList<>(PENDING.values())) {
            advance(server, pending);
        }
    }

    public static void request(ServerLevel level, BlockPos origin, ResourceLocation structureId,
                               FindStructureTask.PlaceStructure config, Consumer<Optional<Placed>> callback) {
        SiteKey key = new SiteKey(level.dimension(), structureId, new ChunkPos(origin).toLong());
        FAILED.remove(key);
        PENDING.computeIfAbsent(key, k -> new Pending(k, origin, config)).callbacks.add(callback);
    }

    private static void scanPlayer(MinecraftServer server, ServerPlayer player) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData.isEmpty()) return;

        for (Map.Entry<UUID, QuestProgress> entry : new ArrayList<>(playerData.getAllProgress().entrySet())) {
            QuestProgress progress = entry.getValue();
            Optional<Quest> questOpt = QuestManager.getQuest(progress.getQuestId());
            if (questOpt.isEmpty()) continue;
            Quest quest = questOpt.get();

            for (int i = 0; i < quest.tasks().size(); i++) {
                QuestTask task = quest.tasks().get(i);
                if (!(task instanceof FindStructureTask findTask) || !findTask.placesStructure()) continue;
                if (progress.getTaskProgress(i) >= 1) continue;
                if (handleTask(server, player, entry.getKey(), quest, progress, i, findTask)) return;
            }
        }
    }

    // true once the quest's state changed, the caller then stops and picks up again next second
    private static boolean handleTask(MinecraftServer server, ServerPlayer player, UUID giverUuid, Quest quest,
                                      QuestProgress progress, int taskIndex, FindStructureTask findTask) {
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        Optional<PlayerQuestData.QuestGiverLocation> location = playerData.getEntityLocation(giverUuid);
        if (location.isEmpty()) return false;

        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, location.get().dimension()));
        if (level == null) return false;

        BlockPos origin = location.get().pos();
        FindStructureTask.PlaceStructure config = findTask.placeStructure().orElseThrow();
        ResourceLocation structureId = findTask.structureId();
        String mapKey = quest.id() + "#" + taskIndex;

        Optional<Placed> placed = PlacedStructureData.get(level).nearest(structureId, origin, config.blockDistance() * 2 + 64);
        if (placed.isPresent()) {
            grantMap(player, findTask, mapKey, level, placed.get().center());
            if (player.level() == level && placed.get().contains(player.blockPosition(), REACHED_MARGIN)
                    && quest.isTaskUnlocked(progress, taskIndex)
                    && findTask.matchesPowerLevel(level, player.blockPosition())) {
                QuestEventHandler.completeFindStructureTask(player, giverUuid, taskIndex);
                return true;
            }
            return false;
        }

        SiteKey key = new SiteKey(level.dimension(), structureId, new ChunkPos(origin).toLong());
        boolean failed = FAILED.contains(key);

        if (isRegisteredStructure(level, structureId)) {
            int reach = failed ? findTask.filters().maxDistance() : config.blockDistance();
            Optional<BlockPos> natural = StructureDistanceUtil.findNearestStructure(level, origin, structureId, reach);
            if (natural.isPresent()) {
                grantMap(player, findTask, mapKey, level, natural.get());
                return false;
            }
        }

        if (failed) {
            // the quest gets cancelled, so accepting it again retries the placement
            FAILED.remove(key);
            cancelQuest(player, giverUuid, level);
            return true;
        }

        PENDING.computeIfAbsent(key, k -> new Pending(k, origin, config));
        return false;
    }

    private static boolean isRegisteredStructure(ServerLevel level, ResourceLocation structureId) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).containsKey(structureId);
    }

    private static void grantMap(ServerPlayer player, FindStructureTask findTask, String mapKey, ServerLevel level, BlockPos target) {
        if (!findTask.providesMap()) return;
        PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
        if (playerData.hasMapBeenGranted(mapKey)) return;

        ItemStack map = StructureMapUtil.buildMapStack(level, target);
        if (!player.getInventory().add(map)) {
            player.drop(map, false);
        }
        playerData.markMapGranted(mapKey);
        QuestEntityAccess.setPlayerData(player, playerData);
    }

    private static void cancelQuest(ServerPlayer player, UUID giverUuid, ServerLevel level) {
        Entity giver = level.getEntity(giverUuid);
        if (giver == null || !QuestEntityAccess.dismissQuest(player, giver)) {
            PlayerQuestData playerData = QuestEntityAccess.getPlayerData(player);
            com.qeapi.event.QuestEventHandler.endQuest(player, playerData, giverUuid);
            QuestEntityAccess.setPlayerData(player, playerData);
        }
        player.sendSystemMessage(Component.translatable("message.quest_api.structure_placement_failed")
                .withStyle(ChatFormatting.RED));
    }

    private static void advance(MinecraftServer server, Pending pending) {
        ServerLevel level = server.getLevel(pending.key.dimension());
        if (level == null) {
            finish(pending, Optional.empty());
            return;
        }

        if (pending.candidate == null) {
            pending.candidate = pickCandidate(level, pending);
            pending.waited = 0;
            level.getChunkSource().addRegionTicket(TICKET, pending.candidate, LOAD_RADIUS, pending.candidate);
            return;
        }

        if (!isAreaLoaded(level, pending.candidate)) {
            if (++pending.waited > MAX_WAIT_SECONDS) retry(pending);
            return;
        }

        Optional<Placed> placed = tryPlace(level, pending);
        if (placed.isPresent()) {
            PlacedStructureData.get(level).add(placed.get());
            QuestAPI.LOGGER.debug("place_structure: {} near {}", placed.get(), pending.origin);
            finish(pending, placed);
        } else if (PENDING.containsKey(pending.key)) {
            retry(pending);
        }
    }

    private static void retry(Pending pending) {
        pending.candidate = null;
        if (++pending.attempts >= MAX_ATTEMPTS) {
            QuestAPI.LOGGER.warn("place_structure: found no spot for {} around {} after {} attempts",
                    pending.key.structureId(), pending.origin, MAX_ATTEMPTS);
            finish(pending, Optional.empty());
        }
    }

    private static void giveUp(Pending pending, String reason) {
        QuestAPI.LOGGER.warn("place_structure: {} can't be placed - {}", pending.key.structureId(), reason);
        finish(pending, Optional.empty());
    }

    private static void finish(Pending pending, Optional<Placed> result) {
        PENDING.remove(pending.key);
        if (result.isEmpty()) FAILED.add(pending.key);
        pending.callbacks.forEach(callback -> callback.accept(result));
    }

    // biomes come from the noise sampler, so candidates are judged without loading a single chunk
    private static ChunkPos pickCandidate(ServerLevel level, Pending pending) {
        RandomSource random = level.random;
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(pending.key.structureId());
        double spread = Math.min(0.6, 0.15 + 0.08 * pending.attempts);
        BlockPos fallback = null;

        for (int i = 0; i < CANDIDATE_SAMPLES; i++) {
            double distance = Math.max(MIN_DISTANCE, pending.config.blockDistance() * (1.0 + (random.nextDouble() * 2 - 1) * spread));
            double angle = random.nextDouble() * Math.PI * 2;
            BlockPos pos = new BlockPos(
                    pending.origin.getX() + (int) Math.round(Math.cos(angle) * distance),
                    level.getSeaLevel(),
                    pending.origin.getZ() + (int) Math.round(Math.sin(angle) * distance));
            if (!level.getWorldBorder().isWithinBounds(pos)) continue;
            if (fallback == null) fallback = pos;

            Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(
                    QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()), sampler);
            boolean fits = structure != null
                    ? structure.biomes().contains(biome)
                    : !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER);
            if (fits) return new ChunkPos(pos);
        }
        return new ChunkPos(fallback != null ? fallback : pending.origin);
    }

    private static boolean isAreaLoaded(ServerLevel level, ChunkPos center) {
        for (int x = center.x - PLACE_RADIUS; x <= center.x + PLACE_RADIUS; x++) {
            for (int z = center.z - PLACE_RADIUS; z <= center.z + PLACE_RADIUS; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }

    private static Optional<Placed> tryPlace(ServerLevel level, Pending pending) {
        ChunkPos center = pending.candidate;
        for (int x = center.x - PLACE_RADIUS; x <= center.x + PLACE_RADIUS; x++) {
            for (int z = center.z - PLACE_RADIUS; z <= center.z + PLACE_RADIUS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null || chunk.getInhabitedTime() > MAX_INHABITED_TICKS) return Optional.empty();
                if (chunk.getAllReferences().values().stream().anyMatch(references -> !references.isEmpty())) return Optional.empty();
            }
        }

        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(pending.key.structureId());
        return structure != null ? placeStructure(level, pending, structure) : placeTemplate(level, pending);
    }

    private static Optional<Placed> placeStructure(ServerLevel level, Pending pending, Structure structure) {
        ChunkPos center = pending.candidate;
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        boolean anyBiome = pending.attempts >= RELAXED_ATTEMPTS;

        StructureStart start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(),
                level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(), center, 0, level,
                biome -> anyBiome || structure.biomes().contains(biome));
        if (!start.isValid()) return Optional.empty();

        if (start.getPieces().size() > pending.config.maxPieces()) {
            giveUp(pending, "it has " + start.getPieces().size() + " pieces, max_pieces is " + pending.config.maxPieces());
            return Optional.empty();
        }

        BoundingBox box = start.getBoundingBox();
        ChunkPos min = new ChunkPos(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minZ()));
        ChunkPos max = new ChunkPos(SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxZ()));
        if (min.x < center.x - PLACE_RADIUS || max.x > center.x + PLACE_RADIUS
                || min.z < center.z - PLACE_RADIUS || max.z > center.z + PLACE_RADIUS) {
            giveUp(pending, "it is larger than " + (PLACE_RADIUS * 2 + 1) + " chunks");
            return Optional.empty();
        }

        ChunkPos.rangeClosed(min, max).forEach(chunkPos -> start.placeInChunk(level, level.structureManager(), generator,
                level.getRandom(), new BoundingBox(chunkPos.getMinBlockX(), level.getMinBuildHeight(), chunkPos.getMinBlockZ(),
                        chunkPos.getMaxBlockX(), level.getMaxBuildHeight(), chunkPos.getMaxBlockZ()), chunkPos));

        // registered like a generated one, so in_structure filters and the normal find_structure check see it too
        level.getChunk(center.x, center.z).setStartForStructure(structure, start);
        ChunkPos.rangeClosed(min, max).forEach(chunkPos ->
                level.getChunk(chunkPos.x, chunkPos.z).addReferenceForStructure(structure, center.toLong()));

        return Optional.of(new Placed(pending.key.structureId(),
                new BlockPos(box.minX(), box.minY(), box.minZ()), new BlockPos(box.maxX(), box.maxY(), box.maxZ())));
    }

    private static Optional<Placed> placeTemplate(ServerLevel level, Pending pending) {
        Optional<StructureTemplate> templateOpt = level.getStructureManager().get(pending.key.structureId());
        if (templateOpt.isEmpty()) {
            giveUp(pending, "there is no structure and no template file with that id");
            return Optional.empty();
        }

        StructureTemplate template = templateOpt.get();
        Vec3i size = template.getSize();
        if (size.getX() > MAX_TEMPLATE_SIZE || size.getZ() > MAX_TEMPLATE_SIZE) {
            giveUp(pending, "the template is larger than " + MAX_TEMPLATE_SIZE + " blocks");
            return Optional.empty();
        }

        int centerX = pending.candidate.getMiddleBlockX();
        int centerZ = pending.candidate.getMiddleBlockZ();
        int minX = centerX - size.getX() / 2;
        int minZ = centerZ - size.getZ() / 2;
        int maxX = minX + size.getX() - 1;
        int maxZ = minZ + size.getZ() - 1;

        int groundY = groundY(level, centerX, centerZ);
        BlockPos surface = new BlockPos(centerX, groundY, centerZ);
        if (!level.getFluidState(surface).isEmpty() || !level.getFluidState(surface.below()).isEmpty()) return Optional.empty();

        if (pending.attempts < RELAXED_ATTEMPTS) {
            int lowest = groundY;
            int highest = groundY;
            for (int[] corner : new int[][]{{minX, minZ}, {minX, maxZ}, {maxX, minZ}, {maxX, maxZ}}) {
                int y = groundY(level, corner[0], corner[1]);
                lowest = Math.min(lowest, y);
                highest = Math.max(highest, y);
            }
            if (highest - lowest > MAX_SLOPE) return Optional.empty();
        }

        // the template's bottom layer replaces the top ground block, like a floor
        BlockPos corner = new BlockPos(minX, groundY - 1, minZ);
        StructurePlaceSettings settings = new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        template.placeInWorld(level, corner, corner, settings, level.getRandom(), Block.UPDATE_CLIENTS);

        BoundingBox box = template.getBoundingBox(settings, corner);
        return Optional.of(new Placed(pending.key.structureId(),
                new BlockPos(box.minX(), box.minY(), box.minZ()), new BlockPos(box.maxX(), box.maxY(), box.maxZ())));
    }

    private static int groundY(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(
                x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (pos.getY() > level.getMinBuildHeight() && level.getBlockState(pos).is(BlockTags.LOGS)) {
            pos.move(0, -1, 0);
        }
        return pos.getY() + 1;
    }
}
