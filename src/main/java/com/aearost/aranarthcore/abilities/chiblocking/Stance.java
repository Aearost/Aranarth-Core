package com.aearost.aranarthcore.abilities.chiblocking;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.StanceForm;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.StanceUtils;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.ability.MultiAbility;
import com.projectkorra.projectkorra.ability.StanceAbility;
import com.projectkorra.projectkorra.ability.util.MultiAbilityManager;
import com.projectkorra.projectkorra.ability.util.MultiAbilityManager.MultiAbilityInfoSub;
import com.projectkorra.projectkorra.board.BendingBoardManager;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents the Stance ability, which lets a Chiblocker swap between fighting stances that each have their own cooldown.
 */
public class Stance extends ChiAbility implements AddonAbility, MultiAbility, StanceAbility {

    private static final String NAME = "Stance";
    /** The hotbar slot held as the menu opens, which has no form so that every form can be picked with its number key. */
    private static final int NEUTRAL_SLOT = 8;
    /** Kept short so that a form's effects fade by themselves, which never takes away the player's own potion effects. */
    private static final int EFFECT_DURATION = 10; // ticks

    private static final Map<UUID, Stance> activeInstances = new HashMap<>();

    private boolean isMenuOpen;
    private StanceForm activeForm;
    private long ambushEndTime;
    private double enduredDamage;
    private long lastHurtTime;
    private long lastRecoveryTime;

    /**
     * Opens the stance menu for the player.
     *
     * @param player The player.
     */
    public Stance(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }

