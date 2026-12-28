package org.hwyl.sexytopo.control.stats;

import java.io.File;
import java.nio.file.Files;
import org.junit.Assert;
import org.junit.Test;

public class UsageStatsTest {

    private static File tempFile() throws Exception {
        File file = Files.createTempFile("usage", ".json").toFile();
        Assert.assertTrue(file.delete());
        file.deleteOnExit();
        return file;
    }

    @Test
    public void testUsesAndTimesAreCounted() throws Exception {
        UsageStats stats = new UsageStats(tempFile());
        stats.add("button:undo", 1, 0, 10);
        stats.add("button:undo", 1, 0, 20);
        stats.add("time_in_mode:CREATE", 0, 4000, 30);

        Assert.assertEquals("button:undo", stats.getEntries().get(0).getKey());
        Assert.assertEquals(2, stats.getEntries().get(0).getCount());
        Assert.assertEquals(20, stats.getEntries().get(0).getLastUsed());
        Assert.assertEquals(4000, stats.getEntries().get(1).getMillis());
    }

    @Test
    public void testTheTallySurvivesBeingSaved() throws Exception {
        File file = tempFile();
        UsageStats stats = new UsageStats(file);
        stats.add("tool:PENCIL", 3, 0, 5);
        stats.flush();

        UsageStats reloaded = new UsageStats(file);

        Assert.assertEquals(1, reloaded.getEntries().size());
        Assert.assertEquals(3, reloaded.getEntries().get(0).getCount());
    }

    @Test
    public void testCsvHasAHeaderAndARowPerKey() throws Exception {
        UsageStats stats = new UsageStats(tempFile());
        stats.add("a", 2, 1500, 7);
        stats.add("b", 1, 0, 8);

        String[] lines = stats.toCsv().split("\n");

        Assert.assertEquals("key,uses,seconds,last_used", lines[0]);
        Assert.assertEquals("a,2,1.5,7", lines[1]);
        Assert.assertEquals("b,1,0.0,8", lines[2]);
    }

    @Test
    public void testResetEmptiesTheTally() throws Exception {
        UsageStats stats = new UsageStats(tempFile());
        stats.add("a", 1, 0, 1);

        stats.reset();

        Assert.assertTrue(stats.getEntries().isEmpty());
    }

    @Test
    public void testAnUnreadableFileIsStartedAfresh() throws Exception {
        File file = tempFile();
        Files.write(file.toPath(), "not json".getBytes());

        UsageStats stats = new UsageStats(file);

        Assert.assertTrue(stats.getEntries().isEmpty());
    }
}
