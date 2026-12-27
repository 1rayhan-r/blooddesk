package com.blooddesk.app;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.Deflater;

/**
 * Self-check test suite for BdkClient (unit tests + optional live end-to-end test against blooddesk.exe host).
 */
public final class BdkSelfTest {
    public static void main(String[] args) throws Exception {
        String accept = BdkClient.computeWsAccept("dGhlIHNhbXBsZSBub25jZQ==");
        assertEq("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", accept, "RFC 6455 accept key");

        byte[] pkt = BdkClient.encodeBdkPacket(BdkClient.KIND_AUTH_PROOF, 7, new byte[] { '1', '2', '3', '4' });
        assertTrue(pkt.length == 20 && pkt[0] == 'B' && pkt[1] == 'D' && pkt[2] == 'K' && pkt[3] == '1', "BDK1 magic");
        assertTrue(pkt[4] == BdkClient.KIND_AUTH_PROOF && pkt[8] == 7 && pkt[12] == 4, "BDK1 fields");

        byte[] tileRgba = new byte[64 * 64 * 4];
        for (int i = 0; i < 64 * 64; i++) {
            tileRgba[i * 4] = (byte) 0xD9;
            tileRgba[i * 4 + 1] = (byte) 0x14;
            tileRgba[i * 4 + 2] = (byte) 0x3A;
            tileRgba[i * 4 + 3] = (byte) 0xFF;
        }
        Deflater def = new Deflater(1, true);
        def.setInput(tileRgba);
        def.finish();
        byte[] comp = new byte[16384];
        int clen = def.deflate(comp);
        def.end();

        byte[] frame = new byte[8 + (14 + 4) + (14 + clen)];
        putU16(frame, 0, 128);
        putU16(frame, 2, 64);
        frame[5] = 64;
        putU16(frame, 6, 2);
        int p = 8;
        putU16(frame, p, 0); putU16(frame, p + 2, 0); putU16(frame, p + 4, 64); putU16(frame, p + 6, 64);
        frame[p + 8] = 0; putU32(frame, p + 10, 4); p += 14;
        frame[p++] = 16; frame[p++] = (byte) 185; frame[p++] = (byte) 129; frame[p++] = (byte) 255;
        putU16(frame, p, 1); putU16(frame, p + 2, 0); putU16(frame, p + 4, 64); putU16(frame, p + 6, 64);
        frame[p + 8] = 2; putU32(frame, p + 10, clen); p += 14;
        System.arraycopy(comp, 0, frame, p, clen);

        AtomicInteger tilesSeen = new AtomicInteger();
        AtomicInteger crimsonPx = new AtomicInteger();
        BdkClient dec = new BdkClient(null);
        int dirty = dec.decodeTileFrame(frame, 0, frame.length, new BdkClient.TileSink() {
            @Override public void onResize(int w, int h) {}
            @Override public void onTile(int x0, int y0, int tw, int th, int[] argb) {
                tilesSeen.incrementAndGet();
                if (x0 == 64 && y0 == 0) crimsonPx.set(argb[0]);
            }
            @Override public void onFrameComplete(int w, int h, int d, int us, int b) {}
        });
        assertTrue(dirty == 2 && tilesSeen.get() == 2 && dec.getWidth() == 128 && dec.getHeight() == 64, "tile sink");
        assertTrue(crimsonPx.get() == 0xFFD9143A, "DeflateRaw bit-exact crimson ARGB pixel");
        System.out.println("PASS: Android BdkClient unit tests (RFC 6455 + BDK1 + Solid/DeflateRaw bit-exact)");

        if (args.length >= 3 && "--live".equals(args[0])) {
            String host = args[1];
            int port = Integer.parseInt(args[2]);
            String pin = args.length >= 4 ? args[3] : "482917";
            CountDownLatch gotFrames = new CountDownLatch(4);
            AtomicBoolean authOk = new AtomicBoolean(false);
            AtomicInteger lastW = new AtomicInteger();
            AtomicInteger lastH = new AtomicInteger();
            AtomicInteger lastUs = new AtomicInteger();
            AtomicInteger lastBytes = new AtomicInteger();
            AtomicInteger tilesBlitted = new AtomicInteger();

            BdkClient live = new BdkClient(new BdkClient.Listener() {
                @Override public void onAuthOk() { authOk.set(true); }
                @Override public void onAuthReject(String r) { throw new RuntimeException("Auth rejected: " + r); }
                @Override public void onResize(int w, int h) { lastW.set(w); lastH.set(h); }
                @Override public void onTile(int x0, int y0, int tw, int th, int[] argb) { tilesBlitted.incrementAndGet(); }
                @Override public void onFrameComplete(int w, int h, int d, int us, int bytes) {
                    lastUs.set(us); lastBytes.set(bytes);
                    gotFrames.countDown();
                }
                @Override public void onStats(int fps, int kbps, int rttMs, int d, int us) {}
                @Override public void onDisconnected(String r) {}
            });
            live.connect(host, port, pin);
            boolean ok = gotFrames.await(8, TimeUnit.SECONDS);
            live.disconnect();
            assertTrue(authOk.get() && ok && lastW.get() > 0 && tilesBlitted.get() > 0, "live BDK1 Android stream");
            System.out.println("PASS: live Android BdkClient streamed " + lastW.get() + "x" + lastH.get()
                    + " (" + tilesBlitted.get() + " dirty tiles blitted, last delta=" + lastBytes.get()
                    + " B, native C zlib decode=" + lastUs.get() + " us)");
        }
    }

    private static void putU16(byte[] b, int o, int v) { b[o] = (byte) (v & 0xFF); b[o + 1] = (byte) ((v >>> 8) & 0xFF); }
    private static void putU32(byte[] b, int o, int v) {
        b[o] = (byte) (v & 0xFF); b[o + 1] = (byte) ((v >>> 8) & 0xFF);
        b[o + 2] = (byte) ((v >>> 16) & 0xFF); b[o + 3] = (byte) ((v >>> 24) & 0xFF);
    }
    private static void assertEq(String want, String got, String msg) {
        if (!want.equals(got)) throw new AssertionError(msg + ": want=" + want + " got=" + got);
    }
    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError("Failed: " + msg);
    }
}
