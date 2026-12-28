package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.JobType;
import com.aearost.aranarthcore.objects.JobData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.nio.file.Files;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests that the remaining data files are unchanged after being loaded and saved again.
 */
class DataFileTest extends PersistenceTestSupport {

    private static final String A = "00000000-0000-0000-0000-00000000000a";
    private static final String B = "00000000-0000-0000-0000-00000000000b";

    private void assertUnchanged(String file, Executable load, Executable save, String... rows) throws Throwable {
        write(file, rows);
        load.execute();
        DataSafetyUtils.finishLoading();
        Files.delete(dataFolder.resolve(file));
        save.execute();
        assertEquals(Set.of(rows), Set.copyOf(readRows(file)));
    }

    @Test
    void homepads() throws Throwable {
        assertUnchanged("homepads.txt", PersistenceUtils::loadHomepads, PersistenceUtils::saveHomepads,
                "Farm|world|1.5|64.0|-3.5|90.0|0.0|WHEAT", "NEW|smp:world|8.0|70.0|8.0|0.0|0.0|HEAVY_WEIGHTED_PRESSURE_PLATE");
    }

    @Test
    void warps() throws Throwable {
        assertUnchanged("warps.txt", PersistenceUtils::loadWarps, PersistenceUtils::saveWarps,
                "&eTutorial|spawn|0.5|101.0|0.5|180.0|0.0|BOOK");
    }

    @Test
    void lockedContainers() throws Throwable {
        assertUnchanged("lockedcontainers.txt", PersistenceUtils::loadLockedContainers, PersistenceUtils::saveLockedContainers,
                A + "|" + A + "***" + B + "|world|1|64|2|2|64|2", B + "|" + B + "|resource|-5|12|-9|||");
    }

    @Test
    void punishments() throws Throwable {
        assertUnchanged("punishments.txt", PersistenceUtils::loadPunishments, PersistenceUtils::savePunishments,
                A + "|1700000000000|MUTE|Spamming|CONSOLE", A + "|1700000001000|WARN|Being rude|" + B + "|chat");
    }

    @Test
    void killsAndDeaths() throws Throwable {
        assertUnchanged("kills_and_deaths.txt", PersistenceUtils::loadKillDeathCount, PersistenceUtils::saveKillDeathCount,
                A + "|world|12|3", A + "|arena|7|9", B + "|smp|0|1");
    }

    @Test
    void loginStreaks() throws Throwable {
        assertUnchanged("login_streaks.txt", PersistenceUtils::loadLoginStreaks, PersistenceUtils::saveLoginStreaks,
                A + "|4|20000|20001", B + "|1|19000|19000");
    }

    @Test
    void mail() throws Throwable {
        assertUnchanged("mail.txt", PersistenceUtils::loadMail, PersistenceUtils::saveMail,
                A + "|" + B + "|1700000000000|Meet at spawn | bring food", B + "|" + A + "|1700000001000|Ok");
    }

    @Test
    void crateKeys() throws Throwable {
        assertUnchanged("vote_keys.txt", PersistenceUtils::loadVoteKeys, PersistenceUtils::saveVoteKeys, A + "|3");
        assertUnchanged("rare_keys.txt", PersistenceUtils::loadRareKeys, PersistenceUtils::saveRareKeys, A + "|2");
        assertUnchanged("epic_keys.txt", PersistenceUtils::loadEpicKeys, PersistenceUtils::saveEpicKeys, B + "|5");
        assertUnchanged("godly_keys.txt", PersistenceUtils::loadGodlyKeys, PersistenceUtils::saveGodlyKeys, B + "|1");
    }

    @Test
    void jobs() {
        JobData jobs = new JobData();
        jobs.setActiveJobs(List.of(JobType.values()[0], JobType.values()[1]));
        jobs.setTotalXp(JobType.values()[0], 1234.5);
        jobs.setLastLeftAt(99L);

        String json = PersistenceUtils.serializeJobData(jobs);

        assertEquals(json, PersistenceUtils.serializeJobData(PersistenceUtils.deserializeJobData(json)));
        assertEquals(1234.5, PersistenceUtils.deserializeJobData(json).getTotalXp(JobType.values()[0]));
    }

    @Test
    void aDamagedRowStopsTheStartupInsteadOfBeingDropped() throws Exception {
        write("warps.txt", "Tutorial|spawn|zero|101.0|0.5|180.0|0.0|BOOK");

        assertThrows(RuntimeException.class, PersistenceUtils::loadWarps);
        assertFalse(DataSafetyUtils.isSavingAllowed());
    }
}
