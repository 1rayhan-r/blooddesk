package com.blooddesk.app;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * BloodDesk Native Android Client — surgical darkroom UI, zero third-party dependencies,
 * TCP_NODELAY + native C zlib + tile-granular dirty-rect GPU SurfaceView blitting.
 */
public final class MainActivity extends Activity implements BdkClient.Listener, RemoteSurfaceView.InputSink {
    private static final int COL_BG = Color.rgb(9, 9, 12);
    private static final int COL_SURFACE = Color.rgb(18, 19, 24);
    private static final int COL_SURFACE_2 = Color.rgb(25, 27, 34);
    private static final int COL_HAIRLINE = Color.argb(26, 255, 255, 255);
    private static final int COL_CRIMSON = Color.rgb(217, 20, 58);
    private static final int COL_CRIMSON_TINT = Color.argb(38, 217, 20, 58);
    private static final int COL_EMERALD = Color.rgb(16, 185, 129);
    private static final int COL_TEXT = Color.rgb(243, 244, 246);
    private static final int COL_SECONDARY = Color.rgb(161, 166, 179);
    private static final int COL_MUTED = Color.rgb(107, 114, 128);

    private BdkClient client;
    private RemoteSurfaceView surfaceView;
    private View overlayPanel;
    private View statusDot;
    private TextView telemetryView;
    private TextView errorView;
    private Button ctrlBtn;
    private Button rclickBtn;
    private Button discBtn;
    private EditText hostInput;
    private EditText pinInput;
    private volatile boolean controlEnabled = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        client = new BdkClient(this);
        setContentView(buildUi());
        restorePrefs();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (client != null) client.disconnect();
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COL_BG);

        // Top surgical HUD bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(COL_SURFACE);
        header.setPadding(dp(12), dp(6), dp(12), dp(6));

        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.ic_launcher);
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(dp(22), dp(22));
        markLp.setMarginEnd(dp(8));
        header.addView(mark, markLp);

        TextView brand = new TextView(this);
        brand.setText("BloodDesk");
        brand.setTextColor(COL_TEXT);
        brand.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        header.addView(brand);

        statusDot = new View(this);
        statusDot.setBackground(pillDrawable(COL_MUTED, COL_MUTED, dp(4)));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(7), dp(7));
        dotLp.setMarginStart(dp(8));
        header.addView(statusDot, dotLp);

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        telemetryView = new TextView(this);
        telemetryView.setText("-- fps  |  -- ms  |  -- KB/s");
        telemetryView.setTextColor(COL_SECONDARY);
        telemetryView.setTypeface(Typeface.MONOSPACE);
        telemetryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        telemetryView.setBackground(pillDrawable(COL_BG, COL_HAIRLINE, dp(6)));
        telemetryView.setPadding(dp(10), dp(5), dp(10), dp(5));
        header.addView(telemetryView);

        ctrlBtn = makeHudButton("Control", true);
        ctrlBtn.setOnClickListener(v -> {
            controlEnabled = !controlEnabled;
            ctrlBtn.setText(controlEnabled ? "Control" : "View only");
            ctrlBtn.setBackground(pillDrawable(
                    controlEnabled ? COL_CRIMSON_TINT : COL_SURFACE_2,
                    controlEnabled ? COL_CRIMSON : COL_HAIRLINE,
                    dp(6)));
        });
        header.addView(ctrlBtn);

        rclickBtn = makeHudButton("R-Click", false);
        rclickBtn.setVisibility(View.GONE);
        rclickBtn.setOnClickListener(v -> {
            if (isControlEnabled()) {
                client.sendMouseButton(1, true);
                client.sendMouseButton(1, false);
            }
        });
        header.addView(rclickBtn);

        Button kbBtn = makeHudButton("Keys", false);
        kbBtn.setOnClickListener(v -> toggleSoftKeyboard());
        header.addView(kbBtn);

        discBtn = makeHudButton("Close", false);
        discBtn.setVisibility(View.GONE);
        discBtn.setOnClickListener(v -> {
            client.disconnect();
            showOverlay("Disconnected");
        });
        header.addView(discBtn);

        root.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));

        View hairline = new View(this);
        hairline.setBackgroundColor(COL_HAIRLINE);
        root.addView(hairline, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));

        // Hardware-accelerated SurfaceView + Connect Card
        FrameLayout stage = new FrameLayout(this);
        surfaceView = new RemoteSurfaceView(this, this);
        stage.addView(surfaceView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        overlayPanel = buildConnectOverlay();
        stage.addView(overlayPanel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private View buildConnectOverlay() {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackgroundColor(Color.argb(236, 9, 9, 12));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(18));
        card.setBackground(pillDrawable(COL_SURFACE, COL_HAIRLINE, dp(12)));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_launcher);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(34), dp(34));
        ilp.setMarginEnd(dp(12));
        head.addView(icon, ilp);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("Connect to host");
        title.setTextColor(COL_TEXT);
        title.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        titles.addView(title);

        TextView sub = new TextView(this);
        sub.setText("BDK1 native · TCP_NODELAY · C zlib tiles");
        sub.setTextColor(COL_SECONDARY);
        sub.setTypeface(Typeface.MONOSPACE);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        titles.addView(sub);

        head.addView(titles);
        card.addView(head);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(14), 0, 0);

        hostInput = makeInput("192.168.1.42:21118", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, dp(42), 1.35f);
        hlp.setMarginEnd(dp(8));
        row.addView(hostInput, hlp);

        pinInput = makeInput("Session PIN", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, dp(42), 0.9f);
        row.addView(pinInput, plp);

        card.addView(row);

        errorView = new TextView(this);
        errorView.setTextColor(Color.rgb(255, 107, 133));
        errorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        errorView.setGravity(Gravity.CENTER);
        errorView.setPadding(0, dp(8), 0, dp(8));
        card.addView(errorView);

        Button connectBtn = new Button(this);
        connectBtn.setText("Connect live");
        connectBtn.setAllCaps(false);
        connectBtn.setTextColor(Color.WHITE);
        connectBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        connectBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        connectBtn.setBackground(pillDrawable(COL_CRIMSON, COL_CRIMSON, dp(8)));
        connectBtn.setOnClickListener(v -> triggerConnect());
        card.addView(connectBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(420), FrameLayout.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        wrap.addView(card, clp);
        return wrap;
    }

    private void triggerConnect() {
        String raw = hostInput.getText().toString().trim();
        String pin = pinInput.getText().toString().trim();
        if (raw.isEmpty()) {
            errorView.setText("Enter host IP:port (e.g. 192.168.1.42:21118)");
            return;
        }
        String host = raw;
        int port = 21118;
        int colon = raw.lastIndexOf(':');
        if (colon > 0 && colon < raw.length() - 1) {
            host = raw.substring(0, colon).trim();
            try {
                port = Integer.parseInt(raw.substring(colon + 1).trim());
            } catch (NumberFormatException e) {
                errorView.setText("Invalid port number");
                return;
            }
        }
        savePrefs(raw);
        errorView.setText("Connecting to " + host + ":" + port + "...");
        client.connect(host, port, pin);
    }

    private void toggleSoftKeyboard() {
        surfaceView.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (overlayPanel.getVisibility() != View.VISIBLE && controlEnabled) {
            int action = event.getAction();
            if (action == KeyEvent.ACTION_DOWN || action == KeyEvent.ACTION_UP) {
                int vk = mapAndroidKeyToWinVk(event);
                if (vk > 0) {
                    client.sendKeyEvent(vk, action == KeyEvent.ACTION_DOWN);
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private static int mapAndroidKeyToWinVk(KeyEvent ev) {
        int code = ev.getKeyCode();
        if (code == KeyEvent.KEYCODE_ENTER) return 0x0D;
        if (code == KeyEvent.KEYCODE_DEL) return 0x08;
        if (code == KeyEvent.KEYCODE_TAB) return 0x09;
        if (code == KeyEvent.KEYCODE_ESCAPE) return 0x1B;
        if (code == KeyEvent.KEYCODE_SPACE) return 0x20;
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) return 0x25;
        if (code == KeyEvent.KEYCODE_DPAD_UP) return 0x26;
        if (code == KeyEvent.KEYCODE_DPAD_RIGHT) return 0x27;
        if (code == KeyEvent.KEYCODE_DPAD_DOWN) return 0x28;
        int ch = ev.getUnicodeChar();
        if (ch >= 'a' && ch <= 'z') return ch - 32;
        if (ch >= 'A' && ch <= 'Z') return ch;
        if (ch >= '0' && ch <= '9') return ch;
        return 0;
    }

    @Override
    public void onAuthOk() {
        runOnUiThread(() -> {
            errorView.setText("");
            overlayPanel.setVisibility(View.GONE);
            rclickBtn.setVisibility(View.VISIBLE);
            discBtn.setVisibility(View.VISIBLE);
            statusDot.setBackground(pillDrawable(COL_EMERALD, COL_EMERALD, dp(4)));
            surfaceView.requestFocus();
        });
    }

    @Override
    public void onAuthReject(final String reason) {
        runOnUiThread(() -> {
            statusDot.setBackground(pillDrawable(COL_CRIMSON, COL_CRIMSON, dp(4)));
            errorView.setText(reason);
        });
    }

    @Override public void onResize(int w, int h) { surfaceView.resizeBitmap(w, h); }
    @Override public void onTile(int x0, int y0, int tw, int th, int[] argb) { surfaceView.blitTile(x0, y0, tw, th, argb); }
    @Override public void onFrameComplete(int w, int h, int dirty, int decodeUs, int wireBytes) { surfaceView.present(); }

    @Override
    public void onStats(final int fps, final int kbps, final int rttMs, final int lastDirty, final int lastDecodeUs) {
        runOnUiThread(() -> telemetryView.setText(
                fps + " fps  |  " + (rttMs > 0 ? rttMs + " ms" : "-- ms")
                        + "  |  " + kbps + " KB/s  |  " + lastDirty + "t (" + lastDecodeUs + "us)"));
    }

    @Override
    public void onDisconnected(final String reason) {
        runOnUiThread(() -> showOverlay(reason));
    }

    private void showOverlay(String msg) {
        statusDot.setBackground(pillDrawable(COL_MUTED, COL_MUTED, dp(4)));
        rclickBtn.setVisibility(View.GONE);
        discBtn.setVisibility(View.GONE);
        overlayPanel.setVisibility(View.VISIBLE);
        errorView.setText(msg);
    }

    @Override public boolean isControlEnabled() { return controlEnabled && client.isConnected(); }
    @Override public void onMouseMove(int x, int y, int w, int h) { client.sendMouseMove(x, y, w, h); }
    @Override public void onMouseButton(int button, boolean down) { client.sendMouseButton(button, down); }
    @Override public void onMouseWheel(int deltaY) { client.sendMouseWheel(deltaY); }

    private Button makeHudButton(String text, boolean activeCrimson) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(COL_TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        b.setAllCaps(false);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        b.setBackground(pillDrawable(
                activeCrimson ? COL_CRIMSON_TINT : COL_SURFACE_2,
                activeCrimson ? COL_CRIMSON : COL_HAIRLINE,
                dp(6)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(28));
        lp.setMarginStart(dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private EditText makeInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(COL_MUTED);
        et.setTextColor(COL_TEXT);
        et.setTypeface(Typeface.MONOSPACE);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setInputType(inputType);
        et.setSingleLine(true);
        et.setPadding(dp(10), dp(6), dp(10), dp(6));
        et.setBackground(pillDrawable(COL_BG, COL_HAIRLINE, dp(8)));
        return et;
    }

    private static GradientDrawable pillDrawable(int fill, int stroke, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setStroke(1, stroke);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    private void savePrefs(String host) {
        SharedPreferences sp = getSharedPreferences("blooddesk", MODE_PRIVATE);
        sp.edit().putString("host", host).apply();
    }

    private void restorePrefs() {
        SharedPreferences sp = getSharedPreferences("blooddesk", MODE_PRIVATE);
        hostInput.setText(sp.getString("host", "192.168.1.42:21118"));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
