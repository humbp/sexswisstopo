package org.hwyl.sexytopo.control.sync;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.junit.Assert;
import org.junit.Test;

public class SyncFramingTest {

    @Test
    public void testMessagesComeOutAsTheyWentIn() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        SyncFraming.write(out, "premier");
        SyncFraming.write(out, "");
        SyncFraming.write(out, "été, \u00e0 la caverne");

        ByteArrayInputStream in = new ByteArrayInputStream(out.toByteArray());
        Assert.assertEquals("premier", SyncFraming.read(in));
        Assert.assertEquals("", SyncFraming.read(in));
        Assert.assertEquals("été, \u00e0 la caverne", SyncFraming.read(in));
        Assert.assertNull(SyncFraming.read(in));
    }

    @Test(expected = IOException.class)
    public void testATruncatedMessageIsAnError() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        SyncFraming.write(out, "a long enough message");
        byte[] bytes = out.toByteArray();
        byte[] cut = new byte[bytes.length - 5];
        System.arraycopy(bytes, 0, cut, 0, cut.length);
        SyncFraming.read(new ByteArrayInputStream(cut));
    }

    @Test(expected = IOException.class)
    public void testAnAbsurdLengthIsAnError() throws Exception {
        byte[] bytes = {0x7f, 0x00, 0x00, 0x00, 1, 2, 3};
        SyncFraming.read(new ByteArrayInputStream(bytes));
    }
}
