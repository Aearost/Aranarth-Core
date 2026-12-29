package com.aearost.aranarthcore.database;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.enums.RelicDestroyCause;
import com.aearost.aranarthcore.enums.RelicStatus;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.ChatGameCredit;
import com.aearost.aranarthcore.objects.ChatGameStat;
import com.aearost.aranarthcore.objects.Coupon;
import com.aearost.aranarthcore.objects.Relic;
import com.aearost.aranarthcore.objects.RelicProgress;
import com.aearost.aranarthcore.objects.TradeMarketData;
import com.aearost.aranarthcore.utils.DataSafetyUtils;
import com.aearost.aranarthcore.utils.PlayerRowUtils;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Central MySQL persistence layer for AranarthCore.
 * Uses HikariCP for connection pooling.
 * Only active when the public server config is enabled and a MySQL connection succeeds.
 */
public class DatabaseManager {

    private static final long CONNECT_TIMEOUT_MS = 120_000L;
    private static final long CONNECT_RETRY_DELAY_MS = 10_000L;

    private static DatabaseManager instance;

    public static DatabaseManager getInstance() {
        return instance;
    }

    public static boolean isActive() {
        return Objects.nonNull(instance) && Objects.nonNull(instance.dataSource) && !instance.dataSource.isClosed();
    }

    /**
     * Connects to MySQL, trying again for up to two minutes as it may still be starting. Startup waits in the meantime.
     *
     * @throws IllegalStateException If MySQL could still not be reached.
     */
    public static void initialize(String host, int port, String database, String username, String password) {
        shutdown();
        instance = connectWithRetry(() -> new DatabaseManager(host, port, database, username, password), CONNECT_TIMEOUT_MS, CONNECT_RETRY_DELAY_MS);
        AranarthCore.getInstance().getLogger().info("DatabaseManager connected to MySQL at " + host + ":" + port + "/" + database);
    }

