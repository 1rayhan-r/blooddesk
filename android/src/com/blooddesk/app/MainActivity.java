package com.blooddesk.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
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
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/**
 * BloodDesk Vertical Portrait Android Client (RustDesk-style quick-access UX).
 * - Zero IP:port friction: scan terminal/web QR (`blooddesk://`) or enter CRC-16 Pairing Code.
 * - Saved Devices list with 1-tap connect, rename, and delete.
 * - Vertical portrait streaming with pinch-to-zoom + pan + RustDesk sticky modifiers & key combos
 *   (Ctrl, Alt, Shift, Win + Ctrl+C, Ctrl+V, Alt+Tab, Win+D, Ctrl+Alt+Del, Esc, Tab, Arrows).
 */
public final class MainActivity extends Activity implements BdkClient.Listener, RemoteSurfaceView.InputSink {
    private static final int REQ_QR_SCAN = 4091;

    // Unslop surgical darkroom palette (1 graphite ramp + 1 arterial Blood crimson accent)
    private static final int COL_BG = Color.rgb(9, 9, 12);
    private static final int COL_SURFACE = Color.rgb(18, 19, 24);
    private static final int COL_SURFACE_2 = Color.rgb(26, 28, 36);
    private static final int COL_HAIRLINE = Color.argb(24, 255, 255, 255);
    private static final int COL_HAIRLINE_HI = Color.argb(46, 255, 255, 255);
    private static final int COL_CRIMSON = Color.rgb(217, 20, 58);
    private static final int COL_CRIMSON_TINT = Color.argb(42, 217, 20, 58);
    private static final int COL_EMERALD = Color.rgb(16, 185, 129);
    private static final int COL_TEXT = Color.rgb(243, 244, 246);
    private static final int COL_SECONDARY = Color.rgb(161, 166, 179);
    private static final int COL_MUTED = Color.rgb(107, 114, 128);

    // Win32 Virtual-Key constants for RustDesk-style combos
    private static final int VK_CTRL = 0x11;
    private static final int VK_ALT = 0x12;
    private static final int VK_SHIFT = 0x10;
    private static final int VK_LWIN = 0x5B;
    private static final int VK_DEL = 0x2E;
    private static final int VK_TAB = 0x09;
    private static final int VK_ESC = 0x1B;

    private BdkClient client;
    private DeviceStore deviceStore;

    // Home screen views
    private View homeScreen;
    private EditText codeInput;
    private TextView homeStatus;
    private LinearLayout savedListContainer;
    private TextView savedCountLabel;
    private View manualBox;
    private EditText manualHostInput;
    private EditText manualPinInput;

    // Live session screen views
    private View sessionScreen;
    private RemoteSurfaceView surfaceView;
    private View liveDot;
    private TextView liveTitle;
    private TextView telemetryView;
    private Button ctrlBtn;
    private Button modCtrlBtn;
    private Button modAltBtn;
    private Button modShiftBtn;
    private Button modWinBtn;

    // Active connection + sticky modifiers
    private volatile boolean controlEnabled = true;
    private boolean modCtrl;
    private boolean modAlt;
    private boolean modShift;
    private boolean modWin;
    private DeviceStore.SavedDevice pendingDevice;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(COL_BG);
        getWindow().setNavigationBarColor(COL_BG);

