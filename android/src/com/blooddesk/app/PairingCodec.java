package com.blooddesk.app;

import java.util.Locale;

/**
 * Decodes BloodDesk QR URIs (`blooddesk://p/BDK-XXXXX-XXXXX-XXXXX-XXXXX?id=839624473`)
 * and CRC-16 validated short Pairing Codes (`BDK-XXXXX-XXXXX-XXXXX-XXXXX`) — zero IP:port typing.
 */
public final class PairingCodec {
    private static final String B32 = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

    public static final class Parsed {
        public final String host;
        public final int port;
        public final String pin;
        public final String deviceId;
        public final String rawCode;

        public Parsed(String host, int port, String pin, String deviceId, String rawCode) {
            this.host = host;
            this.port = port;
            this.pin = pin;
            this.deviceId = deviceId;
            this.rawCode = rawCode;
        }
    }

    public static int crc16Ccitt(byte[] data, int off, int len) {
        int crc = 0xFFFF;
        for (int i = 0; i < len; i++) {
            crc ^= (data[off + i] & 0xFF) << 8;
            for (int b = 0; b < 8; b++) {
                if ((crc & 0x8000) != 0) crc = ((crc << 1) ^ 0x1021) & 0xFFFF;
                else crc = (crc << 1) & 0xFFFF;
            }
        }
        return crc;
    }

    /** Parses either a `blooddesk://p/<CODE>?id=...` QR URI or a bare `BDK-...` pairing code. */
    public static Parsed parseAny(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (s.isEmpty()) return null;

        String deviceId = "";
        String codePart = s;
        if (s.toLowerCase(Locale.US).startsWith("blooddesk://")) {
            int q = s.indexOf('?');
            String path = q >= 0 ? s.substring(12, q) : s.substring(12);
            if (q >= 0) {
                String query = s.substring(q + 1);
                for (String kv : query.split("&")) {
                    if (kv.startsWith("id=")) {
                        deviceId = formatDeviceId(kv.substring(3));
                    }
                }
            }
            if (path.startsWith("p/")) path = path.substring(2);
            codePart = path;
        }

        String up = codePart.trim().toUpperCase(Locale.US);
        if (up.startsWith("BDK-")) up = up.substring(4);
        int[] vals = new int[20];
        int vi = 0;
        for (int i = 0; i < up.length(); i++) {
            char c = up.charAt(i);
            if (c == '-' || c == ' ') continue;
            int v = decodeB32(c);
            if (v < 0 || vi >= 20) return null;
            vals[vi++] = v;
        }
        if (vi != 20) return null;

        byte[] raw = new byte[12];
        int acc = 0;
        int bits = 0;
        int outI = 0;
        for (int i = 0; i < 20; i++) {
            acc = (acc << 5) | vals[i];
            bits += 5;
            if (bits >= 8 && outI < 12) {
                bits -= 8;
                raw[outI++] = (byte) ((acc >>> bits) & 0xFF);
            }
        }

        int wantCrc = ((raw[10] & 0xFF) << 8) | (raw[11] & 0xFF);
        if (crc16Ccitt(raw, 0, 10) != wantCrc) return null;

        String host = (raw[0] & 0xFF) + "." + (raw[1] & 0xFF) + "." + (raw[2] & 0xFF) + "." + (raw[3] & 0xFF);
        int port = ((raw[4] & 0xFF) << 8) | (raw[5] & 0xFF);
        long pinVal = (((long) (raw[6] & 0xFF)) << 24)
                | (((long) (raw[7] & 0xFF)) << 16)
                | (((long) (raw[8] & 0xFF)) << 8)
                | ((long) (raw[9] & 0xFF));
        String pin = String.format(Locale.US, "%06d", pinVal);
        if (deviceId.isEmpty()) deviceId = host + ":" + port;
        return new Parsed(host, port, pin, deviceId, codePart.trim().toUpperCase(Locale.US));
    }

    private static int decodeB32(char c) {
        if (c == 'O') return 0;
        if (c == 'I' || c == 'L') return 1;
        return B32.indexOf(c);
    }

    public static String formatDeviceId(String digits) {
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            char c = digits.charAt(i);
            if (c >= '0' && c <= '9') d.append(c);
        }
        if (d.length() == 9) {
            return d.substring(0, 3) + " " + d.substring(3, 6) + " " + d.substring(6, 9);
        }
        return digits;
    }
}
