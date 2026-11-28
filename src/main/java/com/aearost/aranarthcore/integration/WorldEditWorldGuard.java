package com.aearost.aranarthcore.integration;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.entity.BaseEntity;
import com.sk89q.worldedit.entity.Entity;
import com.sk89q.worldedit.event.extent.EditSessionEvent;
import com.sk89q.worldedit.extension.platform.Actor;
import com.sk89q.worldedit.extent.AbstractDelegateExtent;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.util.Location;
import com.sk89q.worldedit.util.eventbus.Subscribe;
import com.sk89q.worldedit.world.biome.BiomeType;
import com.sk89q.worldedit.world.block.BlockStateHolder;

import java.util.Objects;

/**
 * Prevents players from using WorldEdit on the survival worlds. Players get WorldEdit in the creative
 * worlds, and without this a selection or a world switch could reach survival from there.
 */
public class WorldEditWorldGuard {

    private static boolean registered = false;

    /**
     * Registers the guard. Safe to call more than once.
     */
    public static void enable() {
        if (registered) {
            return;
        }
        WorldEdit.getInstance().getEventBus().register(new WorldEditWorldGuard());
        registered = true;
        AranarthCore.getInstance().getLogger().info("WorldEdit survival world guard enabled");
    }

    /**
     * Blocks every change made in a survival world unless the player is Council or in architect mode.
     */
    @Subscribe
    public void onEditSession(EditSessionEvent event) {
        if (event.getStage() != EditSession.Stage.BEFORE_CHANGE || Objects.isNull(event.getWorld())
                || !AranarthUtils.isSurvivalWorld(event.getWorld().getName())) {
            return;
        }
        Actor actor = event.getActor();
        if (Objects.isNull(actor) || !actor.isPlayer()) {
            return;
        }
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(actor.getUniqueId());
        if (Objects.nonNull(aranarthPlayer) && (aranarthPlayer.getCouncilRank() > 0 || aranarthPlayer.isInArchitectMode())) {
            return;
        }

        event.setExtent(new AbstractDelegateExtent(event.getExtent()) {
            @Override
            public <T extends BlockStateHolder<T>> boolean setBlock(BlockVector3 location, T block) {
                return false;
            }

            @Override
            public boolean setBiome(BlockVector3 position, BiomeType biome) {
                return false;
            }

            @Override
            public Entity createEntity(Location location, BaseEntity entity) {
                return null;
            }
        });
    }
}
