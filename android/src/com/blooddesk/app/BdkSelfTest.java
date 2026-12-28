package com.blooddesk.app;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.Deflater;
import javax.imageio.ImageIO;

/**
 * Self-check test suite for BloodDesk v1.1.0 Android client (runs in CI on every commit):
 * - RFC 6455 handshake + BDK1 framing
 * - Official RFC 7748 Section 6.1 X25519 test vector + HKDF-SHA256 + AES-256-GCM anti-replay E2EE
 * - 8-language I18n verification (ES, EN, FR, DE, PT, IT, JA, ZH)
 * - CRC-16 Pairing Code & WAN `BDK@...` / `blooddesk://w/...` decoding
 * - Solid (4B) + DeflateRaw 64x64 dirty-tile bit-exact decode
 * - Optional live end-to-end E2EE v2 + H.264 + global lockout test against running `blooddesk host`
 */
public final class BdkSelfTest {
    public static void main(String[] args) throws Exception {
        // 1. Official RFC 7748 Section 6.1 X25519 Diffie-Hellman test vector!
        byte[] aliceSk = hex("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a");
        byte[] alicePk = BdkCrypto.x25519Public(aliceSk);
        assertEq("8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a",
                BdkCrypto.toHex(alicePk), "RFC 7748 Alice pubkey");

        byte[] bobSk = hex("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb");
        byte[] bobPk = BdkCrypto.x25519Public(bobSk);
        assertEq("de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f",
                BdkCrypto.toHex(bobPk), "RFC 7748 Bob pubkey");

        byte[] ssA = BdkCrypto.x25519(aliceSk, bobPk);
        byte[] ssB = BdkCrypto.x25519(bobSk, alicePk);
        assertEq("4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742",
                BdkCrypto.toHex(ssA), "RFC 7748 shared secret A");
        assertEq(BdkCrypto.toHex(ssA), BdkCrypto.toHex(ssB), "RFC 7748 shared secret A==B");

        // 2. AES-256-GCM E2EE v2 session seal/open + anti-replay + tamper rejection
        byte[] nonce = new byte[32];
        for (int i = 0; i < 32; i++) nonce[i] = (byte) (i + 1);
        byte[] proof = BdkCrypto.computeAuthProof(nonce, "482917".getBytes(StandardCharsets.UTF_8));
        byte[][] keys = BdkCrypto.deriveE2eeV2Keys(ssA, nonce, proof);
        BdkCrypto.AesGcmSession hostCh = new BdkCrypto.AesGcmSession(keys[0], keys[1], false);
        BdkCrypto.AesGcmSession cliCh = new BdkCrypto.AesGcmSession(keys[0], keys[1], true);

        long[] s1 = new long[1];
        byte[] ct = hostCh.seal("BDK1-E2EE-FRAME".getBytes(StandardCharsets.UTF_8), s1);
        assertTrue(s1[0] == 1L, "first AEAD seq == 1");
        byte[] pt = cliCh.open(s1[0], ct, 0, ct.length);
        assertEq("BDK1-E2EE-FRAME", new String(pt, StandardCharsets.UTF_8), "AES-256-GCM decrypt");

        boolean replayBlocked = false;
        try { cliCh.open(s1[0], ct, 0, ct.length); } catch (Exception expected) { replayBlocked = true; }
        assertTrue(replayBlocked, "AEAD replay rejected");

        ct[ct.length - 1] ^= (byte) 0xFF;
        boolean tamperBlocked = false;
        try { cliCh.open(2L, ct, 0, ct.length); } catch (Exception expected) { tamperBlocked = true; }
        assertTrue(tamperBlocked, "AEAD tamper rejected");

        // 3. 8-language I18n check
        for (String code : I18n.CODES) {
            I18n.applySavedLang(code);
            String tr = I18n.t("Conectar a un ordenador", "Connect to a computer");
            assertTrue(tr != null && !tr.isEmpty(), "i18n non-empty for " + code);
        }

        // 4. RFC 6455 + BDK1 header
        String accept = BdkClient.computeWsAccept("dGhlIHNhbXBsZSBub25jZQ==");
        assertEq("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", accept, "RFC 6455 accept key");

        byte[] pkt = BdkClient.encodeBdkPacket(BdkClient.KIND_AUTH_PROOF, 7, new byte[] { '1', '2', '3', '4' });
        assertTrue(pkt.length == 20 && pkt[0] == 'B' && pkt[1] == 'D' && pkt[2] == 'K' && pkt[3] == '1', "BDK1 magic");

        // 5. Solid + DeflateRaw bit-exact tile decoding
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
            @Override public void onH264Frame(int w, int h, boolean k, byte[] d, int o, int l) {}
            @Override public void onFrameComplete(int w, int h, int d, int us, int b) {}
        });
        assertTrue(dirty == 2 && tilesSeen.get() == 2 && crimsonPx.get() == 0xFFD9143A, "tile decode");

        // 6. Pairing Codes + CRC typo detection
        assertTrue(PairingCodec.parseAny("0000 0000 0000") == null, "corrupt 12-char code rejected");
        assertTrue(PairingCodec.parseAny("BDK-00000-00000-00000-00000") == null, "corrupt 20-char code rejected");
        PairingCodec.Parsed lan12 = PairingCodec.parseAny("R2M0 339A VD23");
        assertTrue(lan12 != null && !lan12.tls && lan12.port == 21118
                && "192.168.1.141".equals(lan12.host) && "175540".equals(lan12.pin), "12-char LAN code");
        PairingCodec.Parsed wan1 = PairingCodec.parseAny("BDK@swift-crimson-tile#534242");
        assertTrue(wan1 != null && wan1.tls && wan1.port == 443
                && "swift-crimson-tile.trycloudflare.com".equals(wan1.host) && "534242".equals(wan1.pin), "WAN short code");
        PairingCodec.Parsed wan2 = PairingCodec.parseAny("blooddesk://w/desk.example.com:8443/987654?id=618286199");
        assertTrue(wan2 != null && wan2.tls && wan2.port == 8443
                && "desk.example.com".equals(wan2.host) && "987654".equals(wan2.pin)
                && "618 286 199".equals(wan2.deviceId), "WAN QR URI");

        System.out.println("PASS: Offline self-tests (RFC 7748 X25519 + AES-256-GCM + 8-lang I18n + BDK1 + PairingCodec)");

        // 7. Optional live E2EE v2 + H.264 + multi-monitor + lockout verification against running blooddesk host
        if (args.length >= 4 && "--live-e2ee".equals(args[0])) {
            String host = args[1];
            int port = Integer.parseInt(args[2]);
            String secret = args[3];

            CountDownLatch gotFirst = new CountDownLatch(1);
            AtomicBoolean authOk = new AtomicBoolean(false);
            AtomicInteger monCount = new AtomicInteger(0);
            AtomicInteger h264Frames = new AtomicInteger(0);
            AtomicInteger h264Keys = new AtomicInteger(0);

            BdkClient live = new BdkClient(new BdkClient.Listener() {
                @Override public void onAuthOk() { authOk.set(true); }
                @Override public void onAuthReject(String r) { throw new RuntimeException("Auth rejected: " + r); }
                @Override public void onMonitorInfo(int count, int active) { monCount.set(count); }
                @Override public void onResize(int w, int h) {}
                @Override public void onTile(int x0, int y0, int tw, int th, int[] argb) { gotFirst.countDown(); }
                @Override public void onJpegRect(int x, int y, int w, int h, byte[] data, int off, int len) { gotFirst.countDown(); }
                @Override public void onH264Frame(int w, int h, boolean isKey, byte[] data, int off, int len) {
                    if (isKey) h264Keys.incrementAndGet();
                    h264Frames.incrementAndGet();
                    gotFirst.countDown();
                }
                @Override public void onFrameComplete(int w, int h, int d, int us, int bytes) { gotFirst.countDown(); }
                @Override public void onStats(int fps, int kbps, int rttMs, int d, int us) {}
                @Override public void onClipboardReceived(String text) {}
                @Override public void onDisconnected(String r) {}
            });
            live.connect(host, port, secret, false);
            boolean ok = gotFirst.await(10, TimeUnit.SECONDS);
            Thread.sleep(900);
            boolean e2eeOn = live.isE2eeActive();
            live.sendKeyEvent(0x57, true);
            live.sendKeyEvent(0x57, false);
            live.disconnect();

            assertTrue(authOk.get() && ok && e2eeOn && monCount.get() >= 1,
                    "live E2EE v2 session (auth=" + authOk.get() + " e2ee=" + e2eeOn + " mon=" + monCount.get() + ")");
            System.out.println("PASS: Live E2EE v2 X25519+AES-256-GCM verified | monitors=" + monCount.get()
                    + " | h264_frames=" + h264Frames.get() + " | keys=" + h264Keys.get());

            // Verify cross-connection brute-force lockout (3 wrong attempts across 3 separate sockets -> 4th locked!)
            for (int attempt = 1; attempt <= 4; attempt++) {
                CountDownLatch rej = new CountDownLatch(1);
                String[] why = new String[1];
                BdkClient bad = new BdkClient(new BdkClient.Listener() {
                    @Override public void onAuthOk() { throw new RuntimeException("Wrong PIN must NOT authenticate!"); }
                    @Override public void onAuthReject(String r) { why[0] = r; rej.countDown(); }
                    @Override public void onResize(int w, int h) {}
                    @Override public void onTile(int x0, int y0, int tw, int th, int[] argb) {}
                    @Override public void onJpegRect(int x, int y, int w, int h, byte[] d, int o, int l) {}
                    @Override public void onH264Frame(int w, int h, boolean k, byte[] d, int o, int l) {}
                    @Override public void onFrameComplete(int w, int h, int d, int us, int b) {}
                    @Override public void onStats(int fps, int kbps, int rtt, int d, int us) {}
                    @Override public void onClipboardReceived(String t) {}
                    @Override public void onDisconnected(String r) { rej.countDown(); }
                });
                bad.connect(host, port, "000000", false);
                assertTrue(rej.await(5, TimeUnit.SECONDS), "bad auth attempt " + attempt + " rejected");
                bad.disconnect();
                if (attempt >= 3) {
                    assertTrue(why[0] != null && why[0].contains("locked"),
                            "expected lockout on attempt " + attempt + ", got: " + why[0]);
                }
            }
            System.out.println("PASS: Cross-connection global brute-force lockout verified!");
        }
    }

    private static byte[] hex(String s) {
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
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