        deviceStore = new DeviceStore(this);
        client = new BdkClient(this);
        setContentView(buildRoot());
        refreshSavedDevices();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (client != null) client.disconnect();
    }

    @Override
    public void onBackPressed() {
        if (sessionScreen.getVisibility() == View.VISIBLE) {
            disconnectToHome("Session closed");
        } else {
            super.onBackPressed();
        }
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        Uri data = intent.getData();
        if (data != null && "blooddesk".equalsIgnoreCase(data.getScheme())) {
            connectWithCodeOrUri(data.toString());
        }
    }

    private View buildRoot() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(COL_BG);

        homeScreen = buildHomeScreen();
        sessionScreen = buildSessionScreen();
        sessionScreen.setVisibility(View.GONE);

        root.addView(homeScreen, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(sessionScreen, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    // ==================== VERTICAL PORTRAIT HOME SCREEN ====================

    private View buildHomeScreen() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(COL_BG);

        // Clean top app bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(16), dp(20), dp(12));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(32), dp(32));
        llp.setMarginEnd(dp(12));
        bar.addView(logo, llp);

        LinearLayout titleStack = new LinearLayout(this);
        titleStack.setOrientation(LinearLayout.VERTICAL);
        TextView appTitle = new TextView(this);
        appTitle.setText("BloodDesk");
        appTitle.setTextColor(COL_TEXT);
        appTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        titleStack.addView(appTitle);

        TextView appSub = new TextView(this);
        appSub.setText("BDK1 · ML-KEM-768 PQC · WAN + LAN");
        appSub.setTextColor(COL_MUTED);
        appSub.setTypeface(Typeface.MONOSPACE);
        appSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        titleStack.addView(appSub);
        bar.addView(titleStack);
        page.addView(bar);

        View topRule = new View(this);
        topRule.setBackgroundColor(COL_HAIRLINE);
        page.addView(topRule, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(16), dp(16), dp(24));

        // 1. Primary Quick-Pair Card (QR + Short Pairing Code)
        LinearLayout pairCard = new LinearLayout(this);
        pairCard.setOrientation(LinearLayout.VERTICAL);
        pairCard.setPadding(dp(18), dp(18), dp(18), dp(18));
        pairCard.setBackground(box(COL_SURFACE, COL_HAIRLINE_HI, dp(14)));

        TextView pairHdr = new TextView(this);
        pairHdr.setText("Pair a desktop");
        pairHdr.setTextColor(COL_TEXT);
        pairHdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        pairHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        pairCard.addView(pairHdr);

        TextView pairSub = new TextView(this);
        pairSub.setText("Scan the QR shown by `blooddesk host` or enter the short pairing code.");
        pairSub.setTextColor(COL_SECONDARY);
        pairSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pairSub.setPadding(0, dp(4), 0, dp(16));
        pairCard.addView(pairSub);

        // Primary 52dp arterial crimson QR CTA
        Button scanBtn = new Button(this);
        scanBtn.setText("Scan QR code");
        scanBtn.setAllCaps(false);
        scanBtn.setTextColor(Color.WHITE);
        scanBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        scanBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        scanBtn.setBackground(box(COL_CRIMSON, COL_CRIMSON, dp(10)));
        scanBtn.setOnClickListener(v -> launchQrScanner());
        pairCard.addView(scanBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        // Pairing Code input row
        TextView orLbl = new TextView(this);
        orLbl.setText("Or enter pairing code");
        orLbl.setTextColor(COL_MUTED);
        orLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        orLbl.setPadding(0, dp(16), 0, dp(8));
        pairCard.addView(orLbl);

        LinearLayout codeRow = new LinearLayout(this);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);

        codeInput = makeInput("BDK@code#PIN or BDK-XXXXX-...",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        LinearLayout.LayoutParams cilp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        cilp.setMarginEnd(dp(8));
        codeRow.addView(codeInput, cilp);

        Button goBtn = new Button(this);
        goBtn.setText("Connect");
        goBtn.setAllCaps(false);
        goBtn.setTextColor(COL_TEXT);
        goBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        goBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        goBtn.setBackground(box(COL_SURFACE_2, COL_HAIRLINE_HI, dp(10)));
        goBtn.setPadding(dp(16), 0, dp(16), 0);
        goBtn.setOnClickListener(v -> connectWithCodeOrUri(codeInput.getText().toString()));
        codeRow.addView(goBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)));
        pairCard.addView(codeRow);

        homeStatus = new TextView(this);
        homeStatus.setTextColor(Color.rgb(255, 107, 133));
        homeStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        homeStatus.setPadding(0, dp(10), 0, 0);
        homeStatus.setVisibility(View.GONE);
        pairCard.addView(homeStatus);

        // Quiet collapsible manual fallback (hidden by default — zero IP clutter)
        TextView manualToggle = new TextView(this);
        manualToggle.setText("Paste from clipboard · Manual host");
        manualToggle.setTextColor(COL_MUTED);
        manualToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        manualToggle.setPadding(0, dp(14), 0, dp(4));
        manualToggle.setOnClickListener(v -> {
            if (!tryPastePairingCode()) {
                manualBox.setVisibility(manualBox.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            }
        });
        pairCard.addView(manualToggle);

        manualBox = buildManualFallbackBox();
        manualBox.setVisibility(View.GONE);
        pairCard.addView(manualBox);

        body.addView(pairCard);

        // 2. Saved Devices Quick-Access Section
        LinearLayout savedHeader = new LinearLayout(this);
        savedHeader.setOrientation(LinearLayout.HORIZONTAL);
        savedHeader.setGravity(Gravity.CENTER_VERTICAL);
        savedHeader.setPadding(dp(4), dp(24), dp(4), dp(10));

        TextView savedTitle = new TextView(this);
        savedTitle.setText("Saved devices");
        savedTitle.setTextColor(COL_TEXT);
        savedTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        savedTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        savedHeader.addView(savedTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        savedCountLabel = new TextView(this);
        savedCountLabel.setText("0");
        savedCountLabel.setTextColor(COL_MUTED);
        savedCountLabel.setTypeface(Typeface.MONOSPACE);
        savedCountLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        savedHeader.addView(savedCountLabel);
        body.addView(savedHeader);

        savedListContainer = new LinearLayout(this);
        savedListContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(savedListContainer);

        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return page;
    }

    private View buildManualFallbackBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(10), 0, 0);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        manualHostInput = makeInput("host:21118", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, dp(44), 1.3f);
        hlp.setMarginEnd(dp(8));
        row.addView(manualHostInput, hlp);

        manualPinInput = makeInput("PIN", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        row.addView(manualPinInput, new LinearLayout.LayoutParams(0, dp(44), 0.7f));
        box.addView(row);

        Button mBtn = new Button(this);
        mBtn.setText("Connect manually");
        mBtn.setAllCaps(false);
        mBtn.setTextColor(COL_SECONDARY);
        mBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        mBtn.setBackground(box(COL_BG, COL_HAIRLINE, dp(8)));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        mlp.topMargin = dp(8);
        mBtn.setOnClickListener(v -> triggerManualConnect());
        box.addView(mBtn, mlp);
        return box;
    }

    private void refreshSavedDevices() {
        savedListContainer.removeAllViews();
        List<DeviceStore.SavedDevice> list = deviceStore.list();
        savedCountLabel.setText(String.valueOf(list.size()));

        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No saved devices yet. Pair once via QR or pairing code for instant 1-tap access.");
            empty.setTextColor(COL_MUTED);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            empty.setPadding(dp(18), dp(20), dp(18), dp(20));
            empty.setBackground(box(COL_SURFACE, COL_HAIRLINE, dp(12)));
            savedListContainer.addView(empty);
            return;
        }

        for (final DeviceStore.SavedDevice d : list) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(12), dp(10), dp(12));
            card.setBackground(box(COL_SURFACE, COL_HAIRLINE, dp(12)));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = dp(10);

            View accentBar = new View(this);
            accentBar.setBackground(box(COL_CRIMSON, COL_CRIMSON, dp(2)));
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(4), dp(36));
            alp.setMarginEnd(dp(12));
            card.addView(accentBar, alp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);

            TextView nameTv = new TextView(this);
            nameTv.setText(d.name.isEmpty() ? "Desktop" : d.name);
            nameTv.setTextColor(COL_TEXT);
            nameTv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            info.addView(nameTv);

            TextView idTv = new TextView(this);
            idTv.setText("ID " + (d.id.isEmpty() ? d.host : d.id) + (d.tls ? " · WSS TLS" : " · LAN BDK1"));
            idTv.setTextColor(COL_SECONDARY);
            idTv.setTypeface(Typeface.MONOSPACE);
            idTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            info.addView(idTv);

            card.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button conn = new Button(this);
            conn.setText("Open");
            conn.setAllCaps(false);
            conn.setTextColor(Color.WHITE);
            conn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            conn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            conn.setBackground(box(COL_CRIMSON, COL_CRIMSON, dp(8)));
            conn.setPadding(dp(14), 0, dp(14), 0);
            conn.setOnClickListener(v -> connectSavedDevice(d));
            card.addView(conn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42)));

            Button more = new Button(this);
            more.setText("...");
            more.setTextColor(COL_SECONDARY);
            more.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            more.setBackground(box(Color.TRANSPARENT, Color.TRANSPARENT, dp(8)));
            more.setOnClickListener(v -> showDeviceMenu(d));
            card.addView(more, new LinearLayout.LayoutParams(dp(42), dp(42)));

            savedListContainer.addView(card, clp);
        }
    }

    private void showDeviceMenu(final DeviceStore.SavedDevice d) {
        new AlertDialog.Builder(this)
                .setTitle(d.name.isEmpty() ? d.id : d.name)
                .setItems(new String[] { "Rename device", "Remove saved device" }, (dlg, which) -> {
                    if (which == 0) {
                        final EditText input = makeInput("Device name", InputType.TYPE_CLASS_TEXT);
                        input.setText(d.name);
                        new AlertDialog.Builder(this)
                                .setTitle("Rename device")
                                .setView(input)
                                .setPositiveButton("Save", (di, w) -> {
                                    deviceStore.rename(d.host, d.port, input.getText().toString());
                                    refreshSavedDevices();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    } else {
                        deviceStore.remove(d.host, d.port);
                        refreshSavedDevices();
                    }
                })
                .show();
    }

    // ==================== LIVE VERTICAL STREAM + RUSTDESK COMBO DECK ====================

    private View buildSessionScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COL_BG);

        // Top compact telemetry bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(COL_SURFACE);
        top.setPadding(dp(12), dp(6), dp(10), dp(6));

        liveDot = new View(this);
        liveDot.setBackground(box(COL_EMERALD, COL_EMERALD, dp(4)));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dlp.setMarginEnd(dp(8));
        top.addView(liveDot, dlp);

        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        liveTitle = new TextView(this);
        liveTitle.setText("BloodDesk");
        liveTitle.setTextColor(COL_TEXT);
        liveTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        liveTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        meta.addView(liveTitle);

        telemetryView = new TextView(this);
        telemetryView.setText("-- fps · -- ms · -- KB/s");
        telemetryView.setTextColor(COL_SECONDARY);
        telemetryView.setTypeface(Typeface.MONOSPACE);
        telemetryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        meta.addView(telemetryView);
        top.addView(meta, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        ctrlBtn = makeMiniKey("Control", true);
        ctrlBtn.setOnClickListener(v -> {
            controlEnabled = !controlEnabled;
            ctrlBtn.setText(controlEnabled ? "Control" : "View only");
            ctrlBtn.setBackground(box(controlEnabled ? COL_CRIMSON_TINT : COL_SURFACE_2,
                    controlEnabled ? COL_CRIMSON : COL_HAIRLINE, dp(8)));
        });
        top.addView(ctrlBtn);

        Button closeBtn = makeMiniKey("Close", false);
        closeBtn.setOnClickListener(v -> disconnectToHome("Disconnected"));
        top.addView(closeBtn);

        root.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50)));

        View r1 = new View(this);
        r1.setBackgroundColor(COL_HAIRLINE);
        root.addView(r1, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        // Hardware-blitted vertical-ready zoomable SurfaceView
        surfaceView = new RemoteSurfaceView(this, this);
        root.addView(surfaceView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        View r2 = new View(this);
        r2.setBackgroundColor(COL_HAIRLINE);
        root.addView(r2, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        // Bottom RustDesk-style Sticky Modifier + Key Combo Thumb Dock
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.VERTICAL);
        dock.setBackgroundColor(COL_SURFACE);
        dock.setPadding(dp(8), dp(8), dp(8), dp(10));

        // Row 1: Sticky modifiers (Ctrl / Alt / Shift / Win) + Keys + Reset Zoom
        LinearLayout modRow = new LinearLayout(this);
        modRow.setOrientation(LinearLayout.HORIZONTAL);
        modRow.setGravity(Gravity.CENTER_VERTICAL);

        modCtrlBtn = makeModButton("Ctrl", () -> { modCtrl = !modCtrl; styleMod(modCtrlBtn, modCtrl); });
        modAltBtn = makeModButton("Alt", () -> { modAlt = !modAlt; styleMod(modAltBtn, modAlt); });
        modShiftBtn = makeModButton("Shift", () -> { modShift = !modShift; styleMod(modShiftBtn, modShift); });
        modWinBtn = makeModButton("Win", () -> { modWin = !modWin; styleMod(modWinBtn, modWin); });

        modRow.addView(modCtrlBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));
        modRow.addView(modAltBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));
        modRow.addView(modShiftBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));
        modRow.addView(modWinBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));

        Button kbBtn = makeModButton("Keys", this::toggleSoftKeyboard);
        modRow.addView(kbBtn, new LinearLayout.LayoutParams(0, dp(40), 1f));

        Button zoomBtn = makeModButton("Fit", () -> surfaceView.resetZoom());
        modRow.addView(zoomBtn, new LinearLayout.LayoutParams(0, dp(40), 0.9f));
        dock.addView(modRow);

        // Row 2: 1-tap RustDesk combos + Right-Click + Arrows (horizontal scroll)
        HorizontalScrollView comboScroll = new HorizontalScrollView(this);
        comboScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout comboRow = new LinearLayout(this);
        comboRow.setOrientation(LinearLayout.HORIZONTAL);
        comboRow.setPadding(0, dp(8), 0, 0);

        addComboChip(comboRow, "Ctrl+C", () -> sendCombo(new int[] { VK_CTRL, 'C' }));
        addComboChip(comboRow, "Ctrl+V", () -> sendCombo(new int[] { VK_CTRL, 'V' }));
        addComboChip(comboRow, "Alt+Tab", () -> sendCombo(new int[] { VK_ALT, VK_TAB }));
        addComboChip(comboRow, "Win+D", () -> sendCombo(new int[] { VK_LWIN, 'D' }));
        addComboChip(comboRow, "Ctrl+Alt+Del", () -> sendCombo(new int[] { VK_CTRL, VK_ALT, VK_DEL }));
        addComboChip(comboRow, "Esc", () -> sendCombo(new int[] { VK_ESC }));
        addComboChip(comboRow, "Tab", () -> sendCombo(new int[] { VK_TAB }));
        addComboChip(comboRow, "R-Click", () -> {
            if (isControlEnabled()) {
                client.sendMouseButton(1, true);
                client.sendMouseButton(1, false);
            }
        });
        addComboChip(comboRow, "Left", () -> sendCombo(new int[] { 0x25 }));
        addComboChip(comboRow, "Up", () -> sendCombo(new int[] { 0x26 }));
        addComboChip(comboRow, "Down", () -> sendCombo(new int[] { 0x28 }));
        addComboChip(comboRow, "Right", () -> sendCombo(new int[] { 0x27 }));

        comboScroll.addView(comboRow);
        dock.addView(comboScroll);

        root.addView(dock, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return root;
    }

    // ==================== PAIRING, QR & KEY COMBO LOGIC ====================

    private void launchQrScanner() {
        Intent zxing = new Intent("com.google.zxing.client.android.SCAN");
        zxing.putExtra("SCAN_MODE", "QR_CODE_MODE");
        try {
            startActivityForResult(zxing, REQ_QR_SCAN);
            return;
        } catch (ActivityNotFoundException ignored) {}

        // If no external scanner app handles ZXING intent, guide user cleanly:
        // stock Android Camera / Google Lens scans `blooddesk://` QRs natively!
        if (!tryPastePairingCode()) {
            showHomeError("Tip: Point your stock Camera app at the terminal QR (opens BloodDesk automatically) or paste a BDK code.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_QR_SCAN && resultCode == RESULT_OK && data != null) {
            String contents = data.getStringExtra("SCAN_RESULT");
            if (contents != null) connectWithCodeOrUri(contents);
        }
    }

    private boolean tryPastePairingCode() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
                String txt = clip.getItemAt(0).getText().toString().trim();
                if (PairingCodec.parseAny(txt) != null) {
                    codeInput.setText(txt);
                    connectWithCodeOrUri(txt);
                    return true;
                }
            }
        }
        return false;
    }

    private void connectWithCodeOrUri(String raw) {
        PairingCodec.Parsed p = PairingCodec.parseAny(raw);
        if (p == null) {
            showHomeError("Invalid pairing code. Use BDK@code#PIN (4G/WAN) or BDK-XXXXX-... (LAN).");
            return;
        }
        String label = p.deviceId.contains(".") ? "Remote PC" : ("Desktop " + p.deviceId);
        DeviceStore.SavedDevice dev = new DeviceStore.SavedDevice(
                p.deviceId, label, p.host, p.port, p.pin, System.currentTimeMillis(), p.tls);
        connectSavedDevice(dev);
    }

    private void triggerManualConnect() {
        String raw = manualHostInput.getText().toString().trim();
        String pin = manualPinInput.getText().toString().trim();
        if (raw.isEmpty() || pin.isEmpty()) {
            showHomeError("Enter host and session PIN.");
            return;
        }
        boolean tls = false;
        String clean = raw;
        if (clean.startsWith("https://")) { tls = true; clean = clean.substring(8); }
        else if (clean.startsWith("wss://")) { tls = true; clean = clean.substring(6); }
        else if (clean.startsWith("http://")) { clean = clean.substring(7); }
        else if (clean.startsWith("ws://")) { clean = clean.substring(5); }
        int slash = clean.indexOf('/');
        if (slash >= 0) clean = clean.substring(0, slash);

        String host = clean;
        int port = tls ? 443 : 21118;
        int colon = clean.lastIndexOf(':');
        if (colon > 0 && colon < clean.length() - 1) {
            host = clean.substring(0, colon).trim();
            try { port = Integer.parseInt(clean.substring(colon + 1).trim()); }
            catch (NumberFormatException e) { showHomeError("Invalid port."); return; }
        }
        if (port == 443) tls = true;
        connectSavedDevice(new DeviceStore.SavedDevice(host, host, host, port, pin, System.currentTimeMillis(), tls));
    }

    private void connectSavedDevice(DeviceStore.SavedDevice dev) {
        pendingDevice = dev;
        showHomeError("Connecting to " + dev.name + (dev.tls ? " (TLS)..." : "..."));
        client.disconnect();
        client = new BdkClient(this);
        client.connect(dev.host, dev.port, dev.pin, dev.tls);
    }

    private void sendCombo(int[] vks) {
        if (!isControlEnabled()) return;
        for (int vk : vks) client.sendKeyEvent(vk, true);
        for (int i = vks.length - 1; i >= 0; i--) client.sendKeyEvent(vks[i], false);
    }

    private void sendWithStickyMods(int vk, boolean down) {
        if (!isControlEnabled()) return;
        if (down) {
            if (modCtrl) client.sendKeyEvent(VK_CTRL, true);
            if (modAlt) client.sendKeyEvent(VK_ALT, true);
            if (modShift) client.sendKeyEvent(VK_SHIFT, true);
            if (modWin) client.sendKeyEvent(VK_LWIN, true);
            client.sendKeyEvent(vk, true);
        } else {
            client.sendKeyEvent(vk, false);
            if (modWin) { client.sendKeyEvent(VK_LWIN, false); modWin = false; styleMod(modWinBtn, false); }
            if (modShift) { client.sendKeyEvent(VK_SHIFT, false); modShift = false; styleMod(modShiftBtn, false); }
            if (modAlt) { client.sendKeyEvent(VK_ALT, false); modAlt = false; styleMod(modAltBtn, false); }
            if (modCtrl) { client.sendKeyEvent(VK_CTRL, false); modCtrl = false; styleMod(modCtrlBtn, false); }
        }
    }

    private void toggleSoftKeyboard() {
        surfaceView.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (sessionScreen.getVisibility() == View.VISIBLE && controlEnabled) {
            int action = event.getAction();
            if (action == KeyEvent.ACTION_DOWN || action == KeyEvent.ACTION_UP) {
                int vk = mapAndroidKeyToWinVk(event);
                if (vk > 0) {
                    sendWithStickyMods(vk, action == KeyEvent.ACTION_DOWN);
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
        if (code == KeyEvent.KEYCODE_TAB) return VK_TAB;
        if (code == KeyEvent.KEYCODE_ESCAPE) return VK_ESC;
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

    // ==================== BDK CLIENT CALLBACKS ====================

    @Override
    public void onAuthOk() {
        runOnUiThread(() -> {
            if (pendingDevice != null) {
                pendingDevice.lastUsedMs = System.currentTimeMillis();
                deviceStore.upsert(pendingDevice);
                liveTitle.setText(pendingDevice.name);
                refreshSavedDevices();
            }
            homeStatus.setVisibility(View.GONE);
            homeScreen.setVisibility(View.GONE);
            sessionScreen.setVisibility(View.VISIBLE);
            liveDot.setBackground(box(COL_EMERALD, COL_EMERALD, dp(4)));
            surfaceView.requestFocus();
        });
    }

    @Override
    public void onAuthReject(final String reason) {
        runOnUiThread(() -> disconnectToHome(reason));
    }

    @Override public void onResize(int w, int h) { surfaceView.resizeBitmap(w, h); }
    @Override public void onTile(int x0, int y0, int tw, int th, int[] argb) { surfaceView.blitTile(x0, y0, tw, th, argb); }
    @Override public void onFrameComplete(int w, int h, int d, int us, int b) { surfaceView.present(); }

    @Override
    public void onStats(final int fps, final int kbps, final int rttMs, final int lastDirty, final int lastDecodeUs) {
        runOnUiThread(() -> telemetryView.setText(
                fps + " fps · " + (rttMs > 0 ? rttMs + " ms" : "-- ms") + " · " + kbps + " KB/s"));
    }

    @Override
    public void onDisconnected(final String reason) {
        runOnUiThread(() -> disconnectToHome(reason));
    }

    private void disconnectToHome(String msg) {
        client.disconnect();
        sessionScreen.setVisibility(View.GONE);
        homeScreen.setVisibility(View.VISIBLE);
        refreshSavedDevices();
        if (msg != null && !msg.isEmpty()) showHomeError(msg);
    }

    private void showHomeError(String msg) {
        homeStatus.setText(msg);
        homeStatus.setVisibility(View.VISIBLE);
    }

    @Override public boolean isControlEnabled() { return controlEnabled && client.isConnected(); }
    @Override public void onMouseMove(int x, int y, int w, int h) { client.sendMouseMove(x, y, w, h); }
    @Override public void onMouseButton(int button, boolean down) { client.sendMouseButton(button, down); }
    @Override public void onMouseWheel(int deltaY) { client.sendMouseWheel(deltaY); }

    // ==================== COMPONENT HELPERS ====================

    private Button makeMiniKey(String text, boolean accent) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(COL_TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        b.setBackground(box(accent ? COL_CRIMSON_TINT : COL_SURFACE_2,
                accent ? COL_CRIMSON : COL_HAIRLINE, dp(8)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
        lp.setMarginStart(dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private Button makeModButton(String label, final Runnable onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(COL_TEXT);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(4), dp(4), dp(4), dp(4));
        b.setBackground(box(COL_SURFACE_2, COL_HAIRLINE, dp(8)));
        b.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp.setMarginEnd(dp(4));
        b.setLayoutParams(lp);
        return b;
    }

    private void styleMod(Button b, boolean armed) {
        b.setBackground(box(armed ? COL_CRIMSON : COL_SURFACE_2,
                armed ? COL_CRIMSON : COL_HAIRLINE, dp(8)));
    }

    private void addComboChip(LinearLayout row, String label, final Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(COL_SECONDARY);
        b.setTypeface(Typeface.MONOSPACE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        b.setBackground(box(COL_BG, COL_HAIRLINE_HI, dp(8)));
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(38));
        lp.setMarginEnd(dp(6));
        row.addView(b, lp);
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
        et.setPadding(dp(12), dp(8), dp(12), dp(8));
        et.setBackground(box(COL_BG, COL_HAIRLINE_HI, dp(10)));
        return et;
    }

    private static GradientDrawable box(int fill, int stroke, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setStroke(1, stroke);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
