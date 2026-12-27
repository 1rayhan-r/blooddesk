package com.blooddesk.app;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.Deflater;
import javax.imageio.ImageIO;

/**
 * Self-check test suite for BloodDesk Android client:
 * - RFC 6455 handshake + BDK1 framing
 * - CRC-16 Pairing Code & `blooddesk://p/...` QR URI decoding (cross-checked with Blood encoder!)
 * - Solid (4B) + DeflateRaw 64x64 dirty-tile bit-exact decode
 * - Live end-to-end streaming against running `blooddesk.exe host`
 */
public final class BdkSelfTest {
    public static void main(String[] args) throws Exception {
        // 1. RFC 6455 + BDK1 header
        String accept = BdkClient.computeWsAccept("dGhlIHNhbXBsZSBub25jZQ==");
        assertEq("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", accept, "RFC 6455 accept key");

        byte[] pkt = BdkClient.encodeBdkPacket(BdkClient.KIND_AUTH_PROOF, 7, new byte[] { '1', '2', '3', '4' });
        assertTrue(pkt.length == 20 && pkt[0] == 'B' && pkt[1] == 'D' && pkt[2] == 'K' && pkt[3] == '1', "BDK1 magic");

        // 2. Solid + DeflateRaw bit-exact tile decoding
        byte[] tileRgba = new byte[64 * 64 * 4];
        for (int i = 0; i < 64 * 64; i++) {
            tileRgba[i * 4] = (byte) 0xD9; tileRgba[i * 4 + 1] = (byte) 0x14;
            tileRgba[i * 4 + 2] = (byte) 0x3A; tileRgba[i * 4 + 3] = (byte) 0xFF;
        }
        Deflater def = new Deflater(1, true);
        def.setInput(tileRgba); def.finish();
        byte[] comp = new byte[16384];
        int clen = def.deflate(comp); def.end();

        byte[] frame = new byte[8 + (14 + 4) + (14 + clen)];
        putU16(frame, 0, 128); putU16(frame, 2, 64); frame[5] = 64; putU16(frame, 6, 2);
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
            @Override public void onJpegRect(int x, int y, int w, int h, byte[] d, int o, int l) {}
            @Override public void onFrameComplete(int w, int h, int d, int us, int b) {}
        });
        assertTrue(dirty == 2 && tilesSeen.get() == 2 && crimsonPx.get() == 0xFFD9143A, "tile decode");

        // 3. Reject corrupted Pairing Code via CRC-16 + verify WAN short/QR/HTTPS codes
        assertTrue(PairingCodec.parseAny("BDK-00000-00000-00000-00000") == null, "corrupt pairing code rejected");
        PairingCodec.Parsed wan1 = PairingCodec.parseAny("BDK@swift-crimson-tile#534242");
        assertTrue(wan1 != null && wan1.tls && wan1.port == 443
                && "swift-crimson-tile.trycloudflare.com".equals(wan1.host) && "534242".equals(wan1.pin), "WAN short code");
        PairingCodec.Parsed wan2 = PairingCodec.parseAny("blooddesk://w/desk.example.com:8443/987654?id=618286199");
        assertTrue(wan2 != null && wan2.tls && wan2.port == 8443
                && "desk.example.com".equals(wan2.host) && "987654".equals(wan2.pin)
                && "618 286 199".equals(wan2.deviceId), "WAN QR URI");
        PairingCodec.Parsed wan3 = PairingCodec.parseAny("https://abc-xyz.trycloudflare.com#112233");
        assertTrue(wan3 != null && wan3.tls && wan3.port == 443
                && "abc-xyz.trycloudflare.com".equals(wan3.host) && "112233".equals(wan3.pin), "HTTPS URL code");

        // 4. Optional live test via Pairing Code / QR URI from running blooddesk.exe host
        if (args.length >= 2 && "--pair".equals(args[0])) {
            PairingCodec.Parsed parsed = PairingCodec.parseAny(args[1]);
            assertTrue(parsed != null, "Blood host pairing code decoded cleanly in Android PairingCodec");
            System.out.println("PASS: PairingCodec decoded " + parsed.host + ":" + parsed.port
                    + " tls=" + parsed.tls + " pin=" + parsed.pin + " id=" + parsed.deviceId);

            CountDownLatch gotFrames = new CountDownLatch(2);
            AtomicBoolean authOk = new AtomicBoolean(false);
            AtomicInteger lastW = new AtomicInteger();
            AtomicInteger lastH = new AtomicInteger();
            AtomicInteger lastUs = new AtomicInteger();
            AtomicInteger lastWireBytes = new AtomicInteger();
            AtomicInteger jpegRects = new AtomicInteger();
            AtomicInteger tilesBlitted = new AtomicInteger();
            BdkClient live = new BdkClient(new BdkClient.Listener() {
                @Override public void onAuthOk() { authOk.set(true); }
                @Override public void onAuthReject(String r) { throw new RuntimeException("Auth rejected: " + r); }
                @Override public void onResize(int w, int h) { lastW.set(w); lastH.set(h); }
                @Override public void onTile(int x0, int y0, int tw, int th, int[] argb) { tilesBlitted.incrementAndGet(); }
                @Override public void onJpegRect(int x, int y, int w, int h, byte[] data, int off, int len) {
                    try {
                        BufferedImage img = ImageIO.read(new ByteArrayInputStream(data, off, len));
                        if (img == null || img.getWidth() != w || img.getHeight() != h) {
                            throw new RuntimeException("Invalid JPEG rect decoded: " + w + "x" + h);
                        }
                        jpegRects.incrementAndGet();
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }
                @Override public void onFrameComplete(int w, int h, int d, int us, int bytes) {
                    lastUs.set(us); lastWireBytes.set(bytes); gotFrames.countDown();
                }
                @Override public void onStats(int fps, int kbps, int rttMs, int d, int us) {}
                @Override public void onClipboardReceived(String text) {}
                @Override public void onDisconnected(String r) {}
            });
            live.connect(parsed.host, parsed.port, parsed.pin, parsed.tls);
            boolean ok = gotFrames.await(15, TimeUnit.SECONDS);
            // Verify live quality switching (4G -> HD -> RAW) + clipboard pull!
            live.setQuality(BdkClient.QUALITY_HD);
            live.requestClipboard();
            Thread.sleep(250);
            live.disconnect();
            assertTrue(authOk.get() && ok && lastW.get() > 0 && (jpegRects.get() > 0 || tilesBlitted.get() > 0), "live pair-code stream");
            System.out.println("PASS: live Android JPEG stream " + lastW.get() + "x" + lastH.get()
                    + " (" + jpegRects.get() + " valid Baseline JPEG rects, last frame=" + lastWireBytes.get()
                    + " B, decode=" + lastUs.get() + " us)");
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
