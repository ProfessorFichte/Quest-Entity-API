package com.qeapi.testing;

import com.qeapi.QuestAPI;
import com.qeapi.compat.ModCompatUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

// Loads every datapack in .media/testpacks, seen from the run folder of a loader. This way it works from Gradle and the IDE.
public final class TestPacks {

    private static final Path FOLDER = Path.of("../../.media/testpacks").toAbsolutePath().normalize();

    private TestPacks() {}

    public static boolean isEnabled() {
        return ModCompatUtil.isDevelopmentEnvironment() && Files.isDirectory(FOLDER);
    }

    public static void load(Consumer<Pack> consumer) {
        for (Path folder : packFolders()) {
            String name = folder.getFileName().toString();
            Pack pack = Pack.readMetaAndCreate(
                    new PackLocationInfo("quest_api_dev/" + name, Component.literal(name), PackSource.BUILT_IN, Optional.empty()),
                    new PathPackResources.PathResourcesSupplier(folder), PackType.SERVER_DATA,
                    new PackSelectionConfig(true, Pack.Position.TOP, false));
            if (pack != null) consumer.accept(pack);
        }
    }

    private static List<Path> packFolders() {
        try (Stream<Path> folders = Files.list(FOLDER)) {
            return folders.filter(folder -> Files.isRegularFile(folder.resolve("pack.mcmeta"))).sorted().toList();
        } catch (IOException e) {
            QuestAPI.LOGGER.warn("Could not read test packs from {}", FOLDER, e);
            return List.of();
        }
    }
}