    /**
     * Repeats a connection attempt until it succeeds or the time runs out.
     *
     * @param attempt The connection attempt, which throws if it fails.
     * @param timeoutMs The time after which no further attempt is made.
     * @param delayMs The time to wait between attempts.
     * @return The connected manager.
     * @throws IllegalStateException If no attempt succeeded in time.
     */
    @SuppressWarnings("BusyWait")
    static DatabaseManager connectWithRetry(Supplier<DatabaseManager> attempt, long timeoutMs, long delayMs) {
        long start = System.nanoTime();
        while (true) {
            try {
                return attempt.get();
            } catch (RuntimeException e) {
                long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
                if (elapsedMs + delayMs > timeoutMs) {
                    throw new IllegalStateException("MySQL could not be reached. Check that it is running and that the network.mysql "
                            + "settings in config.yml are correct", e);
                }
                AranarthCore.getInstance().getLogger().warning("Failed to connect to MySQL, trying again in " + delayMs / 1000 + " seconds: "
                        + e.getMessage());
            }

            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while connecting to MySQL", e);
            }
        }
    }

    public static void shutdown() {
        if (Objects.nonNull(instance)) {
            instance.doShutdown();
            instance = null;
        }
    }

    public static class MessageRow {

        public final long id;
        public final String channel;
        public final String payload;

        public MessageRow(long id, String channel, String payload) {
            this.id = id;
            this.channel = channel;
            this.payload = payload;
        }
    }

    public static class LastLocation {

        public final String server;
        public final String world;
        public final double x, y, z;
        public final float yaw, pitch;

        public LastLocation(String server, String world, double x, double y, double z, float yaw, float pitch) {
            this.server = server;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    private final HikariDataSource dataSource;

    private DatabaseManager(String host, int port, String database, String username, String password) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useSSL=false&allowPublicKeyRetrieval=true"
                + "&serverTimezone=UTC&rewriteBatchedStatements=true"
                + "&useUnicode=true&characterEncoding=UTF-8");
        config.setUsername(username);
        config.setPassword(password);
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(10_000);
        config.setIdleTimeout(300_000);
        config.setMaxLifetime(600_000);
        config.setPoolName("AranarthCore-Pool");
        config.setConnectionInitSql("SET NAMES utf8mb4");
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        dataSource = new HikariDataSource(config);

        // Test connectivity
        try (Connection conn = dataSource.getConnection()) {
            conn.createStatement().execute("SELECT 1");
        } catch (SQLException e) {
            dataSource.close();
            throw new RuntimeException("MySQL connectivity test failed: " + e.getMessage(), e);
        }

        renameLegacyTables();
        createTables();
        migrateSchema();
    }

    /**
     * Renames tables whose feature was renamed, keeping their data.
     */
    private void renameLegacyTables() {
        String[][] renames = {
                {"server_dominion_plots", "server_dominion_regions"}
        };
        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            for (String[] rename : renames) {
                try {
                    if (!tableExists(conn, rename[0])) {
                        continue;
                    }
                    if (tableExists(conn, rename[1])) {
                        AranarthCore.getInstance().getLogger().warning("[DB] Both " + rename[0] + " and " + rename[1]
                                + " exist, so " + rename[0] + " was not renamed. Its data is not being used");
                        continue;
                    }
                    stmt.execute("RENAME TABLE " + rename[0] + " TO " + rename[1]);
                    AranarthCore.getInstance().getLogger().info("[DB] Renamed table " + rename[0] + " to " + rename[1]);
                } catch (SQLException e) {
                    // The other server may have renamed it at the same moment
                    AranarthCore.getInstance().getLogger().warning("[DB] Failed to rename table " + rename[0] + ": " + e.getMessage());
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("Table rename error: " + e.getMessage());
        }
    }

    private boolean tableExists(Connection conn, String table) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getTables(conn.getCatalog(), null, table, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private void doShutdown() {
        if (Objects.nonNull(dataSource) && !dataSource.isClosed()) {
            dataSource.close();
            AranarthCore.getInstance().getLogger().info("DatabaseManager disconnected from MySQL");
        }
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    private void createTables() {
        String[] ddl = {
                """
            CREATE TABLE IF NOT EXISTS network_messages (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                channel VARCHAR(64) NOT NULL,
                payload MEDIUMTEXT NOT NULL,
                origin_server VARCHAR(64) NOT NULL,
                created_at TIMESTAMP(3) DEFAULT CURRENT_TIMESTAMP(3),
                INDEX idx_created (created_at)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS network_roster (
                uuid VARCHAR(36) PRIMARY KEY,
                username VARCHAR(64) NOT NULL,
                nickname VARCHAR(1000) DEFAULT '',
                server VARCHAR(64) NOT NULL,
                `rank` INT DEFAULT 0,
                council_rank INT DEFAULT 0,
                saint_rank INT DEFAULT 0,
                architect_rank INT DEFAULT 0,
                vanished TINYINT(1) DEFAULT 0,
                pronouns VARCHAR(64) DEFAULT '',
                afk TINYINT(1) NOT NULL DEFAULT 0,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS aranarth_players (
                uuid VARCHAR(36) PRIMARY KEY,
                username VARCHAR(64) NOT NULL,
                data_json MEDIUMTEXT NOT NULL,
                raw_data MEDIUMTEXT DEFAULT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_kill_death (
                uuid VARCHAR(36) NOT NULL,
                target_uuid VARCHAR(36) NOT NULL,
                kill_count INT DEFAULT 0,
                death_count INT DEFAULT 0,
                PRIMARY KEY (uuid, target_uuid)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_chat_game_guesses (
                uuid VARCHAR(36) PRIMARY KEY,
                guess_count INT NOT NULL DEFAULT 0
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_chat_game_stats (
                uuid VARCHAR(36) NOT NULL,
                game VARCHAR(32) NOT NULL,
                wins INT NOT NULL DEFAULT 0,
                earnings DOUBLE NOT NULL DEFAULT 0,
                best_time DOUBLE NOT NULL DEFAULT 0,
                PRIMARY KEY (uuid, game)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS discord_chat_game_credits (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                discord_id VARCHAR(32) NOT NULL,
                game VARCHAR(32) NOT NULL,
                amount DOUBLE NOT NULL,
                seconds DOUBLE NOT NULL,
                streak INT NOT NULL,
                INDEX idx_discord_id (discord_id)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_votes (
                uuid VARCHAR(36) PRIMARY KEY,
                vote_count INT DEFAULT 0,
                pending_vote_keys INT DEFAULT 0,
                pending_rare_keys INT DEFAULT 0,
                pending_epic_keys INT DEFAULT 0,
                pending_godly_keys INT DEFAULT 0
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_quest_data (
                uuid VARCHAR(36) PRIMARY KEY,
                quest_state_json MEDIUMTEXT,
                quest_progress_json MEDIUMTEXT,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_login_streaks (
                uuid VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_mail (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                recipient_uuid VARCHAR(36) NOT NULL,
                data_json MEDIUMTEXT NOT NULL,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                INDEX idx_recipient (recipient_uuid)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_mounts (
                uuid VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_punishments (
                uuid VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS network_bans (
                uuid VARCHAR(36) PRIMARY KEY,
                reason TEXT NOT NULL,
                expires_at BIGINT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_boosts (
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                id INT DEFAULT 1 PRIMARY KEY
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS network_temp_data (
                key_name VARCHAR(128) PRIMARY KEY,
                value_json MEDIUMTEXT NOT NULL,
                expires_at TIMESTAMP NOT NULL,
                INDEX idx_expires (expires_at)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_date (
                id INT DEFAULT 1 PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_homepads (
                id INT DEFAULT 1 PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_warps (
                id INT DEFAULT 1 PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_locked_containers (
                id INT DEFAULT 1 PRIMARY KEY,
                data_json LONGTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_gates (
                id INT DEFAULT 1 PRIMARY KEY,
                data_json LONGTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_avatars (
                id INT DEFAULT 1 PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_dominions (
                id VARCHAR(36) PRIMARY KEY,
                raw_data LONGTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_dominion_permissions (
                dominion_id VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_dominion_player_perms (
                dominion_id VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_dominion_regions (
                dominion_id VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_outposts (
                id VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_defenders (
                dominion_id VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_toggles (
                uuid VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_compressible (
                uuid VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_sentinels (
                uuid VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_shops (
                id INT DEFAULT 1 PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_shops (
                uuid VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_shop_locations (
                uuid VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_shop_collaborators (
                uuid VARCHAR(36) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_shop_earnings (
                uuid VARCHAR(36) PRIMARY KEY,
                earnings DOUBLE NOT NULL DEFAULT 0,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_last_seen (
                uuid VARCHAR(36) PRIMARY KEY,
                last_seen BIGINT NOT NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_last_location (
                uuid      VARCHAR(36) PRIMARY KEY,
                server    VARCHAR(64) NOT NULL,
                world     VARCHAR(64) NOT NULL,
                x         DOUBLE      NOT NULL,
                y         DOUBLE      NOT NULL,
                z         DOUBLE      NOT NULL,
                yaw       FLOAT       NOT NULL,
                pitch     FLOAT       NOT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_original_players (
                uuid VARCHAR(36) PRIMARY KEY
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_brew_unlocks (
                uuid VARCHAR(36) NOT NULL,
                recipe_id VARCHAR(64) NOT NULL,
                PRIMARY KEY (uuid, recipe_id)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_jobs (
                uuid VARCHAR(36) NOT NULL,
                job_data_json TEXT NOT NULL,
                PRIMARY KEY (uuid)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_blacklist_presets (
                uuid VARCHAR(36) PRIMARY KEY,
                active_preset_index INT NOT NULL DEFAULT -1,
                preset_data_json MEDIUMTEXT NOT NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_reaper (
                uuid VARCHAR(36) NOT NULL PRIMARY KEY,
                drops_b64 MEDIUMTEXT NOT NULL,
                death_time BIGINT NOT NULL,
                death_world VARCHAR(64) NOT NULL DEFAULT 'world',
                death_x DOUBLE NOT NULL DEFAULT 0,
                death_y DOUBLE NOT NULL DEFAULT 64,
                death_z DOUBLE NOT NULL DEFAULT 0,
                death_server VARCHAR(32) NULL DEFAULT NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS market_dynamics (
                shop_key VARCHAR(192) PRIMARY KEY,
                default_sell_price DOUBLE NOT NULL,
                current_price_modifier DOUBLE NOT NULL DEFAULT 1.0,
                sell_pressure DOUBLE NOT NULL DEFAULT 0.0,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS trade_market_prices (
                market_key VARCHAR(256) PRIMARY KEY,
                display_name VARCHAR(256) NOT NULL,
                material VARCHAR(64) NOT NULL,
                item_model_key VARCHAR(256),
                total_value DOUBLE NOT NULL DEFAULT 0,
                total_units BIGINT NOT NULL DEFAULT 0,
                first_price DOUBLE NOT NULL DEFAULT 0,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_creative_plots (
                plot_key VARCHAR(32) PRIMARY KEY,
                data_json MEDIUMTEXT NOT NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS server_coupons (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                discount INT NOT NULL,
                code VARCHAR(64) NOT NULL UNIQUE,
                INDEX idx_discount (discount, id)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS relic_instances (
                id VARCHAR(36) PRIMARY KEY,
                type VARCHAR(16) NOT NULL,
                owner_uuid VARCHAR(36) NOT NULL,
                first_owner_uuid VARCHAR(36) NOT NULL,
                obtained_at BIGINT NOT NULL,
                lock_until BIGINT NOT NULL DEFAULT 0,
                owned_since BIGINT NOT NULL DEFAULT 0,
                holder_uuid VARCHAR(36) NULL DEFAULT NULL,
                holder_server VARCHAR(16) NULL DEFAULT NULL,
                status VARCHAR(16) NOT NULL,
                destroyed_cause VARCHAR(16) NULL DEFAULT NULL,
                destroyed_at BIGINT NOT NULL DEFAULT 0,
                custom_name TEXT NULL DEFAULT NULL,
                enchantments VARCHAR(1024) NULL DEFAULT NULL,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """,
                """
            CREATE TABLE IF NOT EXISTS player_relic_progress (
                uuid VARCHAR(36) NOT NULL,
                type VARCHAR(16) NOT NULL,
                progress DOUBLE NOT NULL DEFAULT 0,
                unlocked_at BIGINT NOT NULL DEFAULT 0,
                claimed_at BIGINT NOT NULL DEFAULT 0,
                PRIMARY KEY (uuid, type)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """
        };

        try (Connection conn = dataSource.getConnection();
                Statement stmt = conn.createStatement()) {
            for (String sql : ddl) {
                try {
                    stmt.execute(sql.trim());
                } catch (SQLException e) {
                    AranarthCore.getInstance().getLogger().log(Level.SEVERE, "Failed to create MySQL schema: " + e.getMessage(), e);
                }
            }
            AranarthCore.getInstance().getLogger().info("MySQL schema verified/created");
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().log(Level.SEVERE, "Failed to connect for schema creation: " + e.getMessage(), e);
        }
    }

    private void migrateSchema() {
        String[] migrations = {
                "ALTER TABLE aranarth_players ADD COLUMN IF NOT EXISTS raw_data LONGTEXT",
                "ALTER TABLE relic_instances ADD COLUMN IF NOT EXISTS owned_since BIGINT NOT NULL DEFAULT 0",
                "ALTER TABLE relic_instances ADD COLUMN IF NOT EXISTS custom_name TEXT NULL DEFAULT NULL",
                "ALTER TABLE relic_instances ADD COLUMN IF NOT EXISTS enchantments VARCHAR(1024) NULL DEFAULT NULL",
                "ALTER TABLE player_votes ADD COLUMN IF NOT EXISTS history_json MEDIUMTEXT",
                "ALTER TABLE network_roster MODIFY COLUMN nickname VARCHAR(1000) DEFAULT ''",
                "ALTER TABLE player_chat_game_guesses ADD COLUMN IF NOT EXISTS total_earnings DOUBLE NOT NULL DEFAULT 0",
                "ALTER TABLE player_chat_game_guesses ADD COLUMN IF NOT EXISTS best_time DOUBLE NOT NULL DEFAULT 0",
                "ALTER TABLE player_chat_game_guesses ADD COLUMN IF NOT EXISTS highest_streak INT NOT NULL DEFAULT 0",
                "ALTER TABLE player_reaper ADD COLUMN IF NOT EXISTS death_world VARCHAR(64) NOT NULL DEFAULT 'world'",
                "ALTER TABLE player_reaper ADD COLUMN IF NOT EXISTS death_x DOUBLE NOT NULL DEFAULT 0",
                "ALTER TABLE player_reaper ADD COLUMN IF NOT EXISTS death_y DOUBLE NOT NULL DEFAULT 64",
                "ALTER TABLE player_reaper ADD COLUMN IF NOT EXISTS death_z DOUBLE NOT NULL DEFAULT 0",
                "ALTER TABLE player_reaper ADD COLUMN IF NOT EXISTS death_server VARCHAR(32) NULL DEFAULT NULL",
                "ALTER TABLE network_temp_data MODIFY COLUMN value_json MEDIUMTEXT NOT NULL",
                "ALTER TABLE network_roster ADD COLUMN IF NOT EXISTS pronouns VARCHAR(10) NOT NULL DEFAULT 'MALE'",
                "ALTER TABLE network_roster ADD COLUMN IF NOT EXISTS afk TINYINT(1) NOT NULL DEFAULT 0"
        };
        try (Connection conn = dataSource.getConnection(); Statement stmt = conn.createStatement()) {
            for (String sql : migrations) {
                try {
                    // MySQL does not support ADD COLUMN IF NOT EXISTS (only MariaDB does), so the column is
                    // checked first and added with a plain ADD COLUMN when it is missing
                    Matcher addColumn = ADD_COLUMN_IF_NOT_EXISTS.matcher(sql);
                    if (addColumn.matches()) {
                        String table = addColumn.group(1);
                        String column = addColumn.group(2);
                        if (!columnExists(conn, table, column)) {
                            stmt.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + addColumn.group(3));
                            AranarthCore.getInstance().getLogger().info("[DB] Added column " + table + "." + column);
                        }
                    } else {
                        stmt.execute(sql);
                    }
                } catch (SQLException e) {
                    AranarthCore.getInstance().getLogger().warning("[DB] Schema migration failed (" + sql + "): " + e.getMessage());
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("Schema migration error: " + e.getMessage());
        }
    }

    private static final Pattern ADD_COLUMN_IF_NOT_EXISTS = Pattern.compile(
            "ALTER TABLE (\\w+) ADD COLUMN IF NOT EXISTS (\\w+) (.+)", Pattern.CASE_INSENSITIVE);

    private boolean columnExists(Connection conn, String table, String column) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getColumns(conn.getCatalog(), null, table, column)) {
            return rs.next();
        }
    }

    /**
     * Returns uuid - raw pipe-delimited player row.
     */
    public Map<UUID, String> loadAllAranarthPlayersRaw() {
        String sql = "SELECT uuid, raw_data FROM aranarth_players WHERE raw_data IS NOT NULL AND raw_data != ''";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("raw_data"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load raw player data: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("raw player data from MySQL", e);
        }
        return result;
    }

    /**
     * Every player's balance, loaded asynchronously and reused for a minute.
     */
    private final CachedQuery<Map<UUID, BalanceEntry>> cachedBalances = new CachedQuery<>(this::loadAllPlayerBalances, 60_000L);

    /**
     * Every player's job data, loaded asynchronously and reused for a minute.
     */
    private final CachedQuery<List<JobTopEntry>> cachedJobEntries = new CachedQuery<>(this::loadAllJobEntries, 60_000L);

    /**
     * Provides every player's balance on the main thread, reusing a result up to a minute old.
     */
    public void getCachedPlayerBalances(Consumer<Map<UUID, BalanceEntry>> callback) {
        cachedBalances.get(callback);
    }

    /**
     * Provides every player's job data on the main thread, reusing a result up to a minute old.
     */
    public void getCachedJobEntries(Consumer<List<JobTopEntry>> callback) {
        cachedJobEntries.get(callback);
    }

    /**
     * Row returned by {@link #loadAllPlayerBalances()}.
     */
    public record BalanceEntry(double balance, String username, String nickname) {

    }

    /**
     * Returns a map of UUID - BalanceEntry for all players by parsing raw_data.
     * Includes username and nickname so /baltop can display players not loaded on this server.
     */
    public Map<UUID, BalanceEntry> loadAllPlayerBalances() {
        // Only the first 10 fields (up to the balance) are read, never the serialized inventories
        String sql = "SELECT uuid, username, SUBSTRING_INDEX(raw_data, '|', 10) AS raw_data FROM aranarth_players WHERE raw_data IS NOT NULL AND raw_data != ''";
        Map<UUID, BalanceEntry> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String[] fields = rs.getString("raw_data").split("\\|");
                if (fields.length > 9) {
                    try {
                        double balance = Double.parseDouble(fields[9]);
                        String username = rs.getString("username");
                        String nickname = fields[1]; // raw_data[1] = nickname
                        result.put(UUID.fromString(rs.getString("uuid")), new BalanceEntry(balance, username, nickname));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load player balances: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("player balances from MySQL", e);
        }
        return result;
    }

    /**
     * Returns the UUID of the player with the given username (case-insensitive), or null if not found.
     */
    public UUID getUUIDByUsername(String username) {
        String sql = "SELECT uuid FROM aranarth_players WHERE LOWER(username) = LOWER(?) AND username != '' AND username IS NOT NULL LIMIT 1";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return UUID.fromString(rs.getString("uuid"));
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to look up UUID for username " + username + ": " + e.getMessage());
        }
        return null;
    }

    /**
     * Saves the raw pipe-delimited player row to raw_data column.
     */
    public void saveAranarthPlayerRaw(UUID uuid, String username, String rawData) {
        String problem = DataSafetyUtils.isPlayerHeld(uuid) ? "their stored row could not be read" : PlayerRowUtils.findProblem(uuid, rawData);
        if (Objects.nonNull(problem)) {
            AranarthCore.getInstance().getLogger().severe("[DB] Refused to replace the stored row of " + uuid + " because " + problem);
            return;
        }

        String sql = "INSERT INTO aranarth_players (uuid, username, data_json, raw_data) VALUES (?, ?, '', ?) " +
                "ON DUPLICATE KEY UPDATE raw_data=VALUES(raw_data), " +
                "username=IF(COALESCE(username,'')='', VALUES(username), username)";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, Objects.nonNull(username) ? username : "");
            ps.setString(3, rawData);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save raw player data for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Atomically adds a delta to the balance field of the player's stored raw row, leaving every
     * other field untouched. Used by a server that is NOT authoritative for the player (they are
     * not online on it), so it never overwrites homes, inventory, etc. with its stale in-memory copy.
     *
     * @return true if the row existed and was updated.
     */
    public boolean adjustRawBalance(UUID uuid, double delta) {
        String select = "SELECT raw_data FROM aranarth_players WHERE uuid = ? AND raw_data IS NOT NULL AND raw_data != '' FOR UPDATE";
        String update = "UPDATE aranarth_players SET raw_data = ? WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String raw;
                try (PreparedStatement ps = conn.prepareStatement(select)) {
                    ps.setString(1, uuid.toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.commit();
                            return false;
                        }
                        raw = rs.getString("raw_data");
                    }
                }
                // Field 9 is the balance (see PersistenceUtils.buildAranarthPlayerRow)
                String[] fields = raw.split("\\|", -1);
                if (fields.length < 10) {
                    conn.commit();
                    return false;
                }
                fields[9] = String.valueOf(Double.parseDouble(fields[9]) + delta);
                try (PreparedStatement ps = conn.prepareStatement(update)) {
                    ps.setString(1, String.join("|", fields));
                    ps.setString(2, uuid.toString());
                    ps.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (SQLException | NumberFormatException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException | NumberFormatException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to adjust raw balance for " + uuid + ": " + e.getMessage());
        }
        return false;
    }

    /**
     * Replaces a single field of a stored player row, for players who are not online on any server.
     */
    public void setRawPlayerField(UUID uuid, int index, String value) {
        String select = "SELECT raw_data FROM aranarth_players WHERE uuid = ? AND raw_data IS NOT NULL AND raw_data != '' FOR UPDATE";
        String update = "UPDATE aranarth_players SET raw_data = ? WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String raw;
                try (PreparedStatement ps = conn.prepareStatement(select)) {
                    ps.setString(1, uuid.toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.commit();
                            return;
                        }
                        raw = rs.getString("raw_data");
                    }
                }
                String[] fields = raw.split("\\|", -1);
                if (fields.length <= index) {
                    conn.commit();
                    return;
                }
                fields[index] = value;
                try (PreparedStatement ps = conn.prepareStatement(update)) {
                    ps.setString(1, String.join("|", fields));
                    ps.setString(2, uuid.toString());
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to set field " + index + " for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns uuid - stored username for every player that has one.
     */
    public Map<UUID, String> loadAllPlayerUsernames() {
        String sql = "SELECT uuid, username FROM aranarth_players WHERE username IS NOT NULL AND username != ''";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("username"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load player usernames: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("player usernames from MySQL", e);
        }
        return result;
    }

    /**
     * Returns the stored username for the given uuid, or null if not found.
     */
    public String loadPlayerUsername(UUID uuid) {
        String sql = "SELECT username FROM aranarth_players WHERE uuid = ? AND username IS NOT NULL AND username != ''";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("username");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load username for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    /**
     * Returns the raw pipe-delimited row for the given uuid, or null if not found.
     */
    public String loadAranarthPlayerRaw(UUID uuid) {
        try {
            return findAranarthPlayerRaw(uuid);
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load raw player data for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    /**
     * Finds a player's stored row, telling a player without one apart from a failed query.
     *
     * @param uuid The UUID of the player.
     * @return The row, or null if the player has none.
     * @throws SQLException If the query failed, meaning that the player may still have a row.
     */
    public String findAranarthPlayerRaw(UUID uuid) throws SQLException {
        String sql = "SELECT raw_data FROM aranarth_players WHERE uuid = ? AND raw_data IS NOT NULL AND raw_data != ''";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("raw_data") : null;
            }
        }
    }

    /**
     * Returns uuid - {worldPrefix - int[]{kills, deaths}} for all players.
     */
    public Map<UUID, Map<String, int[]>> loadAllKillDeathData() {
        String sql = "SELECT uuid, target_uuid, kill_count, death_count FROM player_kill_death";
        Map<UUID, Map<String, int[]>> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                UUID uuid = UUID.fromString(rs.getString("uuid"));
                result.computeIfAbsent(uuid, k -> new HashMap<>())
                        .put(rs.getString("target_uuid"), new int[]{rs.getInt("kill_count"), rs.getInt("death_count")});
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all kill/death data: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all kill/death data from MySQL", e);
        }
        return result;
    }

    /**
     * Holds a player's chat game stats loaded from the database.
     */
    public record ChatGameEntry(int guessCount, double totalEarnings, String username, String nickname, double bestTime,
            int highestStreak) {
        /**
         * Constructor used during startup load (no display info needed).
         */
        public ChatGameEntry(int guessCount, double totalEarnings) {
            this(guessCount, totalEarnings, "", "", 0.0, 0);
        }

        public ChatGameEntry(int guessCount, double totalEarnings, String username, String nickname) {
            this(guessCount, totalEarnings, username, nickname, 0.0, 0);
        }

        public ChatGameEntry(int guessCount, double totalEarnings, String username, String nickname, double bestTime) {
            this(guessCount, totalEarnings, username, nickname, bestTime, 0);
        }
    }

    /**
     * Holds the global all-time best unscramble speed record.
     */
    public record GlobalBestEntry(UUID holderUUID, double time, String nickname) {

    }

    /**
     * Upserts the guess count, total earnings, and personal best time for a single player.
     * A bestTime of 0 means unset and will not overwrite an existing record.
     */
    public void saveChatGameGuessCount(UUID uuid, int guessCount, double totalEarnings, double bestTime, int highestStreak) {
        String sql = """
                INSERT INTO player_chat_game_guesses (uuid, guess_count, total_earnings, best_time, highest_streak)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE guess_count = VALUES(guess_count), total_earnings = VALUES(total_earnings),
                    best_time = IF(VALUES(best_time) > 0 AND (best_time = 0 OR VALUES(best_time) < best_time), VALUES(best_time), best_time),
                    highest_streak = IF(VALUES(highest_streak) > highest_streak, VALUES(highest_streak), highest_streak)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setInt(2, guessCount);
            ps.setDouble(3, totalEarnings);
            ps.setDouble(4, bestTime);
            ps.setInt(5, highestStreak);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save chat game guess count for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Atomically updates a player's highest chat game streak if the new streak is higher.
     */
    public void updateHighestStreak(UUID uuid, int streak) {
        String sql = """
                INSERT INTO player_chat_game_guesses (uuid, guess_count, total_earnings, highest_streak)
                VALUES (?, 0, 0, ?)
                ON DUPLICATE KEY UPDATE highest_streak = IF(VALUES(highest_streak) > highest_streak, VALUES(highest_streak), highest_streak)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setInt(2, streak);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to update highest streak for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Atomically updates a player's personal best unscramble time if the new time is faster.
     */
    public void updatePersonalBestTime(UUID uuid, double time) {
        String sql = """
                INSERT INTO player_chat_game_guesses (uuid, guess_count, total_earnings, best_time)
                VALUES (?, 0, 0, ?)
                ON DUPLICATE KEY UPDATE best_time = IF(best_time = 0 OR VALUES(best_time) < best_time, VALUES(best_time), best_time)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setDouble(2, time);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to update personal best time for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns the holder of the global all-time best unscramble speed, or null if no record exists.
     */
    public GlobalBestEntry loadGlobalBestTime() {
        String sql = """
                SELECT g.uuid, g.best_time, COALESCE(p.raw_data, '') AS raw_data
                FROM player_chat_game_guesses g
                LEFT JOIN aranarth_players p ON p.uuid = g.uuid
                WHERE g.best_time > 0
                ORDER BY g.best_time ASC
                LIMIT 1
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                String rawData = rs.getString("raw_data");
                String nickname = "";
                if (Objects.nonNull(rawData) && !rawData.isEmpty()) {
                    String[] fields = rawData.split("\\|");
                    if (fields.length > 1) {
                        nickname = fields[1];
                    }
                }
                return new GlobalBestEntry(UUID.fromString(rs.getString("uuid")), rs.getDouble("best_time"), nickname);
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load global best time: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("global best time from MySQL", e);
        }
        return null;
    }

    /**
     * Atomically increments the guess count and total earnings for a single player by 1 and
     * the given amount respectively. Safe for concurrent updates from multiple servers.
     */
    public void incrementChatGameGuessCount(UUID uuid, double earnedAmount) {
        String sql = """
                INSERT INTO player_chat_game_guesses (uuid, guess_count, total_earnings)
                VALUES (?, 1, ?)
                ON DUPLICATE KEY UPDATE guess_count = guess_count + 1, total_earnings = total_earnings + VALUES(total_earnings)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setDouble(2, earnedAmount);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to increment chat game guess count for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Loads all chat game stats (guess count, total earnings, username, nickname) across all
     * servers by joining with aranarth_players. Sorted descending by guess count.
     *
     * @return Map of UUID to ChatGameEntry.
     */
    public Map<UUID, ChatGameEntry> loadAllChatGameGuesses() {
        String sql = """
                SELECT g.uuid, g.guess_count, g.total_earnings, g.best_time, g.highest_streak,
                       COALESCE(p.username, '') AS username,
                       COALESCE(p.raw_data, '') AS raw_data
                FROM player_chat_game_guesses g
                LEFT JOIN aranarth_players p ON p.uuid = g.uuid
                """;
        Map<UUID, ChatGameEntry> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String rawData = rs.getString("raw_data");
                String nickname = "";
                if (Objects.nonNull(rawData) && !rawData.isEmpty()) {
                    String[] fields = rawData.split("\\|");
                    if (fields.length > 1) {
                        nickname = fields[1]; // raw_data[1] = nickname
                    }
                }
                result.put(UUID.fromString(rs.getString("uuid")),
                        new ChatGameEntry(rs.getInt("guess_count"), rs.getDouble("total_earnings"),
                                rs.getString("username"), nickname, rs.getDouble("best_time"), rs.getInt("highest_streak")));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load chat game guesses: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("chat game guesses from MySQL", e);
        }
        return result;
    }

    /**
     * Adds a win to a player's record in one chat game, keeping the faster of the two best times. Safe for concurrent
     * updates from multiple servers.
     *
     * @param uuid The UUID of the winner.
     * @param type The game.
     * @param earned The money earned from the win.
     * @param seconds How long the win took, in seconds.
     */
    public void recordChatGameWin(UUID uuid, ChatGameType type, double earned, double seconds) {
        String sql = """
                INSERT INTO player_chat_game_stats (uuid, game, wins, earnings, best_time)
                VALUES (?, ?, 1, ?, ?)
                ON DUPLICATE KEY UPDATE wins = wins + 1, earnings = earnings + VALUES(earnings),
                    best_time = IF(best_time = 0 OR VALUES(best_time) < best_time, VALUES(best_time), best_time)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, type.name());
            ps.setDouble(3, earned);
            ps.setDouble(4, seconds);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to record chat game win for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Stores a chat game win for a Discord user who has not linked their account yet.
     *
     * @param discordId The Discord user ID of the winner.
     * @param credit The win.
     * @return True if the win was stored.
     */
    public boolean saveChatGameCredit(String discordId, ChatGameCredit credit) {
        String sql = "INSERT INTO discord_chat_game_credits (discord_id, game, amount, seconds, streak) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, discordId);
            ps.setString(2, Objects.isNull(credit.type()) ? "" : credit.type().name());
            ps.setDouble(3, credit.amount());
            ps.setDouble(4, credit.seconds());
            ps.setInt(5, credit.streak());
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save a chat game credit of " + credit.amount()
                    + " for Discord user " + discordId + ": " + e.getMessage());
        }
        return false;
    }

    /**
     * Removes and returns every stored chat game win of a Discord user. The rows are locked while they are read, so
     * two servers can never both receive the same win.
     *
     * @param discordId The Discord user ID.
     * @return The wins, empty if there are none or they could not be removed.
     */
    public List<ChatGameCredit> takeChatGameCredits(String discordId) {
        String select = "SELECT id, game, amount, seconds, streak FROM discord_chat_game_credits WHERE discord_id = ? ORDER BY id FOR UPDATE";
        String delete = "DELETE FROM discord_chat_game_credits WHERE discord_id = ? AND id <= ?";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                List<ChatGameCredit> credits = new ArrayList<>();
                long lastId = 0;
                try (PreparedStatement ps = conn.prepareStatement(select)) {
                    ps.setString(1, discordId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            lastId = rs.getLong("id");
                            credits.add(new ChatGameCredit(ChatGameType.fromName(rs.getString("game")), rs.getDouble("amount"),
                                    rs.getDouble("seconds"), rs.getInt("streak")));
                        }
                    }
                }
                if (!credits.isEmpty()) {
                    try (PreparedStatement ps = conn.prepareStatement(delete)) {
                        ps.setString(1, discordId);
                        ps.setLong(2, lastId);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
                return credits;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to take the chat game credits of Discord user " + discordId + ": " + e.getMessage());
        }
        return List.of();
    }

    /**
     * Loads every player's record in each chat game across all servers.
     *
     * @return The records of each player by game. Rows for games that no longer exist are skipped.
     */
    public Map<UUID, Map<ChatGameType, ChatGameStat>> loadAllChatGameStats() {
        String sql = "SELECT uuid, game, wins, earnings, best_time FROM player_chat_game_stats";
        Map<UUID, Map<ChatGameType, ChatGameStat>> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ChatGameType type = ChatGameType.fromName(rs.getString("game"));
                if (Objects.isNull(type)) {
                    continue;
                }
                ChatGameStat stat = new ChatGameStat(rs.getInt("wins"), rs.getDouble("earnings"), rs.getDouble("best_time"));
                result.computeIfAbsent(UUID.fromString(rs.getString("uuid")), uuid -> new EnumMap<>(ChatGameType.class)).put(type, stat);
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load chat game stats: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("chat game stats from MySQL", e);
        }
        return result;
    }

    /**
     * Saves the vote history JSON blob for a player.
     */
    public void saveVoteHistory(UUID uuid, String historyJson) {
        String sql = "INSERT INTO player_votes (uuid, vote_count, pending_vote_keys, pending_rare_keys, pending_epic_keys, pending_godly_keys, history_json) " +
                "VALUES (?, 0, 0, 0, 0, 0, ?) ON DUPLICATE KEY UPDATE history_json=VALUES(history_json)";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, historyJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save vote history for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns uuid for every row in player_votes.
     */
    public Map<UUID, int[]> loadAllVoteCounts() {
        String sql = "SELECT uuid, vote_count, pending_vote_keys, pending_rare_keys, pending_epic_keys, pending_godly_keys FROM player_votes";
        Map<UUID, int[]> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), new int[]{
                        rs.getInt("vote_count"),
                        rs.getInt("pending_vote_keys"),
                        rs.getInt("pending_rare_keys"),
                        rs.getInt("pending_epic_keys"),
                        rs.getInt("pending_godly_keys")
                });
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load vote counts: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("vote counts from MySQL", e);
            return null; // Query error
        }
        return result;
    }

    /**
     * Returns the history_json blob for a single player, or null if not found / on error.
     */
    public String loadVoteHistoryForPlayer(UUID uuid) {
        String sql = "SELECT history_json FROM player_votes WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("history_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load vote history for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    /**
     * Returns uuid - history_json for players that have vote history stored.
     */
    public Map<UUID, String> loadAllVoteHistories() {
        String sql = "SELECT uuid, history_json FROM player_votes WHERE history_json IS NOT NULL AND history_json != ''";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("history_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load vote histories: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("vote histories from MySQL", e);
            return null; // Query error
        }
        return result;
    }

    /**
     * Returns uuid - [quest_state_json, quest_progress_json] for all rows in player_quest_data.
     */
    public Map<UUID, String[]> loadAllQuestData() {
        String sql = "SELECT uuid, quest_state_json, quest_progress_json FROM player_quest_data";
        Map<UUID, String[]> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")),
                        new String[]{rs.getString("quest_state_json"), rs.getString("quest_progress_json")});
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all quest data: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all quest data from MySQL", e);
        }
        return result;
    }

    /**
     * Returns uuid - data_json for all login streak rows.
     */
    public Map<UUID, String> loadAllLoginStreaks() {
        String sql = "SELECT uuid, data_json FROM player_login_streaks";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all login streaks: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all login streaks from MySQL", e);
        }
        return result;
    }

    /**
     * Returns recipient_uuid - data_json for every row in player_mail.
     * Returns an empty map when the table is genuinely empty. Returns null on SQL failure
     * so callers can distinguish "no mail" from "query error". #195
     */
    public Map<UUID, String> loadAllMailData() {
        String sql = "SELECT recipient_uuid, data_json FROM player_mail";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("recipient_uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all mail: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all mail from MySQL", e);
            return null; // null = query error; empty map = table genuinely has no rows
        }
        return result;
    }

    /**
     * Returns uuid - data_json for all mount rows.
     */
    public Map<UUID, String> loadAllMountsData() {
        String sql = "SELECT uuid, data_json FROM player_mounts";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all mounts: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all mounts from MySQL", e);
        }
        return result;
    }

    /**
     * Returns uuid - data_json for all punishment rows.
     */
    public Map<UUID, String> loadAllPunishmentsData() {
        String sql = "SELECT uuid, data_json FROM server_punishments";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all punishments: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all punishments from MySQL", e);
        }
        return result;
    }

    public void publishMessage(String channel, String payloadJson, String originServer) {
        String sql = "INSERT INTO network_messages (channel, payload, origin_server) VALUES (?, ?, ?)";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, channel);
            ps.setString(2, payloadJson);
            ps.setString(3, originServer);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to publish message on " + channel + ": " + e.getMessage());
        }
    }

    /**
     * Polls for new messages since lastMessageId, excluding messages from thisServer.
     */
    public List<MessageRow> pollMessages(long lastMessageId, String thisServer) {
        String sql = "SELECT id, channel, payload FROM network_messages WHERE id > ? AND origin_server != ? ORDER BY id ASC";
        List<MessageRow> rows = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, lastMessageId);
            ps.setString(2, thisServer);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new MessageRow(rs.getLong("id"), rs.getString("channel"), rs.getString("payload")));
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to poll messages: " + e.getMessage());
        }
        return rows;
    }

    /**
     * Returns the current max message id (0 if table is empty). Used on startup to avoid replaying old messages.
     */
    public long getMaxMessageId() {
        String sql = "SELECT COALESCE(MAX(id), 0) FROM network_messages";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to get max message id: " + e.getMessage());
        }
        return 0L;
    }

    /**
     * Deletes messages older than 5 minutes to keep the table small.
     */
    public void cleanupMessages() {
        String sql = "DELETE FROM network_messages WHERE created_at < DATE_SUB(NOW(3), INTERVAL 5 MINUTE)";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to cleanup messages: " + e.getMessage());
        }
    }

    public void upsertRosterEntry(UUID uuid, String username, String nickname, String server,
            int rank, int councilRank, int saintRank, int architectRank, boolean vanished,
            String pronouns) {
        String sql = """
                INSERT INTO network_roster (uuid, username, nickname, server, `rank`, council_rank, saint_rank, architect_rank, vanished, pronouns)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE username=VALUES(username), nickname=VALUES(nickname), server=VALUES(server),
                `rank`=VALUES(`rank`), council_rank=VALUES(council_rank), saint_rank=VALUES(saint_rank),
                architect_rank=VALUES(architect_rank), vanished=VALUES(vanished), pronouns=VALUES(pronouns), afk=0
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, username);
            String safeNick = Objects.nonNull(nickname) ? nickname : "";
            if (safeNick.length() > 750) {
                safeNick = safeNick.substring(0, 750);
            }
            ps.setString(3, safeNick);
            ps.setString(4, server);
            ps.setInt(5, rank);
            ps.setInt(6, councilRank);
            ps.setInt(7, saintRank);
            ps.setInt(8, architectRank);
            ps.setBoolean(9, vanished);
            ps.setString(10, Objects.nonNull(pronouns) ? pronouns : "MALE");
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to upsert roster entry for " + uuid + ": " + e.getMessage());
        }
    }

    public void updateRosterPronouns(UUID uuid, String pronouns) {
        String sql = "UPDATE network_roster SET pronouns = ? WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, Objects.nonNull(pronouns) ? pronouns : "MALE");
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to update roster pronouns for " + uuid + ": " + e.getMessage());
        }
    }

    public void updateRosterNickname(UUID uuid, String nickname) {
        String sql = "UPDATE network_roster SET nickname = ? WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nickname);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to update roster nickname for " + uuid + ": " + e.getMessage());
        }
    }

    public void updateRosterVanished(UUID uuid, boolean vanished) {
        String sql = "UPDATE network_roster SET vanished = ? WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, vanished);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to update roster vanished for " + uuid + ": " + e.getMessage());
        }
    }

    public void updateRosterAfk(UUID uuid, boolean afk) {
        String sql = "UPDATE network_roster SET afk = ? WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, afk);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to update roster AFK status for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Removes the player's roster entry only if it still belongs to the given server.
     */
    public void removeRosterEntry(UUID uuid, String server) {
        String sql = "DELETE FROM network_roster WHERE uuid = ? AND server = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, server);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to remove roster entry for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Removes all roster entries for the given server. Used on startup/shutdown to prevent stale entries.
     */
    public void clearRosterForServer(String server) {
        try (Connection conn = dataSource.getConnection();
                PreparedStatement stmt = conn.prepareStatement(
                        "DELETE FROM network_roster WHERE server = ?")) {
            stmt.setString(1, server);
            stmt.executeUpdate();
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning("Failed to clear roster for server " + server + ": " + e.getMessage());
        }
    }

    /**
     * Loads all roster entries NOT from thisServer.
     */
    public Map<UUID, NetworkPlayer> loadRemoteRoster(String thisServer) {
        String sql = "SELECT uuid, username, nickname, server, `rank`, council_rank, saint_rank, architect_rank, vanished, pronouns FROM network_roster WHERE server != ?";
        Map<UUID, NetworkPlayer> roster = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, thisServer);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID uuid = UUID.fromString(rs.getString("uuid"));
                    String pronouns = rs.getString("pronouns");
                    roster.put(uuid, new NetworkPlayer(
                            uuid,
                            rs.getString("username"),
                            rs.getString("nickname"),
                            rs.getString("server"),
                            rs.getInt("rank"),
                            rs.getInt("council_rank"),
                            rs.getInt("saint_rank"),
                            rs.getInt("architect_rank"),
                            rs.getBoolean("vanished"),
                            "", "", // textures not stored in DB roster; populated via CH_JOIN
                            pronouns
                    ));
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load remote roster: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("remote roster from MySQL", e);
        }
        return roster;
    }

    public void saveAranarthPlayer(UUID uuid, String username, String dataJson) {
        String sql = """
                INSERT INTO aranarth_players (uuid, username, data_json)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE username=VALUES(username), data_json=VALUES(data_json)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, username);
            ps.setString(3, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save aranarth player " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns the data_json for the given uuid, or null if not found.
     */
    public String loadAranarthPlayerJson(UUID uuid) {
        String sql = "SELECT data_json FROM aranarth_players WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load aranarth player " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    /**
     * Saves kill/death data for a player. The data map uses worldPrefix strings as keys
     * (the same strings stored in kills_and_deaths.txt) mapped to int[]{kills, deaths}.
     */
    public void saveKillDeathData(UUID uuid, Map<String, int[]> data) {
        String deleteSql = "DELETE FROM player_kill_death WHERE uuid = ?";
        String insertSql = "INSERT INTO player_kill_death (uuid, target_uuid, kill_count, death_count) VALUES (?, ?, ?, ?)";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement del = conn.prepareStatement(deleteSql)) {
                del.setString(1, uuid.toString());
                del.executeUpdate();
            }
            try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                for (Map.Entry<String, int[]> entry : data.entrySet()) {
                    ins.setString(1, uuid.toString());
                    ins.setString(2, entry.getKey()); // worldPrefix stored as target_uuid column
                    ins.setInt(3, entry.getValue()[0]);
                    ins.setInt(4, entry.getValue()[1]);
                    ins.addBatch();
                }
                ins.executeBatch();
            }
            conn.commit();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save kill/death data for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns worldPrefix - int[]{kills, deaths}
     */
    public Map<String, int[]> loadKillDeathData(UUID uuid) {
        String sql = "SELECT target_uuid, kill_count, death_count FROM player_kill_death WHERE uuid = ?";
        Map<String, int[]> data = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    data.put(rs.getString("target_uuid"), new int[]{rs.getInt("kill_count"), rs.getInt("death_count")});
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load kill/death data for " + uuid + ": " + e.getMessage());
        }
        return data;
    }

    public void saveVoteData(UUID uuid, int voteCount, int voteKeys, int rareKeys, int epicKeys, int godlyKeys) {
        String sql = """
                INSERT INTO player_votes (uuid, vote_count, pending_vote_keys, pending_rare_keys, pending_epic_keys, pending_godly_keys)
                VALUES (?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE vote_count=VALUES(vote_count), pending_vote_keys=VALUES(pending_vote_keys),
                pending_rare_keys=VALUES(pending_rare_keys), pending_epic_keys=VALUES(pending_epic_keys),
                pending_godly_keys=VALUES(pending_godly_keys)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setInt(2, voteCount);
            ps.setInt(3, voteKeys);
            ps.setInt(4, rareKeys);
            ps.setInt(5, epicKeys);
            ps.setInt(6, godlyKeys);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save vote data for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Updates only the vote_count for a player. Used by the periodic sync so that
     * pending key counts written by explicit claim/award events are never overwritten
     * by potentially stale in-memory values from the other server.
     */
    public void saveVoteCountOnly(UUID uuid, int voteCount) {
        String sql = """
                INSERT INTO player_votes (uuid, vote_count, pending_vote_keys, pending_rare_keys, pending_epic_keys, pending_godly_keys)
                VALUES (?, ?, 0, 0, 0, 0)
                ON DUPLICATE KEY UPDATE vote_count=VALUES(vote_count)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setInt(2, voteCount);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save vote count for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns [voteCount, voteKeys, rareKeys, epicKeys, godlyKeys], or null if not found.
     */
    public int[] loadVoteData(UUID uuid) {
        String sql = "SELECT vote_count, pending_vote_keys, pending_rare_keys, pending_epic_keys, pending_godly_keys FROM player_votes WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new int[]{
                            rs.getInt("vote_count"),
                            rs.getInt("pending_vote_keys"),
                            rs.getInt("pending_rare_keys"),
                            rs.getInt("pending_epic_keys"),
                            rs.getInt("pending_godly_keys")
                    };
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load vote data for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    public void saveQuestData(UUID uuid, String questStateJson, String questProgressJson) {
        String sql = """
                INSERT INTO player_quest_data (uuid, quest_state_json, quest_progress_json)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE quest_state_json=VALUES(quest_state_json), quest_progress_json=VALUES(quest_progress_json)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, questStateJson);
            ps.setString(3, questProgressJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save quest data for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns [questStateJson, questProgressJson], or null if not found.
     */
    public String[] loadQuestData(UUID uuid) {
        String sql = "SELECT quest_state_json, quest_progress_json FROM player_quest_data WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new String[]{rs.getString("quest_state_json"), rs.getString("quest_progress_json")};
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load quest data for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    public void saveLoginStreak(UUID uuid, String dataJson) {
        String sql = """
                INSERT INTO player_login_streaks (uuid, data_json)
                VALUES (?, ?)
                ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save login streak for " + uuid + ": " + e.getMessage());
        }
    }

    public String loadLoginStreak(UUID uuid) {
        String sql = "SELECT data_json FROM player_login_streaks WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load login streak for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    public void saveAllMail(UUID recipientUuid, String dataJson) {
        // Delete existing rows for this recipient then insert a single blob row
        String deleteSql = "DELETE FROM player_mail WHERE recipient_uuid = ?";
        String insertSql = "INSERT INTO player_mail (recipient_uuid, data_json) VALUES (?, ?)";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement del = conn.prepareStatement(deleteSql)) {
                del.setString(1, recipientUuid.toString());
                del.executeUpdate();
            }
            if (Objects.nonNull(dataJson) && !dataJson.isEmpty()) {
                try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                    ins.setString(1, recipientUuid.toString());
                    ins.setString(2, dataJson);
                    ins.executeUpdate();
                }
            }
            conn.commit();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save mail for " + recipientUuid + ": " + e.getMessage());
        }
    }

    public String loadAllMail(UUID recipientUuid) {
        String sql = "SELECT data_json FROM player_mail WHERE recipient_uuid = ? ORDER BY created_at ASC LIMIT 1";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, recipientUuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load mail for " + recipientUuid + ": " + e.getMessage());
        }
        return null;
    }

    public void saveMountData(UUID uuid, String dataJson) {
        String sql = """
                INSERT INTO player_mounts (uuid, data_json)
                VALUES (?, ?)
                ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save mount data for " + uuid + ": " + e.getMessage());
        }
    }

    public String loadMountData(UUID uuid) {
        String sql = "SELECT data_json FROM player_mounts WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load mount data for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    public void savePunishments(UUID uuid, String dataJson) {
        String sql = """
                INSERT INTO server_punishments (uuid, data_json)
                VALUES (?, ?)
                ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save punishments for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * @param expiresAt When the ban ends in epoch milliseconds, or -1 for a permanent ban.
     */
    public void upsertNetworkBan(UUID uuid, String reason, long expiresAt) {
        String sql = """
                INSERT INTO network_bans (uuid, reason, expires_at)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE reason=VALUES(reason), expires_at=VALUES(expires_at)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, reason);
            ps.setLong(3, expiresAt);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save network ban for " + uuid + ": " + e.getMessage());
        }
    }

    public void deleteNetworkBan(UUID uuid) {
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement("DELETE FROM network_bans WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete network ban for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns {reason, expiresAtString} or null if the player is not banned.
     */
    public String[] loadNetworkBan(UUID uuid) {
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement("SELECT reason, expires_at FROM network_bans WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new String[]{rs.getString("reason"), String.valueOf(rs.getLong("expires_at"))};
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load network ban for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    public String loadPunishments(UUID uuid) {
        String sql = "SELECT data_json FROM server_punishments WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load punishments for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    public void saveBoosts(String dataJson) {
        String sql = """
                INSERT INTO server_boosts (id, data_json)
                VALUES (1, ?)
                ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save boosts: " + e.getMessage());
        }
    }

    public String loadBoosts() {
        String sql = "SELECT data_json FROM server_boosts WHERE id = 1";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getString("data_json");
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load boosts: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("boosts from MySQL", e);
        }
        return null;
    }

    public record ClaimedCoupon(String code, int remaining) {

    }

    /**
     * Inserts the given coupons into the shared pool, skipping codes that are already stored.
     *
     * @param coupons The coupons to insert.
     * @return {added, skipped}, or null if the import failed and nothing was committed.
     */
    public int[] importCoupons(List<Coupon> coupons) {
        String sql = "INSERT IGNORE INTO server_coupons (discount, code) VALUES (?, ?)";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int added = 0;
                for (Coupon coupon : coupons) {
                    ps.setInt(1, coupon.getDiscountPercentage());
                    ps.setString(2, coupon.getCode());
                    added += ps.executeUpdate();
                }
                conn.commit();
                return new int[]{added, coupons.size() - added};
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to import coupons: " + e.getMessage());
            return null;
        }
    }

    /**
     * Removes and returns the oldest coupon of the given discount tier.
     *
     * @param discount The discount tier (e.g. 10 or 30).
     * @return The claimed code and how many of that tier remain, or null if none are available.
     */
    public ClaimedCoupon claimCoupon(int discount) {
        String select = "SELECT id, code FROM server_coupons WHERE discount = ? ORDER BY id LIMIT 1 FOR UPDATE";
        String delete = "DELETE FROM server_coupons WHERE id = ?";
        String count = "SELECT COUNT(*) FROM server_coupons WHERE discount = ?";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Retry in case the other server deleted the selected row first
                for (int attempt = 0; attempt < 3; attempt++) {
                    long id;
                    String code;
                    try (PreparedStatement ps = conn.prepareStatement(select)) {
                        ps.setInt(1, discount);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                conn.commit();
                                return null;
                            }
                            id = rs.getLong("id");
                            code = rs.getString("code");
                        }
                    }
                    try (PreparedStatement ps = conn.prepareStatement(delete)) {
                        ps.setLong(1, id);
                        if (ps.executeUpdate() == 0) {
                            continue;
                        }
                    }
                    int remaining = 0;
                    try (PreparedStatement ps = conn.prepareStatement(count)) {
                        ps.setInt(1, discount);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                remaining = rs.getInt(1);
                            }
                        }
                    }
                    conn.commit();
                    return new ClaimedCoupon(code, remaining);
                }
                conn.commit();
                return null;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to claim a " + discount + "% coupon: " + e.getMessage());
            return null;
        }
    }

    /**
     * Saves a temp data row that expires after the given time.
     *
     * @return True if the row was saved.
     */
    public boolean saveTempData(String key, String valueJson, int ttlSeconds) {
        String sql = """
                INSERT INTO network_temp_data (key_name, value_json, expires_at)
                VALUES (?, ?, DATE_ADD(NOW(), INTERVAL ? SECOND))
                ON DUPLICATE KEY UPDATE value_json=VALUES(value_json), expires_at=VALUES(expires_at)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, key);
            ps.setString(2, valueJson);
            ps.setInt(3, ttlSeconds);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save temp data key=" + key + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Returns value_json or null if key not found or expired.
     */
    public String loadTempData(String key) {
        String sql = "SELECT value_json FROM network_temp_data WHERE key_name = ? AND expires_at > NOW()";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("value_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load temp data key=" + key + ": " + e.getMessage());
        }
        return null;
    }

    public void deleteTempData(String key) {
        String sql = "DELETE FROM network_temp_data WHERE key_name = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, key);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete temp data key=" + key + ": " + e.getMessage());
        }
    }

    /**
     * Cleans up expired temp data rows.
     */
    public void cleanupTempData() {
        String sql = "DELETE FROM network_temp_data WHERE expires_at <= NOW()";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to cleanup temp data: " + e.getMessage());
        }
    }

    public void saveServerDate(String dataJson) {
        String sql = "INSERT INTO server_date (id, data_json) VALUES (1, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save server_date: " + e.getMessage());
        }
    }

    public String loadServerDate() {
        String sql = "SELECT data_json FROM server_date WHERE id = 1";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getString("data_json");
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load server_date: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("server_date from MySQL", e);
        }
        return null;
    }

    public void saveHomepads(String dataJson) {
        String sql = "INSERT INTO server_homepads (id, data_json) VALUES (1, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save homepads: " + e.getMessage());
        }
    }

    public String loadHomepads() {
        String sql = "SELECT data_json FROM server_homepads WHERE id = 1";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getString("data_json");
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load homepads: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("homepads from MySQL", e);
        }
        return null;
    }

    public void saveWarps(String dataJson) {
        String sql = "INSERT INTO server_warps (id, data_json) VALUES (1, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save warps: " + e.getMessage());
        }
    }

    public String loadWarps() {
        String sql = "SELECT data_json FROM server_warps WHERE id = 1";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getString("data_json");
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load warps: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("warps from MySQL", e);
        }
        return null;
    }

    public void saveLockedContainers(String dataJson) {
        String sql = "INSERT INTO server_locked_containers (id, data_json) VALUES (1, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save locked containers: " + e.getMessage());
        }
    }

    public String loadLockedContainers() {
        String sql = "SELECT data_json FROM server_locked_containers WHERE id = 1";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getString("data_json");
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load locked containers: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("locked containers from MySQL", e);
        }
        return null;
    }

    public void saveGates(String dataJson) {
        String sql = "INSERT INTO server_gates (id, data_json) VALUES (1, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save gates: " + e.getMessage());
        }
    }

    public String loadGates() {
        String sql = "SELECT data_json FROM server_gates WHERE id = 1";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getString("data_json");
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load gates: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("gates from MySQL", e);
        }
        return null;
    }

    public void saveAvatars(String dataJson) {
        String sql = "INSERT INTO server_avatars (id, data_json) VALUES (1, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save avatars: " + e.getMessage());
        }
    }

    public String loadAvatars() {
        String sql = "SELECT data_json FROM server_avatars WHERE id = 1";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getString("data_json");
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load avatars: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("avatars from MySQL", e);
        }
        return null;
    }

    public void saveDominion(UUID id, String rawData) {
        String sql = "INSERT INTO server_dominions (id, raw_data) VALUES (?, ?) ON DUPLICATE KEY UPDATE raw_data=VALUES(raw_data)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id.toString());
            ps.setString(2, rawData);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save dominion " + id + ": " + e.getMessage());
        }
    }

    /**
     * Copies the given fields of sourceRow into the stored row of the dominion, leaving every other
     * field as stored.
     */
    public boolean mergeDominionFields(UUID id, String sourceRow, int[] fieldIndexes) {
        String select = "SELECT raw_data FROM server_dominions WHERE id = ? FOR UPDATE";
        String update = "UPDATE server_dominions SET raw_data = ? WHERE id = ?";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String stored;
                try (PreparedStatement ps = conn.prepareStatement(select)) {
                    ps.setString(1, id.toString());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.commit();
                            return false;
                        }
                        stored = rs.getString("raw_data");
                    }
                }
                String[] storedFields = stored.split("\\|", -1);
                String[] sourceFields = sourceRow.split("\\|", -1);
                for (int index : fieldIndexes) {
                    if (index < storedFields.length && index < sourceFields.length) {
                        storedFields[index] = sourceFields[index];
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(update)) {
                    ps.setString(1, String.join("|", storedFields));
                    ps.setString(2, id.toString());
                    ps.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to merge dominion " + id + ": " + e.getMessage());
        }
        return false;
    }

    public String loadDominion(UUID id) {
        String sql = "SELECT raw_data FROM server_dominions WHERE id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("raw_data");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load dominion " + id + ": " + e.getMessage());
        }
        return null;
    }

    public Map<UUID, String> loadAllDominions() {
        String sql = "SELECT id, raw_data FROM server_dominions";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("id")), rs.getString("raw_data"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all dominions: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all dominions from MySQL", e);
        }
        return result;
    }

    public void deleteDominion(UUID id) {
        String sql = "DELETE FROM server_dominions WHERE id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete dominion " + id + ": " + e.getMessage());
        }
    }

    public void deleteDominionPermissions(UUID dominionId) {
        String sql = "DELETE FROM server_dominion_permissions WHERE dominion_id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete dominion permissions for " + dominionId + ": " + e.getMessage());
        }
    }

    public void deleteDominionPlayerPerms(UUID dominionId) {
        String sql = "DELETE FROM server_dominion_player_perms WHERE dominion_id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete dominion player perms for " + dominionId + ": " + e.getMessage());
        }
    }

    public void deleteDefendersForDominion(UUID dominionId) {
        String sql = "DELETE FROM server_defenders WHERE dominion_id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete defenders for dominion " + dominionId + ": " + e.getMessage());
        }
    }

    public void saveDominionPermissions(UUID dominionId, String dataJson) {
        String sql = "INSERT INTO server_dominion_permissions (dominion_id, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save dominion permissions for " + dominionId + ": " + e.getMessage());
        }
    }

    public Map<UUID, String> loadAllDominionPermissions() {
        String sql = "SELECT dominion_id, data_json FROM server_dominion_permissions";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("dominion_id")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all dominion permissions: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all dominion permissions from MySQL", e);
        }
        return result;
    }

    public String loadDominionPermissionsById(UUID dominionId) {
        String sql = "SELECT data_json FROM server_dominion_permissions WHERE dominion_id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load permissions for dominion " + dominionId + ": " + e.getMessage());
        }
        return null;
    }

    public String loadDominionPlayerPermsById(UUID dominionId) {
        String sql = "SELECT data_json FROM server_dominion_player_perms WHERE dominion_id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load player perms for dominion " + dominionId + ": " + e.getMessage());
        }
        return null;
    }

    public void saveDominionPlayerPerms(UUID dominionId, String dataJson) {
        String sql = "INSERT INTO server_dominion_player_perms (dominion_id, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save dominion player perms for " + dominionId + ": " + e.getMessage());
        }
    }

    public Map<UUID, String> loadAllDominionPlayerPerms() {
        String sql = "SELECT dominion_id, data_json FROM server_dominion_player_perms";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("dominion_id")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all dominion player perms: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all dominion player perms from MySQL", e);
        }
        return result;
    }

    public void deleteDominionRegions(UUID dominionId) {
        String sql = "DELETE FROM server_dominion_regions WHERE dominion_id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete dominion regions for " + dominionId + ": " + e.getMessage());
        }
    }

    public void saveDominionRegions(UUID dominionId, String dataJson) {
        String sql = "INSERT INTO server_dominion_regions (dominion_id, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save dominion regions for " + dominionId + ": " + e.getMessage());
        }
    }

    public String loadDominionRegionsById(UUID dominionId) {
        String sql = "SELECT data_json FROM server_dominion_regions WHERE dominion_id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load regions for dominion " + dominionId + ": " + e.getMessage());
        }
        return null;
    }

    public Map<UUID, String> loadAllDominionRegions() {
        String sql = "SELECT dominion_id, data_json FROM server_dominion_regions";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("dominion_id")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all dominion regions: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all dominion regions from MySQL", e);
        }
        return result;
    }

    public void saveOutpost(UUID id, String dataJson) {
        String sql = "INSERT INTO server_outposts (id, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save outpost " + id + ": " + e.getMessage());
        }
    }

    public Map<UUID, String> loadAllOutposts() {
        String sql = "SELECT id, data_json FROM server_outposts";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("id")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all outposts: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all outposts from MySQL", e);
        }
        return result;
    }

    public void saveCreativePlot(String plotKey, String dataJson) {
        String sql = "INSERT INTO server_creative_plots (plot_key, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, plotKey);
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save creative plot " + plotKey + ": " + e.getMessage());
        }
    }

    public Map<String, String> loadAllCreativePlots() {
        String sql = "SELECT plot_key, data_json FROM server_creative_plots";
        Map<String, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(rs.getString("plot_key"), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load creative plots: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("creative plots from MySQL", e);
        }
        return result;
    }

    public void deleteCreativePlot(String plotKey) {
        String sql = "DELETE FROM server_creative_plots WHERE plot_key = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, plotKey);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete creative plot " + plotKey + ": " + e.getMessage());
        }
    }

    public void deleteOutpost(UUID id) {
        String sql = "DELETE FROM server_outposts WHERE id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete outpost " + id + ": " + e.getMessage());
        }
    }

    public void saveDefendersForDominion(UUID dominionId, String dataJson) {
        String sql = "INSERT INTO server_defenders (dominion_id, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dominionId.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save defenders for dominion " + dominionId + ": " + e.getMessage());
        }
    }

    public Map<UUID, String> loadAllDefenders() {
        String sql = "SELECT dominion_id, data_json FROM server_defenders";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("dominion_id")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all defenders: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all defenders from MySQL", e);
        }
        return result;
    }

    public void savePlayerToggles(UUID uuid, String dataJson) {
        String sql = "INSERT INTO player_toggles (uuid, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save player toggles for " + uuid + ": " + e.getMessage());
        }
    }

    public Map<UUID, String> loadAllPlayerToggles() {
        String sql = "SELECT uuid, data_json FROM player_toggles";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all player toggles: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all player toggles from MySQL", e);
        }
        return result;
    }

    public String loadPlayerToggles(UUID uuid) {
        String sql = "SELECT data_json FROM player_toggles WHERE uuid=?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load player toggles for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    public void savePlayerCompressible(UUID uuid, String dataJson) {
        String sql = "INSERT INTO player_compressible (uuid, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save player compressible for " + uuid + ": " + e.getMessage());
        }
    }

    public Map<UUID, String> loadAllPlayerCompressible() {
        String sql = "SELECT uuid, data_json FROM player_compressible";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all player compressible: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all player compressible from MySQL", e);
        }
        return result;
    }

    public void savePlayerSentinels(UUID uuid, String dataJson) {
        String sql = "INSERT INTO player_sentinels (uuid, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save player sentinels for " + uuid + ": " + e.getMessage());
        }
    }

    public Map<UUID, String> loadAllPlayerSentinels() {
        String sql = "SELECT uuid, data_json FROM player_sentinels";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all player sentinels: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all player sentinels from MySQL", e);
        }
        return result;
    }

    public String loadPlayerSentinels(UUID uuid) {
        String sql = "SELECT data_json FROM player_sentinels WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load player sentinels for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    /**
     * Rewrites the server shops while they are locked, so both servers saving at once cannot overwrite each other.
     *
     * @param merger Given the stored server shops JSON (or null), returns the JSON to store.
     * @return The JSON that was stored, or null if it failed.
     */
    public String mergeServerShops(UnaryOperator<String> merger) {
        String select = "SELECT data_json FROM server_shops WHERE id = 1 FOR UPDATE";
        String upsert = "INSERT INTO server_shops (id, data_json) VALUES (1, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String stored = null;
                try (PreparedStatement ps = conn.prepareStatement(select); ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        stored = rs.getString("data_json");
                    }
                }
                String merged = merger.apply(stored);
                if (!merged.equals(stored)) {
                    try (PreparedStatement ps = conn.prepareStatement(upsert)) {
                        ps.setString(1, merged);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
                return merged;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException | RuntimeException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to merge server shops: " + e.getMessage());
            return null;
        }
    }

    public String loadServerShops() {
        String sql = "SELECT data_json FROM server_shops WHERE id = 1";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getString("data_json");
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load server shops: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("server shops from MySQL", e);
        }
        return null;
    }

    public void saveMarketDynamic(String shopKey, double defaultSellPrice, double modifier, double pressure) {
        String sql = "INSERT INTO market_dynamics (shop_key, default_sell_price, current_price_modifier, sell_pressure) VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE default_sell_price=VALUES(default_sell_price), current_price_modifier=VALUES(current_price_modifier), sell_pressure=VALUES(sell_pressure)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, shopKey);
            ps.setDouble(2, defaultSellPrice);
            ps.setDouble(3, modifier);
            ps.setDouble(4, pressure);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save market dynamic for " + shopKey + ": " + e.getMessage());
        }
    }

    /**
     * Increments the sell_pressure for a shop by the given delta.
     */
    public void addMarketSellPressure(String shopKey, double delta) {
        String sql = "UPDATE market_dynamics SET sell_pressure = sell_pressure + ? WHERE shop_key = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, delta);
            ps.setString(2, shopKey);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to add market sell pressure for " + shopKey + ": " + e.getMessage());
        }
    }

    public List<Object[]> loadAllMarketDynamics() {
        String sql = "SELECT shop_key, default_sell_price, current_price_modifier, sell_pressure FROM market_dynamics";
        List<Object[]> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new Object[]{
                        rs.getString("shop_key"),
                        rs.getDouble("default_sell_price"),
                        rs.getDouble("current_price_modifier"),
                        rs.getDouble("sell_pressure")
                });
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load market dynamics: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("market dynamics from MySQL", e);
        }
        return result;
    }

    public void upsertTradeMarketData(TradeMarketData data) {
        String sql = "INSERT INTO trade_market_prices (market_key, display_name, material, item_model_key, total_value, total_units, first_price) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE " +
                "display_name=VALUES(display_name), total_value=VALUES(total_value), " +
                "total_units=VALUES(total_units), first_price=VALUES(first_price)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, data.getMarketKey());
            ps.setString(2, data.getDisplayName());
            ps.setString(3, data.getMaterial());
            ps.setString(4, data.getItemModelKey());
            ps.setDouble(5, data.getTotalValue());
            ps.setLong(6, data.getTotalUnits());
            ps.setDouble(7, data.getFirstPrice());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to upsert trade market data for " + data.getMarketKey() + ": " + e.getMessage());
        }
    }

    public List<TradeMarketData> loadAllTradeMarketData() {
        String sql = "SELECT market_key, display_name, material, item_model_key, total_value, total_units, first_price FROM trade_market_prices";
        List<TradeMarketData> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new TradeMarketData(
                        rs.getString("market_key"),
                        rs.getString("display_name"),
                        rs.getString("material"),
                        rs.getString("item_model_key"),
                        rs.getDouble("total_value"),
                        rs.getLong("total_units"),
                        rs.getDouble("first_price")
                ));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load trade market data: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("trade market data from MySQL", e);
        }
        return result;
    }

    /**
     * Rewrites every player's shops while they are locked, so both servers saving at once cannot overwrite each other.
     *
     * @param merger Given each player's stored shops JSON, returns the JSON to store for each player.
     * @return The JSON that was stored for each player, or null if it failed.
     */
    public Map<UUID, String> mergePlayerShops(Function<Map<UUID, String>, Map<UUID, String>> merger) {
        String select = "SELECT uuid, data_json FROM player_shops FOR UPDATE";
        String upsert = "INSERT INTO player_shops (uuid, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Map<UUID, String> stored = new HashMap<>();
                try (PreparedStatement ps = conn.prepareStatement(select); ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        stored.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
                    }
                }
                Map<UUID, String> merged = merger.apply(stored);
                try (PreparedStatement ps = conn.prepareStatement(upsert)) {
                    for (Map.Entry<UUID, String> entry : merged.entrySet()) {
                        if (entry.getValue().equals(stored.get(entry.getKey()))) {
                            continue;
                        }
                        ps.setString(1, entry.getKey().toString());
                        ps.setString(2, entry.getValue());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                conn.commit();
                return merged;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException | RuntimeException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to merge player shops: " + e.getMessage());
            return null;
        }
    }

    public Map<UUID, String> loadAllPlayerShops() {
        String sql = "SELECT uuid, data_json FROM player_shops";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all player shops: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all player shops from MySQL", e);
        }
        return result;
    }

    public void savePlayerShopLocation(UUID uuid, String dataJson) {
        String sql = "INSERT INTO player_shop_locations (uuid, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save player shop location for " + uuid + ": " + e.getMessage());
        }
    }

    public void deletePlayerShopLocation(UUID uuid) {
        String sql = "DELETE FROM player_shop_locations WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete player shop location for " + uuid + ": " + e.getMessage());
        }
    }

    public Map<UUID, String> loadAllPlayerShopLocations() {
        String sql = "SELECT uuid, data_json FROM player_shop_locations";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all player shop locations: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all player shop locations from MySQL", e);
        }
        return result;
    }

    /**
     * Atomically adds the amount to the owner's net shop earnings, so both servers can write concurrently.
     */
    public void addPlayerShopEarnings(UUID uuid, double amount) {
        String sql = "INSERT INTO player_shop_earnings (uuid, earnings) VALUES (?, ?) ON DUPLICATE KEY UPDATE earnings = earnings + VALUES(earnings)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setDouble(2, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to add player shop earnings for " + uuid + ": " + e.getMessage());
        }
    }

    public Map<UUID, Double> loadAllPlayerShopEarnings() {
        String sql = "SELECT uuid, earnings FROM player_shop_earnings";
        Map<UUID, Double> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getDouble("earnings"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all player shop earnings: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all player shop earnings from MySQL", e);
        }
        return result;
    }

    public void savePlayerShopCollaborators(UUID uuid, String dataJson) {
        String sql = "INSERT INTO player_shop_collaborators (uuid, data_json) VALUES (?, ?) ON DUPLICATE KEY UPDATE data_json=VALUES(data_json)";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, dataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save player shop collaborators for " + uuid + ": " + e.getMessage());
        }
    }

    public Map<UUID, String> loadAllPlayerShopCollaborators() {
        String sql = "SELECT uuid, data_json FROM player_shop_collaborators";
        Map<UUID, String> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")), rs.getString("data_json"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all player shop collaborators: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all player shop collaborators from MySQL", e);
        }
        return result;
    }

    public void saveLastLocation(UUID uuid, String server, String world,
            double x, double y, double z, float yaw, float pitch) {
        String sql = """
                INSERT INTO player_last_location (uuid, server, world, x, y, z, yaw, pitch)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE server=VALUES(server), world=VALUES(world),
                x=VALUES(x), y=VALUES(y), z=VALUES(z), yaw=VALUES(yaw), pitch=VALUES(pitch)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, server);
            ps.setString(3, world);
            ps.setDouble(4, x);
            ps.setDouble(5, y);
            ps.setDouble(6, z);
            ps.setFloat(7, yaw);
            ps.setFloat(8, pitch);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save last location for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Records when players were last seen on the network. An older time never replaces a newer one,
     * so each server can safely submit what it knows.
     *
     * @param lastSeenTimes The time in milliseconds each player was last seen.
     */
    public void savePlayerLastSeen(Map<UUID, Long> lastSeenTimes) {
        if (lastSeenTimes.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO player_last_seen (uuid, last_seen) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE last_seen = GREATEST(last_seen, VALUES(last_seen))
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Map.Entry<UUID, Long> entry : lastSeenTimes.entrySet()) {
                ps.setString(1, entry.getKey().toString());
                ps.setLong(2, entry.getValue());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save last seen times: " + e.getMessage());
        }
    }

    /**
     * Provides when the player was last seen on the network.
     *
     * @param uuid The player.
     * @return The time in milliseconds, or 0 if it is not known.
     */
    public long loadPlayerLastSeen(UUID uuid) {
        String sql = "SELECT last_seen FROM player_last_seen WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("last_seen");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load last seen time for " + uuid + ": " + e.getMessage());
        }
        return 0;
    }

    /**
     * Returns all UUIDs in the original players table.
     */
    public List<UUID> loadAllOriginalPlayers() {
        String sql = "SELECT uuid FROM server_original_players";
        List<UUID> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(UUID.fromString(rs.getString("uuid")));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load original players: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("original players from MySQL", e);
        }
        return result;
    }

    /**
     * Adds or removes a single row in server_original_players. Writes per row rather than replacing the
     * whole table so a stale in-memory list on one server can never wipe a change made on the other.
     */
    public void setOriginalPlayer(UUID uuid, boolean isOriginal) {
        String sql = isOriginal
                ? "INSERT IGNORE INTO server_original_players (uuid) VALUES (?)"
                : "DELETE FROM server_original_players WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save original player " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Adds any UUIDs not already present in server_original_players. Used for one-time file migration.
     */
    public void mergeOriginalPlayers(List<UUID> uuids) {
        if (uuids.isEmpty()) {
            return;
        }
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(
                        "INSERT IGNORE INTO server_original_players (uuid) VALUES (?)")) {
            for (UUID uuid : uuids) {
                ps.setString(1, uuid.toString());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to merge original players: " + e.getMessage());
        }
    }

    /**
     * Returns the player's last logout location, or null if none recorded yet.
     */
    public LastLocation loadLastLocation(UUID uuid) {
        String sql = "SELECT server, world, x, y, z, yaw, pitch FROM player_last_location WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new LastLocation(
                            rs.getString("server"),
                            rs.getString("world"),
                            rs.getDouble("x"),
                            rs.getDouble("y"),
                            rs.getDouble("z"),
                            rs.getFloat("yaw"),
                            rs.getFloat("pitch")
                    );
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load last location for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    /**
     * Loads all brew unlocks for all players from MySQL.
     */
    public Map<UUID, Set<String>> loadAllBrewUnlocks() {
        String sql = "SELECT uuid, recipe_id FROM player_brew_unlocks";
        Map<UUID, Set<String>> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                UUID uuid = UUID.fromString(rs.getString("uuid"));
                result.computeIfAbsent(uuid, k -> new HashSet<>()).add(rs.getString("recipe_id"));
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load brew unlocks: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("brew unlocks from MySQL", e);
        }
        return result;
    }

    /**
     * Persists a single brew unlock for the given player. Uses INSERT IGNORE so duplicates are silently skipped.
     */
    public void saveBrewUnlock(UUID uuid, String recipeId) {
        String sql = "INSERT IGNORE INTO player_brew_unlocks (uuid, recipe_id) VALUES (?, ?)";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, recipeId);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save brew unlock for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Batch-inserts a set of brew unlocks for one player. Used for one-time YAML-DB migration.
     */
    public void saveBrewUnlocksBulk(UUID uuid, Set<String> recipeIds) {
        if (recipeIds.isEmpty()) {
            return;
        }
        String sql = "INSERT IGNORE INTO player_brew_unlocks (uuid, recipe_id) VALUES (?, ?)";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String recipeId : recipeIds) {
                ps.setString(1, uuid.toString());
                ps.setString(2, recipeId);
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to bulk-save brew unlocks for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Loads every relic instance, destroyed ones included.
     *
     * @return The relic instances.
     */
    public List<Relic> loadAllRelics() {
        String sql = "SELECT * FROM relic_instances";
        List<Relic> relics = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Relic relic = readRelic(rs);
                if (Objects.nonNull(relic)) {
                    relics.add(relic);
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load relics: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("relics from MySQL", e);
        }
        return relics;
    }

    /**
     * Loads a single relic instance. Errors are thrown rather than logged, so a failed query is never mistaken for a
     * relic that does not exist.
     *
     * @param id The relic id.
     * @return The relic, or null if it does not exist.
     * @throws SQLException If the query failed.
     */
    public Relic loadRelic(UUID id) throws SQLException {
        String sql = "SELECT * FROM relic_instances WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return readRelic(rs);
                }
            }
        }
        return null;
    }

    /**
     * Inserts or updates a relic instance.
     *
     * @param relic The relic.
     */
    public void saveRelic(Relic relic) {
        String sql = """
                INSERT INTO relic_instances (id, type, owner_uuid, first_owner_uuid, obtained_at, lock_until, holder_uuid,
                holder_server, status, destroyed_cause, destroyed_at, owned_since, custom_name, enchantments)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE owner_uuid=VALUES(owner_uuid), lock_until=VALUES(lock_until), owned_since=VALUES(owned_since),
                holder_uuid=VALUES(holder_uuid),
                holder_server=VALUES(holder_server), status=VALUES(status), destroyed_cause=VALUES(destroyed_cause),
                destroyed_at=VALUES(destroyed_at), custom_name=VALUES(custom_name), enchantments=VALUES(enchantments)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, relic.getId().toString());
            ps.setString(2, relic.getType().getId());
            ps.setString(3, relic.getOwnerUuid().toString());
            ps.setString(4, relic.getFirstOwnerUuid().toString());
            ps.setLong(5, relic.getObtainedAt());
            ps.setLong(6, relic.getLockUntil());
            ps.setString(7, Objects.isNull(relic.getHolderUuid()) ? null : relic.getHolderUuid().toString());
            ps.setString(8, relic.getHolderServer());
            ps.setString(9, relic.getStatus().getId());
            ps.setString(10, Objects.isNull(relic.getDestroyedCause()) ? null : relic.getDestroyedCause().getId());
            ps.setLong(11, relic.getDestroyedAt());
            ps.setLong(12, relic.getOwnedSince());
            ps.setString(13, relic.getCustomName());
            ps.setString(14, relic.getEnchantments());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save relic " + relic.getId() + ": " + e.getMessage());
        }
    }

    /**
     * Reads the relic in the current row of the result set.
     */
    private Relic readRelic(ResultSet rs) throws SQLException {
        RelicType type = RelicType.fromId(rs.getString("type"));
        if (Objects.isNull(type)) {
            AranarthCore.getInstance().getLogger().warning("[DB] Skipped relic " + rs.getString("id") + " of unknown type " + rs.getString("type"));
            return null;
        }

        Relic relic = new Relic(UUID.fromString(rs.getString("id")), type, UUID.fromString(rs.getString("owner_uuid")),
                UUID.fromString(rs.getString("first_owner_uuid")), rs.getLong("obtained_at"));
        relic.setLockUntil(rs.getLong("lock_until"));
        // Relics saved before the column existed have 0, so they keep their claim time
        long ownedSince = rs.getLong("owned_since");
        if (ownedSince > 0) {
            relic.setOwnedSince(ownedSince);
        }
        String holder = rs.getString("holder_uuid");
        if (Objects.nonNull(holder)) {
            relic.setHolderUuid(UUID.fromString(holder));
        }
        relic.setHolderServer(rs.getString("holder_server"));
        relic.setStatus(RelicStatus.fromId(rs.getString("status")));
        relic.setDestroyedCause(RelicDestroyCause.fromId(rs.getString("destroyed_cause")));
        relic.setDestroyedAt(rs.getLong("destroyed_at"));
        relic.setCustomName(rs.getString("custom_name"));
        relic.setEnchantments(rs.getString("enchantments"));
        return relic;
    }

    /**
     * Loads every player's relic mission progress.
     *
     * @return The progress entries.
     */
    public List<RelicProgress> loadAllRelicProgress() {
        String sql = "SELECT uuid, type, progress, unlocked_at, claimed_at FROM player_relic_progress";
        List<RelicProgress> entries = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                RelicType type = RelicType.fromId(rs.getString("type"));
                if (Objects.isNull(type)) {
                    continue;
                }
                RelicProgress relicProgress = new RelicProgress(UUID.fromString(rs.getString("uuid")), type);
                relicProgress.setProgress(rs.getDouble("progress"));
                relicProgress.setUnlockedAt(rs.getLong("unlocked_at"));
                relicProgress.setClaimedAt(rs.getLong("claimed_at"));
                entries.add(relicProgress);
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load relic progress: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("relic progress from MySQL", e);
        }
        return entries;
    }

    /**
     * Inserts or updates the relic mission progress entries in one batch. Progress, unlocks and claims only ever move
     * forward here, so a late write from the other server can never undo a claim; use {@link #overwriteRelicProgress}
     * to lower them.
     *
     * @param entries The progress entries.
     */
    public void saveRelicProgress(Collection<RelicProgress> entries) {
        if (entries.isEmpty()) {
            return;
        }

        String sql = """
                INSERT INTO player_relic_progress (uuid, type, progress, unlocked_at, claimed_at)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE progress=GREATEST(progress, VALUES(progress)),
                    unlocked_at=IF(unlocked_at > 0, unlocked_at, VALUES(unlocked_at)),
                    claimed_at=IF(claimed_at > 0, claimed_at, VALUES(claimed_at))
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            for (RelicProgress entry : entries) {
                ps.setString(1, entry.getUuid().toString());
                ps.setString(2, entry.getType().getId());
                ps.setDouble(3, entry.getProgress());
                ps.setLong(4, entry.getUnlockedAt());
                ps.setLong(5, entry.getClaimedAt());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save relic progress: " + e.getMessage());
        }
    }

    /**
     * Writes the relic mission progress exactly as given, even if it is lower than what is stored. Used by the admin
     * commands that reset or set progress.
     *
     * @param relicProgress The progress.
     */
    public void overwriteRelicProgress(RelicProgress relicProgress) {
        String sql = """
                INSERT INTO player_relic_progress (uuid, type, progress, unlocked_at, claimed_at)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE progress=VALUES(progress), unlocked_at=VALUES(unlocked_at), claimed_at=VALUES(claimed_at)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, relicProgress.getUuid().toString());
            ps.setString(2, relicProgress.getType().getId());
            ps.setDouble(3, relicProgress.getProgress());
            ps.setLong(4, relicProgress.getUnlockedAt());
            ps.setLong(5, relicProgress.getClaimedAt());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to overwrite relic progress: " + e.getMessage());
        }
    }

    /**
     * Marks an unlocked relic as claimed, only if it is unlocked and not claimed yet. Both servers share the row, so
     * exactly one claim can ever succeed.
     *
     * @param uuid The player's UUID.
     * @param type The relic type.
     * @param claimedAt When it is claimed (epoch ms).
     * @return True if this call claimed it.
     * @throws SQLException If the database could not be reached.
     */
    public boolean claimRelicUnlock(UUID uuid, RelicType type, long claimedAt) throws SQLException {
        String sql = "UPDATE player_relic_progress SET claimed_at = ? WHERE uuid = ? AND type = ? AND unlocked_at > 0 AND claimed_at = 0";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, claimedAt);
            ps.setString(2, uuid.toString());
            ps.setString(3, type.getId());
            return ps.executeUpdate() == 1;
        }
    }

    public void saveJobData(UUID uuid, String json) {
        String sql = """
                INSERT INTO player_jobs (uuid, job_data_json)
                VALUES (?, ?)
                ON DUPLICATE KEY UPDATE job_data_json=VALUES(job_data_json)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, json);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save job data for " + uuid + ": " + e.getMessage());
        }
    }

    public String loadJobData(UUID uuid) {
        String sql = "SELECT job_data_json FROM player_jobs WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("job_data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load job data for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    /**
     * Row returned by {@link #loadAllJobEntries()}.
     */
    public record JobTopEntry(UUID uuid, String username, String jobDataJson) {

    }

    /**
     * Returns all job rows joined with player usernames for the /jobs top command.
     */
    public List<JobTopEntry> loadAllJobEntries() {
        String sql = "SELECT pj.uuid, COALESCE(ap.username, '') AS username, pj.job_data_json " +
                "FROM player_jobs pj " +
                "LEFT JOIN aranarth_players ap ON ap.uuid = pj.uuid";
        List<JobTopEntry> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String uuidStr = rs.getString("uuid");
                String json = rs.getString("job_data_json");
                if (Objects.isNull(uuidStr) || Objects.isNull(json) || json.isEmpty()) {
                    continue;
                }
                String username = rs.getString("username");
                try {
                    result.add(new JobTopEntry(UUID.fromString(uuidStr), Objects.nonNull(username) ? username : "", json));
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load job entries: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("job entries from MySQL", e);
        }
        return result;
    }

    /**
     * Returns the job_data_json for the given username (case-insensitive), or null if not found.
     */
    public String loadJobDataByUsername(String username) {
        String sql = "SELECT pj.job_data_json FROM player_jobs pj " +
                "JOIN aranarth_players ap ON ap.uuid = pj.uuid " +
                "WHERE LOWER(ap.username) = LOWER(?)";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("job_data_json");
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load job data for username " + username + ": " + e.getMessage());
        }
        return null;
    }

    public void saveBlacklistPresets(UUID uuid, int activePresetIndex, String presetDataJson) {
        String sql = """
                INSERT INTO player_blacklist_presets (uuid, active_preset_index, preset_data_json)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE active_preset_index=VALUES(active_preset_index), preset_data_json=VALUES(preset_data_json)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setInt(2, activePresetIndex);
            ps.setString(3, presetDataJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to save blacklist presets for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns [activePresetIndex, presetDataJson] or null if not found.
     */
    public Object[] loadBlacklistPresets(UUID uuid) {
        String sql = "SELECT active_preset_index, preset_data_json FROM player_blacklist_presets WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Object[]{rs.getInt("active_preset_index"), rs.getString("preset_data_json")};
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load blacklist presets for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    public void upsertReaperInventory(UUID uuid, String dropsB64, long deathTime, String deathWorld, double deathX, double deathY, double deathZ,
            String deathServer) {
        String sql = """
                INSERT INTO player_reaper (uuid, drops_b64, death_time, death_world, death_x, death_y, death_z, death_server)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE drops_b64=VALUES(drops_b64), death_time=VALUES(death_time),
                death_world=VALUES(death_world), death_x=VALUES(death_x), death_y=VALUES(death_y), death_z=VALUES(death_z),
                death_server=VALUES(death_server)
                """;
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, dropsB64);
            ps.setLong(3, deathTime);
            ps.setString(4, deathWorld);
            ps.setDouble(5, deathX);
            ps.setDouble(6, deathY);
            ps.setDouble(7, deathZ);
            ps.setString(8, deathServer);
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to upsert reaper inventory for " + uuid + ": " + e.getMessage());
        }
    }

    /**
     * Returns {dropsB64, deathTimeString, deathWorld, deathXStr, deathYStr, deathZStr, deathServer} or null if not found.
     * deathServer is null for entries saved before it was recorded.
     */
    public String[] loadReaperInventory(UUID uuid) {
        String sql = "SELECT drops_b64, death_time, death_world, death_x, death_y, death_z, death_server FROM player_reaper WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new String[]{
                            rs.getString("drops_b64"),
                            String.valueOf(rs.getLong("death_time")),
                            rs.getString("death_world"),
                            String.valueOf(rs.getDouble("death_x")),
                            String.valueOf(rs.getDouble("death_y")),
                            String.valueOf(rs.getDouble("death_z")),
                            rs.getString("death_server")
                    };
                }
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load reaper inventory for " + uuid + ": " + e.getMessage());
        }
        return null;
    }

    /**
     * Deletes the Reaper Inventory only if it is still the one from the given death. Returns true if
     * this call removed it, so a death can only ever be claimed once across both servers.
     */
    public boolean claimReaperInventory(UUID uuid, long deathTime) {
        String sql = "DELETE FROM player_reaper WHERE uuid = ? AND death_time = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setLong(2, deathTime);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to claim reaper inventory for " + uuid + ": " + e.getMessage());
            return false;
        }
    }

    public void deleteReaperInventory(UUID uuid) {
        String sql = "DELETE FROM player_reaper WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to delete reaper inventory for " + uuid + ": " + e.getMessage());
        }
    }

    public void deleteExpiredReaperInventories(long expiryMs) {
        String sql = "DELETE FROM player_reaper WHERE death_time < ?";
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, System.currentTimeMillis() - expiryMs);
            int deleted = ps.executeUpdate();
            if (deleted > 0) {
                AranarthCore.getInstance().getLogger().info("Purged " + deleted + " expired reaper inventories");
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to purge expired reaper inventories: " + e.getMessage());
        }
    }

    /**
     * Returns uuid - [activePresetIndex, presetDataJson] for all rows.
     */
    public Map<UUID, Object[]> loadAllBlacklistPresets() {
        String sql = "SELECT uuid, active_preset_index, preset_data_json FROM player_blacklist_presets";
        Map<UUID, Object[]> result = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.put(UUID.fromString(rs.getString("uuid")),
                        new Object[]{rs.getInt("active_preset_index"), rs.getString("preset_data_json")});
            }
        } catch (SQLException e) {
            AranarthCore.getInstance().getLogger().warning("[DB] Failed to load all blacklist presets: " + e.getMessage());
            DataSafetyUtils.reportLoadFailure("all blacklist presets from MySQL", e);
        }
        return result;
    }
}
