package com.qeapi.fabric.mixin;

import com.qeapi.testing.TestPacks;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.server.packs.repository.ServerPacksSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Arrays;

@Mixin(PackRepository.class)
public abstract class PackRepositoryMixin {

    // The constructor covers existing worlds, dedicated servers and the create world screen.
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static RepositorySource[] quest_api$addTestPacks(RepositorySource[] sources) {
        if (!TestPacks.isEnabled() || Arrays.stream(sources).noneMatch(ServerPacksSource.class::isInstance)) return sources;
        RepositorySource[] extended = Arrays.copyOf(sources, sources.length + 1);
        extended[sources.length] = TestPacks::load;
        return extended;
    }
}
