package com.aearost.aranarthcore.network;

/**
 * Represents a teleport that should be executed when a player arrives on this server
 * after a cross-server transfer.
 *
 * <p>If {@code targetUuid} is set, the player is teleported to that player's current location
 * (resolved at time of arrival). Otherwise the explicit x/y/z/world coordinates are used.</p>
 */
public class PendingTeleport {

    /**
     * "player" - teleport to targetUuid's current position; "location" - use explicit coords; "command" - dispatch a command.
     */
    private String type;

    // Used when type = "location"
    private String world;
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float pitch;

    // Used when type = "player"
    private String targetUuid;

    // Used when type = "command"
    private String command;

    private String titleMain;
    private String titleSub;
    private boolean applyInventory = false;

    /**
     * True when this pending teleport was created purely to route a player back to the server
     * they last logged off on at login. In that case the receiving server should NOT reload
     * quest progress from the database - the in-memory (or startup-loaded) data for that server
     * is already authoritative and the async DB write from the quit event may not have finished.
     */
    private boolean loginRouting = false;
    /**
     * True when a join announcement was already broadcast on the intermediate server
     * (e.g. Survival) before routing the player to their final destination.
     */
    private boolean joinAlreadyAnnounced = false;
    private long createdAt = 0;

    public PendingTeleport() {
    }

    /**
     * Constructor for a fixed-location pending teleport.
     */
    public PendingTeleport(String world, double x, double y, double z, float yaw, float pitch,
            String titleMain, String titleSub) {
        this.type = "location";
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.titleMain = titleMain;
        this.titleSub = titleSub;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Constructor for a player-target pending teleport (teleport to wherever that player is).
     */
    public PendingTeleport(String targetUuid, String titleMain, String titleSub) {
        this.type = "player";
        this.targetUuid = targetUuid;
        this.titleMain = titleMain;
        this.titleSub = titleSub;
        this.createdAt = System.currentTimeMillis();
    }

    /**
     * Factory method for a command-dispatch pending teleport (dispatches the command on arrival).
     */
    public static PendingTeleport forCommand(String command, String titleMain, String titleSub) {
        PendingTeleport pt = new PendingTeleport();
        pt.type = "command";
        pt.command = command;
        pt.titleMain = titleMain;
        pt.titleSub = titleSub;
        pt.createdAt = System.currentTimeMillis();
        return pt;
    }

    /**
     * Returns true if this pending teleport is too old to be valid (older than 30 seconds).
     */
    public boolean isStale() {
        return createdAt == 0 || System.currentTimeMillis() - createdAt > 30_000;
    }

    public String getType() {
        return type;
    }

    public String getWorld() {
        return world;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    public float getYaw() {
        return yaw;
    }

    public float getPitch() {
        return pitch;
    }

    public String getTargetUuid() {
        return targetUuid;
    }

    public String getCommand() {
        return command;
    }

    public String getTitleMain() {
        return titleMain;
    }

    public String getTitleSub() {
        return titleSub;
    }

    public boolean isApplyInventory() {
        return applyInventory;
    }

    public void setApplyInventory(boolean applyInventory) {
        this.applyInventory = applyInventory;
    }

    public boolean isLoginRouting() {
        return loginRouting;
    }

    public void setLoginRouting(boolean loginRouting) {
        this.loginRouting = loginRouting;
    }

    public boolean isJoinAlreadyAnnounced() {
        return joinAlreadyAnnounced;
    }

    public void setJoinAlreadyAnnounced(boolean joinAlreadyAnnounced) {
        this.joinAlreadyAnnounced = joinAlreadyAnnounced;
    }
}
