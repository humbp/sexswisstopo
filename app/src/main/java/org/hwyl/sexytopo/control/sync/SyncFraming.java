package org.hwyl.sexytopo.control.sync;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Sends and receives whole messages over a stream, each as its length followed by its text, so that
 * the other tablet knows where one ends and the next begins.
 */
public final class SyncFraming {

    /** A message longer than this is taken to be garbage rather than something to wait for. */
    public static final int MAX_MESSAGE_BYTES = 64 * 1024 * 1024;

    private SyncFraming() {}

    public static void write(OutputStream stream, String message) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        DataOutputStream out = new DataOutputStream(stream);
        out.writeInt(bytes.length);
        out.write(bytes);
        out.flush();
    }

    /** The next message, or null if the stream ended cleanly before a new one began. */
    public static String read(InputStream stream) throws IOException {
        DataInputStream in = new DataInputStream(stream);
        int length;
        try {
            length = in.readInt();
        } catch (EOFException e) {
            return null;
        }
        if (length < 0 || length > MAX_MESSAGE_BYTES) {
            throw new IOException("Bad message length: " + length);
        }
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
