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
import android.view.animation.DecelerateInterpolator;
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

/**
 * BloodDesk v0.8.0 — Hardware H.264 Zero-Copy Mobile Remote Client (~78 KB, 0 dependencies):
 * - Hardware GPU MediaCodec("video/avc") -> TextureView zero-copy 60 FPS video + 120 FPS Matrix zoom/pan
 * - Clean 9:16 full-width darkroom bottom sheets with scrim backdrop, safe insets, bounded height & in-place toggles
 * - 5-item labeled thumb-zone bottom bar + punch-hole-safe telemetry badge + collapsible fullscreen mode
 * - 1024-char invisible IME buffer (flawless Gboard/Spanish/Backspace) + translucent KeyHelpTools bar
 */
public final class MainActivity extends Activity implements BdkClient.Listener,
        RemoteSurfaceView.InputSink, FloatingMouseView.Callback {

    private static final int COL_BG = Color.rgb(9, 9, 12);
    private static final int COL_SURFACE = Color.rgb(18, 20, 26);
    private static final int COL_SURFACE_2 = Color.rgb(26, 29, 38);
    private static final int COL_SHEET = Color.rgb(21, 23, 32);
    private static final int COL_BAR = Color.argb(244, 15, 17, 24);
    private static final int COL_KEYBAR = Color.argb(226, 12, 13, 19);
    private static final int COL_HAIRLINE = Color.argb(28, 255, 255, 255);
    private static final int COL_HAIRLINE_HI = Color.argb(56, 255, 255, 255);
    private static final int COL_TEXT = Color.rgb(245, 246, 248);
    private static final int COL_SECONDARY = Color.rgb(176, 183, 198);
    private static final int COL_MUTED = Color.rgb(122, 129, 146);
    private static final int COL_CRIMSON = Color.rgb(217, 20, 58);
    private static final int COL_CRIMSON_TINT = Color.argb(46, 217, 20, 58);
    private static final int COL_RIPPLE = Color.argb(66, 255, 255, 255);
    private static final int COL_EMERALD = Color.rgb(16, 185, 129);
    private static final int COL_EMERALD_TINT = Color.argb(38, 16, 185, 129);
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

    private static final String INIT_TEXT = buildInitText();

    private static String buildInitText() {
        StringBuilder sb = new StringBuilder(1024);
        for (int i = 0; i < 1024; i++) sb.append('1');
        return sb.toString();
    }

    /** ScrollView capped at a fraction of screen height so bottom sheets never overflow on 9:16 or landscape. */
    private static final class MaxHeightScrollView extends ScrollView {
        private final int maxHeightPx;

        MaxHeightScrollView(Context ctx, int maxHeightPx) {
            super(ctx);
            this.maxHeightPx = maxHeightPx;
            setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int capped = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST);
            super.onMeasure(widthMeasureSpec, capped);
        }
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

    // Safe system bar insets cached for 9:16 portrait notch + gesture pill clearance
    private int insetTopPx = 0;
    private int insetBottomPx = 0;

    // Immersive Remote Session views
    private RemoteSurfaceView surfaceView;
    private FloatingMouseView floatingMouse;
    private LinearLayout telemetryPill;
    private View telemetryDot;
    private TextView telemetryText;

    // 1024-char hidden EditText + translucent KeyHelpTools bar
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

    // 5-item labeled 9:16 Bottom Bar + floating restore FAB
    private LinearLayout bottomBarWrap;
    private ImageView barModeIcon;
    private TextView barModeLabel;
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

        rootContainer.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bot = insets.getSystemWindowInsetBottom();
            int left = insets.getSystemWindowInsetLeft();
            int right = insets.getSystemWindowInsetRight();
            if (top > 0) insetTopPx = top;
            if (bot > 0 && bot < dp(100)) insetBottomPx = bot;

            boolean inSession = sessionScreen != null && sessionScreen.getVisibility() == View.VISIBLE;
            if (inSession) {
                int kbPad = (bot > dp(120)) ? bot : 0;
                v.setPadding(0, 0, 0, kbPad);
                applySessionSafeInsets();
            } else {
                v.setPadding(left, top, right, bot);
            }
            return insets.consumeSystemWindowInsets();
        });

        refreshSavedDevices();
        handleIncomingIntent(getIntent());
    }

    private void applySessionSafeInsets() {
        if (telemetryPill != null) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) telemetryPill.getLayoutParams();
            int safeTop = Math.max(dp(12), insetTopPx + dp(6));
            if (lp.topMargin != safeTop) {
                lp.topMargin = safeTop;
                telemetryPill.setLayoutParams(lp);
            }
        }
        if (bottomBarWrap != null) {
            int safeBot = softKeyboardOpen ? 0 : Math.max(dp(4), insetBottomPx);
            bottomBarWrap.setPadding(0, 0, 0, safeBot);
        }
        if (floatingFab != null) {
            FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) floatingFab.getLayoutParams();
            int safeBot = softKeyboardOpen ? dp(14) : (Math.max(dp(14), insetBottomPx + dp(10)));
            if (flp.bottomMargin != safeBot) {
                flp.bottomMargin = safeBot;
                floatingFab.setLayoutParams(flp);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void configureSystemBars() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(COL_BG);
        w.setNavigationBarColor(COL_BG);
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
        if (surfaceView != null) surfaceView.resetDecoder();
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

    // ==================== 9:16 PORTRAIT HOME SCREEN ====================

    private View buildHomeScreen() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(COL_BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(14), dp(14), dp(14));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        logo.setContentDescription("BloodDesk");
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(38), dp(38));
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
        appSub.setText(I18n.t("H.264 60 FPS · 4G y Wi-Fi", "H.264 60 FPS · 4G & Wi-Fi"));
        appSub.setTextColor(COL_SECONDARY);
        appSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        titleStack.addView(appSub);
        bar.addView(titleStack, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        bar.addView(makeVectorIconBtn(R.drawable.ic_settings, COL_SURFACE,
                I18n.t("Ajustes de control", "Control settings"),
                v -> showInputModeSheet()));

        page.addView(bar);

        View topRule = new View(this);
        topRule.setBackgroundColor(COL_HAIRLINE);
        page.addView(topRule, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(18), dp(18), dp(32));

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
        clipBannerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        clipBannerSub.setSingleLine(true);
        cbTxt.addView(clipBannerSub);
        clipBanner.addView(cbTxt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView cbGo = new TextView(this);
        cbGo.setText(I18n.t("Entrar", "Open"));
        cbGo.setTextColor(Color.BLACK);
        cbGo.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        cbGo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cbGo.setPadding(dp(16), dp(10), dp(16), dp(10));
        cbGo.setBackground(box(COL_EMERALD, COL_EMERALD, dp(10)));
        clipBanner.addView(cbGo);

        LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cblp.bottomMargin = dp(16);
        body.addView(clipBanner, cblp);

        // Primary Connect Card
        LinearLayout pairCard = new LinearLayout(this);
        pairCard.setOrientation(LinearLayout.VERTICAL);
        pairCard.setPadding(dp(20), dp(20), dp(20), dp(18));
        pairCard.setBackground(box(COL_SURFACE, COL_HAIRLINE_HI, dp(20)));

        TextView pairHdr = new TextView(this);
        pairHdr.setText(I18n.t("Conectar con tu PC", "Connect to your PC"));
        pairHdr.setTextColor(COL_TEXT);
        pairHdr.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        pairHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        pairCard.addView(pairHdr);

        TextView pairSub = new TextView(this);
        pairSub.setText(I18n.t(
                "Escanea el QR o pega el código que aparece en BloodDesk en tu PC.",
                "Scan the QR or paste the code shown by BloodDesk on your PC."));
        pairSub.setTextColor(COL_SECONDARY);
        pairSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        pairSub.setLineSpacing(dp(2), 1.0f);
        pairSub.setPadding(0, dp(6), 0, dp(18));
        pairCard.addView(pairSub);

        LinearLayout scanBtn = new LinearLayout(this);
        scanBtn.setOrientation(LinearLayout.HORIZONTAL);
        scanBtn.setGravity(Gravity.CENTER);
        scanBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(14)));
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

        codeInput = makeInput(I18n.t("Pega aquí el código BDK@...", "Paste BDK@... code here"),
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
        pasteBtn.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE_HI, dp(12)));
        pasteBtn.setOnClickListener(v -> {
            haptic(v);
            if (!tryPastePairingCode()) {
                showHomeError(I18n.t("No hay ningún código copiado en el portapapeles.",
                        "No BloodDesk code found in clipboard."));
            }
        });
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, dp(50), 1f);
        plp.setMarginEnd(dp(10));
        btnRow.addView(pasteBtn, plp);

        Button goBtn = new Button(this);
        goBtn.setText(I18n.t("Conectar", "Connect"));
        goBtn.setAllCaps(false);
        goBtn.setTextColor(Color.WHITE);
        goBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        goBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        goBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(12)));
        goBtn.setOnClickListener(v -> {
            haptic(v);
            connectWithCodeOrUri(codeInput.getText().toString());
        });
        btnRow.addView(goBtn, new LinearLayout.LayoutParams(0, dp(50), 1.3f));
        pairCard.addView(btnRow, brlp);

        homeStatus = new TextView(this);
        homeStatus.setTextColor(Color.rgb(255, 128, 150));
        homeStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        homeStatus.setPadding(0, dp(12), 0, 0);
        homeStatus.setVisibility(View.GONE);
        pairCard.addView(homeStatus);

        TextView manualToggle = new TextView(this);
        manualToggle.setText(I18n.t("Conexión manual (IP o URL)", "Manual host (IP or URL)"));
        manualToggle.setTextColor(COL_MUTED);
        manualToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        manualToggle.setPadding(0, dp(16), 0, dp(4));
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
        box.setPadding(0, dp(12), 0, 0);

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
        mBtn.setBackground(rippleBox(COL_BG, COL_HAIRLINE_HI, dp(12)));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        mlp.topMargin = dp(10);
        mBtn.setOnClickListener(v -> triggerManualConnect());
        box.addView(mBtn, mlp);
        return box;
    }

    // ==================== IMMERSIVE 9:16 REMOTE SESSION ====================

    private View buildSessionScreen() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(6, 6, 8));

        // 1. Hardware GPU TextureView + Zero-Cursor Overlay Viewport
        surfaceView = new RemoteSurfaceView(this, this);
        surfaceView.applyPrefs(prefs);
        root.addView(surfaceView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // 2. Invisible 1x1 px 1024-char IME input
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
                handleSoftKeyboardDiff(s.toString());
            }
        });
        hiddenImeInput.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_ENTER) { sendKeyWithMods(0x0D); return true; }
                if (keyCode == KeyEvent.KEYCODE_DEL) { sendKeyWithMods(0x08); return true; }
            }
            return false;
        });
        root.addView(hiddenImeInput, new FrameLayout.LayoutParams(1, 1));

        // 3. Optional Translucent Floating Virtual Mouse
        floatingMouse = new FloatingMouseView(this, this);
        floatingMouse.setVisibility(prefs.showFloatingMouse ? View.VISIBLE : View.GONE);
        FrameLayout.LayoutParams fmlp = new FrameLayout.LayoutParams(dp(92), dp(112));
        fmlp.leftMargin = dp(80);
        fmlp.topMargin = dp(180);
        root.addView(floatingMouse, fmlp);

        // 4. Notch-Safe Top-Right Translucent Telemetry Pill
        telemetryPill = new LinearLayout(this);
        telemetryPill.setOrientation(LinearLayout.HORIZONTAL);
        telemetryPill.setGravity(Gravity.CENTER_VERTICAL);
        telemetryPill.setPadding(dp(11), dp(6), dp(11), dp(6));
        telemetryPill.setBackground(box(Color.argb(172, 12, 13, 19), COL_HAIRLINE_HI, dp(16)));
        telemetryPill.setOnClickListener(v -> { haptic(v); showDisplaySheet(); });

        telemetryDot = new View(this);
        telemetryDot.setBackground(box(COL_EMERALD, COL_EMERALD, dp(4)));
        LinearLayout.LayoutParams tdlp = new LinearLayout.LayoutParams(dp(7), dp(7));
        tdlp.setMarginEnd(dp(7));
        telemetryPill.addView(telemetryDot, tdlp);

        telemetryText = new TextView(this);
        telemetryText.setText("H.264 · 4G");
        telemetryText.setTextColor(Color.argb(235, 245, 246, 248));
        telemetryText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        telemetryText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        telemetryPill.addView(telemetryText);

        FrameLayout.LayoutParams tplp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        tplp.setMargins(0, dp(14), dp(12), 0);
        telemetryPill.setVisibility(prefs.showTelemetry ? View.VISIBLE : View.GONE);
        root.addView(telemetryPill, tplp);

        // 5. Bottom Overlay Stack: KeyHelpTools + Clean 5-Item Labeled 9:16 Bottom Bar
        LinearLayout bottomStack = new LinearLayout(this);
        bottomStack.setOrientation(LinearLayout.VERTICAL);

        keyHelpBar = buildKeyHelpBar();
        keyHelpBar.setVisibility(View.GONE);
        bottomStack.addView(keyHelpBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        bottomBarWrap = buildBottomBar();
        bottomStack.addView(bottomBarWrap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams bslp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(bottomStack, bslp);

        // 6. Sleek Floating Restore / Dismiss-Keyboard FAB
        floatingFab = new ImageButton(this);
        floatingFab.setImageResource(R.drawable.ic_expand_less);
        floatingFab.setContentDescription(I18n.t("Mostrar barra", "Show toolbar"));
        floatingFab.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        floatingFab.setPadding(dp(11), dp(11), dp(11), dp(11));
        floatingFab.setBackground(rippleBox(Color.argb(232, 217, 20, 58), COL_CRIMSON, dp(24)));
        floatingFab.setVisibility(View.GONE);
        floatingFab.setOnClickListener(v -> {
            haptic(v);
            if (softKeyboardOpen) closeSoftKeyboard();
            else setBottomBarVisible(true);
        });
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.BOTTOM | Gravity.END);
        fabLp.setMargins(0, 0, dp(14), dp(16));
        root.addView(floatingFab, fabLp);

        return root;
    }

    /** Clean 5-item labeled thumb-zone bottom bar designed for 9:16 portrait (72dp per tab, >=56dp height). */
    private LinearLayout buildBottomBar() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(COL_BAR);

        View topBorder = new View(this);
        topBorder.setBackgroundColor(COL_HAIRLINE_HI);
        wrap.addView(topBorder, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(4), dp(4), dp(4));

        row.addView(makeBarTab(R.drawable.ic_display, I18n.t("Vista", "View"),
                v -> showDisplaySheet()), barTabLp());

        row.addView(makeBarTab(R.drawable.ic_keyboard, I18n.t("Teclado", "Keys"),
                v -> toggleSoftKeyboard()), barTabLp());

        LinearLayout modeTab = makeBarTab(
                prefs.touchMode ? R.drawable.ic_touch : R.drawable.ic_mouse,
                prefs.touchMode ? I18n.t("Táctil", "Touch") : I18n.t("Ratón", "Mouse"),
                v -> showInputModeSheet());
        barModeIcon = (ImageView) modeTab.getChildAt(0);
        barModeLabel = (TextView) modeTab.getChildAt(1);
        row.addView(modeTab, barTabLp());

        row.addView(makeBarTab(R.drawable.ic_rotate, I18n.t("Girar", "Rotate"),
                v -> toggleOrientation()), barTabLp());

        row.addView(makeBarTab(R.drawable.ic_more, I18n.t("Más", "More"),
                v -> showMoreActionsSheet()), barTabLp());

        wrap.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58)));
        return wrap;
    }

    private LinearLayout makeBarTab(int iconRes, String label, View.OnClickListener click) {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setGravity(Gravity.CENTER);
        tab.setPadding(dp(2), dp(6), dp(2), dp(6));
        tab.setBackground(rippleBox(Color.TRANSPARENT, Color.TRANSPARENT, dp(12)));
        tab.setContentDescription(label);
        tab.setOnClickListener(v -> { haptic(v); click.onClick(v); });

        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(22), dp(22));
        ilp.bottomMargin = dp(3);
        tab.addView(iv, ilp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(COL_SECONDARY);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setSingleLine(true);
        tab.addView(tv);
        return tab;
    }

    private LinearLayout.LayoutParams barTabLp() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
    }

    /** Translucent KeyHelpTools bar floating cleanly over soft keyboard. */
    private LinearLayout buildKeyHelpBar() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(COL_KEYBAR);
        box.setPadding(dp(8), dp(7), dp(8), dp(7));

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

        HorizontalScrollView fnScroll = new HorizontalScrollView(this);
        fnScroll.setHorizontalScrollBarEnabled(false);
        fnKeysRow = new LinearLayout(this);
        fnKeysRow.setOrientation(LinearLayout.HORIZONTAL);
        fnKeysRow.setPadding(0, dp(6), 0, 0);
        for (int i = 1; i <= 12; i++) {
            final int vk = 0x70 + (i - 1);
            fnKeysRow.addView(makeKeyChip("F" + i, false, v -> sendKeyWithMods(vk)));
        }
        fnScroll.addView(fnKeysRow);
        fnScroll.setVisibility(View.GONE);
        box.addView(fnScroll);

        HorizontalScrollView moreScroll = new HorizontalScrollView(this);
        moreScroll.setHorizontalScrollBarEnabled(false);
        moreKeysRow = new LinearLayout(this);
        moreKeysRow.setOrientation(LinearLayout.HORIZONTAL);
        moreKeysRow.setPadding(0, dp(6), 0, 0);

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
        bottomBarWrap.setVisibility(show ? View.VISIBLE : View.GONE);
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
        applySessionSafeInsets();
    }

    // ==================== 1024-CHAR SOFT KEYBOARD ENGINE ====================

    private void toggleSoftKeyboard() {
        if (softKeyboardOpen) closeSoftKeyboard();
        else openSoftKeyboard();
    }

    private void openSoftKeyboard() {
        softKeyboardOpen = true;
        setImmersiveMode(false);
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

    private void handleSoftKeyboardDiff(String newVal) {
        if (!isControlEnabled()) return;
        String oldVal = lastImeValue;
        lastImeValue = newVal;

        if (newVal.length() < oldVal.length()) {
            int deletes = oldVal.length() - newVal.length();
            for (int i = 0; i < deletes; i++) sendKeyWithMods(0x08);
            if (newVal.length() < 128) {
                suppressingIme = true;
                lastImeValue = INIT_TEXT;
                hiddenImeInput.setText(INIT_TEXT);
                hiddenImeInput.setSelection(INIT_TEXT.length());
                suppressingIme = false;
            }
        } else if (newVal.length() > oldVal.length()) {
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

    private void showDictateDialog() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        final EditText et = makeInput(I18n.t("Usa el micrófono o escribe aquí...", "Use voice mic or type here..."),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        content.addView(et, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54)));

        final Dialog[] holder = new Dialog[1];
        Button send = new Button(this);
        send.setText(I18n.t("Enviar texto al PC", "Send text to PC"));
        send.setAllCaps(false);
        send.setTextColor(Color.WHITE);
        send.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        send.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        send.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(12)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.topMargin = dp(14);
        send.setOnClickListener(v -> {
            String txt = et.getText().toString();
            if (!txt.isEmpty()) client.sendUnicodeText(txt);
            if (holder[0] != null) holder[0].dismiss();
        });
        content.addView(send, lp);

        holder[0] = presentBottomSheet(I18n.t("Escribir o dictar al PC", "Type or dictate to PC"), content);
    }

    // ==================== FULL-WIDTH 9:16 BOTTOM SHEETS (ZERO FLICKER!) ====================

    private void showDisplaySheet() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);

        // 1. Video Quality (GPU H.264 4G / Native HD / Lossless RAW)
        body.addView(makeSectionHeader(I18n.t("Motor de vídeo y calidad", "Video engine & quality")));

        LinearLayout qRow = new LinearLayout(this);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        final Button[] qBtns = new Button[3];
        final TextView qDesc = new TextView(this);
        qDesc.setTextColor(COL_SECONDARY);
        qDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        qDesc.setPadding(dp(2), dp(8), dp(2), dp(16));

        final Runnable syncQuality = () -> {
            styleSegmentPill(qBtns[0], qualityPreset == BdkClient.QUALITY_4G);
            styleSegmentPill(qBtns[1], qualityPreset == BdkClient.QUALITY_HD);
            styleSegmentPill(qBtns[2], qualityPreset == BdkClient.QUALITY_RAW);
            if (qualityPreset == BdkClient.QUALITY_4G) {
                qDesc.setText(I18n.t("H.264 GPU a 60 FPS optimizado para datos móviles 4G/5G.",
                        "60 FPS GPU H.264 optimized for smooth 4G/5G streaming."));
            } else if (qualityPreset == BdkClient.QUALITY_HD) {
                qDesc.setText(I18n.t("H.264 GPU a resolución nativa completa del monitor (máxima nitidez).",
                        "Full native monitor resolution GPU H.264 for sharpest text."));
            } else {
                qDesc.setText(I18n.t("Sin pérdida (píxel exacto) ideal para Wi-Fi local y texto fino.",
                        "Bit-exact lossless tiles for local Wi-Fi precision."));
            }
        };

        qBtns[0] = makeSegmentPill("4G H.264", v -> {
            qualityPreset = BdkClient.QUALITY_4G; client.setQuality(qualityPreset); syncQuality.run();
        });
        qBtns[1] = makeSegmentPill("HD Nativo", v -> {
            qualityPreset = BdkClient.QUALITY_HD; client.setQuality(qualityPreset); syncQuality.run();
        });
        qBtns[2] = makeSegmentPill("RAW", v -> {
            qualityPreset = BdkClient.QUALITY_RAW; client.setQuality(qualityPreset); syncQuality.run();
        });

        LinearLayout.LayoutParams q1 = new LinearLayout.LayoutParams(0, dp(48), 1f); q1.setMarginEnd(dp(8));
        LinearLayout.LayoutParams q2 = new LinearLayout.LayoutParams(0, dp(48), 1f); q2.setMarginEnd(dp(8));
        qRow.addView(qBtns[0], q1);
        qRow.addView(qBtns[1], q2);
        qRow.addView(qBtns[2], new LinearLayout.LayoutParams(0, dp(48), 1f));
        body.addView(qRow);
        body.addView(qDesc);
        syncQuality.run();

        // 2. Zoom Slider (100% - 800%) + Fit / Fill
        final TextView scaleLbl = makeSectionHeader(I18n.t("Zoom de pantalla: ", "Screen zoom: ")
                + Math.round(surfaceView.getZoom() * 100f) + "%");
        body.addView(scaleLbl);

        final SeekBar sb = new SeekBar(this);
        sb.setMax(70);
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
        sblp.bottomMargin = dp(10);
        body.addView(sb, sblp);

        LinearLayout zoomRow = new LinearLayout(this);
        zoomRow.setOrientation(LinearLayout.HORIZONTAL);
        final Dialog[] dlgRef = new Dialog[1];
        Button fitB = makeSegmentPill(I18n.t("Encajar (100%)", "Fit (100%)"), v -> {
            surfaceView.resetZoom();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        styleSegmentPill(fitB, surfaceView.getZoom() <= 1.15f);
        Button fillB = makeSegmentPill(I18n.t("Llenar altura", "Fill height"), v -> {
            surfaceView.toggleFitOrFill();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        styleSegmentPill(fillB, surfaceView.getZoom() > 1.15f);
        LinearLayout.LayoutParams zl1 = new LinearLayout.LayoutParams(0, dp(48), 1f); zl1.setMarginEnd(dp(10));
        zoomRow.addView(fitB, zl1);
        zoomRow.addView(fillB, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams zrlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        zrlp.bottomMargin = dp(18);
        body.addView(zoomRow, zrlp);

        // 3. Live In-Place Toggles (zero dialog flicker!)
        body.addView(buildLiveToggleRow(
                I18n.t("Bloquear lienzo", "Lock canvas"),
                I18n.t("Evita mover o hacer zoom accidentalmente", "Prevent accidental pinch-zoom or pan"),
                () -> prefs.lockCanvas,
                () -> {
                    prefs.lockCanvas = !prefs.lockCanvas; prefs.save();
                    surfaceView.applyPrefs(prefs);
                }));

        body.addView(buildLiveToggleRow(
                I18n.t("Indicador FPS y latencia", "FPS & latency badge"),
                I18n.t("Muestra velocidad real arriba a la derecha", "Compact live telemetry pill"),
                () -> prefs.showTelemetry,
                () -> {
                    prefs.showTelemetry = !prefs.showTelemetry; prefs.save();
                    telemetryPill.setVisibility(prefs.showTelemetry ? View.VISIBLE : View.GONE);
                }));

        dlgRef[0] = presentBottomSheet(I18n.t("Pantalla y calidad", "Display & quality"), body);
    }

    private void showInputModeSheet() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);

        // 1. Mouse vs Touch Mode Segmented Control (updates hint in place!)
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        final Button[] modeBtns = new Button[2];
        final TextView hint = new TextView(this);
        hint.setTextColor(COL_SECONDARY);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setLineSpacing(dp(3), 1.0f);
        hint.setPadding(dp(14), dp(12), dp(14), dp(12));
        hint.setBackground(box(COL_BG, COL_HAIRLINE, dp(12)));

        final Runnable syncMode = () -> {
            styleSegmentPill(modeBtns[0], !prefs.touchMode);
            styleSegmentPill(modeBtns[1], prefs.touchMode);
            hint.setText(!prefs.touchMode
                    ? I18n.t("• 1 dedo: mover cursor · Toque: clic izq · 2 dedos toque: clic dcho\n• 2 dedos pellizco/arrastre: zoom y mover · 3 dedos: scroll",
                             "• 1 finger: move pointer · Tap: click · 2-finger tap: right-click\n• 2-finger pinch/drag: zoom & pan · 3-finger drag: scroll")
                    : I18n.t("• Toque: clic directo · Mantener: clic dcho · 1 dedo: arrastrar\n• 2 dedos pellizco/arrastre: zoom y mover · 3 dedos: scroll",
                             "• Tap: direct click · Long-press: right-click · 1-finger: drag\n• 2-finger pinch/drag: zoom & pan · 3-finger drag: scroll"));
            syncInputModeUi();
        };

        modeBtns[0] = makeSegmentPill(I18n.t("Modo Ratón", "Mouse mode"), v -> {
            prefs.touchMode = false; prefs.save(); syncMode.run();
        });
        modeBtns[1] = makeSegmentPill(I18n.t("Modo Táctil", "Touch mode"), v -> {
            prefs.touchMode = true; prefs.save(); syncMode.run();
        });

        LinearLayout.LayoutParams s1 = new LinearLayout.LayoutParams(0, dp(48), 1f); s1.setMarginEnd(dp(10));
        seg.addView(modeBtns[0], s1);
        seg.addView(modeBtns[1], new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams seglp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        seglp.bottomMargin = dp(12);
        body.addView(seg, seglp);

        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(14);
        body.addView(hint, hlp);
        syncMode.run();

        // 2. Live In-Place Settings (No cursor-size bloat — native PC cursor only!)
        body.addView(buildLiveToggleRow(
                I18n.t("Ratón virtual flotante", "Floating virtual mouse"),
                I18n.t("Botones L / R / rueda flotantes sobre el escritorio", "Translucent L / R / wheel overlay"),
                () -> prefs.showFloatingMouse,
                () -> {
                    prefs.showFloatingMouse = !prefs.showFloatingMouse; prefs.save();
                    if (floatingMouse != null) floatingMouse.setVisibility(prefs.showFloatingMouse ? View.VISIBLE : View.GONE);
                }));

        final String[] spdLbls = { I18n.t("Preciso", "Precise"), I18n.t("Normal", "Normal"), I18n.t("Rápido", "Fast") };
        body.addView(buildLiveCycleRow(
                I18n.t("Velocidad del ratón", "Pointer speed"),
                I18n.t("Sensibilidad en modo Trackpad", "Trackpad pointer gain"),
                () -> spdLbls[prefs.pointerSpeed],
                () -> {
                    prefs.pointerSpeed = (prefs.pointerSpeed + 1) % 3; prefs.save();
                    surfaceView.applyPrefs(prefs);
                }));

        body.addView(buildLiveToggleRow(
                I18n.t("Cámara sigue al cursor", "Auto-follow cursor"),
                I18n.t("Desplaza el zoom suavemente al llegar al borde", "Glides zoomed camera with cursor"),
                () -> prefs.autoFollowCursor,
                () -> {
                    prefs.autoFollowCursor = !prefs.autoFollowCursor; prefs.save();
                    surfaceView.applyPrefs(prefs);
                }));

        body.addView(buildLiveToggleRow(
                I18n.t("Barra lateral de scroll", "Edge scroll rail"),
                I18n.t("Desliza el borde derecho para bajar con 1 dedo", "Right-edge 1-thumb scrolling"),
                () -> prefs.scrollRail,
                () -> {
                    prefs.scrollRail = !prefs.scrollRail; prefs.save();
                    surfaceView.applyPrefs(prefs);
                }));

        presentBottomSheet(I18n.t("Control y gestos", "Control & gestures"), body);
    }

    private void showMoreActionsSheet() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        final Dialog[] dlgRef = new Dialog[1];

        // 2x2 Quick Action Grid (spacious 54dp cards for 9:16 thumbs)
        LinearLayout grid1 = new LinearLayout(this);
        grid1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gl1 = new LinearLayout.LayoutParams(0, dp(52), 1f); gl1.setMarginEnd(dp(10));
        grid1.addView(makeGridAction(I18n.t("Enviar texto", "Push clip"), v -> {
            pushClipboardToPc(); if (dlgRef[0] != null) dlgRef[0].dismiss();
        }), gl1);
        grid1.addView(makeGridAction(I18n.t("Traer del PC", "Pull clip"), v -> {
            client.requestClipboard();
            announce(I18n.t("Solicitando portapapeles del PC...", "Requesting PC clipboard..."));
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        }), new LinearLayout.LayoutParams(0, dp(52), 1f));
        LinearLayout.LayoutParams gr1lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gr1lp.bottomMargin = dp(10);
        body.addView(grid1, gr1lp);

        LinearLayout grid2 = new LinearLayout(this);
        grid2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gl2 = new LinearLayout.LayoutParams(0, dp(52), 1f); gl2.setMarginEnd(dp(10));
        grid2.addView(makeGridAction(I18n.t("Ocultar barra", "Hide toolbar"), v -> {
            setBottomBarVisible(false); if (dlgRef[0] != null) dlgRef[0].dismiss();
        }), gl2);
        grid2.addView(makeGridAction(
                surfaceView.isDragLocked() ? I18n.t("Soltar clic", "Release drag") : I18n.t("Mantener clic", "Hold drag"),
                v -> {
                    surfaceView.setDragLocked(!surfaceView.isDragLocked());
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                }), new LinearLayout.LayoutParams(0, dp(52), 1f));
        LinearLayout.LayoutParams gr2lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gr2lp.bottomMargin = dp(16);
        body.addView(grid2, gr2lp);

        // Clean Session & Shortcut Rows
        body.addView(makeSectionHeader(I18n.t("Atajos y sesión", "Shortcuts & session")));

        body.addView(makeActionRow(
                keyBarPinned ? I18n.t("Ocultar barra fija de teclas", "Unpin key bar")
                        : I18n.t("Fijar barra de teclas (Ctrl / Alt / F1-F12)", "Pin key bar (Ctrl / Alt / F1-F12)"),
                false, v -> {
                    keyBarPinned = !keyBarPinned;
                    styleKeyChip(pinToggleBtn, keyBarPinned);
                    syncKeyHelpBarVisibility();
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                }));

        body.addView(makeActionRow(
                controlEnabled ? I18n.t("Cambiar a modo solo lectura", "Switch to View-Only")
                        : I18n.t("Activar control total", "Enable Full Control"),
                false, v -> {
                    controlEnabled = !controlEnabled;
                    announce(controlEnabled ? I18n.t("Control activado", "Control enabled")
                            : I18n.t("Solo lectura", "View-only"));
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                }));

        body.addView(makeActionRow("Ctrl + Alt + Del", false, v -> {
            sendCombo(new int[] { VK_CTRL, VK_ALT, VK_DEL });
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        }));

        body.addView(makeActionRow(I18n.t("Administrador de tareas (Ctrl+Shift+Esc)", "Task Manager (Ctrl+Shift+Esc)"),
                false, v -> {
                    sendCombo(new int[] { VK_CTRL, VK_SHIFT, VK_ESC });
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                }));

        body.addView(makeActionRow(I18n.t("Bloquear ordenador (Win+L)", "Lock PC (Win+L)"),
                false, v -> {
                    sendCombo(new int[] { VK_LWIN, 'L' });
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                }));

        // Prominent Full-Width Disconnect Button
        View spacer = new View(this);
        body.addView(spacer, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8)));

        body.addView(makeActionRow(I18n.t("Desconectar sesión", "Disconnect session"), true, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            cancelReconnect();
            disconnectToHome(I18n.t("Sesión finalizada", "Session closed"));
        }));

        dlgRef[0] = presentBottomSheet(activeDevice != null ? activeDevice.name : "BloodDesk", body);
    }

    private void syncInputModeUi() {
        if (surfaceView != null) surfaceView.applyPrefs(prefs);
        if (barModeIcon != null) {
            barModeIcon.setImageResource(prefs.touchMode ? R.drawable.ic_touch : R.drawable.ic_mouse);
        }
        if (barModeLabel != null) {
            barModeLabel.setText(prefs.touchMode ? I18n.t("Táctil", "Touch") : I18n.t("Ratón", "Mouse"));
        }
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
            empty.setBackground(box(COL_SURFACE, COL_HAIRLINE, dp(16)));
            savedListContainer.addView(empty);
            return;
        }

        for (final DeviceStore.SavedDevice d : list) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(16), dp(14), dp(8), dp(14));
            card.setBackground(box(COL_SURFACE, COL_HAIRLINE, dp(16)));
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
            idTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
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
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        final Dialog[] dlgRef = new Dialog[1];

        body.addView(makeActionRow(I18n.t("Cambiar nombre", "Rename computer"), false, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            showRenameDialog(d);
        }));
        body.addView(makeActionRow(I18n.t("Eliminar de guardados", "Remove from saved"), true, v -> {
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            deviceStore.remove(d.host, d.port);
            refreshSavedDevices();
        }));

        dlgRef[0] = presentBottomSheet(
                d.name.isEmpty() ? I18n.t("Ordenador guardado", "Saved computer") : d.name, body);
    }

    private void showRenameDialog(final DeviceStore.SavedDevice d) {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        final EditText input = makeInput(I18n.t("Ej: PC Casa, Oficina...", "e.g. Home PC..."),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setText(d.name);
        body.addView(input, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        final Dialog[] dlgRef = new Dialog[1];
        Button saveBtn = new Button(this);
        saveBtn.setText(I18n.t("Guardar nombre", "Save name"));
        saveBtn.setAllCaps(false);
        saveBtn.setTextColor(Color.WHITE);
        saveBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        saveBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        saveBtn.setBackground(rippleBox(COL_CRIMSON, COL_CRIMSON, dp(12)));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        slp.topMargin = dp(14);
        saveBtn.setOnClickListener(v -> {
            deviceStore.rename(d.host, d.port, input.getText().toString());
            refreshSavedDevices();
            if (dlgRef[0] != null) dlgRef[0].dismiss();
        });
        body.addView(saveBtn, slp);
        dlgRef[0] = presentBottomSheet(I18n.t("Nombre del ordenador", "Computer name"), body);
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
        surfaceView.resetDecoder();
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
            applySessionSafeInsets();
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
    @Override public void onH264Frame(int w, int h, boolean isKey, byte[] d, int o, int l) { surfaceView.submitH264Frame(w, h, isKey, d, o, l); }
    @Override public void onFrameComplete(int w, int h, int d, int us, int b) { surfaceView.present(); }

    @Override
    public void onH264FallbackRequested() {
        runOnUiThread(() -> {
            if (qualityPreset == BdkClient.QUALITY_HD) {
                qualityPreset = BdkClient.QUALITY_4G;
                client.setQuality(BdkClient.QUALITY_4G);
            } else {
                qualityPreset = BdkClient.QUALITY_RAW;
                client.setQuality(BdkClient.QUALITY_RAW);
            }
        });
    }

    @Override
    public void onRequestKeyframe() {
        if (client != null && client.isConnected()) {
            client.setQuality(qualityPreset);
        }
    }

    @Override
    public void onStats(final int fps, final int kbps, final int rttMs, final int lastDirty, final int lastDecodeUs) {
        final String modeTag = surfaceView.isH264Active()
                ? (qualityPreset == BdkClient.QUALITY_HD ? "HD" : "H264")
                : (qualityPreset == BdkClient.QUALITY_RAW ? "RAW" : "JPG");
        runOnUiThread(() -> telemetryText.setText(
                fps + " fps · " + (rttMs > 0 ? rttMs + "ms" : "--") + " · " + kbps + "K · " + modeTag));
    }

    @Override public void onZoomChanged(final float z) {}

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
                    surfaceView.resetDecoder();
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
        surfaceView.resetDecoder();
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

    // ==================== FULL-WIDTH 9:16 BOTTOM SHEET SYSTEM ====================

    private interface BoolGetter { boolean get(); }
    private interface StrGetter { String get(); }

    /**
     * Presents a true full-width 9:16 darkroom bottom sheet:
     * - Theme_Translucent_NoTitleBar + MATCH_PARENT window set AFTER setContentView (fixes squished Android dialogs!)
     * - Full-screen dimmed scrim backdrop (tap outside to dismiss)
     * - Bounded MaxHeightScrollView (72% screen height) + bottom gesture-bar safe padding
     * - Crisp header with drag handle + bold title + 48dp circular close button + smooth slide-up entrance
     */
    private Dialog presentBottomSheet(String title, View bodyContent) {
        final Dialog dlg = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        dlg.setCanceledOnTouchOutside(true);

        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(Color.argb(172, 0, 0, 0));
        backdrop.setOnClickListener(v -> dlg.dismiss());

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setClickable(true); // Consume clicks inside sheet so backdrop doesn't dismiss
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COL_SHEET);
        bg.setStroke(1, COL_HAIRLINE_HI);
        float r = dp(24);
        bg.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        sheet.setBackground(bg);

        // Top drag handle pill
        View handle = new View(this);
        handle.setBackground(box(Color.argb(95, 255, 255, 255), Color.TRANSPARENT, dp(3)));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(40), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.topMargin = dp(10);
        hlp.bottomMargin = dp(8);
        sheet.addView(handle, hlp);

        // Header row: Bold Title + 48dp Circular Close Button
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(4), dp(12), dp(12));

        TextView hdrTitle = new TextView(this);
        hdrTitle.setText(title);
        hdrTitle.setTextColor(COL_TEXT);
        hdrTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        hdrTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        hdrTitle.setSingleLine(true);
        header.addView(hdrTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton closeBtn = new ImageButton(this);
        closeBtn.setImageResource(R.drawable.ic_close);
        closeBtn.setContentDescription(I18n.t("Cerrar", "Close"));
        closeBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        closeBtn.setPadding(dp(11), dp(11), dp(11), dp(11));
        closeBtn.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE, dp(22)));
        closeBtn.setOnClickListener(v -> { haptic(v); dlg.dismiss(); });
        header.addView(closeBtn, new LinearLayout.LayoutParams(dp(42), dp(42)));
        sheet.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(COL_HAIRLINE);
        sheet.addView(divider, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));

        // Bounded scrollable content area with safe bottom padding for Android gesture pill
        int screenH = getResources().getDisplayMetrics().heightPixels;
        MaxHeightScrollView sv = new MaxHeightScrollView(this, (int) (screenH * 0.72f));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        int botPad = Math.max(dp(24), insetBottomPx + dp(20));
        inner.setPadding(dp(20), dp(16), dp(20), botPad);
        inner.addView(bodyContent, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        sv.addView(inner);
        sheet.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        backdrop.addView(sheet, slp);

        dlg.setContentView(backdrop);

        // CRITICAL: Set MATCH_PARENT AFTER setContentView so Android never squishes sheet width in 9:16!
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            if (Build.VERSION.SDK_INT >= 28) {
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                w.setAttributes(lp);
            }
        }

        // Smooth hardware-accelerated slide-up entrance
        sheet.setTranslationY(dp(56));
        sheet.setAlpha(0f);
        dlg.show();
        sheet.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(190L)
                .setInterpolator(new DecelerateInterpolator(2.0f))
                .start();
        return dlg;
    }

    private TextView makeSectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COL_SECONDARY);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setPadding(dp(2), 0, dp(2), dp(10));
        return tv;
    }

    private Button makeSegmentPill(String label, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        b.setSingleLine(true);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setOnClickListener(v -> { haptic(v); click.onClick(v); });
        return b;
    }

    private void styleSegmentPill(Button b, boolean active) {
        b.setTextColor(active ? Color.WHITE : COL_SECONDARY);
        b.setBackground(rippleBox(active ? COL_CRIMSON : COL_SURFACE_2,
                active ? COL_CRIMSON : COL_HAIRLINE_HI, dp(12)));
    }

    private Button makeGridAction(String label, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(COL_TEXT);
        b.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        b.setSingleLine(true);
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE_HI, dp(14)));
        b.setOnClickListener(v -> { haptic(v); click.onClick(v); });
        return b;
    }

    private Button makeActionRow(String label, boolean danger, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setGravity(danger ? Gravity.CENTER : (Gravity.START | Gravity.CENTER_VERTICAL));
        b.setTextColor(danger ? Color.rgb(255, 118, 140) : COL_TEXT);
        b.setTypeface(Typeface.SANS_SERIF, danger ? Typeface.BOLD : Typeface.NORMAL);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setPadding(dp(16), 0, dp(16), 0);
        b.setBackground(rippleBox(
                danger ? COL_CRIMSON_TINT : COL_SURFACE_2,
                danger ? COL_CRIMSON : COL_HAIRLINE,
                dp(14)));
        b.setOnClickListener(v -> { haptic(v); click.onClick(v); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        lp.bottomMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private View buildLiveToggleRow(String title, String sub, final BoolGetter state, final Runnable onToggle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(13), dp(14), dp(13));
        row.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE, dp(14)));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(10);
        row.setLayoutParams(rlp);

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.setPadding(0, 0, dp(12), 0);
        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextColor(COL_TEXT);
        t1.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        txt.addView(t1);

        TextView t2 = new TextView(this);
        t2.setText(sub);
        t2.setTextColor(COL_SECONDARY);
        t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        txt.addView(t2);
        row.addView(txt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final TextView pill = new TextView(this);
        pill.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        pill.setGravity(Gravity.CENTER);
        pill.setMinWidth(dp(56));
        pill.setPadding(dp(12), dp(7), dp(12), dp(7));
        row.addView(pill);

        final Runnable sync = () -> {
            boolean on = state.get();
            pill.setText(on ? I18n.t("Sí", "On") : I18n.t("No", "Off"));
            pill.setTextColor(on ? Color.WHITE : COL_SECONDARY);
            pill.setBackground(box(on ? COL_CRIMSON : COL_BG, on ? COL_CRIMSON : COL_HAIRLINE_HI, dp(10)));
        };
        sync.run();

        row.setOnClickListener(v -> {
            haptic(v);
            onToggle.run();
            sync.run();
        });
        return row;
    }

    private View buildLiveCycleRow(String title, String sub, final StrGetter label, final Runnable onCycle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(13), dp(14), dp(13));
        row.setBackground(rippleBox(COL_SURFACE_2, COL_HAIRLINE, dp(14)));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(10);
        row.setLayoutParams(rlp);

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.setPadding(0, 0, dp(12), 0);
        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextColor(COL_TEXT);
        t1.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        txt.addView(t1);

        TextView t2 = new TextView(this);
        t2.setText(sub);
        t2.setTextColor(COL_SECONDARY);
        t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        txt.addView(t2);
        row.addView(txt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final TextView pill = new TextView(this);
        pill.setText(label.get());
        pill.setTextColor(Color.WHITE);
        pill.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        pill.setPadding(dp(14), dp(7), dp(14), dp(7));
        pill.setBackground(box(COL_CRIMSON, COL_CRIMSON, dp(10)));
        row.addView(pill);

        row.setOnClickListener(v -> {
            haptic(v);
            onCycle.run();
            pill.setText(label.get());
        });
        return row;
    }

    private ImageButton makeVectorIconBtn(int resId, int bgCol, String desc, View.OnClickListener click) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(resId);
        b.setContentDescription(desc);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(dp(11), dp(11), dp(11), dp(11));
        b.setBackground(rippleBox(bgCol, bgCol == Color.TRANSPARENT ? Color.TRANSPARENT : COL_HAIRLINE, dp(12)));
        b.setOnClickListener(v -> { haptic(v); click.onClick(v); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(48), dp(48));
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
        b.setPadding(dp(12), dp(7), dp(12), dp(7));
        styleKeyChip(b, active);
        b.setOnClickListener(v -> { haptic(v); click.onClick(v); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(38));
        lp.setMarginEnd(dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private void styleKeyChip(Button b, boolean active) {
        b.setBackground(rippleBox(active ? COL_CRIMSON : Color.argb(150, 38, 41, 56),
                active ? COL_CRIMSON : COL_HAIRLINE, dp(8)));
    }

    private EditText makeInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(COL_MUTED);
        et.setTextColor(COL_TEXT);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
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