        start();
        if (isRemoved()) {
            return;
        }
        activeInstances.put(player.getUniqueId(), this);
        openMenu();
        if (!isMenuOpen) {
            remove();
        }
    }

    /**
     * Applies the active form, and ends the stance once the player can no longer bend or use that form.
     */
    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline() || !bPlayer.canBendIgnoreBinds(this)) {
            remove();
            return;
        }
        if (Objects.isNull(activeForm)) {
            return;
        }
        // The arena opens every form to everyone, which must not be carried out of it
        if (!StanceUtils.isUnlocked(player, activeForm)) {
            remove();
            return;
        }

        switch (activeForm) {
            case ACROBAT -> {
                refreshEffect(PotionEffectType.SPEED, "Speed");
                refreshEffect(PotionEffectType.JUMP_BOOST, "Jump");
            }
            case WARRIOR -> refreshEffect(PotionEffectType.STRENGTH, "Strength");
            case GUARDIAN -> {
                refreshEffect(PotionEffectType.RESISTANCE, "Resistance");
                refreshEffect(PotionEffectType.SLOWNESS, "Slowness");
            }
            case MONK -> recover();
            // Shadow and Viper only act on hits, targeting and cooldowns, through StanceUtils
            case SHADOW, VIPER -> {
            }
        }
    }

    /**
     * Applies one of the active form's effects, unless the player already has it as strong from elsewhere.
     */
    private void refreshEffect(PotionEffectType type, String levelKey) {
        int amplifier = AbilityConfig.getInt(activeForm.getConfigPath(levelKey)) - 1;
        if (amplifier < 0) {
            return;
        }
        PotionEffect existing = player.getPotionEffect(type);
        if (Objects.nonNull(existing)) {
            boolean isLasting = existing.isInfinite() || existing.getDuration() > 1;
            if (existing.getAmplifier() > amplifier || (existing.getAmplifier() == amplifier && isLasting)) {
                return;
            }
        }

        player.addPotionEffect(new PotionEffect(type, EFFECT_DURATION, amplifier, true, false));
    }

    /**
     * Heals the damage endured in the Monk form bit by bit, once the player has not been hurt for a while.
     */
    private void recover() {
        long now = System.currentTimeMillis();
        if (enduredDamage <= 0 || now - lastHurtTime < AbilityConfig.getLong("Stance.Monk.RecoveryDelay")
                || now - lastRecoveryTime < AbilityConfig.getLong("Stance.Monk.RecoveryInterval")) {
            return;
        }
        if (player.getHealth() >= player.getAttribute(Attribute.MAX_HEALTH).getValue()) {
            enduredDamage = 0;
            return;
        }

        double amount = Math.min(enduredDamage, AbilityConfig.getDouble("Stance.Monk.RecoveryAmount"));
        enduredDamage -= amount;
        lastRecoveryTime = now;
        player.heal(amount, RegainReason.CUSTOM);
        AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1, 0), 4, 0.3, 0.5, 0.3, 0);
    }

    /**
     * Stores a share of the damage the player took, which the Monk form heals back later.
     *
     * @param damage The damage dealt to the player's health.
     */
    public void endure(double damage) {
        if (activeForm != StanceForm.MONK || damage <= 0) {
            return;
        }

        double endured = Math.min(damage, player.getHealth()) * AbilityConfig.getDouble("Stance.Monk.EnduredFraction");
        enduredDamage = Math.min(AbilityConfig.getDouble("Stance.Monk.MaxEndured"), enduredDamage + endured);
        lastHurtTime = System.currentTimeMillis();
    }

    /**
     * Starts the damage bonus of the Shadow form, for having started the fight.
     */
    public void startAmbush() {
        if (activeForm != StanceForm.SHADOW) {
            return;
        }

        boolean isInArena = player.getWorld().getName().equalsIgnoreCase("arena");
        ambushEndTime = System.currentTimeMillis() + AbilityConfig.getLong(isInArena ? "Stance.Shadow.ArenaAmbushDuration" : "Stance.Shadow.AmbushDuration");
        AranarthBendingUtils.spawnParticle(player.getWorld(), Particle.SMOKE, player.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.02);
        player.playSound(player.getLocation(), Sound.ENTITY_PHANTOM_BITE, 0.7F, 0.7F);
    }

    /**
     * Determines whether the damage bonus of the Shadow form is running.
     *
     * @return True if the player's damage is increased.
     */
    public boolean isAmbushing() {
        return activeForm == StanceForm.SHADOW && System.currentTimeMillis() < ambushEndTime;
    }

    /**
     * Shows the forms in the player's hotbar slots, with the active one underlined and the unavailable ones crossed out.
     */
    public void openMenu() {
        if (isMenuOpen) {
            return;
        }
        MultiAbilityManager.bindMultiAbility(player, NAME);
        // Another plugin may have cancelled the bind
        if (!MultiAbilityManager.hasMultiAbilityBound(player, NAME)) {
            return;
        }

        isMenuOpen = true;
        for (StanceForm form : StanceForm.values()) {
            String style = "";
            if (form == activeForm) {
                style = "&n";
            } else if (!StanceUtils.isUnlocked(player, form) || bPlayer.isOnCooldown(form.getCooldownName())) {
                style = "&m";
            }
            bPlayer.getAbilities().put(form.ordinal() + 1, Element.CHI.getColor() + ChatUtils.translateToColor(style) + form.getDisplayName());
        }
        player.getInventory().setHeldItemSlot(NEUTRAL_SLOT);
        BendingBoardManager.updateAllSlots(player);
    }

    /**
     * Closes the menu as sneak is released, keeping the active form if there is one.
     */
    public void onSneakRelease() {
        if (!isMenuOpen) {
            return;
        }

        closeMenu();
        if (Objects.isNull(activeForm)) {
            remove();
        }
    }

    private void closeMenu() {
        isMenuOpen = false;
        MultiAbilityManager.unbindMultiAbility(player);
    }

    /**
     * Picks the form of the slot the player moved to while the menu is open. Picking the active form leaves the stance.
     *
     * @param newSlot The hotbar slot, starting at 0.
     * @return True if the menu was open, so the slot change was not a change of ability.
     */
    public boolean onSlotChange(int newSlot) {
        if (!isMenuOpen) {
            return false;
        }
        StanceForm form = StanceForm.fromSlot(newSlot);
        if (Objects.isNull(form)) {
            return true;
        }
        if (form == activeForm) {
            remove();
            return true;
        }
        if (!StanceUtils.isUnlocked(player, form)) {
            String rankId = AranarthUtils.getPlayer(player.getUniqueId()).getPronouns().getRankId(form.getRequiredRank());
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "rank.must_rankup_first", "rank", Lang.key("rank.title_" + rankId))));
            return true;
        }
        if (bPlayer.isOnCooldown(form.getCooldownName())) {
            long seconds = (bPlayer.getCooldown(form.getCooldownName()) - System.currentTimeMillis()) / 1000 + 1;
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.astral_cooldown", "ability", form.getDisplayName(), "seconds", seconds)));
            return true;
        }

        closeMenu();
        leaveForm();
        enterForm(form);
        return true;
    }

    private void enterForm(StanceForm form) {
        activeForm = form;
        bPlayer.setStance(this);
        if (form == StanceForm.GUARDIAN) {
            AttributeInstance knockbackResistance = player.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
            knockbackResistance.removeModifier(getKnockbackKey());
            knockbackResistance.addTransientModifier(new AttributeModifier(getKnockbackKey(),
                    AbilityConfig.getDouble("Stance.Guardian.KnockbackResistance"), AttributeModifier.Operation.ADD_NUMBER));
        }
        player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_HURT, 0.5F, 2F);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.stance_entered", "name", form.getDisplayName())));
    }

    /**
     * Undoes the active form and starts its cooldown, which leaves the other forms available.
     */
    private void leaveForm() {
        if (Objects.isNull(activeForm)) {
            return;
        }

        if (activeForm == StanceForm.GUARDIAN) {
            player.getAttribute(Attribute.KNOCKBACK_RESISTANCE).removeModifier(getKnockbackKey());
        }
        bPlayer.addCooldown(activeForm.getCooldownName(), AbilityConfig.getLong(activeForm.getConfigPath("Cooldown")));
        bPlayer.setStance(null);
        activeForm = null;
        ambushEndTime = 0;
        enduredDamage = 0;
    }

    private static NamespacedKey getKnockbackKey() {
        return new NamespacedKey(AranarthCore.getInstance(), "stance_guardian");
    }

    /**
     * Ends the stance, restoring the player's binds and starting the active form's cooldown.
     */
    @Override
    public void remove() {
        if (Objects.isNull(player) || isRemoved()) {
            return;
        }

        super.remove();
        activeInstances.remove(player.getUniqueId(), this);
        if (isMenuOpen) {
            closeMenu();
        }
        if (Objects.nonNull(activeForm)) {
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_SHOOT, 0.5F, 2F);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.stance_left", "name", activeForm.getDisplayName())));
            leaveForm();
        }
    }

    /**
     * Ends the stance of every player.
     */
    public static void endAllInstances() {
        new ArrayList<>(activeInstances.values()).forEach(Stance::remove);
    }

    /**
     * Ends the player's stance if they have one.
     *
     * @param uuid The UUID of the player.
     */
    public static void endInstance(UUID uuid) {
        Stance stance = activeInstances.get(uuid);
        if (Objects.nonNull(stance)) {
            stance.remove();
        }
    }

    public static Stance getActiveInstance(UUID uuid) {
        return activeInstances.get(uuid);
    }

    public StanceForm getActiveForm() {
        return activeForm;
    }

    @Override
    public ArrayList<MultiAbilityInfoSub> getMultiAbilities() {
        ArrayList<MultiAbilityInfoSub> forms = new ArrayList<>();
        for (StanceForm form : StanceForm.values()) {
            forms.add(new MultiAbilityInfoSub(form.getDisplayName(), Element.CHI));
        }
        return forms;
    }

    @Override
    public String getStanceName() {
        return NAME;
    }

    @Override
    public boolean isSneakAbility() {
        return true;
    }

    @Override
    public boolean isHarmlessAbility() {
        return true;
    }

    @Override
    public long getCooldown() {
        return 0;
    }

    @Override
    public Location getLocation() {
        return Objects.nonNull(player) ? player.getLocation() : null;
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public String getDescription() {
        return "Take on one of six fighting stances, which lasts until you leave it. Each stance has its own cooldown, so you can swap freely between the others.\n"
                + ChatUtils.translateToColor("&fAcrobat: Move faster, jump higher, and chiblock slightly more often\n")
                + ChatUtils.translateToColor("&fWarrior: Deal more damage, but take more as well\n")
                + ChatUtils.translateToColor("&fGuardian: Resist damage and knockback, but move slower\n")
                + ChatUtils.translateToColor("&fShadow: Mobs only notice you up close, and starting a fight with a player briefly boosts your damage\n")
                + ChatUtils.translateToColor("&fViper: Chiblock more often with shorter Chi cooldowns, but deal less damage\n")
                + ChatUtils.translateToColor("&fMonk: Endure the damage you take, and heal part of it back once you avoid being hurt\n")
                + ChatUtils.translateToColor("&fUsage: Hold Sneak and select a stance from your hotbar | Select your current stance again to leave it");
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
    }

    @Override
    public String getAuthor() {
        return "Aearost";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }
}
