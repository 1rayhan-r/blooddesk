package com.blooddesk.app;

import java.util.Locale;

/**
 * Decodes BloodDesk LAN and WAN (4G/5G over TLS wss://) Pairing Codes and QR URIs:
 * - WAN short code:  `BDK@swift-crimson-tile#534242` (auto-expands `.trycloudflare.com` if no dot)
 *                    `BDK@desk.mydomain.com#534242` or `BDK@desk.mydomain.com:8443#534242`
 * - WAN QR URI:      `blooddesk://w/<host>/<pin>?id=618286199`
 * - Direct HTTPS:    `https://<host>#<pin>` or `https://<host>/?pin=<pin>`
 * - LAN CRC-16 code: `BDK-XXXXX-XXXXX-XXXXX-XXXXX` or `blooddesk://p/BDK-...`
 */
public final class PairingCodec {
    private static final String B32 = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    private static final String QUICK_TUNNEL_SUFFIX = ".trycloudflare.com";

    public static final class Parsed {
        public final String host;
        public final int port;
        public final String pin;
        public final String deviceId;
        public final String rawCode;
        public final boolean tls;

        public Parsed(String host, int port, String pin, String deviceId, String rawCode) {
            this(host, port, pin, deviceId, rawCode, port == 443);
        }

        public Parsed(String host, int port, String pin, String deviceId, String rawCode, boolean tls) {
            this.host = host;
            this.port = port;
            this.pin = pin;
            this.deviceId = deviceId;
            this.rawCode = rawCode;
            this.tls = tls;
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

    /** Parses any WAN or LAN BloodDesk Pairing Code, QR URI, or HTTPS URL. */
    public static Parsed parseAny(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (s.isEmpty()) return null;

        String lower = s.toLowerCase(Locale.US);

        // 1. WAN short code: BDK@<slug-or-host>#<pin>
        if (lower.startsWith("bdk@")) {
            return parseWanShort(s.substring(4), "", s);
        }

        // 2. WAN QR URI: blooddesk://w/<host>/<pin>?id=...
        if (lower.startsWith("blooddesk://w/")) {
            String deviceId = "";
            int q = s.indexOf('?');
            String path = q >= 0 ? s.substring(14, q) : s.substring(14);
            if (q >= 0) deviceId = extractQueryParam(s.substring(q + 1), "id");
            if (path.toLowerCase(Locale.US).startsWith("bdk@")) {
                return parseWanShort(path.substring(4), deviceId, s);
            }
            int slash = path.indexOf('/');
            if (slash <= 0 || slash >= path.length() - 1) return null;
            String hostPort = path.substring(0, slash).trim();
            String pin = path.substring(slash + 1).trim();
            return buildWanParsed(hostPort, pin, deviceId, s);
        }

        // 3. Direct HTTPS / WSS URL with #PIN or ?pin=PIN
        if (lower.startsWith("https://") || lower.startsWith("wss://")) {
            String rest = s.substring(lower.startsWith("https://") ? 8 : 6);
            String pin = "";
            int hash = rest.indexOf('#');
            if (hash >= 0) {
                pin = rest.substring(hash + 1).trim();
                rest = rest.substring(0, hash);
            }
            int q = rest.indexOf('?');
            String deviceId = "";
            if (q >= 0) {
                String qs = rest.substring(q + 1);
                if (pin.isEmpty()) pin = extractQueryParam(qs, "pin");
                deviceId = extractQueryParam(qs, "id");
                rest = rest.substring(0, q);
            }
            int slash = rest.indexOf('/');
            String hostPort = (slash >= 0 ? rest.substring(0, slash) : rest).trim();
            return buildWanParsed(hostPort, pin, deviceId, s);
        }

        // 4. LAN QR URI (`blooddesk://p/BDK-...`) or bare LAN CRC-16 Pairing Code (`BDK-...`)
        String deviceId = "";
        String codePart = s;
        if (lower.startsWith("blooddesk://")) {
            int q = s.indexOf('?');
            String path = q >= 0 ? s.substring(12, q) : s.substring(12);
            if (q >= 0) deviceId = extractQueryParam(s.substring(q + 1), "id");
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
                | ((raw[9] & 0xFF));
        String pin = String.format(Locale.US, "%06d", pinVal);
        if (deviceId.isEmpty()) deviceId = host + ":" + port;
        return new Parsed(host, port, pin, deviceId, codePart.trim().toUpperCase(Locale.US), false);
    }

    private static Parsed parseWanShort(String body, String deviceId, String raw) {
        int sep = body.indexOf('#');
        if (sep <= 0 || sep >= body.length() - 1) return null;
        String target = body.substring(0, sep).trim();
        String pin = body.substring(sep + 1).trim();
        return buildWanParsed(target, pin, deviceId, raw);
    }

    private static Parsed buildWanParsed(String hostPort, String pin, String deviceId, String raw) {
        if (hostPort.isEmpty() || pin.isEmpty()) return null;
        String host = hostPort;
        int port = 443;
        int colon = hostPort.lastIndexOf(':');
        if (colon > 0 && colon < hostPort.length() - 1) {
            try {
                port = Integer.parseInt(hostPort.substring(colon + 1));
                host = hostPort.substring(0, colon);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (port <= 0 || port > 65535) return null;
        // Strip accidental trailing slash and expand compact Cloudflare quick-tunnel slug.
        while (host.endsWith("/")) host = host.substring(0, host.length() - 1);
        host = host.toLowerCase(Locale.US);
        if (host.isEmpty() || host.indexOf(' ') >= 0) return null;
        if (host.indexOf('.') < 0) host = host + QUICK_TUNNEL_SUFFIX;
        String id = deviceId.isEmpty() ? host : formatDeviceId(deviceId);
        return new Parsed(host, port, pin, id, raw, true);
    }

    private static String extractQueryParam(String query, String key) {
        String prefix = key + "=";
        for (String kv : query.split("&")) {
            if (kv.startsWith(prefix)) return kv.substring(prefix.length()).trim();
        }
        return "";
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
