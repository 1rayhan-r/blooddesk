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
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;
import java.util.Locale;

/**
 * BloodDesk v0.7.0 — RustDesk-Architecture Mobile Remote Client in Native Android (~72 KB, 0 dependencies):
 * - True Immersive Fullscreen canvas (98% desktop area, hides system bars like RustDesk remote_page.dart)
 * - Slim collapsible RustDesk BottomAppBar with crisp 24dp VectorDrawable icons + floating restore FAB
 * - RustDesk's exact 1024-char invisible EditText IME trick (zero Backspace glitches, full Gboard/Spanish/swipe)
 *   paired with translucent KeyHelpTools bar (Ctrl/Alt/Shift/Win/Fn/F1-F12/Pin/Arrows/Shortcuts)
 * - RustDesk Display & Custom Scale Slider sheet + Gesture/Mouse/Touch Mode sheet + Floating Virtual Mouse
 * - Clean human-first ES/EN Home with QR scan, auto-clipboard banner & Saved Computers
 */
public final class MainActivity extends Activity implements BdkClient.Listener,
        RemoteSurfaceView.InputSink, FloatingMouseView.Callback {

    private static final int COL_BG = Color.rgb(9, 9, 12);
    private static final int COL_SURFACE = Color.rgb(18, 19, 25);
    private static final int COL_SURFACE_2 = Color.rgb(27, 29, 38);
    private static final int COL_SHEET = Color.rgb(20, 22, 29);
    private static final int COL_BAR = Color.argb(236, 16, 17, 23);
    private static final int COL_KEYBAR = Color.argb(206, 10, 10, 14);
    private static final int COL_HAIRLINE = Color.argb(30, 255, 255, 255);
    private static final int COL_HAIRLINE_HI = Color.argb(54, 255, 255, 255);
    private static final int COL_TEXT = Color.rgb(245, 246, 248);
    private static final int COL_SECONDARY = Color.rgb(176, 182, 196);
    private static final int COL_MUTED = Color.rgb(122, 128, 144);
    private static final int COL_CRIMSON = Color.rgb(217, 20, 58);
    private static final int COL_CRIMSON_TINT = Color.argb(48, 217, 20, 58);
    private static final int COL_RIPPLE = Color.argb(68, 255, 255, 255);
    private static final int COL_EMERALD = Color.rgb(16, 185, 129);
    private static final int COL_EMERALD_TINT = Color.argb(40, 16, 185, 129);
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
    private static final int VK_HOME = 0x24;
    private static final int VK_END = 0x23;
    private static final int VK_PGUP = 0x21;
    private static final int VK_PGDN = 0x22;

    // RustDesk's exact 1024-char buffer trick: Backspace works hundreds of times without hitting empty!
    private static final String INIT_TEXT = buildInitText();

    private static String buildInitText() {
        StringBuilder sb = new StringBuilder(1024);
        for (int i = 0; i < 1024; i++) sb.append('1');
        return sb.toString();
    }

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

    // Immersive Remote Session views
    private RemoteSurfaceView surfaceView;
    private FloatingMouseView floatingMouse;
    private LinearLayout telemetryPill;
    private View telemetryDot;
    private TextView telemetryText;

    // RustDesk 1024-char hidden EditText + translucent KeyHelpTools bar
    private EditText hiddenImeInput;
    private String lastImeValue = INIT_TEXT;
    private boolean suppressingIme = false;
    private boolean softKeyboardOpen = false;
    private LinearLayout keyHelpBar;
    private LinearLayout fnKeysRow;
    private LinearLayout moreKeysRow;
    private boolean keyBarPinned = false;
    private boolean showFnRow = false;
    private boolean showMoreKeysRow = true;

    // RustDesk slim collapsible BottomAppBar + floating restore FAB
    private LinearLayout bottomBar;
    private ImageButton barModeIcon;
    private ImageButton floatingFab;
    private boolean bottomBarVisible = true;

    // Sticky modifiers
    private boolean modCtrl, modAlt, modShift, modWin;
    private Button modCtrlBtn, modAltBtn, modShiftBtn, modWinBtn, fnToggleBtn, pinToggleBtn, moreKeysBtn;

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

        // Apply safe insets on Home; in immersive remote session only apply IME bottom inset!
        rootContainer.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bot = insets.getSystemWindowInsetBottom();
            int left = insets.getSystemWindowInsetLeft();
            int right = insets.getSystemWindowInsetRight();
            boolean inSession = sessionScreen != null && sessionScreen.getVisibility() == View.VISIBLE;
            if (inSession) {
                // Only push bottom up when soft keyboard is actually open (> 120dp).
                int kbPad = (bot > dp(120)) ? bot : 0;
                v.setPadding(0, 0, 0, kbPad);
            } else {
                v.setPadding(left, top, right, bot);
            }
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

    @SuppressWarnings("deprecation")
    private void setImmersiveMode(boolean immersive) {
        View decor = getWindow().getDecorView();
        if (immersive) {
            decor.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        } else {
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        }
        rootContainer.requestApplyInsets();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionScreen.getVisibility() == View.VISIBLE) {
            if (!softKeyboardOpen) setImmersiveMode(true);
        } else {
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
            if (softKeyboardOpen) {
                closeSoftKeyboard();
                return;
            }
            if (!bottomBarVisible) {
                setBottomBarVisible(true);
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

    // ==================== HOME SCREEN (CLEAN PLAY-STORE FINISH) ====================

    private View buildHomeScreen() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(COL_BG);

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
        appSub.setText(I18n.t("Escritorio remoto · 4G y Wi-Fi", "Remote desktop · 4G & Wi-Fi"));
        appSub.setTextColor(COL_SECONDARY);
        appSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleStack.addView(appSub);
        bar.addView(titleStack, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        bar.addView(makeVectorIconBtn(R.drawable.ic_settings, COL_SURFACE,
                I18n.t("Ajustes de control y accesibilidad", "Control & accessibility settings"),
                v -> showInputModeSheet()));

        page.addView(bar);

        View topRule = new View(this);
        topRule.setBackgroundColor(COL_HAIRLINE);
        page.addView(topRule, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(16), dp(16), dp(32));

        // Auto-detected Clipboard Banner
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
        cbTitle.setText(I18n.t("Código copiado listo para entrar", "Copied PC code ready"));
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

        // Connect Card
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
                "Escanea el QR o pega el código que muestra BloodDesk en tu ordenador.",
                "Scan the QR or paste the code shown by BloodDesk on your computer."));
        pairSub.setTextColor(COL_SECONDARY);
        pairSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        pairSub.setPadding(0, dp(6), 0, dp(18));
        pairCard.addView(pairSub);

        // Primary Crimson Scan QR Button with crisp vector icon
        LinearLayout scanBtn = new LinearLayout(this);
        scanBtn.setOrientation(LinearLayout.HORIZONTAL);
        scanBtn.setGravity(Gravity.CENTER);
        scanBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(12)));
        scanBtn.setOnClickListener(v -> { haptic(v); launchQrScanner(); });

        ImageView qrIv = new ImageView(this);
        qrIv.setImageResource(R.drawable.ic_qr);
        LinearLayout.LayoutParams qilp = new LinearLayout.LayoutParams(dp(22), dp(22));
        qilp.setMarginEnd(dp(10));
        scanBtn.addView(qrIv, qilp);

        TextView qrTv = new TextView(this);
        qrTv.setText(I18n.t("Escanear código QR", "Scan QR code"));
        qrTv.setTextColor(Color.WHITE);
        qrTv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        qrTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        scanBtn.addView(qrTv);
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
        pasteBtn.setText(I18n.t("Pegar", "Paste"));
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
        btnRow.addView(goBtn, new LinearLayout.LayoutParams(0, dp(50), 1.2f));
        pairCard.addView(btnRow, brlp);

        homeStatus = new TextView(this);
        homeStatus.setTextColor(Color.rgb(255, 128, 150));
        homeStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        homeStatus.setPadding(0, dp(12), 0, 0);
        homeStatus.setVisibility(View.GONE);
        pairCard.addView(homeStatus);

        TextView manualToggle = new TextView(this);
        manualToggle.setText(I18n.t("Conexión manual (IP o URL)", "Manual host (IP or URL)"));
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

        // Saved Computers Section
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

    // ==================== RUSTDESK-ARCHITECTURE IMMERSIVE REMOTE SESSION ====================

    private View buildSessionScreen() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(6, 6, 8));

        // 1. 100% Full-Screen Hardware Desktop Canvas
        surfaceView = new RemoteSurfaceView(this, this);
        surfaceView.applyPrefs(prefs);
        root.addView(surfaceView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // 2. Invisible 1x1 px RustDesk 1024-char EditText (zero UI clutter, infinite Backspace!)
        hiddenImeInput = new EditText(this);
        hiddenImeInput.setAlpha(0f);
        hiddenImeInput.setBackground(null);
        hiddenImeInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hiddenImeInput.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        hiddenImeInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressingIme) return;
                handleRustDeskSoftKeyboardDiff(s.toString());
            }
        });
        hiddenImeInput.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_ENTER) {
                    sendKeyWithMods(0x0D);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DEL) {
                    sendKeyWithMods(0x08);
                    return true;
                }
            }
            return false;
        });
        root.addView(hiddenImeInput, new FrameLayout.LayoutParams(1, 1));

        // 3. Optional RustDesk Translucent Floating Virtual Mouse
        floatingMouse = new FloatingMouseView(this, this);
        floatingMouse.setVisibility(prefs.showFloatingMouse ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams fmlp = new FrameLayout.LayoutParams(dp(92), dp(112));
        fmlp.leftMargin = dp(80);
        fmlp.topMargin = dp(180);
        root.addView(floatingMouse, fmlp);

        // 4. RustDesk Top-Right Translucent Quality Monitor Pill (zero screen space stolen!)
        telemetryPill = new LinearLayout(this);
        telemetryPill.setOrientation(LinearLayout.HORIZONTAL);
        telemetryPill.setGravity(Gravity.CENTER_VERTICAL);
        telemetryPill.setPadding(dp(10), dp(5), dp(10), dp(5));
        telemetryPill.setBackground(box(Color.argb(155, 10, 10, 14), COL_HAIRLINE, dp(14)));
        telemetryPill.setOnClickListener(v -> { haptic(v); showDisplaySheet(); });

        telemetryDot = new View(this);
        telemetryDot.setBackground(box(COL_EMERALD, COL_EMERALD, dp(4)));
        LinearLayout.LayoutParams tdlp = new LinearLayout.LayoutParams(dp(7), dp(7));
        tdlp.setMarginEnd(dp(6));
        telemetryPill.addView(telemetryDot, tdlp);

        telemetryText = new TextView(this);
        telemetryText.setText("4G · 1.0×");
        telemetryText.setTextColor(Color.argb(225, 245, 246, 248));
        telemetryText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        telemetryText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        telemetryPill.addView(telemetryText);

        FrameLayout.LayoutParams tplp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        tplp.setMargins(0, dp(12), dp(12), 0);
        telemetryPill.setVisibility(prefs.showTelemetry ? View.VISIBLE : View.GONE);
        root.addView(telemetryPill, tplp);

        // 5. Bottom Overlay Stack: RustDesk Translucent KeyHelpTools + Slim BottomAppBar
        LinearLayout bottomStack = new LinearLayout(this);
        bottomStack.setOrientation(LinearLayout.VERTICAL);

        keyHelpBar = buildRustDeskKeyHelpBar();
        keyHelpBar.setVisibility(View.GONE);
        bottomStack.addView(keyHelpBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        bottomBar = buildRustDeskBottomBar();
        bottomStack.addView(bottomBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        FrameLayout.LayoutParams bslp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(bottomStack, bslp);

        // 6. RustDesk Floating Circular Restore / Dismiss-Keyboard FAB (bottom-right)
        floatingFab = new ImageButton(this);
        floatingFab.setImageResource(R.drawable.ic_expand_less);
        floatingFab.setContentDescription(I18n.t("Mostrar barra de herramientas", "Show toolbar"));
        floatingFab.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        floatingFab.setPadding(dp(10), dp(10), dp(10), dp(10));
        floatingFab.setBackground(rippleBox(Color.argb(225, 217, 20, 58), COL_CRIMSON, dp(24)));
        floatingFab.setVisibility(View.GONE);
        floatingFab.setOnClickListener(v -> {
            haptic(v);
            if (softKeyboardOpen) {
                closeSoftKeyboard();
            } else {
                setBottomBarVisible(true);
            }
        });
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(dp(46), dp(46), Gravity.BOTTOM | Gravity.END);
        fabLp.setMargins(0, 0, dp(14), dp(14));
        root.addView(floatingFab, fabLp);

        return root;
    }

    /** Exact RustDesk slim BottomAppBar with crisp 24dp VectorDrawable icons! */
    private LinearLayout buildRustDeskBottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(COL_BAR);
        bar.setPadding(dp(6), dp(4), dp(6), dp(4));

        bar.addView(makeBarIcon(R.drawable.ic_close, I18n.t("Cerrar conexión", "Disconnect"),
                v -> { cancelReconnect(); disconnectToHome(I18n.t("Sesión finalizada", "Session closed")); }), barIconLp());

        bar.addView(makeBarIcon(R.drawable.ic_display, I18n.t("Pantalla, zoom y calidad", "Display, zoom & quality"),
                v -> showDisplaySheet()), barIconLp());

        bar.addView(makeBarIcon(R.drawable.ic_keyboard, I18n.t("Abrir teclado", "Open keyboard"),
                v -> toggleSoftKeyboard()), barIconLp());

        barModeIcon = makeBarIcon(
                prefs.touchMode ? R.drawable.ic_touch : R.drawable.ic_mouse,
                I18n.t("Modo ratón, táctil y gestos", "Mouse, touch mode & gestures"),
                v -> showInputModeSheet());
        bar.addView(barModeIcon, barIconLp());

        bar.addView(makeBarIcon(R.drawable.ic_rotate, I18n.t("Girar pantalla", "Rotate screen"),
                v -> toggleOrientation()), barIconLp());

        bar.addView(makeBarIcon(R.drawable.ic_more, I18n.t("Portapapeles y acciones", "Clipboard & actions"),
                v -> showMoreActionsSheet()), barIconLp());

        bar.addView(makeBarIcon(R.drawable.ic_expand_more, I18n.t("Ocultar barra (pantalla completa)", "Hide bar (fullscreen)"),
                v -> setBottomBarVisible(false)), barIconLp());

        return bar;
    }

    /** Exact RustDesk translucent KeyHelpTools bar (`remote_page.dart:995`) floating cleanly over keyboard! */
    private LinearLayout buildRustDeskKeyHelpBar() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(COL_KEYBAR);
        box.setPadding(dp(6), dp(6), dp(6), dp(6));

        // Row 1: Sticky Ctrl / Alt / Shift / Win + Fn + Pin + ... + Dictate
        HorizontalScrollView r1Scroll = new HorizontalScrollView(this);
        r1Scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);

        modCtrlBtn = makeKeyChip("Ctrl", false, v -> { modCtrl = !modCtrl; styleKeyChip(modCtrlBtn, modCtrl); });
        modAltBtn = makeKeyChip("Alt", false, v -> { modAlt = !modAlt; styleKeyChip(modAltBtn, modAlt); });
        modShiftBtn = makeKeyChip("Shift", false, v -> { modShift = !modShift; styleKeyChip(modShiftBtn, modShift); });
        modWinBtn = makeKeyChip("Win", false, v -> { modWin = !modWin; styleKeyChip(modWinBtn, modWin); });
        fnToggleBtn = makeKeyChip("Fn", false, v -> {
            showFnRow = !showFnRow;
            if (showFnRow) showMoreKeysRow = false;
            syncKeyRows();
        });
        pinToggleBtn = makeKeyChip(I18n.t("Fijar", "Pin"), false, v -> {
            keyBarPinned = !keyBarPinned;
            styleKeyChip(pinToggleBtn, keyBarPinned);
            syncKeyHelpBarVisibility();
        });
        moreKeysBtn = makeKeyChip("...", true, v -> {
            showMoreKeysRow = !showMoreKeysRow;
            if (showMoreKeysRow) showFnRow = false;
            syncKeyRows();
        });
        Button dictateBtn = makeKeyChip(I18n.t("Dictar", "Draft"), false, v -> showDictateDialog());

        r1.addView(modCtrlBtn); r1.addView(modAltBtn); r1.addView(modShiftBtn); r1.addView(modWinBtn);
        r1.addView(fnToggleBtn); r1.addView(pinToggleBtn); r1.addView(moreKeysBtn); r1.addView(dictateBtn);
        r1Scroll.addView(r1);
        box.addView(r1Scroll);

        // Row 2A: F1..F12
        HorizontalScrollView fnScroll = new HorizontalScrollView(this);
        fnScroll.setHorizontalScrollBarEnabled(false);
        fnKeysRow = new LinearLayout(this);
        fnKeysRow.setOrientation(LinearLayout.HORIZONTAL);
        fnKeysRow.setPadding(0, dp(5), 0, 0);
        for (int i = 1; i <= 12; i++) {
            final int vk = 0x70 + (i - 1);
            fnKeysRow.addView(makeKeyChip("F" + i, false, v -> sendKeyWithMods(vk)));
        }
        fnScroll.addView(fnKeysRow);
        fnScroll.setVisibility(View.GONE);
        box.addView(fnScroll);

        // Row 2B: Esc, Tab, Arrows, Home, End, Del, PgUp, PgDn, Ctrl+C/V/Z, Alt+Tab, Win+D
        HorizontalScrollView moreScroll = new HorizontalScrollView(this);
        moreScroll.setHorizontalScrollBarEnabled(false);
        moreKeysRow = new LinearLayout(this);
        moreKeysRow.setOrientation(LinearLayout.HORIZONTAL);
        moreKeysRow.setPadding(0, dp(5), 0, 0);

        moreKeysRow.addView(makeKeyChip("Esc", false, v -> sendKeyWithMods(VK_ESC)));
        moreKeysRow.addView(makeKeyChip("Tab", false, v -> sendKeyWithMods(VK_TAB)));
        moreKeysRow.addView(makeKeyChip("←", false, v -> sendKeyWithMods(0x25)));
        moreKeysRow.addView(makeKeyChip("↑", false, v -> sendKeyWithMods(0x26)));
        moreKeysRow.addView(makeKeyChip("↓", false, v -> sendKeyWithMods(0x28)));
        moreKeysRow.addView(makeKeyChip("→", false, v -> sendKeyWithMods(0x27)));
        moreKeysRow.addView(makeKeyChip("Del", false, v -> sendKeyWithMods(VK_DEL)));
        moreKeysRow.addView(makeKeyChip("Home", false, v -> sendKeyWithMods(VK_HOME)));
        moreKeysRow.addView(makeKeyChip("End", false, v -> sendKeyWithMods(VK_END)));
        moreKeysRow.addView(makeKeyChip("PgUp", false, v -> sendKeyWithMods(VK_PGUP)));
        moreKeysRow.addView(makeKeyChip("PgDn", false, v -> sendKeyWithMods(VK_PGDN)));
        moreKeysRow.addView(makeKeyChip("Ctrl+C", false, v -> sendCombo(new int[] { VK_CTRL, 'C' })));
        moreKeysRow.addView(makeKeyChip("Ctrl+V", false, v -> sendCombo(new int[] { VK_CTRL, 'V' })));
        moreKeysRow.addView(makeKeyChip("Ctrl+Z", false, v -> sendCombo(new int[] { VK_CTRL, 'Z' })));
        moreKeysRow.addView(makeKeyChip("Alt+Tab", false, v -> sendCombo(new int[] { VK_ALT, VK_TAB })));
        moreKeysRow.addView(makeKeyChip("Win+D", false, v -> sendCombo(new int[] { VK_LWIN, 'D' })));
        moreScroll.addView(moreKeysRow);
        box.addView(moreScroll);

        return box;
    }

    private void syncKeyRows() {
        ((View) fnKeysRow.getParent()).setVisibility(showFnRow ? View.VISIBLE : View.GONE);
        ((View) moreKeysRow.getParent()).setVisibility(showMoreKeysRow ? View.VISIBLE : View.GONE);
        styleKeyChip(fnToggleBtn, showFnRow);
        styleKeyChip(moreKeysBtn, showMoreKeysRow);
    }

    private void syncKeyHelpBarVisibility() {
        boolean show = softKeyboardOpen || keyBarPinned || hasArmedMods();
        keyHelpBar.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void setBottomBarVisible(boolean show) {
        bottomBarVisible = show;
        bottomBar.setVisibility(show ? View.VISIBLE : View.GONE);
        updateFabState();
    }

    private void updateFabState() {
        if (softKeyboardOpen) {
            floatingFab.setImageResource(R.drawable.ic_expand_more);
            floatingFab.setVisibility(View.VISIBLE);
        } else if (!bottomBarVisible) {
            floatingFab.setImageResource(R.drawable.ic_expand_less);
            floatingFab.setVisibility(View.VISIBLE);
        } else {
            floatingFab.setVisibility(View.GONE);
        }
    }

    // ==================== RUSTDESK 1024-CHAR SOFT KEYBOARD ENGINE ====================

    private void toggleSoftKeyboard() {
        if (softKeyboardOpen) closeSoftKeyboard();
        else openSoftKeyboard();
    }

    private void openSoftKeyboard() {
        softKeyboardOpen = true;
        setImmersiveMode(false); // Allow Android IME adjustResize cleanly while typing!
        suppressingIme = true;
        lastImeValue = INIT_TEXT;
        hiddenImeInput.setText(INIT_TEXT);
        hiddenImeInput.setSelection(INIT_TEXT.length());
        suppressingIme = false;

        syncKeyHelpBarVisibility();
        updateFabState();
        surfaceView.centerCameraOnCursor();

        hiddenImeInput.requestFocus();
        hiddenImeInput.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(hiddenImeInput, InputMethodManager.SHOW_IMPLICIT);
        }, 60L);
    }

    private void closeSoftKeyboard() {
        softKeyboardOpen = false;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(hiddenImeInput.getWindowToken(), 0);
        hiddenImeInput.clearFocus();
        surfaceView.requestFocus();
        syncKeyHelpBarVisibility();
        updateFabState();
        if (sessionScreen.getVisibility() == View.VISIBLE) {
            uiHandler.postDelayed(() -> setImmersiveMode(true), 80L);
        }
    }

    /** Exact RustDesk `_handleNonIOSSoftKeyboardInput` diffing over the 1024-char buffer! */
    private void handleRustDeskSoftKeyboardDiff(String newVal) {
        if (!isControlEnabled()) return;
        String oldVal = lastImeValue;
        lastImeValue = newVal;

        if (newVal.length() < oldVal.length()) {
            int deletes = oldVal.length() - newVal.length();
            for (int i = 0; i < deletes; i++) sendKeyWithMods(0x08);
            if (newVal.length() < 128) {
                // Re-seed buffer quietly if user deleted ~900 chars in one session
                suppressingIme = true;
                lastImeValue = INIT_TEXT;
                hiddenImeInput.setText(INIT_TEXT);
                hiddenImeInput.setSelection(INIT_TEXT.length());
                suppressingIme = false;
            }
        } else if (newVal.length() > oldVal.length()) {
            // Find common prefix so swipe/autocorrect replacements also work cleanly!
            int common = 0;
            int minLen = Math.min(oldVal.length(), newVal.length());
            while (common < minLen && oldVal.charAt(common) == newVal.charAt(common)) common++;
            int backspaces = oldVal.length() - common;
            for (int i = 0; i < backspaces; i++) sendKeyWithMods(0x08);
            String added = newVal.substring(common);
            if (!added.isEmpty()) sendTypedText(added);
        } else if (!newVal.equals(oldVal)) {
            int common = 0;
            while (common < oldVal.length() && oldVal.charAt(common) == newVal.charAt(common)) common++;
            for (int i = common; i < oldVal.length(); i++) sendKeyWithMods(0x08);
            sendTypedText(newVal.substring(common));
        }
    }

    /** Clean voice-dictation / draft dialog for writing whole paragraphs with autocorrect. */
    private void showDictateDialog() {
        final Dialog dlg = createDarkSheetDialog();
        LinearLayout sheet = buildSheetContainer(I18n.t("Escribir o dictar texto al PC", "Type or dictate to PC"));
        final EditText et = makeInput(I18n.t("Usa el micrófono o escribe aquí...", "Use voice mic or type here..."),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        sheet.addView(et, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54)));

        Button send = new Button(this);
        send.setText(I18n.t("Enviar al PC", "Send to PC"));
        send.setAllCaps(false);
        send.setTextColor(Color.WHITE);
        send.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        send.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        send.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(12)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        lp.topMargin = dp(12);
        send.setOnClickListener(v -> {
            String txt = et.getText().toString();
            if (!txt.isEmpty()) client.sendUnicodeText(txt);
            dlg.dismiss();
        });
        sheet.addView(send, lp);
        dlg.setContentView(sheet);
        dlg.show();
    }

    // ==================== RUSTDESK SHEETS (DISPLAY/ZOOM · MOUSE/TOUCH · MORE) ====================

    /** Exact RustDesk `showOptions` + `MobileCustomScaleControls` slider! */
    private void showDisplaySheet() {
        final Dialog dlg = createDarkSheetDialog();
        ScrollView sv = new ScrollView(this);
        LinearLayout sheet = buildSheetContainer(I18n.t("Pantalla, zoom y calidad", "Display, zoom & quality"));

        // 1. Scale Slider (100% - 800%) + Fit / Fill quick buttons
        final TextView scaleLbl = new TextView(this);
        scaleLbl.setText(I18n.t("Zoom de pantalla: ", "Screen zoom: ")
                + Math.round(surfaceView.getZoom() * 100f) + "%");
        scaleLbl.setTextColor(COL_TEXT);
        scaleLbl.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        scaleLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sheet.addView(scaleLbl);

        SeekBar sb = new SeekBar(this);
        sb.setMax(70); // 1.0x .. 8.0x in 0.1x steps
        sb.setProgress(Math.max(0, Math.min(70, Math.round((surfaceView.getZoom() - 1.0f) * 10f))));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                float z = 1.0f + (progress / 10f);
                scaleLbl.setText(I18n.t("Zoom de pantalla: ", "Screen zoom: ") + Math.round(z * 100f) + "%");
                if (fromUser) surfaceView.setZoomExact(z);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sblp.topMargin = dp(8); sblp.bottomMargin = dp(10);
        sheet.addView(sb, sblp);

        LinearLayout zoomBtns = new LinearLayout(this);
        zoomBtns.setOrientation(LinearLayout.HORIZONTAL);
        Button fitB = makeSheetPill(I18n.t("Encajar (100%)", "Fit (100%)"), surfaceView.getZoom() <= 1.15f, v -> {
            surfaceView.resetZoom(); dlg.dismiss();
        });
        Button fillB = makeSheetPill(I18n.t("Llenar altura", "Fill height"), surfaceView.getZoom() > 1.15f, v -> {
            surfaceView.toggleFitOrFill(); dlg.dismiss();
        });
        LinearLayout.LayoutParams zlp1 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        zlp1.setMarginEnd(dp(8));
        zoomBtns.addView(fitB, zlp1);
        zoomBtns.addView(fillB, new LinearLayout.LayoutParams(0, dp(46), 1f));
        LinearLayout.LayoutParams zrlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        zrlp.bottomMargin = dp(16);
        sheet.addView(zoomBtns, zrlp);

        // 2. Quality Preset (4G Auto JPEG / HD Full JPEG / RAW Lossless)
        TextView qHdr = new TextView(this);
        qHdr.setText(I18n.t("Calidad de imagen", "Image quality"));
        qHdr.setTextColor(COL_SECONDARY);
        qHdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        qHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        qHdr.setPadding(0, 0, 0, dp(8));
        sheet.addView(qHdr);

        LinearLayout qRow = new LinearLayout(this);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        qlp.setMarginEnd(dp(6));
        qRow.addView(makeSheetPill(I18n.t("4G Fluido", "4G Fast"), qualityPreset == BdkClient.QUALITY_4G, v -> {
            qualityPreset = BdkClient.QUALITY_4G; client.setQuality(qualityPreset); dlg.dismiss();
        }), qlp);
        LinearLayout.LayoutParams qlp2 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        qlp2.setMarginEnd(dp(6));
        qRow.addView(makeSheetPill("HD Full", qualityPreset == BdkClient.QUALITY_HD, v -> {
            qualityPreset = BdkClient.QUALITY_HD; client.setQuality(qualityPreset); dlg.dismiss();
        }), qlp2);
        qRow.addView(makeSheetPill(I18n.t("Sin pérdida", "Lossless"), qualityPreset == BdkClient.QUALITY_RAW, v -> {
            qualityPreset = BdkClient.QUALITY_RAW; client.setQuality(qualityPreset); dlg.dismiss();
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        LinearLayout.LayoutParams qrlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        qrlp.bottomMargin = dp(16);
        sheet.addView(qRow, qrlp);

        // 3. RustDesk Display Toggles
        sheet.addView(buildSettingRow(
                I18n.t("Bloquear lienzo", "Lock canvas"),
                I18n.t("Evita mover o hacer zoom accidentalmente", "Prevent accidental pinch-zoom or pan"),
                prefs.lockCanvas ? I18n.t("Sí", "On") : I18n.t("No", "Off"),
                prefs.lockCanvas,
                v -> {
                    prefs.lockCanvas = !prefs.lockCanvas; prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss(); showDisplaySheet();
                }));

        sheet.addView(buildSettingRow(
                I18n.t("Mostrar FPS y latencia", "Show FPS & latency badge"),
                I18n.t("Indicador discreto arriba a la derecha", "Compact corner status badge"),
                prefs.showTelemetry ? I18n.t("Sí", "On") : I18n.t("No", "Off"),
                prefs.showTelemetry,
                v -> {
                    prefs.showTelemetry = !prefs.showTelemetry; prefs.save();
                    telemetryPill.setVisibility(prefs.showTelemetry ? View.VISIBLE : View.GONE);
                    dlg.dismiss(); showDisplaySheet();
                }));

        sv.addView(sheet);
        dlg.setContentView(sv);
        dlg.show();
    }

    /** Exact RustDesk `GestureHelp`: Mouse Mode vs Touch Mode + Floating Virtual Mouse + Pointer Tuning! */
    private void showInputModeSheet() {
        final Dialog dlg = createDarkSheetDialog();
        ScrollView sv = new ScrollView(this);
        LinearLayout sheet = buildSheetContainer(I18n.t("Control, ratón y gestos", "Control, mouse & gestures"));

        // Segmented Switch: Mouse Mode vs Touch Mode
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams s1 = new LinearLayout.LayoutParams(0, dp(48), 1f);
        s1.setMarginEnd(dp(8));
        seg.addView(makeSheetPill(I18n.t("Modo Ratón", "Mouse mode"), !prefs.touchMode, v -> {
            prefs.touchMode = false; prefs.save();
            syncInputModeUi();
            dlg.dismiss(); showInputModeSheet();
        }), s1);
        seg.addView(makeSheetPill(I18n.t("Modo Táctil", "Touch mode"), prefs.touchMode, v -> {
            prefs.touchMode = true; prefs.save();
            syncInputModeUi();
            dlg.dismiss(); showInputModeSheet();
        }), new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams seglp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        seglp.bottomMargin = dp(12);
        sheet.addView(seg, seglp);

        // Concise Gesture Summary for active mode
        TextView hint = new TextView(this);
        hint.setText(!prefs.touchMode
                ? I18n.t("• 1 dedo: mover cursor · Toque: clic · 2 dedos toque: clic dcho\n• 2 dedos pellizco/arrastre: zoom y mover pantalla · 3 dedos: scroll",
                         "• 1 finger: move cursor · Tap: left-click · 2-finger tap: right-click\n• 2-finger pinch/drag: zoom & pan · 3-finger drag: scroll")
                : I18n.t("• Toque: clic directo · Mantener pulsado: clic dcho · 1 dedo: arrastrar\n• 2 dedos pellizco/arrastre: zoom y mover pantalla · 3 dedos: scroll",
                         "• Tap: direct click · Long-press: right-click · 1-finger: drag\n• 2-finger pinch/drag: zoom & pan · 3-finger drag: scroll"));
        hint.setTextColor(COL_SECONDARY);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hint.setPadding(dp(12), dp(10), dp(12), dp(10));
        hint.setBackground(box(COL_BG, COL_HAIRLINE, dp(10)));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(12);
        sheet.addView(hint, hlp);

        sheet.addView(buildSettingRow(
                I18n.t("Ratón virtual flotante", "Show floating virtual mouse"),
                I18n.t("Ratón translúcido L / R / rueda sobre la pantalla", "Translucent L / R / wheel mouse overlay"),
                prefs.showFloatingMouse ? I18n.t("Sí", "On") : I18n.t("No", "Off"),
                prefs.showFloatingMouse,
                v -> {
                    prefs.showFloatingMouse = !prefs.showFloatingMouse; prefs.save();
                    if (floatingMouse != null) floatingMouse.setVisibility(prefs.showFloatingMouse ? View.VISIBLE : View.GONE);
                    dlg.dismiss(); showInputModeSheet();
                }));

        String[] curLbls = { I18n.t("Normal", "Normal"), I18n.t("Grande", "Large"), "XL" };
        sheet.addView(buildSettingRow(
                I18n.t("Tamaño del cursor", "Cursor size"),
                I18n.t("Alta visibilidad en pantallas pequeñas", "High-contrast pointer visibility"),
                curLbls[prefs.cursorSize],
                prefs.cursorSize > 0,
                v -> {
                    prefs.cursorSize = (prefs.cursorSize + 1) % 3; prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss(); showInputModeSheet();
                }));

        String[] spdLbls = { I18n.t("Preciso", "Precise"), I18n.t("Normal", "Normal"), I18n.t("Rápido", "Fast") };
        sheet.addView(buildSettingRow(
                I18n.t("Velocidad del ratón", "Pointer speed"),
                I18n.t("Sensibilidad en modo Trackpad", "Trackpad sensitivity"),
                spdLbls[prefs.pointerSpeed],
                true,
                v -> {
                    prefs.pointerSpeed = (prefs.pointerSpeed + 1) % 3; prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss(); showInputModeSheet();
                }));

        sheet.addView(buildSettingRow(
                I18n.t("Cámara sigue al cursor", "Auto-follow cursor on zoom"),
                I18n.t("Desplaza la vista automáticamente al llegar al borde", "Glides zoomed viewport with cursor"),
                prefs.autoFollowCursor ? I18n.t("Sí", "On") : I18n.t("No", "Off"),
                prefs.autoFollowCursor,
                v -> {
                    prefs.autoFollowCursor = !prefs.autoFollowCursor; prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss(); showInputModeSheet();
                }));

        sheet.addView(buildSettingRow(
                I18n.t("Barra lateral de scroll", "Edge scroll rail"),
                I18n.t("Desliza el borde derecho para bajar páginas con 1 dedo", "Right-edge 1-thumb vertical scrolling"),
                prefs.scrollRail ? I18n.t("Sí", "On") : I18n.t("No", "Off"),
                prefs.scrollRail,
                v -> {
                    prefs.scrollRail = !prefs.scrollRail; prefs.save();
                    surfaceView.applyPrefs(prefs);
                    dlg.dismiss(); showInputModeSheet();
                }));

        sv.addView(sheet);
        dlg.setContentView(sv);
        dlg.show();
    }

    private void syncInputModeUi() {
        if (surfaceView != null) surfaceView.applyPrefs(prefs);
        if (barModeIcon != null) {
            barModeIcon.setImageResource(prefs.touchMode ? R.drawable.ic_touch : R.drawable.ic_mouse);
        }
    }

    private void showMoreActionsSheet() {
        String[] items = new String[] {
                I18n.t("Enviar portapapeles del móvil → PC", "Send phone clipboard → PC"),
                I18n.t("Traer portapapeles del PC → móvil", "Pull PC clipboard → phone"),
                surfaceView.isDragLocked()
                        ? I18n.t("Soltar botón izquierdo (Arrastrar OFF)", "Release left button (Drag OFF)")
                        : I18n.t("Mantener clic izquierdo (Arrastrar ON)", "Hold left click (Drag ON)"),
                controlEnabled
                        ? I18n.t("Cambiar a modo solo lectura", "Switch to View-Only")
                        : I18n.t("Reactivar control total", "Enable Full Control"),
                I18n.t("Mostrar barra fija de teclas (Ctrl / Alt / F1-F12)", "Toggle pinned key bar (Ctrl / Alt / F1-F12)"),
                "Ctrl + Alt + Del",
                I18n.t("Administrador de tareas (Ctrl+Shift+Esc)", "Task Manager (Ctrl+Shift+Esc)"),
                I18n.t("Bloquear ordenador (Win+L)", "Lock PC (Win+L)"),
                I18n.t("Desconectar", "Disconnect")
        };
        showDarkActionSheet(activeDevice != null ? activeDevice.name : "BloodDesk", items, idx -> {
            if (idx == 0) pushClipboardToPc();
            else if (idx == 1) {
                client.requestClipboard();
                announce(I18n.t("Solicitando portapapeles del PC...", "Requesting PC clipboard..."));
            } else if (idx == 2) {
                surfaceView.setDragLocked(!surfaceView.isDragLocked());
            } else if (idx == 3) {
                controlEnabled = !controlEnabled;
                announce(controlEnabled ? I18n.t("Control activado", "Control enabled")
                        : I18n.t("Solo lectura", "View-only"));
            } else if (idx == 4) {
                keyBarPinned = !keyBarPinned;
                styleKeyChip(pinToggleBtn, keyBarPinned);
                syncKeyHelpBarVisibility();
            } else if (idx == 5) {
                sendCombo(new int[] { VK_CTRL, VK_ALT, VK_DEL });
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

    // ==================== DEVICE LIST & CONNECTION LOGIC ====================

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
                            ? I18n.t("Acceso remoto seguro 4G/5G · Toca para entrar", "Secure 4G/5G · Tap to open")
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
                    "Your saved computers will appear here for 1-tap access."));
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
            conn.setOnClickListener(v -> { haptic(v); connectSavedDevice(d); });
            card.addView(conn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)));

            card.addView(makeVectorIconBtn(R.drawable.ic_more, Color.TRANSPARENT,
                    I18n.t("Opciones", "Options"), v -> showDeviceMenu(d)));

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
                    if (idx == 0) showRenameDialog(d);
                    else { deviceStore.remove(d.host, d.port); refreshSavedDevices(); }
                });
    }

    private void showRenameDialog(final DeviceStore.SavedDevice d) {
        final Dialog dlg = createDarkSheetDialog();
        LinearLayout sheet = buildSheetContainer(I18n.t("Nombre del ordenador", "Computer name"));
        final EditText input = makeInput(I18n.t("Ej: PC Casa, Oficina...", "e.g. Home PC..."),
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

    private void launchQrScanner() {
        Intent zxing = new Intent("com.google.zxing.client.android.SCAN");
        zxing.putExtra("SCAN_MODE", "QR_CODE_MODE");
        try {
            startActivityForResult(zxing, REQ_QR_SCAN);
            return;
        } catch (ActivityNotFoundException ignored) {}

        if (!tryPastePairingCode()) {
            showHomeError(I18n.t(
                    "Apunta con la Cámara normal de tu móvil al QR del PC (abrirá BloodDesk solo) o pega el código.",
                    "Point your stock Camera app at the PC QR (opens BloodDesk automatically) or paste the code."));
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
            showHomeError(I18n.t("Código no reconocido. Copia el código completo de tu PC.",
                    "Unrecognized code. Copy the full code shown on your PC."));
            return;
        }
        String label = p.deviceId.contains(".") ? I18n.t("Mi PC remoto", "My Remote PC") : ("PC " + p.deviceId);
        connectSavedDevice(new DeviceStore.SavedDevice(
                p.deviceId, label, p.host, p.port, p.pin, System.currentTimeMillis(), p.tls));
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
        qualityPreset = dev.tls ? BdkClient.QUALITY_4G : BdkClient.QUALITY_HD;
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

    private void toggleOrientation() {
        int cur = getRequestedOrientation();
        setRequestedOrientation(cur == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
    }

    private void pushClipboardToPc() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
                client.sendClipboard(clip.getItemAt(0).getText().toString());
                announce(I18n.t("Portapapeles enviado al PC", "Clipboard sent to PC"));
                return;
            }
        }
        announce(I18n.t("Portapapeles vacío", "Clipboard is empty"));
    }

    // ==================== KEY DISPATCH ====================

    private void sendCombo(int[] vks) {
        if (!isControlEnabled()) return;
        for (int vk : vks) client.sendKeyEvent(vk, true);
        for (int i = vks.length - 1; i >= 0; i--) client.sendKeyEvent(vks[i], false);
    }

    private boolean hasArmedMods() { return modCtrl || modAlt || modShift || modWin; }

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
        if (modWin) { client.sendKeyEvent(VK_LWIN, false); modWin = false; styleKeyChip(modWinBtn, false); }
        if (modShift) { client.sendKeyEvent(VK_SHIFT, false); modShift = false; styleKeyChip(modShiftBtn, false); }
        if (modAlt) { client.sendKeyEvent(VK_ALT, false); modAlt = false; styleKeyChip(modAltBtn, false); }
        if (modCtrl) { client.sendKeyEvent(VK_CTRL, false); modCtrl = false; styleKeyChip(modCtrlBtn, false); }
        syncKeyHelpBarVisibility();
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

    // ==================== CALLBACKS ====================

    @Override
    public void onAuthOk() {
        runOnUiThread(() -> {
            reconnectAttempt = 0;
            cancelReconnect();
            if (pendingDevice != null) {
                pendingDevice.lastUsedMs = System.currentTimeMillis();
                deviceStore.upsert(pendingDevice);
                activeDevice = pendingDevice;
                refreshSavedDevices();
            }
            client.setQuality(qualityPreset);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            homeStatus.setVisibility(View.GONE);
            homeScreen.setVisibility(View.GONE);
            sessionScreen.setVisibility(View.VISIBLE);
            telemetryDot.setBackground(box(COL_EMERALD, COL_EMERALD, dp(4)));
            syncInputModeUi();
            setBottomBarVisible(true);
            setImmersiveMode(true);
            surfaceView.requestFocus();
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
    @Override public void onJpegRect(int x, int y, int w, int h, byte[] d, int o, int l) { surfaceView.blitJpegRect(x, y, d, o, l); }
    @Override public void onFrameComplete(int w, int h, int d, int us, int b) { surfaceView.present(); }

    @Override
    public void onStats(final int fps, final int kbps, final int rttMs, final int lastDirty, final int lastDecodeUs) {
        final String qTag = qualityPreset == BdkClient.QUALITY_4G ? "4G"
                : (qualityPreset == BdkClient.QUALITY_HD ? "HD" : "RAW");
        runOnUiThread(() -> telemetryText.setText(
                fps + " fps · " + (rttMs > 0 ? rttMs + "ms" : "--") + " · " + kbps + "K · " + qTag));
    }

    @Override
    public void onZoomChanged(final float z) {
        // Subtle readout update without stealing screen space
    }

    @Override
    public void onDisconnected(final String reason) {
        runOnUiThread(() -> {
            if (sessionScreen.getVisibility() == View.VISIBLE && activeDevice != null && reconnectAttempt < MAX_RECONNECT) {
                reconnectAttempt++;
                long delayMs = reconnectAttempt * 1200L;
                telemetryDot.setBackground(box(COL_AMBER, COL_AMBER, dp(4)));
                telemetryText.setText(I18n.t("Reconectando ", "Reconnecting ") + reconnectAttempt + "/" + MAX_RECONNECT);
                final DeviceStore.SavedDevice target = activeDevice;
                pendingReconnectTask = () -> {
                    client = new BdkClient(MainActivity.this);
                    client.connect(target.host, target.port, target.pin, target.tls);
                };
                uiHandler.postDelayed(pendingReconnectTask, delayMs);
            } else {
                disconnectToHome(I18n.t("Conexión perdida. Comprueba BloodDesk en tu PC.", reason));
            }
        });
    }

    private void disconnectToHome(String msg) {
        activeDevice = null;
        closeSoftKeyboard();
        surfaceView.setDragLocked(false);
        client.disconnect();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        sessionScreen.setVisibility(View.GONE);
        homeScreen.setVisibility(View.VISIBLE);
        setImmersiveMode(false);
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

    @Override public boolean isControlEnabled() { return controlEnabled && client.isConnected(); }
    @Override public void onMouseMove(int x, int y, int w, int h) { client.sendMouseMove(x, y, w, h); }
    @Override public void onMouseButton(int button, boolean down) { client.sendMouseButton(button, down); }
    @Override public void onMouseWheel(int deltaY) { client.sendMouseWheel(deltaY); }

    @Override public void onFloatingAim(float vx, float vy) { if (isControlEnabled()) surfaceView.moveCursorFromOverlay(vx, vy); }
    @Override public void onFloatingButton(int btn, boolean down) { if (isControlEnabled()) client.sendMouseButton(btn, down); }
    @Override public void onFloatingWheel(int dy) { if (isControlEnabled()) client.sendMouseWheel(dy); }

    // ==================== DARKROOM SHEET & COMPONENT HELPERS ====================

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
            b.setOnClickListener(v -> { haptic(v); dlg.dismiss(); cb.onSelect(idx); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
            lp.bottomMargin = dp(8);
            sheet.addView(b, lp);
        }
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
        row.setOnClickListener(v -> { haptic(v); click.onClick(v); });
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

    private Button makeSheetPill(String label, boolean active, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(active ? Color.WHITE : COL_SECONDARY);
        b.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setBackground(rippleBox(active ? COL_CRIMSON : COL_SURFACE_2,
                active ? COL_CRIMSON : COL_HAIRLINE_HI, dp(10)));
        b.setOnClickListener(v -> { haptic(v); click.onClick(v); });
        return b;
    }

    private ImageButton makeBarIcon(int resId, String desc, View.OnClickListener click) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(resId);
        b.setContentDescription(desc);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        b.setBackground(rippleBox(Color.TRANSPARENT, Color.TRANSPARENT, dp(10)));
        b.setOnClickListener(v -> { haptic(v); click.onClick(v); });
        return b;
    }

    private LinearLayout.LayoutParams barIconLp() {
        return new LinearLayout.LayoutParams(0, dp(44), 1f);
    }

    private ImageButton makeVectorIconBtn(int resId, int bgCol, String desc, View.OnClickListener click) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(resId);
        b.setContentDescription(desc);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        b.setBackground(rippleBox(bgCol, bgCol == Color.TRANSPARENT ? Color.TRANSPARENT : COL_HAIRLINE, dp(12)));
        b.setOnClickListener(v -> { haptic(v); click.onClick(v); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(46), dp(46));
        lp.setMarginStart(dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private Button makeKeyChip(String label, boolean active, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(11), dp(6), dp(11), dp(6));
        styleKeyChip(b, active);
        b.setOnClickListener(v -> { haptic(v); click.onClick(v); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(36));
        lp.setMarginEnd(dp(5));
        b.setLayoutParams(lp);
        return b;
    }

    private void styleKeyChip(Button b, boolean active) {
        b.setBackground(rippleBox(active ? COL_CRIMSON : Color.argb(140, 38, 41, 54),
                active ? COL_CRIMSON : COL_HAIRLINE, dp(7)));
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

    private static String formatTimeAgo(long ms) {
        long diffSec = Math.max(0L, (System.currentTimeMillis() - ms) / 1000L);
        if (diffSec < 60L) return I18n.t("Ahora", "Just now");
        long min = diffSec / 60L;
        if (min < 60L) return I18n.t("Hace " + min + " min", min + "m ago");
        long hrs = min / 60L;
        if (hrs < 24L) return I18n.t("Hace " + hrs + " h", hrs + "h ago");
        return I18n.t("Hace " + (hrs / 24L) + " d", (hrs / 24L) + "d ago");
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
