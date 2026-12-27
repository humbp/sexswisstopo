package org.hwyl.sexytopo.control;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DebugFileLogTest {

    @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private File logDirectory;

    @Before
    public void setUp() throws Exception {
        DebugFileLog.resetForTesting();
        logDirectory = new File(temporaryFolder.getRoot(), "debuglog");
    }

    @After
    public void tearDown() throws Exception {
        DebugFileLog.resetForTesting();
    }

    private String readCurrent() throws Exception {
        File file = new File(logDirectory, "sexytopo-debug.log");
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void testHexFormatsBytesAsLowerCaseSeparatedPairs() {
        Assert.assertEquals("00 0a ff", DebugFileLog.hex(new byte[] {0x00, 0x0a, (byte) 0xff}));
    }

    @Test
    public void testHexCopesWithNullAndEmpty() {
        Assert.assertEquals("null", DebugFileLog.hex(null));
        Assert.assertEquals("", DebugFileLog.hex(new byte[] {}));
    }

    @Test
    public void testLineContainsLevelThreadSourceAndMessage() {
        String line = DebugFileLog.formatLine(0L, "W", "main", "distox-socket", "it broke");
        Assert.assertTrue(line, line.contains(" W [main] distox-socket: it broke"));
    }

    @Test
    public void testWrittenLinesAppearAfterTheSessionHeader() throws Exception {
        DebugFileLog.initialise(logDirectory, 100_000, "test header\n");
        DebugFileLog.write("I", "test", "first line");
        DebugFileLog.write("E", "test", "second line");
        DebugFileLog.flush();

        String content = readCurrent();
        int header = content.indexOf("test header");
        int first = content.indexOf("first line");
        int second = content.indexOf("second line");
        Assert.assertTrue(content, header >= 0);
        Assert.assertTrue(content, first > header);
        Assert.assertTrue(content, second > first);
    }

    @Test
    public void testExceptionsAreLoggedWithStackTrace() throws Exception {
        DebugFileLog.initialise(logDirectory, 100_000, "header\n");
        DebugFileLog.writeException("test", "went wrong", new IllegalStateException("boom"));
        DebugFileLog.flush();

        String content = readCurrent();
        Assert.assertTrue(content, content.contains("went wrong"));
        Assert.assertTrue(content, content.contains("IllegalStateException: boom"));
        Assert.assertTrue(content, content.contains("testExceptionsAreLoggedWithStackTrace"));
    }

    @Test
    public void testFullFileIsKeptAsPreviousAndLoggingContinues() throws Exception {
        DebugFileLog.initialise(logDirectory, 2_000, "header\n");
        for (int i = 0; i < 100; i++) {
            DebugFileLog.write("I", "test", "message number " + i + " padding padding padding");
        }
        DebugFileLog.write("I", "test", "the very last message");
        DebugFileLog.flush();

        File previous = new File(logDirectory, "sexytopo-debug.1.log");
        Assert.assertTrue("previous file should exist", previous.exists());
        Assert.assertTrue(readCurrent().contains("the very last message"));
        Assert.assertTrue(readCurrent().contains("=== Log continued ==="));
        long limitWithOneLineOfSlack = 2_000 + 200;
        Assert.assertTrue(
                new File(logDirectory, "sexytopo-debug.log").length() < limitWithOneLineOfSlack);
        Assert.assertTrue(previous.length() < limitWithOneLineOfSlack);
    }
}
