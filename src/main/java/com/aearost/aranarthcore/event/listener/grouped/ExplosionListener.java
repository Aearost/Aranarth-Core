package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.earthbending.sandbending.Crumble;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.Outpost;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.JuggernautUtils;
import com.aearost.aranarthcore.utils.OutpostUtils;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.entity.BreezeWindCharge;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Item;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Handles all logic regarding preventing specified explosions.
 */
public class ExplosionListener implements Listener {

    public ExplosionListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Deals with cancelling explosion block damage.
     *
     * @param e The event.
     */
    @EventHandler
    public void onExplodeBlock(EntityExplodeEvent e) {
        if (!(e.getEntity() instanceof WindCharge) && !(e.getEntity() instanceof BreezeWindCharge)) {
            if (e.getEntity() instanceof EnderDragon dragon
                    && dragon.getPersistentDataContainer().has(CustomKeys.FANG_OWNER, PersistentDataType.STRING)) {
                e.setCancelled(true);
                return;
            }
            if (e.getEntity() instanceof Creeper creeper) {
                // Defender creepers: allow explosion entity damage but clear block list
                if (DefenderUtils.isDefender(creeper.getUniqueId())) {
                    e.blockList().clear();
                    // Remove all potion effects before the explosion finalizes so no lingering cloud spawns
                    for (PotionEffect effect : new ArrayList<>(creeper.getActivePotionEffects())) {
                        creeper.removePotionEffect(effect.getType());
                    }
                    // Decrement the defender count - EntityDeathEvent may not fire reliably for explosion deaths
                    DefenderUtils.onDefenderDeath(creeper.getUniqueId());
                    return;
                }
                // Non-defender creepers: cancel entirely (existing behavior)
                e.setCancelled(true);
                return;
            }

            if (isExplosionAllowed(e.getEntity().getLocation().getChunk())) {
                filterBlocks(e.blockList());
            } else {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Throws the spikes of a Juggernaut when it is gone because it exploded, which also happens where no block may break.
     *
     * @param e The event.
     */
    @EventHandler
    public void onJuggernautExplode(EntityRemoveEvent e) {
        if (e.getCause() == EntityRemoveEvent.Cause.EXPLODE && JuggernautUtils.isJuggernaut(e.getEntity())) {
            JuggernautUtils.scatterSpikes((Creeper) e.getEntity());
        }
    }

    /**
     * Deals with block explosions such as beds and respawn anchors.
     *
     * @param e The event.
     */
    @EventHandler
    public void onBlockExplode(BlockExplodeEvent e) {
        if (isExplosionAllowed(e.getBlock().getChunk())) {
            filterBlocks(e.blockList());
        } else {
            e.setCancelled(true);
        }
    }

    /**
     * Removes locked containers and blocks in land where explosions are disabled, so an explosion just
     * outside a border cannot destroy protected blocks. Crumbled blocks are removed too, as they would drop
     * their sand while the original block still returns.
     */
    private void filterBlocks(List<Block> blocks) {
        Map<Long, Boolean> allowedByChunk = new HashMap<>();
        blocks.removeIf(block -> {
            long chunkKey = ((long) (block.getX() >> 4) << 32) | ((block.getZ() >> 4) & 0xFFFFFFFFL);
            boolean allowed = allowedByChunk.computeIfAbsent(chunkKey, k -> isExplosionAllowed(block.getChunk()));
            return !allowed || Objects.nonNull(AranarthUtils.getLockedContainerAtBlock(block)) || Crumble.isCrumbledBlock(block);
        });
    }

    /**
     * Provides whether explosions may damage blocks in the chunk, using the outpost flag first and then
     * the dominion flag. Unclaimed land always allows explosions.
     */
    private boolean isExplosionAllowed(Chunk chunk) {
        Outpost outpost = OutpostUtils.getOutpostOfChunk(chunk);
        if (Objects.nonNull(outpost)) {
            return outpost.isExplosionEnabled();
        }
        Dominion chunkDominion = DominionUtils.getDominionOfChunk(chunk);
        return Objects.isNull(chunkDominion) || chunkDominion.isExplosionEnabled();
    }

    /**
     * Deals with cancelling explosion item damage.
     *
     * @param e The event.
     */
    @EventHandler
    public void onExplodeItem(EntityDamageEvent e) {
        if (e.getEntity() instanceof Item) {
            if (e.getCause() == DamageCause.BLOCK_EXPLOSION || e.getCause() == DamageCause.ENTITY_EXPLOSION) {
                if (!isExplosionAllowed(e.getEntity().getLocation().getChunk())) {
                    e.setCancelled(true);
                }
            }
        }
    }
}
