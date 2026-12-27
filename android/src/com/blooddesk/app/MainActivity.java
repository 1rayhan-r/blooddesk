package com.blooddesk.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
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
import java.util.Locale;

/**
 * BloodDesk v0.5.0 — Human-First, Ultra-Accessible Native Android Remote Desktop (~58 KB, 0 dependencies):
 * - Auto ES/EN natural UI with zero cryptic dev jargon
 * - 100% reliable mobile keyboard (real EditText + live streaming mode + Voice/Dictate draft mode + sticky combos)
 * - Accessible zoom controls (- / Fit↔Fill / +), 1:1 isotropic Trackpad with auto-follow camera, & scroll rail
 * - Accessibility settings sheet (large controls, cursor size Normal/Large/XL, pointer speed, haptics)
 * - Styled darkroom bottom sheets, auto-detected clipboard banner, auto-reconnect, & notch/cutout insets
 */
public final class MainActivity extends Activity implements BdkClient.Listener, RemoteSurfaceView.InputSink {
    private static final int COL_BG = Color.rgb(9, 9, 12);
    private static final int COL_SURFACE = Color.rgb(18, 19, 25);
    private static final int COL_SURFACE_2 = Color.rgb(27, 29, 38);
    private static final int COL_SHEET = Color.rgb(21, 22, 29);
    private static final int COL_HAIRLINE = Color.argb(30, 255, 255, 255);
    private static final int COL_HAIRLINE_HI = Color.argb(54, 255, 255, 255);
    private static final int COL_TEXT = Color.rgb(245, 246, 248);
    private static final int COL_SECONDARY = Color.rgb(176, 182, 196);
    private static final int COL_MUTED = Color.rgb(122, 128, 144);
    private static final int COL_CRIMSON = Color.rgb(217, 20, 58);
    private static final int COL_CRIMSON_TINT = Color.argb(46, 217, 20, 58);
    private static final int COL_RIPPLE = Color.argb(64, 255, 255, 255);
    private static final int COL_EMERALD = Color.rgb(16, 185, 129);
    private static final int COL_EMERALD_TINT = Color.argb(40, 16, 185, 129);
    private static final int COL_AMBER = Color.rgb(245, 158, 11);

    private static final int REQ_QR_SCAN = 1001;
    private static final int MAX_RECONNECT = 4;
    private static final String LIVE_SENTINEL = "\u200B";

    private static final int VK_CTRL = 0x11;
    private static final int VK_ALT = 0x12;
    private static final int VK_SHIFT = 0x10;
    private static final int VK_LWIN = 0x5B;
    private static final int VK_TAB = 0x09;
    private static final int VK_ESC = 0x1B;
    private static final int VK_DEL = 0x2E;
    private static final int VK_F5 = 0x74;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private UiPrefs prefs;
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
    private Button zoomReadoutBtn;

    // Reliable mobile keyboard bar (Live instant typing OR Dictate/Send whole phrase)
    private LinearLayout keyboardBar;
    private EditText imeInput;
    private Button imeModeBtn;
    private Button imeSendBtn;
    private boolean imeLiveMode = true;
    private boolean suppressingImeWatch = false;

    // Ergonomic bottom dock + expandable RustDesk combos
    private LinearLayout dockContainer;
    private LinearLayout primaryThumbRow;
    private LinearLayout combosTray;
    private Button showDockPill;
    private Button kbDockBtn;
    private Button modeDockBtn;
    private Button rightClickDockBtn;
    private Button dragDockBtn;
    private Button combosToggleBtn;
    private Button hideDockBtn;
    private boolean combosExpanded = false;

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

        prefs = new UiPrefs(this);
        deviceStore = new DeviceStore(this);
        client = new BdkClient(this);
        rootContainer = buildRoot();
        setContentView(rootContainer);

