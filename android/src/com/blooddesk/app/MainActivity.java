package com.blooddesk.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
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
import android.widget.Toast;
import java.util.List;

/**
 * BloodDesk v0.4.0 Native Vertical Portrait Android App (~46 KB, zero third-party dependencies):
 * - Zero IP:port friction: 4G/5G WAN TLS 1.3 (`BDK@code#PIN`) + LAN CRC-16 + QR deep links
 * - Auto-detected clipboard quick-connect banner + Saved Devices 1-tap quick access
 * - Precision Trackpad + Direct Touch, focal pinch-to-zoom, drag-lock, full Unicode Gboard IME
 * - Live 4G / HD / RAW quality switch, bidirectional clipboard sync, auto-reconnect, keep-screen-on
 * - Edge-to-edge notch/cutout & gesture nav insets + collapsible RustDesk sticky combo dock
 */
public final class MainActivity extends Activity implements BdkClient.Listener, RemoteSurfaceView.InputSink {
    private static final int COL_BG = Color.rgb(9, 9, 12);
    private static final int COL_SURFACE = Color.rgb(18, 19, 24);
    private static final int COL_SURFACE_2 = Color.rgb(25, 27, 34);
    private static final int COL_HAIRLINE = Color.argb(26, 255, 255, 255);
    private static final int COL_HAIRLINE_HI = Color.argb(46, 255, 255, 255);
    private static final int COL_TEXT = Color.rgb(243, 244, 246);
    private static final int COL_SECONDARY = Color.rgb(168, 174, 188);
    private static final int COL_MUTED = Color.rgb(112, 118, 134);
    private static final int COL_CRIMSON = Color.rgb(217, 20, 58);
    private static final int COL_CRIMSON_TINT = Color.argb(42, 217, 20, 58);
    private static final int COL_RIPPLE = Color.argb(56, 255, 255, 255);
    private static final int COL_EMERALD = Color.rgb(16, 185, 129);
    private static final int COL_AMBER = Color.rgb(245, 158, 11);

    private static final int REQ_QR_SCAN = 1001;
    private static final int MAX_RECONNECT = 4;

    private static final int VK_CTRL = 0x11;
    private static final int VK_ALT = 0x12;
    private static final int VK_SHIFT = 0x10;
    private static final int VK_LWIN = 0x5B;
    private static final int VK_TAB = 0x09;
    private static final int VK_ESC = 0x1B;
    private static final int VK_DEL = 0x2E;
    private static final int VK_F5 = 0x74;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private DeviceStore deviceStore;
    private BdkClient client;

    private View rootContainer;
    private View homeScreen;
    private View sessionScreen;
    private LinearLayout savedListContainer;
    private TextView savedCountLabel;
    private LinearLayout clipBanner;
    private TextView clipBannerSub;
    private String detectedClipCode = "";
    private EditText codeInput;
    private TextView homeStatus;
    private View manualBox;
    private EditText manualHostInput;
    private EditText manualPinInput;

    // Live session UI
    private RemoteSurfaceView surfaceView;
    private View liveDot;
    private TextView liveTitle;
    private TextView telemetryView;
    private Button qualBtn;
    private Button modeBtn;
    private LinearLayout dockContainer;
    private Button showDockPill;
    private Button dragChipBtn;

    // Sticky RustDesk modifiers
    private boolean modCtrl;
    private boolean modAlt;
    private boolean modShift;
    private boolean modWin;
    private Button modCtrlBtn;
    private Button modAltBtn;
    private Button modShiftBtn;
    private Button modWinBtn;

    private boolean controlEnabled = true;
    private int qualityPreset = BdkClient.QUALITY_4G;
    private DeviceStore.SavedDevice activeDevice;
    private DeviceStore.SavedDevice pendingDevice;
    private int reconnectAttempt = 0;
    private Runnable pendingReconnectTask;
    private long lastBackPressMs = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureSystemBars();

        deviceStore = new DeviceStore(this);
        client = new BdkClient(this);
        rootContainer = buildRoot();
        setContentView(rootContainer);

