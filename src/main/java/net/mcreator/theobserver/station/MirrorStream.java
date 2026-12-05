package net.mcreator.theobserver.station;

import java.io.DataInputStream;
import java.io.IOException;

/** Local pipe format. Byte order is BGRA. Left/right are inverted exactly once. */
public final class MirrorStream {
    public static final int WIDTH = 256;
    public static final int HEIGHT = 192;
    private final DataInputStream input;
    private final byte[] bytes = new byte[WIDTH * HEIGHT * 4];

    public MirrorStream(DataInputStream input) throws IOException {
        this.input = input;
        if (input.readInt() != 0x4e534d31) throw new IOException("Invalid mirror frame stream");
    }

    public int[] read() throws IOException {
        input.readFully(bytes);
        int[] argb = new int[WIDTH * HEIGHT];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int i = (y * WIDTH + WIDTH - 1 - x) * 4;
                argb[y * WIDTH + x] = 0xff000000 | (bytes[i+2] & 255) << 16
                        | (bytes[i+1] & 255) << 8 | bytes[i] & 255;
            }
        }
        return argb;
    }
}
