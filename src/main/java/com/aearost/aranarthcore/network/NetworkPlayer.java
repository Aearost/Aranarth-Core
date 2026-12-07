package com.aearost.aranarthcore.network;

import com.aearost.aranarthcore.enums.TabGroup;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents a player on a remote server in the Aranarth network.
 */
public class NetworkPlayer {

    private final UUID uuid;
    private final String username;
    private String nickname;
    private final String server;
    private int rank;
    private int councilRank;
    private int saintRank;
    private int architectRank;
    private boolean vanished;
    private final String textureValue;
    private final String textureSignature;
    private boolean afk;
    private long afkStartTime = 0;
    /** The reason given through {@code /afk}, with its color codes in {@code &} form, or null for none. */
    private String afkReason;
    private String pronouns;
    private int ping = -1;
    private TabGroup tabGroup = TabGroup.SURVIVAL;

    public NetworkPlayer(UUID uuid, String username, String nickname, String server,
            int rank, int councilRank, int saintRank, int architectRank, boolean vanished,
            String textureValue, String textureSignature, String pronouns) {
        this.uuid = uuid;
        this.username = Objects.nonNull(username) ? username : "";
        this.nickname = nickname;
        this.server = server;
        this.rank = rank;
        this.councilRank = councilRank;
        this.saintRank = saintRank;
        this.architectRank = architectRank;
        this.vanished = vanished;
        this.textureValue = Objects.nonNull(textureValue) ? textureValue : "";
        this.textureSignature = Objects.nonNull(textureSignature) ? textureSignature : "";
        this.pronouns = Objects.nonNull(pronouns) ? pronouns : "MALE";
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getUsername() {
        return username;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getServer() {
        return server;
    }

    public int getRank() {
        return rank;
    }

    public int getCouncilRank() {
        return councilRank;
    }

    public int getSaintRank() {
        return saintRank;
    }

    public int getArchitectRank() {
        return architectRank;
    }

    public boolean isVanished() {
        return vanished;
    }

    public void setVanished(boolean vanished) {
        this.vanished = vanished;
    }

    public String getTextureValue() {
        return textureValue;
    }

    public String getTextureSignature() {
        return textureSignature;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public void setCouncilRank(int councilRank) {
        this.councilRank = councilRank;
    }

    public void setSaintRank(int saintRank) {
        this.saintRank = saintRank;
    }

    public void setArchitectRank(int architectRank) {
        this.architectRank = architectRank;
    }

    public boolean isAfk() {
        return afk;
    }

    public void setAfk(boolean afk) {
        this.afk = afk;
    }

    public long getAfkStartTime() {
        return afkStartTime;
    }

    public void setAfkStartTime(long afkStartTime) {
        this.afkStartTime = afkStartTime;
    }

    public String getAfkReason() {
        return afkReason;
    }

    public void setAfkReason(String afkReason) {
        this.afkReason = afkReason;
    }

    public String getPronouns() {
        return pronouns;
    }

    public void setPronouns(String pronouns) {
        this.pronouns = Objects.nonNull(pronouns) ? pronouns : "MALE";
    }

    public int getPing() {
        return ping;
    }

    public void setPing(int ping) {
        this.ping = ping;
    }

    public TabGroup getTabGroup() {
        return tabGroup;
    }

    public void setTabGroup(TabGroup tabGroup) {
        this.tabGroup = tabGroup;
    }
}