        // Edge-to-edge safe insets so notch/cutout & gesture nav bar never clip controls.
        rootContainer.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bot = insets.getSystemWindowInsetBottom();
            int left = insets.getSystemWindowInsetLeft();
            int right = insets.getSystemWindowInsetRight();
            v.setPadding(left, top, right, bot);
            return insets.consumeSystemWindowInsets();
        });

        refreshSavedDevices();
        handleIncomingIntent(getIntent());
    }

    @SuppressWarnings("deprecation")
    private void configureSystemBars() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(COL_BG);
        w.setNavigationBarColor(COL_SURFACE);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (homeScreen.getVisibility() == View.VISIBLE) {
            uiHandler.postDelayed(this::checkClipboardForCode, 180L);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        Uri data = intent.getData();
        if (data != null && "blooddesk".equalsIgnoreCase(data.getScheme())) {
            connectWithCodeOrUri(data.toString());
        }
    }

    @Override
    protected void onDestroy() {
        cancelReconnect();
        if (client != null) client.disconnect();
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (sessionScreen.getVisibility() == View.VISIBLE) {
            if (dockContainer.getVisibility() != View.VISIBLE) {
                toggleDockVisible(true);
                return;
            }
            long now = System.currentTimeMillis();
            if (now - lastBackPressMs < 1800L) {
                cancelReconnect();
                disconnectToHome("Session closed");
            } else {
                lastBackPressMs = now;
                Toast.makeText(this, "Press back again to disconnect", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        super.onBackPressed();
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

        // Top App Bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(14), dp(20), dp(12));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        logo.setContentDescription("BloodDesk logo");
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(34), dp(34));
        llp.setMarginEnd(dp(12));
        bar.addView(logo, llp);

        LinearLayout titleStack = new LinearLayout(this);
        titleStack.setOrientation(LinearLayout.VERTICAL);
        TextView appTitle = new TextView(this);
        appTitle.setText("BloodDesk");
        appTitle.setTextColor(COL_TEXT);
        appTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        titleStack.addView(appTitle);

        TextView appSub = new TextView(this);
        appSub.setText("v0.4 · 4G/5G TLS · ML-KEM-768 PQC");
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
        body.setPadding(dp(16), dp(16), dp(16), dp(28));

        // 0. Auto-detected Clipboard Quick-Connect Banner (appears only when clipboard holds a valid code)
        clipBanner = new LinearLayout(this);
        clipBanner.setOrientation(LinearLayout.HORIZONTAL);
        clipBanner.setGravity(Gravity.CENTER_VERTICAL);
        clipBanner.setPadding(dp(14), dp(12), dp(12), dp(12));
        clipBanner.setBackground(rippleBox(COL_CRIMSON_TINT, COL_CRIMSON, dp(12)));
        clipBanner.setVisibility(View.GONE);
        clipBanner.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (!detectedClipCode.isEmpty()) connectWithCodeOrUri(detectedClipCode);
        });

        LinearLayout cbTxt = new LinearLayout(this);
        cbTxt.setOrientation(LinearLayout.VERTICAL);
        TextView cbTitle = new TextView(this);
        cbTitle.setText("Copied PC code detected");
        cbTitle.setTextColor(COL_TEXT);
        cbTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        cbTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cbTxt.addView(cbTitle);

        clipBannerSub = new TextView(this);
        clipBannerSub.setTextColor(COL_SECONDARY);
        clipBannerSub.setTypeface(Typeface.MONOSPACE);
        clipBannerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        clipBannerSub.setSingleLine(true);
        cbTxt.addView(clipBannerSub);
        clipBanner.addView(cbTxt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView cbGo = new TextView(this);
        cbGo.setText("Connect");
        cbGo.setTextColor(Color.WHITE);
        cbGo.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        cbGo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        cbGo.setPadding(dp(12), dp(8), dp(12), dp(8));
        cbGo.setBackground(box(COL_CRIMSON, COL_CRIMSON, dp(8)));
        clipBanner.addView(cbGo);

        LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cblp.bottomMargin = dp(14);
        body.addView(clipBanner, cblp);

        // 1. Primary Quick-Pair Card (QR + 4G/WAN & LAN Pairing Code)
        LinearLayout pairCard = new LinearLayout(this);
        pairCard.setOrientation(LinearLayout.VERTICAL);
        pairCard.setPadding(dp(18), dp(18), dp(18), dp(18));
        pairCard.setBackground(box(COL_SURFACE, COL_HAIRLINE_HI, dp(14)));

        TextView pairHdr = new TextView(this);
        pairHdr.setText("Connect to a PC");
        pairHdr.setTextColor(COL_TEXT);
        pairHdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        pairHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        pairCard.addView(pairHdr);

        TextView pairSub = new TextView(this);
        pairSub.setText("Works over 4G/5G anywhere or local Wi-Fi. Scan the QR or paste the pairing code.");
        pairSub.setTextColor(COL_SECONDARY);
        pairSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pairSub.setPadding(0, dp(4), 0, dp(16));
        pairCard.addView(pairSub);

        Button scanBtn = new Button(this);
        scanBtn.setText("Scan QR code");
        scanBtn.setAllCaps(false);
        scanBtn.setTextColor(Color.WHITE);
        scanBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        scanBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        scanBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(10)));
        scanBtn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            launchQrScanner();
        });
        pairCard.addView(scanBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        TextView orLbl = new TextView(this);
        orLbl.setText("Or paste pairing code");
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
        goBtn.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE_HI, dp(10)));
        goBtn.setPadding(dp(16), 0, dp(16), 0);
        goBtn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            connectWithCodeOrUri(codeInput.getText().toString());
        });
        codeRow.addView(goBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)));
        pairCard.addView(codeRow);

        homeStatus = new TextView(this);
        homeStatus.setTextColor(Color.rgb(255, 118, 142));
        homeStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        homeStatus.setPadding(0, dp(10), 0, 0);
        homeStatus.setVisibility(View.GONE);
        pairCard.addView(homeStatus);

        // Quick action links row (48dp height for touch accessibility)
        LinearLayout subLinks = new LinearLayout(this);
        subLinks.setOrientation(LinearLayout.HORIZONTAL);
        subLinks.setGravity(Gravity.CENTER_VERTICAL);
        subLinks.setPadding(0, dp(8), 0, 0);

        TextView pasteLink = new TextView(this);
        pasteLink.setText("Paste from clipboard");
        pasteLink.setTextColor(COL_SECONDARY);
        pasteLink.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pasteLink.setPadding(0, dp(10), dp(16), dp(6));
        pasteLink.setOnClickListener(v -> {
            if (!tryPastePairingCode()) showHomeError("No BloodDesk pairing code found in clipboard.");
        });
        subLinks.addView(pasteLink);

        TextView manualLink = new TextView(this);
        manualLink.setText("Manual host");
        manualLink.setTextColor(COL_MUTED);
        manualLink.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        manualLink.setPadding(dp(8), dp(10), dp(8), dp(6));
        manualLink.setOnClickListener(v ->
                manualBox.setVisibility(manualBox.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        subLinks.addView(manualLink);
        pairCard.addView(subLinks);

        manualBox = buildManualFallbackBox();
        manualBox.setVisibility(View.GONE);
        pairCard.addView(manualBox);

        body.addView(pairCard);

        // 2. Saved Devices Quick-Access Section
        LinearLayout savedHeader = new LinearLayout(this);
        savedHeader.setOrientation(LinearLayout.HORIZONTAL);
        savedHeader.setGravity(Gravity.CENTER_VERTICAL);
        savedHeader.setPadding(dp(4), dp(22), dp(4), dp(10));

        TextView savedTitle = new TextView(this);
        savedTitle.setText("Saved devices");
        savedTitle.setTextColor(COL_TEXT);
        savedTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        savedTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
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

        manualHostInput = makeInput("https://host or IP:21118",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, dp(48), 1.35f);
        hlp.setMarginEnd(dp(8));
        row.addView(manualHostInput, hlp);

        manualPinInput = makeInput("PIN", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        row.addView(manualPinInput, new LinearLayout.LayoutParams(0, dp(48), 0.65f));
        box.addView(row);

        Button mBtn = new Button(this);
        mBtn.setText("Connect manually");
        mBtn.setAllCaps(false);
        mBtn.setTextColor(COL_TEXT);
        mBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        mBtn.setBackground(rippleBox(COL_BG, COL_HAIRLINE_HI, dp(8)));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        mlp.topMargin = dp(8);
        mBtn.setOnClickListener(v -> triggerManualConnect());
        box.addView(mBtn, mlp);
        return box;
    }

    private void checkClipboardForCode() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
                String txt = clip.getItemAt(0).getText().toString().trim();
                PairingCodec.Parsed p = PairingCodec.parseAny(txt);
                if (p != null) {
                    detectedClipCode = txt;
                    clipBannerSub.setText((p.tls ? "4G/WAN TLS · " : "LAN · ") + p.host);
                    clipBanner.setVisibility(View.VISIBLE);
                    return;
                }
            }
        }
        detectedClipCode = "";
        clipBanner.setVisibility(View.GONE);
    }

    private void refreshSavedDevices() {
        savedListContainer.removeAllViews();
        List<DeviceStore.SavedDevice> list = deviceStore.list();
        savedCountLabel.setText(String.valueOf(list.size()));

        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No saved devices yet. Pair once via QR or code for instant 1-tap access.");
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
            card.setPadding(dp(14), dp(12), dp(8), dp(12));
            card.setBackground(box(COL_SURFACE, COL_HAIRLINE, dp(12)));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = dp(10);

            View accentBar = new View(this);
            accentBar.setBackground(box(d.tls ? COL_EMERALD : COL_CRIMSON, d.tls ? COL_EMERALD : COL_CRIMSON, dp(2)));
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(4), dp(38));
            alp.setMarginEnd(dp(12));
            card.addView(accentBar, alp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);

            TextView nameTv = new TextView(this);
            nameTv.setText(d.name.isEmpty() ? "Desktop" : d.name);
            nameTv.setTextColor(COL_TEXT);
            nameTv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            nameTv.setSingleLine(true);
            info.addView(nameTv);

            TextView idTv = new TextView(this);
            idTv.setText((d.tls ? "4G/WAN TLS · " : "LAN BDK1 · ") + (d.id.isEmpty() ? d.host : d.id));
            idTv.setTextColor(COL_SECONDARY);
            idTv.setTypeface(Typeface.MONOSPACE);
            idTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            idTv.setSingleLine(true);
            info.addView(idTv);

            card.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button conn = new Button(this);
            conn.setText("Open");
            conn.setAllCaps(false);
            conn.setTextColor(Color.WHITE);
            conn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            conn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            conn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(8)));
            conn.setPadding(dp(16), 0, dp(16), 0);
            conn.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                connectSavedDevice(d);
            });
            card.addView(conn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)));

            Button more = new Button(this);
            more.setText("⋮");
            more.setContentDescription("Device options");
            more.setTextColor(COL_SECONDARY);
            more.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            more.setBackground(rippleBox(Color.TRANSPARENT, Color.TRANSPARENT, dp(8)));
            more.setOnClickListener(v -> showDeviceMenu(d));
            card.addView(more, new LinearLayout.LayoutParams(dp(48), dp(48)));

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

    // ==================== LIVE VERTICAL SESSION + COLLAPSIBLE RUSTDESK DOCK ====================

    private View buildSessionScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COL_BG);

        // Compact Top HUD Bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(COL_SURFACE);
        top.setPadding(dp(12), dp(6), dp(8), dp(6));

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
        liveTitle.setSingleLine(true);
        meta.addView(liveTitle);

        telemetryView = new TextView(this);
        telemetryView.setText("-- fps · -- ms · -- KB/s");
        telemetryView.setTextColor(COL_SECONDARY);
        telemetryView.setTypeface(Typeface.MONOSPACE);
        telemetryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        telemetryView.setSingleLine(true);
        meta.addView(telemetryView);
        top.addView(meta, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        qualBtn = makeTopChip("4G", true);
        qualBtn.setContentDescription("Switch stream quality");
        qualBtn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            qualityPreset = (qualityPreset + 1) % 3;
            applyQualityBadge();
            client.setQuality(qualityPreset);
            String label = qualityPreset == 2 ? "Turbo 4G (1/2 res)"
                    : (qualityPreset == 1 ? "Balanced HD (5-bit)" : "Lossless RAW (Full)");
            Toast.makeText(this, "Stream: " + label, Toast.LENGTH_SHORT).show();
        });
        top.addView(qualBtn);

        modeBtn = makeTopChip("Pad", false);
        modeBtn.setContentDescription("Toggle Trackpad or Direct Touch");
        modeBtn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            boolean next = !surfaceView.isTrackpadMode();
            surfaceView.setTrackpadMode(next);
            modeBtn.setText(next ? "Pad" : "Touch");
            Toast.makeText(this, next ? "Precision Trackpad mode" : "Direct Touch mode", Toast.LENGTH_SHORT).show();
        });
        top.addView(modeBtn);

        Button menuBtn = makeTopChip("⋮", false);
        menuBtn.setContentDescription("Session actions menu");
        menuBtn.setOnClickListener(v -> showSessionMenu());
        top.addView(menuBtn);

        root.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        View r1 = new View(this);
        r1.setBackgroundColor(COL_HAIRLINE);
        root.addView(r1, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        // Canvas + Floating Re-open Dock Pill
        FrameLayout stage = new FrameLayout(this);
        surfaceView = new RemoteSurfaceView(this, this);
        stage.addView(surfaceView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        showDockPill = new Button(this);
        showDockPill.setText("Keys ▲");
        showDockPill.setAllCaps(false);
        showDockPill.setTextColor(Color.WHITE);
        showDockPill.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        showDockPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        showDockPill.setPadding(dp(14), 0, dp(14), 0);
        showDockPill.setBackground(rippleBox(Color.argb(215, 217, 20, 58), COL_CRIMSON, dp(22)));
        showDockPill.setVisibility(View.GONE);
        showDockPill.setOnClickListener(v -> toggleDockVisible(true));
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, dp(42), Gravity.BOTTOM | Gravity.END);
        plp.setMargins(0, 0, dp(14), dp(14));
        stage.addView(showDockPill, plp);

        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom Collapsible RustDesk Sticky Modifiers + Combos Dock
        dockContainer = new LinearLayout(this);
        dockContainer.setOrientation(LinearLayout.VERTICAL);
        dockContainer.setBackgroundColor(COL_SURFACE);

        View r2 = new View(this);
        r2.setBackgroundColor(COL_HAIRLINE);
        dockContainer.addView(r2, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        LinearLayout dockPad = new LinearLayout(this);
        dockPad.setOrientation(LinearLayout.VERTICAL);
        dockPad.setPadding(dp(8), dp(8), dp(8), dp(10));

        // Row 1: Sticky Ctrl / Alt / Shift / Win + Keys + Fit + Hide Dock
        LinearLayout modRow = new LinearLayout(this);
        modRow.setOrientation(LinearLayout.HORIZONTAL);
        modRow.setGravity(Gravity.CENTER_VERTICAL);

        modCtrlBtn = makeModButton("Ctrl", () -> { modCtrl = !modCtrl; styleMod(modCtrlBtn, modCtrl); });
        modAltBtn = makeModButton("Alt", () -> { modAlt = !modAlt; styleMod(modAltBtn, modAlt); });
        modShiftBtn = makeModButton("Shift", () -> { modShift = !modShift; styleMod(modShiftBtn, modShift); });
        modWinBtn = makeModButton("Win", () -> { modWin = !modWin; styleMod(modWinBtn, modWin); });

        modRow.addView(modCtrlBtn, new LinearLayout.LayoutParams(0, dp(44), 1f));
        modRow.addView(modAltBtn, new LinearLayout.LayoutParams(0, dp(44), 1f));
        modRow.addView(modShiftBtn, new LinearLayout.LayoutParams(0, dp(44), 1f));
        modRow.addView(modWinBtn, new LinearLayout.LayoutParams(0, dp(44), 1f));

        Button kbBtn = makeModButton("Keys", this::toggleSoftKeyboard);
        modRow.addView(kbBtn, new LinearLayout.LayoutParams(0, dp(44), 1f));

        Button fitBtn = makeModButton("Fit", () -> surfaceView.resetZoom());
        modRow.addView(fitBtn, new LinearLayout.LayoutParams(0, dp(44), 0.85f));

        Button hideBtn = makeModButton("▾", () -> toggleDockVisible(false));
        hideBtn.setContentDescription("Hide keyboard dock");
        modRow.addView(hideBtn, new LinearLayout.LayoutParams(0, dp(44), 0.7f));
        dockPad.addView(modRow);

        // Row 2: 1-tap RustDesk combos + Drag-lock + Right-click + Arrows
        HorizontalScrollView comboScroll = new HorizontalScrollView(this);
        comboScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout comboRow = new LinearLayout(this);
        comboRow.setOrientation(LinearLayout.HORIZONTAL);
        comboRow.setPadding(0, dp(8), 0, 0);

        dragChipBtn = addComboChip(comboRow, "Drag", () -> {
            boolean next = !surfaceView.isDragLocked();
            surfaceView.setDragLocked(next);
            dragChipBtn.setBackground(rippleBox(next ? COL_EMERALD : COL_BG,
                    next ? COL_EMERALD : COL_HAIRLINE_HI, dp(8)));
            dragChipBtn.setTextColor(next ? Color.BLACK : COL_SECONDARY);
        });
        addComboChip(comboRow, "R-Click", () -> {
            if (isControlEnabled()) {
                client.sendMouseButton(1, true);
                client.sendMouseButton(1, false);
            }
        });
        addComboChip(comboRow, "Ctrl+C", () -> sendCombo(new int[] { VK_CTRL, 'C' }));
        addComboChip(comboRow, "Ctrl+V", () -> sendCombo(new int[] { VK_CTRL, 'V' }));
        addComboChip(comboRow, "Ctrl+Z", () -> sendCombo(new int[] { VK_CTRL, 'Z' }));
        addComboChip(comboRow, "Alt+Tab", () -> sendCombo(new int[] { VK_ALT, VK_TAB }));
        addComboChip(comboRow, "Win+D", () -> sendCombo(new int[] { VK_LWIN, 'D' }));
        addComboChip(comboRow, "Ctrl+Alt+Del", () -> sendCombo(new int[] { VK_CTRL, VK_ALT, VK_DEL }));
        addComboChip(comboRow, "Esc", () -> sendCombo(new int[] { VK_ESC }));
        addComboChip(comboRow, "Tab", () -> sendCombo(new int[] { VK_TAB }));
        addComboChip(comboRow, "F5", () -> sendCombo(new int[] { VK_F5 }));
        addComboChip(comboRow, "←", () -> sendCombo(new int[] { 0x25 }));
        addComboChip(comboRow, "↑", () -> sendCombo(new int[] { 0x26 }));
        addComboChip(comboRow, "↓", () -> sendCombo(new int[] { 0x28 }));
        addComboChip(comboRow, "→", () -> sendCombo(new int[] { 0x27 }));

        comboScroll.addView(comboRow);
        dockPad.addView(comboScroll);
        dockContainer.addView(dockPad);
        root.addView(dockContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private void toggleDockVisible(boolean show) {
        dockContainer.setVisibility(show ? View.VISIBLE : View.GONE);
        showDockPill.setVisibility(show ? View.GONE : View.VISIBLE);
    }

    private void applyQualityBadge() {
        if (qualityPreset == BdkClient.QUALITY_4G) {
            qualBtn.setText("4G");
            qualBtn.setBackground(rippleBox(COL_CRIMSON_TINT, COL_CRIMSON, dp(8)));
        } else if (qualityPreset == BdkClient.QUALITY_HD) {
            qualBtn.setText("HD");
            qualBtn.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE_HI, dp(8)));
        } else {
            qualBtn.setText("RAW");
            qualBtn.setBackground(rippleBox(Color.argb(40, 16, 185, 129), COL_EMERALD, dp(8)));
        }
    }

    private void showSessionMenu() {
        String[] items = new String[] {
                "Send phone clipboard → PC",
                "Pull PC clipboard → phone",
                controlEnabled ? "Switch to View-Only mode" : "Enable Full Control",
                "Rotate screen (Portrait / Landscape)",
                "Task Manager (Ctrl+Shift+Esc)",
                "Lock PC (Win+L)",
                "Reset zoom (1×)",
                "Disconnect"
        };
        new AlertDialog.Builder(this)
                .setTitle(activeDevice != null ? activeDevice.name : "BloodDesk")
                .setItems(items, (dlg, which) -> {
                    if (which == 0) pushClipboardToPc();
                    else if (which == 1) {
                        client.requestClipboard();
                        Toast.makeText(this, "Requesting PC clipboard...", Toast.LENGTH_SHORT).show();
                    } else if (which == 2) {
                        controlEnabled = !controlEnabled;
                        Toast.makeText(this, controlEnabled ? "Control enabled" : "View-only mode", Toast.LENGTH_SHORT).show();
                    } else if (which == 3) {
                        int cur = getRequestedOrientation();
                        setRequestedOrientation(cur == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                : ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                    } else if (which == 4) {
                        sendCombo(new int[] { VK_CTRL, VK_SHIFT, VK_ESC });
                    } else if (which == 5) {
                        sendCombo(new int[] { VK_LWIN, 'L' });
                    } else if (which == 6) {
                        surfaceView.resetZoom();
                    } else if (which == 7) {
                        cancelReconnect();
                        disconnectToHome("Session closed");
                    }
                })
                .show();
    }

    private void pushClipboardToPc() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
                String txt = clip.getItemAt(0).getText().toString();
                client.sendClipboard(txt);
                Toast.makeText(this, "Sent " + txt.length() + " chars to PC clipboard", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        Toast.makeText(this, "Phone clipboard is empty", Toast.LENGTH_SHORT).show();
    }

    // ==================== PAIRING, QR, RECONNECT & KEY INPUT ====================

    private void launchQrScanner() {
        Intent zxing = new Intent("com.google.zxing.client.android.SCAN");
        zxing.putExtra("SCAN_MODE", "QR_CODE_MODE");
        try {
            startActivityForResult(zxing, REQ_QR_SCAN);
            return;
        } catch (ActivityNotFoundException ignored) {}

        if (!tryPastePairingCode()) {
            showHomeError("Tip: Point your phone Camera at the terminal QR (opens BloodDesk automatically) or copy & paste the BDK code.");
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
        cancelReconnect();
        reconnectAttempt = 0;
        pendingDevice = dev;
        qualityPreset = dev.tls ? BdkClient.QUALITY_4G : BdkClient.QUALITY_RAW;
        applyQualityBadge();
        showHomeError("Connecting to " + dev.name + (dev.tls ? " over TLS 1.3..." : "..."));
        client.disconnect();
        client = new BdkClient(this);
        client.connect(dev.host, dev.port, dev.pin, dev.tls);
    }

    private void cancelReconnect() {
        if (pendingReconnectTask != null) {
            uiHandler.removeCallbacks(pendingReconnectTask);
            pendingReconnectTask = null;
        }
    }

    private void sendCombo(int[] vks) {
        if (!isControlEnabled()) return;
        for (int vk : vks) client.sendKeyEvent(vk, true);
        for (int i = vks.length - 1; i >= 0; i--) client.sendKeyEvent(vks[i], false);
    }

    private boolean hasArmedMods() {
        return modCtrl || modAlt || modShift || modWin;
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
            releaseStickyMods();
        }
    }

    private void releaseStickyMods() {
        if (modWin) { client.sendKeyEvent(VK_LWIN, false); modWin = false; styleMod(modWinBtn, false); }
        if (modShift) { client.sendKeyEvent(VK_SHIFT, false); modShift = false; styleMod(modShiftBtn, false); }
        if (modAlt) { client.sendKeyEvent(VK_ALT, false); modAlt = false; styleMod(modAltBtn, false); }
        if (modCtrl) { client.sendKeyEvent(VK_CTRL, false); modCtrl = false; styleMod(modCtrlBtn, false); }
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
                int vk = mapHardwareKeyToWinVk(event);
                if (vk > 0) {
                    sendWithStickyMods(vk, action == KeyEvent.ACTION_DOWN);
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private static int mapHardwareKeyToWinVk(KeyEvent ev) {
        int code = ev.getKeyCode();
        if (code == KeyEvent.KEYCODE_ENTER) return 0x0D;
        if (code == KeyEvent.KEYCODE_DEL) return 0x08;
        if (code == KeyEvent.KEYCODE_TAB) return VK_TAB;
        if (code == KeyEvent.KEYCODE_ESCAPE) return VK_ESC;
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) return 0x25;
        if (code == KeyEvent.KEYCODE_DPAD_UP) return 0x26;
        if (code == KeyEvent.KEYCODE_DPAD_RIGHT) return 0x27;
        if (code == KeyEvent.KEYCODE_DPAD_DOWN) return 0x28;
        return 0;
    }

    // ==================== BDK CLIENT CALLBACKS ====================

    @Override
    public void onAuthOk() {
        runOnUiThread(() -> {
            reconnectAttempt = 0;
            cancelReconnect();
            if (pendingDevice != null) {
                pendingDevice.lastUsedMs = System.currentTimeMillis();
                deviceStore.upsert(pendingDevice);
                activeDevice = pendingDevice;
                liveTitle.setText(pendingDevice.name);
                refreshSavedDevices();
            }
            client.setQuality(qualityPreset);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            homeStatus.setVisibility(View.GONE);
            homeScreen.setVisibility(View.GONE);
            sessionScreen.setVisibility(View.VISIBLE);
            liveDot.setBackground(box(COL_EMERALD, COL_EMERALD, dp(4)));
            surfaceView.requestFocus();
        });
    }

    @Override
    public void onAuthReject(final String reason) {
        runOnUiThread(() -> {
            cancelReconnect();
            disconnectToHome(reason);
        });
    }

    @Override
    public void onClipboardReceived(final String text) {
        runOnUiThread(() -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("BloodDesk PC", text));
                Toast.makeText(this, "PC clipboard copied (" + text.length() + " chars)", Toast.LENGTH_SHORT).show();
            }
        });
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
        runOnUiThread(() -> {
            // If we were already in a live session, seamlessly auto-reconnect across 4G/Wi-Fi handoffs!
            if (sessionScreen.getVisibility() == View.VISIBLE && activeDevice != null && reconnectAttempt < MAX_RECONNECT) {
                reconnectAttempt++;
                long delayMs = reconnectAttempt * 1200L;
                liveDot.setBackground(box(COL_AMBER, COL_AMBER, dp(4)));
                telemetryView.setText("Reconnecting (" + reconnectAttempt + "/" + MAX_RECONNECT + ")...");
                final DeviceStore.SavedDevice target = activeDevice;
                pendingReconnectTask = () -> {
                    client = new BdkClient(MainActivity.this);
                    client.connect(target.host, target.port, target.pin, target.tls);
                };
                uiHandler.postDelayed(pendingReconnectTask, delayMs);
            } else {
                disconnectToHome(reason);
            }
        });
    }

    private void disconnectToHome(String msg) {
        activeDevice = null;
        surfaceView.setDragLocked(false);
        client.disconnect();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        sessionScreen.setVisibility(View.GONE);
        homeScreen.setVisibility(View.VISIBLE);
        refreshSavedDevices();
        checkClipboardForCode();
        if (msg != null && !msg.isEmpty()) showHomeError(msg);
    }

    private void showHomeError(String msg) {
        homeStatus.setText(msg);
        homeStatus.setVisibility(View.VISIBLE);
    }

    // ==================== INPUT SINK CALLBACKS ====================

    @Override public boolean isControlEnabled() { return controlEnabled && client.isConnected(); }
    @Override public void onMouseMove(int x, int y, int w, int h) { client.sendMouseMove(x, y, w, h); }
    @Override public void onMouseButton(int button, boolean down) { client.sendMouseButton(button, down); }
    @Override public void onMouseWheel(int deltaY) { client.sendMouseWheel(deltaY); }

    @Override
    public void onUnicodeText(String text) {
        if (!isControlEnabled() || text == null || text.isEmpty()) return;
        // If user armed Ctrl/Alt/Win + typed a letter on Gboard (e.g. Ctrl+F, Ctrl+A), dispatch as VK combo!
        if (hasArmedMods() && text.length() == 1) {
            char c = Character.toUpperCase(text.charAt(0));
            if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) {
                sendWithStickyMods(c, true);
                sendWithStickyMods(c, false);
                return;
            }
        }
        client.sendUnicodeText(text);
    }

    @Override
    public void onBackspace() {
        if (!isControlEnabled()) return;
        sendWithStickyMods(0x08, true);
        sendWithStickyMods(0x08, false);
    }

    @Override
    public void onEnter() {
        if (!isControlEnabled()) return;
        sendWithStickyMods(0x0D, true);
        sendWithStickyMods(0x0D, false);
    }

    // ==================== COMPONENT HELPERS ====================

    private Button makeTopChip(String text, boolean accent) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(COL_TEXT);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(11), dp(4), dp(11), dp(4));
        b.setBackground(rippleBox(accent ? COL_CRIMSON_TINT : COL_SURFACE_2,
                accent ? COL_CRIMSON : COL_HAIRLINE_HI, dp(8)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(38));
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
        b.setPadding(dp(2), dp(4), dp(2), dp(4));
        b.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE, dp(8)));
        b.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            onClick.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lp.setMarginEnd(dp(4));
        b.setLayoutParams(lp);
        return b;
    }

    private void styleMod(Button b, boolean armed) {
        b.setBackground(rippleBox(armed ? COL_CRIMSON : COL_SURFACE_2,
                armed ? COL_CRIMSON : COL_HAIRLINE, dp(8)));
    }

    private Button addComboChip(LinearLayout row, String label, final Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(COL_SECONDARY);
        b.setTypeface(Typeface.MONOSPACE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        b.setBackground(rippleBox(COL_BG, COL_HAIRLINE_HI, dp(8)));
        b.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            action.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
        lp.setMarginEnd(dp(6));
        row.addView(b, lp);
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

    private static Drawable rippleBox(int fill, int stroke, int radiusPx) {
        GradientDrawable content = box(fill, stroke, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(COL_RIPPLE), content, content);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