        // Safe edge-to-edge padding for camera notch/cutout, gesture bar, and IME soft keyboard!
        rootContainer.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bot = insets.getSystemWindowInsetBottom();
            int left = insets.getSystemWindowInsetLeft();
            int right = insets.getSystemWindowInsetRight();
            v.setPadding(left, top, right, bot);
            return insets.consumeSystemWindowInsets();
        });

        applyAccessibilityLayout();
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
            if (keyboardBar.getVisibility() == View.VISIBLE) {
                hideMobileKeyboard();
                return;
            }
            if (combosExpanded) {
                setCombosExpanded(false);
                return;
            }
            if (dockContainer.getVisibility() != View.VISIBLE) {
                toggleDockVisible(true);
                return;
            }
            long now = System.currentTimeMillis();
            if (now - lastBackPressMs < 2000L) {
                cancelReconnect();
                disconnectToHome(I18n.t("Sesión finalizada", "Session closed"));
            } else {
                lastBackPressMs = now;
                Toast.makeText(this,
                        I18n.t("Pulsa atrás otra vez para desconectar", "Press back again to disconnect"),
                        Toast.LENGTH_SHORT).show();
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

    // ==================== HUMAN-FIRST ACCESSIBLE HOME SCREEN ====================

    private View buildHomeScreen() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(COL_BG);

        // Clean Header Bar with 48dp Accessibility Settings & Quick Guide actions
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(18), dp(12), dp(12), dp(12));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        logo.setContentDescription("BloodDesk");
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(36), dp(36));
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
        appSub.setText(I18n.t("Tu PC en el móvil · 4G y Wi-Fi", "Your PC on mobile · 4G & Wi-Fi"));
        appSub.setTextColor(COL_SECONDARY);
        appSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleStack.addView(appSub);
        bar.addView(titleStack, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button guideBtn = makeIconBtn("?", I18n.t("Guía rápida de gestos", "Quick gesture guide"),
                v -> showGestureGuide(false));
        bar.addView(guideBtn);

        Button prefsBtn = makeIconBtn("⚙", I18n.t("Ajustes de accesibilidad", "Accessibility settings"),
                v -> showAccessibilitySheet());
        bar.addView(prefsBtn);

        page.addView(bar);

        View topRule = new View(this);
        topRule.setBackgroundColor(COL_HAIRLINE);
        page.addView(topRule, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(16), dp(16), dp(32));

        // 0. 1-Tap Clipboard Quick-Connect Card (auto-detected)
        clipBanner = new LinearLayout(this);
        clipBanner.setOrientation(LinearLayout.HORIZONTAL);
        clipBanner.setGravity(Gravity.CENTER_VERTICAL);
        clipBanner.setPadding(dp(16), dp(14), dp(14), dp(14));
        clipBanner.setBackground(rippleBox(COL_EMERALD_TINT, COL_EMERALD, dp(16)));
        clipBanner.setVisibility(View.GONE);
        clipBanner.setOnClickListener(v -> {
            haptic(v);
            if (!detectedClipCode.isEmpty()) connectWithCodeOrUri(detectedClipCode);
        });

        LinearLayout cbTxt = new LinearLayout(this);
        cbTxt.setOrientation(LinearLayout.VERTICAL);
        TextView cbTitle = new TextView(this);
        cbTitle.setText(I18n.t("Código copiado listo para conectar", "Copied PC code ready"));
        cbTitle.setTextColor(COL_TEXT);
        cbTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        cbTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        cbTxt.addView(cbTitle);

        clipBannerSub = new TextView(this);
        clipBannerSub.setTextColor(COL_SECONDARY);
        clipBannerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        clipBannerSub.setSingleLine(true);
        cbTxt.addView(clipBannerSub);
        clipBanner.addView(cbTxt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView cbGo = new TextView(this);
        cbGo.setText(I18n.t("Entrar", "Open"));
        cbGo.setTextColor(Color.BLACK);
        cbGo.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        cbGo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cbGo.setPadding(dp(14), dp(10), dp(14), dp(10));
        cbGo.setBackground(box(COL_EMERALD, COL_EMERALD, dp(10)));
        clipBanner.addView(cbGo);

        LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cblp.bottomMargin = dp(16);
        body.addView(clipBanner, cblp);

        // 1. Primary Connect Card
        LinearLayout pairCard = new LinearLayout(this);
        pairCard.setOrientation(LinearLayout.VERTICAL);
        pairCard.setPadding(dp(20), dp(20), dp(20), dp(18));
        pairCard.setBackground(box(COL_SURFACE, COL_HAIRLINE_HI, dp(18)));

        TextView pairHdr = new TextView(this);
        pairHdr.setText(I18n.t("Conectar con tu PC", "Connect to your PC"));
        pairHdr.setTextColor(COL_TEXT);
        pairHdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        pairHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        pairCard.addView(pairHdr);

        TextView pairSub = new TextView(this);
        pairSub.setText(I18n.t(
                "Escanea el código QR en tu ordenador o pega el código de acceso.",
                "Scan the QR code on your computer or paste the access code."));
        pairSub.setTextColor(COL_SECONDARY);
        pairSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        pairSub.setPadding(0, dp(6), 0, dp(18));
        pairCard.addView(pairSub);

        Button scanBtn = new Button(this);
        scanBtn.setText(I18n.t("Escanear código QR", "Scan QR code"));
        scanBtn.setAllCaps(false);
        scanBtn.setTextColor(Color.WHITE);
        scanBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        scanBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        scanBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(12)));
        scanBtn.setOnClickListener(v -> {
            haptic(v);
            launchQrScanner();
        });
        pairCard.addView(scanBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54)));

        TextView orLbl = new TextView(this);
        orLbl.setText(I18n.t("Código de acceso", "Access code"));
        orLbl.setTextColor(COL_SECONDARY);
        orLbl.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        orLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        orLbl.setPadding(0, dp(18), 0, dp(8));
        pairCard.addView(orLbl);

        codeInput = makeInput(I18n.t("Pega aquí el código de tu PC...", "Paste your PC code here..."),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        codeInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        pairCard.addView(codeInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        brlp.topMargin = dp(10);

        Button pasteBtn = new Button(this);
        pasteBtn.setText(I18n.t("Pegar código", "Paste code"));
        pasteBtn.setAllCaps(false);
        pasteBtn.setTextColor(COL_TEXT);
        pasteBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        pasteBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        pasteBtn.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE_HI, dp(10)));
        pasteBtn.setOnClickListener(v -> {
            haptic(v);
            if (!tryPastePairingCode()) {
                showHomeError(I18n.t("No hay ningún código copiado en el portapapeles.",
                        "No BloodDesk code found in clipboard."));
            }
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, dp(50), 1f);
        plp.setMarginEnd(dp(8));
        btnRow.addView(pasteBtn, plp);

        Button goBtn = new Button(this);
        goBtn.setText(I18n.t("Conectar", "Connect"));
        goBtn.setAllCaps(false);
        goBtn.setTextColor(Color.WHITE);
        goBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        goBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        goBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(10)));
        goBtn.setOnClickListener(v -> {
            haptic(v);
            connectWithCodeOrUri(codeInput.getText().toString());
        });
        btnRow.addView(goBtn, new LinearLayout.LayoutParams(0, dp(50), 1.15f));
        pairCard.addView(btnRow, brlp);

        homeStatus = new TextView(this);
        homeStatus.setTextColor(Color.rgb(255, 128, 150));
        homeStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        homeStatus.setPadding(0, dp(12), 0, 0);
        homeStatus.setVisibility(View.GONE);
        pairCard.addView(homeStatus);

        TextView manualToggle = new TextView(this);
        manualToggle.setText(I18n.t("Conexión manual (IP o dirección web) ▾", "Manual host (IP or URL) ▾"));
        manualToggle.setTextColor(COL_MUTED);
        manualToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        manualToggle.setPadding(0, dp(14), 0, dp(4));
        manualToggle.setOnClickListener(v ->
                manualBox.setVisibility(manualBox.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        pairCard.addView(manualToggle);

        manualBox = buildManualFallbackBox();
        manualBox.setVisibility(View.GONE);
        pairCard.addView(manualBox);

        body.addView(pairCard);

        // 2. Saved Devices Quick-Access List
        LinearLayout savedHeader = new LinearLayout(this);
        savedHeader.setOrientation(LinearLayout.HORIZONTAL);
        savedHeader.setGravity(Gravity.CENTER_VERTICAL);
        savedHeader.setPadding(dp(4), dp(24), dp(4), dp(12));

        TextView savedTitle = new TextView(this);
        savedTitle.setText(I18n.t("Mis ordenadores", "My computers"));
        savedTitle.setTextColor(COL_TEXT);
        savedTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        savedTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        savedHeader.addView(savedTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        savedCountLabel = new TextView(this);
        savedCountLabel.setText("0");
        savedCountLabel.setTextColor(COL_SECONDARY);
        savedCountLabel.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        savedCountLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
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

        manualHostInput = makeInput("https://... o IP:21118",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, dp(50), 1.35f);
        hlp.setMarginEnd(dp(8));
        row.addView(manualHostInput, hlp);

        manualPinInput = makeInput("PIN", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        row.addView(manualPinInput, new LinearLayout.LayoutParams(0, dp(50), 0.65f));
        box.addView(row);

        Button mBtn = new Button(this);
        mBtn.setText(I18n.t("Conectar manualmente", "Connect manually"));
        mBtn.setAllCaps(false);
        mBtn.setTextColor(COL_TEXT);
        mBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        mBtn.setBackground(rippleBox(COL_BG, COL_HAIRLINE_HI, dp(10)));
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
                    clipBannerSub.setText(p.tls
                            ? I18n.t("Acceso remoto seguro 4G/5G · Toca para entrar", "Secure 4G/5G remote · Tap to enter")
                            : I18n.t("Red Wi-Fi local · ", "Local Wi-Fi · ") + p.host);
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
            empty.setText(I18n.t(
                    "Tus ordenadores guardados aparecerán aquí para entrar en 1 toque.",
                    "Your saved computers will appear here for instant 1-tap access."));
            empty.setTextColor(COL_SECONDARY);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            empty.setPadding(dp(18), dp(20), dp(18), dp(20));
            empty.setBackground(box(COL_SURFACE, COL_HAIRLINE, dp(14)));
            savedListContainer.addView(empty);
            return;
        }

        for (final DeviceStore.SavedDevice d : list) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(14), dp(8), dp(14));
            card.setBackground(box(COL_SURFACE, COL_HAIRLINE, dp(14)));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = dp(10);

            View accentBar = new View(this);
            int barCol = d.tls ? COL_EMERALD : COL_CRIMSON;
            accentBar.setBackground(box(barCol, barCol, dp(3)));
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(4), dp(42));
            alp.setMarginEnd(dp(14));
            card.addView(accentBar, alp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);

            TextView nameTv = new TextView(this);
            nameTv.setText(d.name.isEmpty() ? I18n.t("Mi ordenador", "My computer") : d.name);
            nameTv.setTextColor(COL_TEXT);
            nameTv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            nameTv.setSingleLine(true);
            info.addView(nameTv);

            TextView idTv = new TextView(this);
            String netLabel = d.tls ? I18n.t("4G / Internet seguro", "4G / Secure Internet") : I18n.t("Wi-Fi local", "Local Wi-Fi");
            idTv.setText(netLabel + " · " + formatTimeAgo(d.lastUsedMs));
            idTv.setTextColor(COL_SECONDARY);
            idTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            idTv.setSingleLine(true);
            info.addView(idTv);

            card.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button conn = new Button(this);
            conn.setText(I18n.t("Entrar", "Open"));
            conn.setAllCaps(false);
            conn.setTextColor(Color.WHITE);
            conn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            conn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            conn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(10)));
            conn.setPadding(dp(16), 0, dp(16), 0);
            conn.setOnClickListener(v -> {
                haptic(v);
                connectSavedDevice(d);
            });
            card.addView(conn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)));

            Button more = makeIconBtn("⋮", I18n.t("Opciones del ordenador", "Computer options"),
                    v -> showDeviceMenu(d));
            card.addView(more);

            savedListContainer.addView(card, clp);
        }
    }

    private void showDeviceMenu(final DeviceStore.SavedDevice d) {
        showDarkActionSheet(
                d.name.isEmpty() ? I18n.t("Ordenador guardado", "Saved computer") : d.name,
                new String[] {
                        I18n.t("Cambiar nombre", "Rename computer"),
                        I18n.t("Eliminar de guardados", "Remove from saved")
                },
                idx -> {
                    if (idx == 0) {
                        showRenameDialog(d);
                    } else {
                        deviceStore.remove(d.host, d.port);
                        refreshSavedDevices();
                    }
                });
    }

    private void showRenameDialog(final DeviceStore.SavedDevice d) {
        final Dialog dlg = createDarkSheetDialog();
        LinearLayout sheet = buildSheetContainer(I18n.t("Nombre del ordenador", "Computer name"));
        final EditText input = makeInput(I18n.t("Ej: PC Casa, Oficina...", "e.g. Home PC, Office..."),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setText(d.name);
        sheet.addView(input, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        Button saveBtn = new Button(this);
        saveBtn.setText(I18n.t("Guardar", "Save"));
        saveBtn.setAllCaps(false);
        saveBtn.setTextColor(Color.WHITE);
        saveBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        saveBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        saveBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(10)));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        slp.topMargin = dp(14);
        saveBtn.setOnClickListener(v -> {
            deviceStore.rename(d.host, d.port, input.getText().toString());
            refreshSavedDevices();
            dlg.dismiss();
        });
        sheet.addView(saveBtn, slp);
        dlg.setContentView(sheet);
        dlg.show();
    }

    // ==================== LIVE SESSION: ACCESSIBLE ZOOM, REAL KEYBOARD & ERGONOMIC DOCK ====================

    private View buildSessionScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COL_BG);

        // 1. Clean Top Bar: Status + Accessible Zoom Pill (- / Fit↔Fill / +) + Rotate + Menu
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(COL_SURFACE);
        top.setPadding(dp(10), dp(6), dp(6), dp(6));

        liveDot = new View(this);
        liveDot.setBackground(box(COL_EMERALD, COL_EMERALD, dp(4)));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(9), dp(9));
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
        telemetryView.setText("-- fps · -- ms");
        telemetryView.setTextColor(COL_SECONDARY);
        telemetryView.setTypeface(Typeface.MONOSPACE);
        telemetryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        telemetryView.setSingleLine(true);
        meta.addView(telemetryView);
        top.addView(meta, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        // Accessible 1-Thumb Zoom Pill (- | 1.0x | +)
        LinearLayout zoomPill = new LinearLayout(this);
        zoomPill.setOrientation(LinearLayout.HORIZONTAL);
        zoomPill.setGravity(Gravity.CENTER_VERTICAL);
        zoomPill.setBackground(box(COL_SURFACE_2, COL_HAIRLINE_HI, dp(10)));

        Button zoomOutBtn = makeZoomSegBtn("−", I18n.t("Alejar zoom", "Zoom out"),
                v -> { haptic(v); surfaceView.stepZoom(0.68f); });
        zoomReadoutBtn = makeZoomSegBtn("1.0×", I18n.t("Alternar encajar o llenar pantalla", "Toggle Fit or Fill screen"),
                v -> { haptic(v); surfaceView.toggleFitOrFill(); });
        zoomReadoutBtn.setPadding(dp(8), 0, dp(8), 0);
        Button zoomInBtn = makeZoomSegBtn("+", I18n.t("Acercar zoom", "Zoom in"),
                v -> { haptic(v); surfaceView.stepZoom(1.48f); });

        zoomPill.addView(zoomOutBtn, new LinearLayout.LayoutParams(dp(38), dp(40)));
        zoomPill.addView(zoomReadoutBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40)));
        zoomPill.addView(zoomInBtn, new LinearLayout.LayoutParams(dp(38), dp(40)));
        top.addView(zoomPill);

        Button rotBtn = makeTopActionBtn("↻", I18n.t("Girar pantalla", "Rotate screen"), v -> {
            haptic(v);
            toggleOrientation();
        });
        top.addView(rotBtn);

        Button menuBtn = makeTopActionBtn("⋮", I18n.t("Más opciones", "More options"), v -> {
            haptic(v);
            showSessionMenu();
        });
        top.addView(menuBtn);

        root.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        View r1 = new View(this);
        r1.setBackgroundColor(COL_HAIRLINE);
        root.addView(r1, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        // 2. Canvas Stage + Floating Re-open Controls Pill
        FrameLayout stage = new FrameLayout(this);
        surfaceView = new RemoteSurfaceView(this, this);
        surfaceView.applyPrefs(prefs);
        stage.addView(surfaceView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        showDockPill = new Button(this);
        showDockPill.setText(I18n.t("Controles ▲", "Controls ▲"));
        showDockPill.setAllCaps(false);
        showDockPill.setTextColor(Color.WHITE);
        showDockPill.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        showDockPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        showDockPill.setPadding(dp(16), 0, dp(16), 0);
        showDockPill.setBackground(rippleBox(Color.argb(220, 217, 20, 58), COL_CRIMSON, dp(24)));
        showDockPill.setVisibility(View.GONE);
        showDockPill.setOnClickListener(v -> {
            haptic(v);
            toggleDockVisible(true);
        });
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, dp(46), Gravity.BOTTOM | Gravity.END);
        plp.setMargins(0, 0, dp(14), dp(14));
        stage.addView(showDockPill, plp);

        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // 3. 100% Reliable Real-EditText Mobile Keyboard Bar (Live Typing OR Dictate/Send!)
        keyboardBar = buildKeyboardBar();
        keyboardBar.setVisibility(View.GONE);
        root.addView(keyboardBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // 4. Bottom Ergonomic Thumb Dock + Expandable RustDesk Combos Tray
        dockContainer = new LinearLayout(this);
        dockContainer.setOrientation(LinearLayout.VERTICAL);
        dockContainer.setBackgroundColor(COL_SURFACE);

        View r2 = new View(this);
        r2.setBackgroundColor(COL_HAIRLINE);
        dockContainer.addView(r2, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        // Expandable Shortcuts Tray (hidden by default for maximum clean canvas!)
        combosTray = buildCombosTray();
        combosTray.setVisibility(View.GONE);
        dockContainer.addView(combosTray, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Primary 1-Thumb Row: Teclado | Pad/Táctil | Clic Dcho | Arrastrar | Combos | Ocultar
        primaryThumbRow = new LinearLayout(this);
        primaryThumbRow.setOrientation(LinearLayout.HORIZONTAL);
        primaryThumbRow.setGravity(Gravity.CENTER_VERTICAL);
        primaryThumbRow.setPadding(dp(8), dp(8), dp(8), dp(10));

        kbDockBtn = makeDockButton(I18n.t("⌨ Teclado", "⌨ Keys"), true, v -> toggleMobileKeyboard());
        modeDockBtn = makeDockButton(
                prefs.trackpadDefault ? I18n.t("Trackpad", "Trackpad") : I18n.t("Táctil", "Touch"),
                false,
                v -> {
                    boolean next = !surfaceView.isTrackpadMode();
                    surfaceView.setTrackpadMode(next);
                    modeDockBtn.setText(next ? "Trackpad" : I18n.t("Táctil", "Touch"));
                    announce(next
                            ? I18n.t("Modo Trackpad: desliza para mover, toca para clic", "Trackpad mode: slide to move, tap to click")
                            : I18n.t("Modo Táctil directo: toca donde quieras hacer clic", "Direct Touch mode: tap anywhere to click"));
                });
        rightClickDockBtn = makeDockButton(I18n.t("Clic Dcho", "R-Click"), false, v -> {
            if (isControlEnabled()) {
                client.sendMouseButton(1, true);
                client.sendMouseButton(1, false);
            }
        });
        dragDockBtn = makeDockButton(I18n.t("Arrastrar", "Drag"), false, v -> {
            boolean next = !surfaceView.isDragLocked();
            surfaceView.setDragLocked(next);
            styleDragButton(next);
            if (next) announce(I18n.t("Arrastre bloqueado: mueve para arrastrar y vuelve a pulsar para soltar",
                    "Drag locked: slide to drag, tap again to release"));
        });
        combosToggleBtn = makeDockButton("Ctrl ▴", false, v -> setCombosExpanded(!combosExpanded));
        hideDockBtn = makeDockButton("▾", false, v -> toggleDockVisible(false));
        hideDockBtn.setContentDescription(I18n.t("Ocultar barra de controles", "Hide controls bar"));

        primaryThumbRow.addView(kbDockBtn, dockLp(1.18f));
        primaryThumbRow.addView(modeDockBtn, dockLp(1.12f));
        primaryThumbRow.addView(rightClickDockBtn, dockLp(1.05f));
        primaryThumbRow.addView(dragDockBtn, dockLp(1.05f));
        primaryThumbRow.addView(combosToggleBtn, dockLp(0.95f));
        primaryThumbRow.addView(hideDockBtn, dockLp(0.55f));

        dockContainer.addView(primaryThumbRow);
        root.addView(dockContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private LinearLayout buildKeyboardBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(COL_SURFACE_2);
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));

        imeModeBtn = new Button(this);
        imeModeBtn.setText(I18n.t("Vivo", "Live"));
        imeModeBtn.setAllCaps(false);
        imeModeBtn.setTextColor(Color.WHITE);
        imeModeBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        imeModeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        imeModeBtn.setMinWidth(0); imeModeBtn.setMinimumWidth(0);
        imeModeBtn.setPadding(dp(10), 0, dp(10), 0);
        imeModeBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(8)));
        imeModeBtn.setOnClickListener(v -> {
            haptic(v);
            setImeLiveMode(!imeLiveMode);
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42));
        mlp.setMarginEnd(dp(6));
        bar.addView(imeModeBtn, mlp);

        imeInput = new EditText(this);
        imeInput.setTextColor(COL_TEXT);
        imeInput.setHintTextColor(COL_MUTED);
        imeInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        imeInput.setSingleLine(true);
        imeInput.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        imeInput.setPadding(dp(12), dp(8), dp(12), dp(8));
        imeInput.setBackground(box(COL_BG, COL_HAIRLINE_HI, dp(10)));

        imeInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressingImeWatch || !imeLiveMode) return;
                String cur = s.toString();
                if (cur.isEmpty()) {
                    // User tapped Backspace on the soft keyboard!
                    sendKeyWithMods(0x08);
                    resetLiveSentinel();
                    return;
                }
                if (cur.equals(LIVE_SENTINEL)) return;
                String typed = cur.replace(LIVE_SENTINEL, "");
                if (!typed.isEmpty()) {
                    sendTypedText(typed);
                }
                resetLiveSentinel();
            }
        });

        imeInput.setOnEditorActionListener((v, actionId, event) -> {
            if (imeLiveMode) {
                sendKeyWithMods(0x0D);
            } else {
                flushDraftText();
            }
            return true;
        });

        imeInput.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_ENTER) {
                    if (imeLiveMode) sendKeyWithMods(0x0D);
                    else flushDraftText();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DEL && imeLiveMode) {
                    sendKeyWithMods(0x08);
                    resetLiveSentinel();
                    return true;
                }
            }
            return false;
        });

        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        ilp.setMarginEnd(dp(6));
        bar.addView(imeInput, ilp);

        imeSendBtn = new Button(this);
        imeSendBtn.setText(I18n.t("Enviar", "Send"));
        imeSendBtn.setAllCaps(false);
        imeSendBtn.setTextColor(Color.WHITE);
        imeSendBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        imeSendBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        imeSendBtn.setMinWidth(0); imeSendBtn.setMinimumWidth(0);
        imeSendBtn.setPadding(dp(12), 0, dp(12), 0);
        imeSendBtn.setBackground(rippleBox(COL_EMERALD, COL_EMERALD, dp(8)));
        imeSendBtn.setVisibility(View.GONE);
        imeSendBtn.setOnClickListener(v -> {
            haptic(v);
            flushDraftText();
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42));
        slp.setMarginEnd(dp(6));
        bar.addView(imeSendBtn, slp);

        Button closeKb = new Button(this);
        closeKb.setText("✕");
        closeKb.setContentDescription(I18n.t("Cerrar teclado", "Close keyboard"));
        closeKb.setTextColor(COL_SECONDARY);
        closeKb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        closeKb.setMinWidth(0); closeKb.setMinimumWidth(0);
        closeKb.setBackground(rippleBox(COL_BG, COL_HAIRLINE, dp(8)));
        closeKb.setOnClickListener(v -> {
            haptic(v);
            hideMobileKeyboard();
        });
        bar.addView(closeKb, new LinearLayout.LayoutParams(dp(42), dp(42)));

        setImeLiveMode(true);
        return bar;
    }

    private void setImeLiveMode(boolean live) {
        imeLiveMode = live;
        if (live) {
            imeModeBtn.setText(I18n.t("Vivo", "Live"));
            imeModeBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(8)));
            imeSendBtn.setVisibility(View.GONE);
            // Keep full native Spanish/English QWERTY (ñ, accents, symbols, voice) without suggestion glitches.
            imeInput.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            imeInput.setHint(I18n.t("Escribe en directo en tu PC...", "Type live on your PC..."));
            resetLiveSentinel();
        } else {
            imeModeBtn.setText(I18n.t("Dictar", "Draft"));
            imeModeBtn.setBackground(rippleBox(COL_EMERALD_TINT, COL_EMERALD, dp(8)));
            imeSendBtn.setVisibility(View.VISIBLE);
            imeInput.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            imeInput.setHint(I18n.t("Dicta o escribe frase y pulsa Enviar...", "Dictate or write & tap Send..."));
            suppressingImeWatch = true;
            imeInput.setText("");
            suppressingImeWatch = false;
        }
    }

    private void resetLiveSentinel() {
        suppressingImeWatch = true;
        imeInput.setText(LIVE_SENTINEL);
        imeInput.setSelection(LIVE_SENTINEL.length());
        suppressingImeWatch = false;
    }

    private void flushDraftText() {
        String txt = imeInput.getText().toString();
        if (!txt.isEmpty()) {
            sendTypedText(txt);
            suppressingImeWatch = true;
            imeInput.setText("");
            suppressingImeWatch = false;
        }
    }

    private void toggleMobileKeyboard() {
        if (keyboardBar.getVisibility() == View.VISIBLE) {
            hideMobileKeyboard();
        } else {
            showMobileKeyboard();
        }
    }

    private void showMobileKeyboard() {
        keyboardBar.setVisibility(View.VISIBLE);
        if (imeLiveMode) resetLiveSentinel();
        imeInput.requestFocus();
        // Smoothly bring the remote cursor into clear view above the opening soft keyboard!
        surfaceView.centerCameraOnCursor();
        imeInput.post(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(imeInput, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private void hideMobileKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(imeInput.getWindowToken(), 0);
        keyboardBar.setVisibility(View.GONE);
        surfaceView.requestFocus();
    }

    private LinearLayout buildCombosTray() {
        LinearLayout tray = new LinearLayout(this);
        tray.setOrientation(LinearLayout.VERTICAL);
        tray.setBackgroundColor(COL_SURFACE);
        tray.setPadding(dp(8), dp(8), dp(8), dp(2));

        // Row A: Sticky Modifiers + Esc + Tab + Supr
        LinearLayout modRow = new LinearLayout(this);
        modRow.setOrientation(LinearLayout.HORIZONTAL);

        modCtrlBtn = makeModKey("Ctrl", () -> { modCtrl = !modCtrl; styleMod(modCtrlBtn, modCtrl); });
        modAltBtn = makeModKey("Alt", () -> { modAlt = !modAlt; styleMod(modAltBtn, modAlt); });
        modShiftBtn = makeModKey("Shift", () -> { modShift = !modShift; styleMod(modShiftBtn, modShift); });
        modWinBtn = makeModKey("Win", () -> { modWin = !modWin; styleMod(modWinBtn, modWin); });
        Button escBtn = makeModKey("Esc", () -> sendCombo(new int[] { VK_ESC }));
        Button tabBtn = makeModKey("Tab", () -> sendCombo(new int[] { VK_TAB }));
        Button delBtn = makeModKey(I18n.t("Supr", "Del"), () -> sendCombo(new int[] { VK_DEL }));

        modRow.addView(modCtrlBtn, dockLp(1f));
        modRow.addView(modAltBtn, dockLp(1f));
        modRow.addView(modShiftBtn, dockLp(1f));
        modRow.addView(modWinBtn, dockLp(1f));
        modRow.addView(escBtn, dockLp(0.95f));
        modRow.addView(tabBtn, dockLp(0.95f));
        modRow.addView(delBtn, dockLp(0.95f));
        tray.addView(modRow);

        // Row B: Human-labeled 1-tap RustDesk shortcuts + arrows
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(8), 0, dp(2));

        addComboChip(row, I18n.t("Copiar", "Copy") + " (Ctrl+C)", () -> sendCombo(new int[] { VK_CTRL, 'C' }));
        addComboChip(row, I18n.t("Pegar", "Paste") + " (Ctrl+V)", () -> sendCombo(new int[] { VK_CTRL, 'V' }));
        addComboChip(row, I18n.t("Deshacer", "Undo") + " (Ctrl+Z)", () -> sendCombo(new int[] { VK_CTRL, 'Z' }));
        addComboChip(row, "Alt+Tab", () -> sendCombo(new int[] { VK_ALT, VK_TAB }));
        addComboChip(row, I18n.t("Escritorio", "Desktop") + " (Win+D)", () -> sendCombo(new int[] { VK_LWIN, 'D' }));
        addComboChip(row, I18n.t("Buscar", "Find") + " (Ctrl+F)", () -> sendCombo(new int[] { VK_CTRL, 'F' }));
        addComboChip(row, "Ctrl+Alt+Del", () -> sendCombo(new int[] { VK_CTRL, VK_ALT, VK_DEL }));
        addComboChip(row, "F5", () -> sendCombo(new int[] { VK_F5 }));
        addComboChip(row, "←", () -> sendCombo(new int[] { 0x25 }));
        addComboChip(row, "↑", () -> sendCombo(new int[] { 0x26 }));
        addComboChip(row, "↓", () -> sendCombo(new int[] { 0x28 }));
        addComboChip(row, "→", () -> sendCombo(new int[] { 0x27 }));

        scroll.addView(row);
        tray.addView(scroll);
        return tray;
    }

    private void setCombosExpanded(boolean open) {
        combosExpanded = open;
        combosTray.setVisibility(open ? View.VISIBLE : View.GONE);
        combosToggleBtn.setText(open ? "Ctrl ▾" : "Ctrl ▴");
        combosToggleBtn.setBackground(rippleBox(open ? COL_CRIMSON_TINT : COL_SURFACE_2,
                open ? COL_CRIMSON : COL_HAIRLINE_HI, dp(10)));
    }

    private void toggleDockVisible(boolean show) {
        dockContainer.setVisibility(show ? View.VISIBLE : View.GONE);
        showDockPill.setVisibility(show ? View.GONE : View.VISIBLE);
    }

    private void styleDragButton(boolean active) {
        dragDockBtn.setBackground(rippleBox(active ? COL_EMERALD : COL_SURFACE_2,
                active ? COL_EMERALD : COL_HAIRLINE_HI, dp(10)));
        dragDockBtn.setTextColor(active ? Color.BLACK : COL_TEXT);
    }

    private void toggleOrientation() {
        int cur = getRequestedOrientation();
        if (cur == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        }
    }

    // ==================== DARKROOM ACCESSIBILITY, GUIDE & SESSION SHEETS ====================

    private void showSessionMenu() {
        String qualLabel = qualityPreset == BdkClient.QUALITY_4G
                ? I18n.t("Calidad: Turbo 4G (toca para cambiar)", "Quality: Turbo 4G (tap to switch)")
                : (qualityPreset == BdkClient.QUALITY_HD
                        ? I18n.t("Calidad: HD equilibrada (toca para cambiar)", "Quality: Balanced HD (tap to switch)")
                        : I18n.t("Calidad: Original sin pérdida (toca para cambiar)", "Quality: Lossless RAW (tap to switch)"));
        String[] items = new String[] {
                qualLabel,
                I18n.t("Enviar portapapeles del móvil → PC", "Send phone clipboard → PC"),
                I18n.t("Traer portapapeles del PC → móvil", "Pull PC clipboard → phone"),
                controlEnabled ? I18n.t("Activar modo solo lectura", "Switch to View-Only") : I18n.t("Reactivar control total", "Enable Full Control"),
                I18n.t("Ajustes de accesibilidad y puntero", "Accessibility & pointer settings"),
                I18n.t("Guía rápida de gestos", "Quick gesture guide"),
                I18n.t("Administrador de tareas (Ctrl+Shift+Esc)", "Task Manager (Ctrl+Shift+Esc)"),
                I18n.t("Bloquear ordenador (Win+L)", "Lock PC (Win+L)"),
                I18n.t("Desconectar", "Disconnect")
        };
        showDarkActionSheet(activeDevice != null ? activeDevice.name : "BloodDesk", items, idx -> {
            if (idx == 0) {
                qualityPreset = (qualityPreset + 1) % 3;
                client.setQuality(qualityPreset);
                String qName = qualityPreset == 2 ? "Turbo 4G" : (qualityPreset == 1 ? "HD" : "Original RAW");
                announce(I18n.t("Calidad cambiada a ", "Quality switched to ") + qName);
            } else if (idx == 1) {
                pushClipboardToPc();
            } else if (idx == 2) {
                client.requestClipboard();
                announce(I18n.t("Solicitando portapapeles del PC...", "Requesting PC clipboard..."));
            } else if (idx == 3) {
                controlEnabled = !controlEnabled;
                announce(controlEnabled ? I18n.t("Control activado", "Control enabled") : I18n.t("Modo solo lectura", "View-only mode"));
            } else if (idx == 4) {
                showAccessibilitySheet();
            } else if (idx == 5) {
                showGestureGuide(false);
            } else if (idx == 6) {
                sendCombo(new int[] { VK_CTRL, VK_SHIFT, VK_ESC });
            } else if (idx == 7) {
                sendCombo(new int[] { VK_LWIN, 'L' });
            } else if (idx == 8) {
                cancelReconnect();
                disconnectToHome(I18n.t("Sesión finalizada", "Session closed"));
            }
        });
    }

    private void showAccessibilitySheet() {
        final Dialog dlg = createDarkSheetDialog();
        ScrollView sv = new ScrollView(this);
        LinearLayout sheet = buildSheetContainer(I18n.t("Accesibilidad y comodidad", "Accessibility & comfort"));

        sheet.addView(buildSettingRow(
                I18n.t("Botones grandes", "Large controls"),
                I18n.t("Agranda la barra inferior y mejora el contraste", "Enlarges bottom dock buttons & contrast"),
                prefs.largeControls ? I18n.t("Activado", "On") : I18n.t("Normal", "Off"),
                prefs.largeControls,
                v -> {
                    prefs.largeControls = !prefs.largeControls;
                    prefs.save();
                    applyAccessibilityLayout();
                    dlg.dismiss();
                    showAccessibilitySheet();
                }));

        String[] curLabels = { I18n.t("Normal", "Normal"), I18n.t("Grande", "Large"), "XL" };
        sheet.addView(buildSettingRow(
                I18n.t("Tamaño del cursor", "Cursor size"),
                I18n.t("Haz el puntero más visible en pantallas pequeñas", "Make the pointer easier to spot"),
                curLabels[prefs.cursorSize],
                prefs.cursorSize > 0,
                v -> {
                    prefs.cursorSize = (prefs.cursorSize + 1) % 3;
                    prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss();
                    showAccessibilitySheet();
                }));

        String[] spdLabels = { I18n.t("Preciso", "Precise"), I18n.t("Normal", "Normal"), I18n.t("Rápido", "Fast") };
        sheet.addView(buildSettingRow(
                I18n.t("Velocidad del trackpad", "Trackpad speed"),
                I18n.t("Ajusta cuánto se desplaza el puntero al deslizar", "Tune pointer sensitivity"),
                spdLabels[prefs.pointerSpeed],
                true,
                v -> {
                    prefs.pointerSpeed = (prefs.pointerSpeed + 1) % 3;
                    prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss();
                    showAccessibilitySheet();
                }));

        sheet.addView(buildSettingRow(
                I18n.t("Cámara sigue al cursor", "Auto-follow cursor on zoom"),
                I18n.t("Al hacer zoom, la pantalla te acompaña con 1 mano", "Camera glides with cursor while zoomed"),
                prefs.autoFollowCursor ? I18n.t("Sí", "On") : I18n.t("No", "Off"),
                prefs.autoFollowCursor,
                v -> {
                    prefs.autoFollowCursor = !prefs.autoFollowCursor;
                    prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss();
                    showAccessibilitySheet();
                }));

        sheet.addView(buildSettingRow(
                I18n.t("Barra táctil de scroll", "Edge scroll rail"),
                I18n.t("Desliza por el borde derecho para bajar páginas", "Slide along right edge to scroll"),
                prefs.scrollRail ? I18n.t("Sí", "On") : I18n.t("No", "Off"),
                prefs.scrollRail,
                v -> {
                    prefs.scrollRail = !prefs.scrollRail;
                    prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss();
                    showAccessibilitySheet();
                }));

        sheet.addView(buildSettingRow(
                I18n.t("Vibración al tocar", "Haptic feedback"),
                I18n.t("Confirmación táctil suave en clics y botones", "Subtle tactile click feedback"),
                prefs.haptics ? I18n.t("Sí", "On") : I18n.t("No", "Off"),
                prefs.haptics,
                v -> {
                    prefs.haptics = !prefs.haptics;
                    prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss();
                    showAccessibilitySheet();
                }));

        Button done = new Button(this);
        done.setText(I18n.t("Listo", "Done"));
        done.setAllCaps(false);
        done.setTextColor(Color.WHITE);
        done.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        done.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        done.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(12)));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        dlp.topMargin = dp(12);
        done.setOnClickListener(v -> dlg.dismiss());
        sheet.addView(done, dlp);

        sv.addView(sheet);
        dlg.setContentView(sv);
        dlg.show();
    }

    private View buildSettingRow(String title, String sub, String val, boolean active, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(12), dp(12));
        row.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE, dp(12)));
        row.setOnClickListener(v -> {
            haptic(v);
            click.onClick(v);
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(8);
        row.setLayoutParams(rlp);

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextColor(COL_TEXT);
        t1.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        txt.addView(t1);

        TextView t2 = new TextView(this);
        t2.setText(sub);
        t2.setTextColor(COL_SECONDARY);
        t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        txt.addView(t2);
        row.addView(txt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView pill = new TextView(this);
        pill.setText(val);
        pill.setTextColor(active ? Color.WHITE : COL_SECONDARY);
        pill.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pill.setPadding(dp(12), dp(6), dp(12), dp(6));
        pill.setBackground(box(active ? COL_CRIMSON : COL_BG, active ? COL_CRIMSON : COL_HAIRLINE_HI, dp(8)));
        row.addView(pill);
        return row;
    }

    private void showGestureGuide(boolean markSeen) {
        final Dialog dlg = createDarkSheetDialog();
        LinearLayout sheet = buildSheetContainer(I18n.t("Guía rápida · Control cómodo", "Quick guide · Easy controls"));

        String[][] tips = {
                { "🔍 " + I18n.t("Zoom fácil", "Easy Zoom"),
                  I18n.t("Pellizca con 2 dedos o usa − / 1.0× / + arriba. Toca 1.0× para llenar la pantalla al instante.",
                         "Pinch with 2 fingers or tap − / 1.0× / + above. Tap 1.0× to toggle Fill Screen.") },
                { "🖱 " + I18n.t("Mover y hacer clic", "Move & Click"),
                  I18n.t("Desliza 1 dedo como portátil (Trackpad), toca para clic izquierdo y con 2 dedos para clic derecho.",
                         "Slide 1 finger like a laptop trackpad, tap for left-click, 2-finger tap for right-click.") },
                { "⌨ " + I18n.t("Teclado del móvil", "Mobile Keyboard"),
                  I18n.t("Pulsa ⌨ Teclado abajo. Usa 'Vivo' para escribir al instante o 'Dictar' para dictado por voz y autocorrector.",
                         "Tap ⌨ Keys below. Use 'Live' for instant typing or 'Draft' for voice dictation & autocorrect.") },
                { "↕ " + I18n.t("Scroll sin esfuerzo", "Effortless Scroll"),
                  I18n.t("Desliza arriba/abajo por la barra roja del borde derecho o usa 2 dedos.",
                         "Slide up/down along the right-edge red rail or drag with 2 fingers.") }
        };

        for (String[] tip : tips) {
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(14), dp(10), dp(14), dp(10));
            item.setBackground(box(COL_SURFACE_2, COL_HAIRLINE, dp(12)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);

            TextView th = new TextView(this);
            th.setText(tip[0]);
            th.setTextColor(COL_TEXT);
            th.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            th.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            item.addView(th);

            TextView tb = new TextView(this);
            tb.setText(tip[1]);
            tb.setTextColor(COL_SECONDARY);
            tb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tb.setPadding(0, dp(2), 0, 0);
            item.addView(tb);
            sheet.addView(item, lp);
        }

        Button ok = new Button(this);
        ok.setText(I18n.t("Entendido", "Got it"));
        ok.setAllCaps(false);
        ok.setTextColor(Color.WHITE);
        ok.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        ok.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        ok.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(12)));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        olp.topMargin = dp(8);
        ok.setOnClickListener(v -> {
            if (markSeen) { prefs.seenGuide = true; prefs.save(); }
            dlg.dismiss();
        });
        sheet.addView(ok, olp);
        dlg.setContentView(sheet);
        dlg.show();
    }

    private interface SheetCallback { void onSelect(int index); }

    private void showDarkActionSheet(String title, String[] items, final SheetCallback cb) {
        final Dialog dlg = createDarkSheetDialog();
        ScrollView sv = new ScrollView(this);
        LinearLayout sheet = buildSheetContainer(title);

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            boolean danger = (i == items.length - 1 && (items[i].contains("Desconectar") || items[i].contains("Disconnect")
                    || items[i].contains("Eliminar") || items[i].contains("Remove")));
            Button b = new Button(this);
            b.setText(items[i]);
            b.setAllCaps(false);
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setTextColor(danger ? Color.rgb(255, 112, 136) : COL_TEXT);
            b.setTypeface(Typeface.SANS_SERIF, danger ? Typeface.BOLD : Typeface.NORMAL);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            b.setPadding(dp(16), 0, dp(16), 0);
            b.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE, dp(12)));
            b.setOnClickListener(v -> {
                haptic(v);
                dlg.dismiss();
                cb.onSelect(idx);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
            lp.bottomMargin = dp(8);
            sheet.addView(b, lp);
        }
        sv.addView(sheet);
        dlg.setContentView(sv);
        dlg.show();
    }

    private Dialog createDarkSheetDialog() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return dlg;
    }

    private LinearLayout buildSheetContainer(String title) {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(22));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COL_SHEET);
        bg.setStroke(1, COL_HAIRLINE_HI);
        float r = dp(20);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        sheet.setBackground(bg);

        View handle = new View(this);
        handle.setBackground(box(COL_HAIRLINE_HI, COL_HAIRLINE_HI, dp(3)));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(40), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = dp(14);
        sheet.addView(handle, hlp);

        TextView hdr = new TextView(this);
        hdr.setText(title);
        hdr.setTextColor(COL_TEXT);
        hdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        hdr.setPadding(dp(2), 0, dp(2), dp(14));
        sheet.addView(hdr);
        return sheet;
    }

    private void applyAccessibilityLayout() {
        int h = dp(prefs.largeControls ? 56 : 48);
        float txtSp = prefs.largeControls ? 13.5f : 12f;
        Button[] dockBtns = { kbDockBtn, modeDockBtn, rightClickDockBtn, dragDockBtn, combosToggleBtn, hideDockBtn };
        for (Button b : dockBtns) {
            if (b == null) continue;
            ViewGroup.LayoutParams lp = b.getLayoutParams();
            if (lp != null) { lp.height = h; b.setLayoutParams(lp); }
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, txtSp);
        }
        if (surfaceView != null) surfaceView.applyPrefs(prefs);
    }

    private void pushClipboardToPc() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
                String txt = clip.getItemAt(0).getText().toString();
                client.sendClipboard(txt);
                announce(I18n.t("Portapapeles enviado al PC", "Clipboard sent to PC"));
                return;
            }
        }
        announce(I18n.t("Tu portapapeles está vacío", "Phone clipboard is empty"));
    }

    // ==================== PAIRING, QR, RECONNECT & KEY DISPATCH ====================

    private void launchQrScanner() {
        Intent zxing = new Intent("com.google.zxing.client.android.SCAN");
        zxing.putExtra("SCAN_MODE", "QR_CODE_MODE");
        try {
            startActivityForResult(zxing, REQ_QR_SCAN);
            return;
        } catch (ActivityNotFoundException ignored) {}

        if (!tryPastePairingCode()) {
            showHomeError(I18n.t(
                    "Consejo: apunta con la Cámara normal de tu móvil al QR del PC (abrirá BloodDesk solo) o pega el código.",
                    "Tip: Point your stock Camera app at the PC QR (opens BloodDesk automatically) or paste the code."));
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
            showHomeError(I18n.t(
                    "Código no reconocido. Copia el código completo que muestra tu PC.",
                    "Unrecognized code. Copy the full code shown on your PC."));
            return;
        }
        String label = p.deviceId.contains(".")
                ? I18n.t("Mi PC remoto", "My Remote PC")
                : ("PC " + p.deviceId);
        DeviceStore.SavedDevice dev = new DeviceStore.SavedDevice(
                p.deviceId, label, p.host, p.port, p.pin, System.currentTimeMillis(), p.tls);
        connectSavedDevice(dev);
    }

    private void triggerManualConnect() {
        String raw = manualHostInput.getText().toString().trim();
        String pin = manualPinInput.getText().toString().trim();
        if (raw.isEmpty() || pin.isEmpty()) {
            showHomeError(I18n.t("Introduce dirección y PIN.", "Enter host and session PIN."));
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
            catch (NumberFormatException e) { showHomeError(I18n.t("Puerto inválido.", "Invalid port.")); return; }
        }
        if (port == 443) tls = true;
        connectSavedDevice(new DeviceStore.SavedDevice(host, host, host, port, pin, System.currentTimeMillis(), tls));
    }

    private void connectSavedDevice(DeviceStore.SavedDevice dev) {
        cancelReconnect();
        reconnectAttempt = 0;
        pendingDevice = dev;
        qualityPreset = dev.tls ? BdkClient.QUALITY_4G : BdkClient.QUALITY_RAW;
        showHomeError(I18n.t("Conectando con ", "Connecting to ") + dev.name + "...");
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

    private void sendKeyWithMods(int vk) {
        if (!isControlEnabled()) return;
        if (modCtrl) client.sendKeyEvent(VK_CTRL, true);
        if (modAlt) client.sendKeyEvent(VK_ALT, true);
        if (modShift) client.sendKeyEvent(VK_SHIFT, true);
        if (modWin) client.sendKeyEvent(VK_LWIN, true);
        client.sendKeyEvent(vk, true);
        client.sendKeyEvent(vk, false);
        releaseStickyMods();
    }

    private void releaseStickyMods() {
        if (modWin) { client.sendKeyEvent(VK_LWIN, false); modWin = false; styleMod(modWinBtn, false); }
        if (modShift) { client.sendKeyEvent(VK_SHIFT, false); modShift = false; styleMod(modShiftBtn, false); }
        if (modAlt) { client.sendKeyEvent(VK_ALT, false); modAlt = false; styleMod(modAltBtn, false); }
        if (modCtrl) { client.sendKeyEvent(VK_CTRL, false); modCtrl = false; styleMod(modCtrlBtn, false); }
    }

    private void sendTypedText(String text) {
        if (!isControlEnabled() || text == null || text.isEmpty()) return;
        if (hasArmedMods() && text.length() == 1) {
            char c = Character.toUpperCase(text.charAt(0));
            if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) {
                sendKeyWithMods(c);
                return;
            }
        }
        client.sendUnicodeText(text);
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
            surfaceView.applyPrefs(prefs);
            modeDockBtn.setText(surfaceView.isTrackpadMode() ? "Trackpad" : I18n.t("Táctil", "Touch"));
            surfaceView.requestFocus();
            if (!prefs.seenGuide) {
                uiHandler.postDelayed(() -> showGestureGuide(true), 450L);
            }
        });
    }

    @Override
    public void onAuthReject(final String reason) {
        runOnUiThread(() -> {
            cancelReconnect();
            disconnectToHome(I18n.t("PIN incorrecto o sesión bloqueada.", reason));
        });
    }

    @Override
    public void onClipboardReceived(final String text) {
        runOnUiThread(() -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("BloodDesk PC", text));
                announce(I18n.t("Portapapeles del PC copiado en tu móvil", "PC clipboard copied to phone"));
            }
        });
    }

    @Override public void onResize(int w, int h) { surfaceView.resizeBitmap(w, h); }
    @Override public void onTile(int x0, int y0, int tw, int th, int[] argb) { surfaceView.blitTile(x0, y0, tw, th, argb); }
    @Override public void onJpegRect(int x, int y, int w, int h, byte[] data, int off, int len) { surfaceView.blitJpegRect(x, y, data, off, len); }
    @Override public void onFrameComplete(int w, int h, int d, int us, int b) { surfaceView.present(); }

    @Override
    public void onStats(final int fps, final int kbps, final int rttMs, final int lastDirty, final int lastDecodeUs) {
        final String qTag = qualityPreset == BdkClient.QUALITY_4G ? "4G"
                : (qualityPreset == BdkClient.QUALITY_HD ? "HD" : "RAW");
        runOnUiThread(() -> telemetryView.setText(
                fps + " fps · " + (rttMs > 0 ? rttMs + " ms" : "--") + " · " + kbps + " KB/s · " + qTag));
    }

    @Override
    public void onZoomChanged(final float z) {
        runOnUiThread(() -> zoomReadoutBtn.setText(String.format(Locale.US, "%.1f×", z)));
    }

    @Override
    public void onDisconnected(final String reason) {
        runOnUiThread(() -> {
            if (sessionScreen.getVisibility() == View.VISIBLE && activeDevice != null && reconnectAttempt < MAX_RECONNECT) {
                reconnectAttempt++;
                long delayMs = reconnectAttempt * 1200L;
                liveDot.setBackground(box(COL_AMBER, COL_AMBER, dp(4)));
                telemetryView.setText(I18n.t("Reconectando ", "Reconnecting ") + reconnectAttempt + "/" + MAX_RECONNECT + "...");
                final DeviceStore.SavedDevice target = activeDevice;
                pendingReconnectTask = () -> {
                    client = new BdkClient(MainActivity.this);
                    client.connect(target.host, target.port, target.pin, target.tls);
                };
                uiHandler.postDelayed(pendingReconnectTask, delayMs);
            } else {
                disconnectToHome(I18n.t("No se pudo conectar. Comprueba que BloodDesk esté abierto en tu PC.", reason));
            }
        });
    }

    private void disconnectToHome(String msg) {
        activeDevice = null;
        hideMobileKeyboard();
        surfaceView.setDragLocked(false);
        styleDragButton(false);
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

    private void announce(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        if (rootContainer != null) rootContainer.announceForAccessibility(msg);
    }

    private void haptic(View v) {
        if (prefs.haptics && v != null) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private static String formatTimeAgo(long ms) {
        long diffSec = Math.max(0L, (System.currentTimeMillis() - ms) / 1000L);
        if (diffSec < 60L) return I18n.t("Ahora", "Just now");
        long min = diffSec / 60L;
        if (min < 60L) return I18n.t("Hace " + min + " min", min + "m ago");
        long hrs = min / 60L;
        if (hrs < 24L) return I18n.t("Hace " + hrs + " h", hrs + "h ago");
        long days = hrs / 24L;
        return I18n.t("Hace " + days + " d", days + "d ago");
    }

    // ==================== INPUT SINK CALLBACKS ====================

    @Override public boolean isControlEnabled() { return controlEnabled && client.isConnected(); }
    @Override public void onMouseMove(int x, int y, int w, int h) { client.sendMouseMove(x, y, w, h); }
    @Override public void onMouseButton(int button, boolean down) { client.sendMouseButton(button, down); }
    @Override public void onMouseWheel(int deltaY) { client.sendMouseWheel(deltaY); }

    // ==================== COMPONENT HELPERS ====================

    private Button makeIconBtn(String glyph, String desc, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(glyph);
        b.setContentDescription(desc);
        b.setTextColor(COL_TEXT);
        b.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, 0);
        b.setBackground(rippleBox(COL_SURFACE, COL_HAIRLINE, dp(12)));
        b.setOnClickListener(v -> { haptic(v); onClick.onClick(v); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMarginStart(dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private Button makeTopActionBtn(String glyph, String desc, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(glyph);
        b.setContentDescription(desc);
        b.setTextColor(COL_TEXT);
        b.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, 0);
        b.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE_HI, dp(10)));
        b.setOnClickListener(onClick);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(40));
        lp.setMarginStart(dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private Button makeZoomSegBtn(String text, String desc, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setContentDescription(desc);
        b.setAllCaps(false);
        b.setTextColor(COL_TEXT);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, 0);
        b.setBackground(rippleBox(Color.TRANSPARENT, Color.TRANSPARENT, dp(8)));
        b.setOnClickListener(onClick);
        return b;
    }

    private Button makeDockButton(String label, boolean primary, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(2), dp(4), dp(2), dp(4));
        b.setBackground(rippleBox(primary ? COL_CRIMSON : COL_SURFACE_2,
                primary ? COL_CRIMSON : COL_HAIRLINE_HI, dp(10)));
        b.setOnClickListener(v -> { haptic(v); onClick.onClick(v); });
        return b;
    }

    private LinearLayout.LayoutParams dockLp(float weight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), weight);
        lp.setMarginEnd(dp(5));
        return lp;
    }

    private Button makeModKey(String label, final Runnable onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(COL_TEXT);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(2), dp(4), dp(2), dp(4));
        b.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE, dp(8)));
        b.setOnClickListener(v -> { haptic(v); onClick.run(); });
        return b;
    }

    private void styleMod(Button b, boolean armed) {
        b.setBackground(rippleBox(armed ? COL_CRIMSON : COL_SURFACE_2,
                armed ? COL_CRIMSON : COL_HAIRLINE, dp(8)));
    }

    private void addComboChip(LinearLayout row, String label, final Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(COL_TEXT);
        b.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        b.setBackground(rippleBox(COL_BG, COL_HAIRLINE_HI, dp(10)));
        b.setOnClickListener(v -> { haptic(v); action.run(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(42));
        lp.setMarginEnd(dp(6));
        row.addView(b, lp);
    }

    private EditText makeInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(COL_MUTED);
        et.setTextColor(COL_TEXT);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        et.setInputType(inputType);
        et.setSingleLine(true);
        et.setPadding(dp(14), dp(10), dp(14), dp(10));
        et.setBackground(box(COL_BG, COL_HAIRLINE_HI, dp(12)));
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
