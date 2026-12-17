package cn.shijing.wallpaper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int TAB_CREATE = 0;
    private static final int TAB_GALLERY = 1;
    private static final int TAB_SETTINGS = 2;
    private static final String SAVE_DIR_LABEL = "Pictures/流光壁纸";

    private Engine engine;
    private boolean uiReady;
    private boolean bindingForm;
    private boolean formDirty;
    private boolean wasUpdatingSubscription;

    private int activeTab = TAB_CREATE;
    private int selectedModel;
    private int selectedQuality;
    private int selectedComplexity;
    private boolean scheduleEnabled;
    private int selectedUnit;

    private int insetTop;
    private int insetBottom;
    private int insetLeft;
    private int insetRight;
    private boolean imeVisible;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable hideBannerRunnable = new Runnable() {
        @Override
        public void run() {
            hideBanner();
        }
    };

    // Root containers
    private LinearLayout mainShell;
    private View createTabView;
    private View galleryTabView;
    private View settingsTabView;
    private LinearLayout bottomNavShell;
    private LinearLayout bottomNavBar;
    private final LinearLayout[] navItems = new LinearLayout[3];
    private final ImageView[] navIcons = new ImageView[3];
    private final UiTheme.IconDrawable[] navDrawables = new UiTheme.IconDrawable[3];
    private final TextView[] navLabels = new TextView[3];
    private WallpaperViewerOverlay viewerOverlay;

    // Feedback banner
    private LinearLayout feedbackBanner;
    private ImageView feedbackIcon;
    private TextView feedbackText;

    // Create tab views
    private ScrollView createScroll;
    private LinearLayout createScrollBody;
    private SceneryHeroView heroView;
    private LinearLayout keyWarningCard;
    private EditText promptEdit;
    private PromptPanel promptPanel;
    private AlertDialog promptReview;
    private String draftKey, draftText;
    private TextView promptTitle;
    private TextView promptCountText;
    private TextView promptClearBtn;
    private UiTheme.FlowLayout modelFlow;
    private UiTheme.FlowLayout qualityFlow;
    private LinearLayout complexitySection;
    private UiTheme.FlowLayout complexityFlow;
    private UiTheme.ToggleSwitchView scheduleSwitch;
    private TextView scheduleNextPill;
    private EditText intervalEdit;
    private UiTheme.FlowLayout unitFlow;
    private LinearLayout createActionBar;
    private LinearLayout saveBtn;
    private TextView saveBtnText;
    private View unsavedDot;
    private LinearLayout generateBtn;
    private TextView generateBtnText;

    // Gallery tab views
    private LinearLayout galleryHeader;
    private TextView gallerySubtitle;
    private UiTheme.IconDrawable galleryAutoIconDrawable;
    private View galleryAutoStatusDot;
    private TextView galleryAutoSummaryText;
    private LinearLayout galleryEmptyView;
    private GridView galleryGrid;
    private GalleryAdapter galleryAdapter;
    private final List<Uri> galleryItems = new ArrayList<>();
    private AlertDialog setWallpaperDialog;
    private WallpaperDialogs.AutoRuleDialog autoRuleDialog;

    // Settings tab views
    private ModelPanel modelPanel;
    private TextView customImageLabel;
    private LinearLayout builtinOptions;
    private ScrollView settingsScroll;
    private LinearLayout settingsScrollBody;
    private TextView keyStatusPill;
    private EditText apiKeyEdit;
    private TextView testApiBtn;
    private TextView clearKeyBtn;
    private LinearLayout apiTestStatusBox;
    private ProgressBar apiTestProgress;
    private TextView apiTestStatusText;
    private int apiTestVisualState = -1;
    private TextView proxyStatusText;
    private ProgressBar proxyProgress;
    private TextView subStatusPill;
    private EditText subUrlEdit;
    private TextView updateSubBtn;
    private TextView clearSubBtn;
    private TextView currentNodePill;
    private LinearLayout nodeTestBox;
    private ProgressBar nodeTestProgress;
    private TextView nodeTestSummaryText;
    private TextView batchTestBtn;
    private int nodeTestVisualState = -1;
    private boolean hasProxyNodes;
    private LinearLayout nodeSearchRow;
    private EditText nodeFilterEdit;
    private ImageView nodeFilterClearBtn;
    private LinearLayout nodeListContainer;
    private final Map<Integer, TextView> nodeLatencyViews = new HashMap<>();
    private String nodeFilterQuery = "";

    private Object backCallbackObj;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureEdgeToEdge();

        engine = new Engine(this, new Runnable() {
            @Override
            public void run() {
                onEngineChange();
            }
        });

        buildContentView();
        uiReady = true;
        engine.setDiagnosticsListener(new Runnable() {
            @Override
            public void run() {
                onDiagnosticsChange();
            }
        });

        syncFormFromEngine();
        refreshDynamicState();
        updateSystemBarAppearance(false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (Intent.ACTION_APPLICATION_PREFERENCES.equals(intent.getAction())) {
            if (viewerOverlay.isShowing()) viewerOverlay.dismiss();
            selectTab(TAB_SETTINGS);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (engine != null) {
            engine.refresh();
        }
    }

    @Override
    protected void onDestroy() {
        uiReady = false;
        if (promptReview != null) promptReview.dismiss();
        if (modelPanel != null) modelPanel.close();
        mainHandler.removeCallbacks(hideBannerRunnable);
        unregisterViewerBackCallback();
        if (setWallpaperDialog != null && setWallpaperDialog.isShowing()) {
            setWallpaperDialog.dismiss();
        }
        setWallpaperDialog = null;
        if (autoRuleDialog != null && autoRuleDialog.isShowing()) {
            autoRuleDialog.dismiss();
        }
        autoRuleDialog = null;
        if (heroView != null) {
            heroView.stopShimmer();
        }
        if (apiKeyEdit != null) {
            apiKeyEdit.setText("");
        }
        if (subUrlEdit != null) {
            subUrlEdit.setText("");
        }
        if (engine != null) {
            engine.close();
        }
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (viewerOverlay != null && viewerOverlay.isShowing()) {
            viewerOverlay.dismiss();
            return;
        }
        super.onBackPressed();
    }

    private void configureEdgeToEdge() {
        Window window = getWindow();
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
        } else {
            View decor = window.getDecorView();
            decor.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        if (Build.VERSION.SDK_INT < 35) {
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
        }
    }

    private void updateSystemBarAppearance(final boolean lightBackground) {
        final View decor = getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            decor.post(new Runnable() {
                @Override
                public void run() {
                    WindowInsetsController controller = getWindow().getInsetsController();
                    if (controller == null) {
                        return;
                    }
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    controller.setSystemBarsAppearance(lightBackground ? mask : 0, mask);
                }
            });
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (lightBackground) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    private void registerViewerBackCallback() {
        if (Build.VERSION.SDK_INT >= 33 && backCallbackObj == null) {
            backCallbackObj = BackCompat.register(this, new Runnable() {
                @Override
                public void run() {
                    if (viewerOverlay != null && viewerOverlay.isShowing()) {
                        viewerOverlay.dismiss();
                    }
                }
            });
        }
    }

    private void unregisterViewerBackCallback() {
        if (Build.VERSION.SDK_INT >= 33 && backCallbackObj != null) {
            BackCompat.unregister(this, backCallbackObj);
            backCallbackObj = null;
        }
    }

    private void buildContentView() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(UiTheme.createCyberBackdropDrawable(this));

        mainShell = new LinearLayout(this);
        mainShell.setOrientation(LinearLayout.VERTICAL);

        FrameLayout tabHost = new FrameLayout(this);
        createTabView = buildCreateTab();
        galleryTabView = buildGalleryTab();
        settingsTabView = buildSettingsTab();

        tabHost.addView(createTabView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tabHost.addView(galleryTabView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tabHost.addView(settingsTabView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mainShell.addView(tabHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bottomNavShell = buildBottomNav();
        mainShell.addView(bottomNavShell, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(mainShell, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        feedbackBanner = buildFeedbackBanner();
        FrameLayout.LayoutParams bannerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bannerLp.gravity = Gravity.TOP;
        bannerLp.leftMargin = UiTheme.dp(this, 16);
        bannerLp.rightMargin = UiTheme.dp(this, 16);
        root.addView(feedbackBanner, bannerLp);

        viewerOverlay = new WallpaperViewerOverlay(this, new WallpaperViewerOverlay.Host() {
            @Override
            public void onLoadFull(Uri uri, ImageView target) {
                engine.load(uri, target, true);
            }

            @Override
            public void onSetWallpaper(Uri uri) {
                showSetWallpaperDialog(uri);
            }

            @Override
            public void onShareWallpaper(Uri uri) {
                engine.share(uri);
            }

            @Override
            public void onViewerVisibilityChanged(boolean visible) {
                updateSystemBarAppearance(false);
                if (visible) {
                    registerViewerBackCallback();
                } else {
                    unregisterViewerBackCallback();
                }
            }
        });
        root.addView(viewerOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                handleWindowInsets(insets);
                return insets;
            }
        });

        setContentView(root);
        selectTab(Intent.ACTION_APPLICATION_PREFERENCES.equals(getIntent().getAction()) ? TAB_SETTINGS : TAB_CREATE);
        root.requestApplyInsets();
    }

    private void handleWindowInsets(WindowInsets insets) {
        int imeBottom;
        boolean imeShown;
        if (Build.VERSION.SDK_INT >= 30) {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsets.Type.ime());
            insetTop = bars.top;
            insetBottom = bars.bottom;
            insetLeft = bars.left;
            insetRight = bars.right;
            imeBottom = ime.bottom;
            imeShown = insets.isVisible(WindowInsets.Type.ime());
        } else {
            insetTop = insets.getSystemWindowInsetTop();
            insetBottom = insets.getSystemWindowInsetBottom();
            insetLeft = insets.getSystemWindowInsetLeft();
            insetRight = insets.getSystemWindowInsetRight();
            imeShown = insetBottom > UiTheme.dp(this, 110);
            imeBottom = imeShown ? insetBottom : 0;
        }
        imeVisible = imeShown;

        mainShell.setPadding(insetLeft, 0, insetRight, imeVisible ? imeBottom : 0);
        bottomNavShell.setVisibility(imeVisible ? View.GONE : View.VISIBLE);
        bottomNavBar.setPadding(UiTheme.dp(this, 12), UiTheme.dp(this, 6),
                UiTheme.dp(this, 12), UiTheme.dp(this, 7) + insetBottom);

        int sidePad = UiTheme.dp(this, 14);
        createScrollBody.setPadding(sidePad, insetTop + UiTheme.dp(this, 8),
                sidePad, UiTheme.dp(this, 14));
        galleryHeader.setPadding(sidePad, insetTop + UiTheme.dp(this, 12),
                sidePad, UiTheme.dp(this, 8));
        settingsScrollBody.setPadding(sidePad, insetTop + UiTheme.dp(this, 12),
                sidePad, UiTheme.dp(this, 24));

        FrameLayout.LayoutParams bannerLp = (FrameLayout.LayoutParams) feedbackBanner.getLayoutParams();
        bannerLp.topMargin = insetTop + UiTheme.dp(this, 10);
        bannerLp.leftMargin = sidePad + insetLeft;
        bannerLp.rightMargin = sidePad + insetRight;
        feedbackBanner.setLayoutParams(bannerLp);

        viewerOverlay.applyInsets(insetTop, imeVisible ? 0 : insetBottom, insetLeft, insetRight);
    }

    // ==================== Bottom Navigation ====================

    private LinearLayout buildBottomNav() {
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);

        View topGlowLine = new View(this);
        topGlowLine.setBackground(UiTheme.createNeonHairlineDrawable());
        shell.addView(topGlowLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiTheme.dp(this, 1)));

        bottomNavBar = new LinearLayout(this);
        bottomNavBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomNavBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomNavBar.setBackgroundColor(UiTheme.BG_NAV);
        bottomNavBar.setElevation(UiTheme.dpf(this, 8));

        int[] icons = {UiTheme.ICON_CREATE, UiTheme.ICON_GALLERY, UiTheme.ICON_SETTINGS};
        String[] labels = {"创作", "画廊", "设置"};

        for (int i = 0; i < 3; i++) {
            final int tabIdx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);
            item.setFocusable(true);
            item.setPadding(UiTheme.dp(this, 8), UiTheme.dp(this, 6),
                    UiTheme.dp(this, 8), UiTheme.dp(this, 5));
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectTab(tabIdx);
                }
            });

            UiTheme.IconDrawable drawable = new UiTheme.IconDrawable(
                    icons[i], UiTheme.TEXT_MUTED, UiTheme.dp(this, 20));
            ImageView iconView = new ImageView(this);
            iconView.setImageDrawable(drawable);
            item.addView(iconView, new LinearLayout.LayoutParams(
                    UiTheme.dp(this, 20), UiTheme.dp(this, 20)));

            TextView labelView = new TextView(this);
            labelView.setText(labels[i]);
            labelView.setTextSize(11f);
            labelView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            LinearLayout.LayoutParams lblLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lblLp.topMargin = UiTheme.dp(this, 2);
            item.addView(labelView, lblLp);

            navItems[i] = item;
            navIcons[i] = iconView;
            navDrawables[i] = drawable;
            navLabels[i] = labelView;

            LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            itemLp.leftMargin = UiTheme.dp(this, 4);
            itemLp.rightMargin = UiTheme.dp(this, 4);
            bottomNavBar.addView(item, itemLp);
        }

        shell.addView(bottomNavBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return shell;
    }

    private void selectTab(int tab) {
        activeTab = tab;
        createTabView.setVisibility(tab == TAB_CREATE ? View.VISIBLE : View.GONE);
        galleryTabView.setVisibility(tab == TAB_GALLERY ? View.VISIBLE : View.GONE);
        settingsTabView.setVisibility(tab == TAB_SETTINGS ? View.VISIBLE : View.GONE);

        if (tab != TAB_CREATE) {
            hideKeyboard();
        }
        if (tab == TAB_GALLERY && engine != null) {
            engine.refresh();
        }

        for (int i = 0; i < 3; i++) {
            boolean selected = (i == tab);
            navDrawables[i].setColor(selected ? UiTheme.NEON_CYAN : UiTheme.TEXT_MUTED);
            navIcons[i].invalidate();
            navLabels[i].setTextColor(selected ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_MUTED);
            navLabels[i].setTypeface(Typeface.create("sans-serif-medium",
                    selected ? Typeface.BOLD : Typeface.NORMAL));
            if (selected) {
                navItems[i].setBackground(UiTheme.jellyNavActive(this, 14f));
            } else {
                navItems[i].setBackground(UiTheme.rippleRounded(
                        Color.TRANSPARENT, UiTheme.CYAN_RIPPLE, UiTheme.dpf(this, 14)));
            }
        }
    }

    // ==================== Tab 1: Create & Schedule ====================

    private View buildCreateTab() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        createScroll = new ScrollView(this);
        createScroll.setFillViewport(true);
        createScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        createScroll.setVerticalScrollBarEnabled(false);

        createScrollBody = new LinearLayout(this);
        createScrollBody.setOrientation(LinearLayout.VERTICAL);

        // 1. Compact Cyber-Anime Interactive Canvas Hero (brand + resolution + live status + next run)
        heroView = new SceneryHeroView(this);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiTheme.dp(this, 144));
        heroLp.bottomMargin = UiTheme.dp(this, 10);
        createScrollBody.addView(heroView, heroLp);

        // 2. Slim API Key warning bar (only visible when !hasKey)
        keyWarningCard = new LinearLayout(this);
        keyWarningCard.setOrientation(LinearLayout.HORIZONTAL);
        keyWarningCard.setGravity(Gravity.CENTER_VERTICAL);
        keyWarningCard.setBackground(UiTheme.roundedStroke(
                UiTheme.WARN_BG, UiTheme.WARN_BORDER, UiTheme.dp(this, 1), UiTheme.dpf(this, 14)));
        keyWarningCard.setPadding(UiTheme.dp(this, 12), UiTheme.dp(this, 8),
                UiTheme.dp(this, 10), UiTheme.dp(this, 8));
        keyWarningCard.setVisibility(View.GONE);

        ImageView warnIcon = new ImageView(this);
        warnIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_ALERT, UiTheme.WARN_TEXT, UiTheme.dp(this, 16)));
        LinearLayout.LayoutParams wIconLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 16), UiTheme.dp(this, 16));
        wIconLp.rightMargin = UiTheme.dp(this, 8);
        keyWarningCard.addView(warnIcon, wIconLp);

        TextView warnText = new TextView(this);
        warnText.setText("请在设置中配置所需模型和密钥");
        warnText.setTextColor(UiTheme.WARN_TEXT);
        warnText.setTextSize(12f);
        keyWarningCard.addView(warnText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView goSettingsBtn = new TextView(this);
        goSettingsBtn.setText("去设置");
        goSettingsBtn.setTextColor(UiTheme.TEXT_ON_JELLY);
        goSettingsBtn.setTextSize(11.5f);
        goSettingsBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        goSettingsBtn.setPadding(UiTheme.dp(this, 10), UiTheme.dp(this, 4),
                UiTheme.dp(this, 10), UiTheme.dp(this, 4));
        goSettingsBtn.setBackground(UiTheme.jellyPink(this, 999f));
        goSettingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(TAB_SETTINGS);
            }
        });
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        goLp.leftMargin = UiTheme.dp(this, 8);
        keyWarningCard.addView(goSettingsBtn, goLp);
        addCardWithGap(createScrollBody, keyWarningCard, 10);

        // 3. Prompt Input Card (first-screen priority, right under Hero!)
        LinearLayout promptCard = createGlassCard(UiTheme.NEON_CYAN);
        LinearLayout promptHeader = new LinearLayout(this);
        promptHeader.setOrientation(LinearLayout.HORIZONTAL);
        promptHeader.setGravity(Gravity.CENTER_VERTICAL);

        promptTitle = createSectionTitle("提示词");
        promptHeader.addView(promptTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        promptCountText = new TextView(this);
        promptCountText.setText("0 字");
        promptCountText.setTextColor(UiTheme.TEXT_MUTED);
        promptCountText.setTextSize(11.5f);
        promptHeader.addView(promptCountText);

        promptClearBtn = new TextView(this);
        promptClearBtn.setText("清空");
        promptClearBtn.setTextColor(UiTheme.NEON_PINK);
        promptClearBtn.setTextSize(12f);
        promptClearBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        promptClearBtn.setPadding(UiTheme.dp(this, 10), UiTheme.dp(this, 2), 0, UiTheme.dp(this, 2));
        promptClearBtn.setVisibility(View.GONE);
        promptClearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                promptEdit.setText("");
            }
        });
        promptHeader.addView(promptClearBtn);
        promptCard.addView(promptHeader);

        promptEdit = new EditText(this);
        promptEdit.setHint("描述主体、赛博光影、氛围与构图，支持多行输入...");
        promptEdit.setTextSize(14f);
        promptEdit.setLineSpacing(UiTheme.dpf(this, 3.5f), 1.0f);
        promptEdit.setGravity(Gravity.TOP | Gravity.START);
        promptEdit.setMinLines(3);
        promptEdit.setMaxLines(6);
        promptEdit.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        UiTheme.styleDarkInput(promptEdit, this, 13f);
        promptEdit.setPadding(UiTheme.dp(this, 12), UiTheme.dp(this, 10),
                UiTheme.dp(this, 12), UiTheme.dp(this, 10));
        promptEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                int len = s != null ? s.length() : 0;
                promptCountText.setText(len + " 字");
                promptClearBtn.setVisibility(len > 0 ? View.VISIBLE : View.GONE);
                if (!bindingForm) {
                    markFormDirty();
                }
            }
        });
        promptPanel = new PromptPanel(this, engine, promptEdit, () -> {
            updatePromptMode();
            markFormDirty();
        });
        promptCard.addView(promptPanel);

        addCardWithGap(createScrollBody, promptCard, 10);

        // 4. Generation Parameters Card (Model + Dynamic Quality + Dynamic Complexity)
        LinearLayout paramCard = createGlassCard(UiTheme.NEON_VIOLET);

        customImageLabel = createFieldLabel("", 0);
        customImageLabel.setOnClickListener(v -> selectTab(TAB_SETTINGS));
        paramCard.addView(customImageLabel);
        builtinOptions = new LinearLayout(this);
        builtinOptions.setOrientation(LinearLayout.VERTICAL);
        paramCard.addView(builtinOptions);
        builtinOptions.addView(createFieldLabel("模型", 0));
        modelFlow = new UiTheme.FlowLayout(this, UiTheme.dp(this, 8), UiTheme.dp(this, 8));
        builtinOptions.addView(modelFlow, topMarginParams(7));

        builtinOptions.addView(createFieldLabel("画质", 11));
        qualityFlow = new UiTheme.FlowLayout(this, UiTheme.dp(this, 8), UiTheme.dp(this, 8));
        builtinOptions.addView(qualityFlow, topMarginParams(7));

        complexitySection = new LinearLayout(this);
        complexitySection.setOrientation(LinearLayout.VERTICAL);
        complexitySection.addView(createFieldLabel("复杂度 · 生成前的规划程度", 11));
        complexityFlow = new UiTheme.FlowLayout(this, UiTheme.dp(this, 8), UiTheme.dp(this, 8));
        complexitySection.addView(complexityFlow, topMarginParams(7));
        builtinOptions.addView(complexitySection);

        addCardWithGap(createScrollBody, paramCard, 10);

        // 5. Schedule Card (Toggle + 1-999 Interval + Hour/Day/Week/Month + Cost Notice)
        LinearLayout scheduleCard = createGlassCard(UiTheme.NEON_PINK);

        LinearLayout schedHeader = new LinearLayout(this);
        schedHeader.setOrientation(LinearLayout.HORIZONTAL);
        schedHeader.setGravity(Gravity.CENTER_VERTICAL);

        ImageView schedIcon = new ImageView(this);
        schedIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_CLOCK, UiTheme.NEON_PINK, UiTheme.dp(this, 17)));
        LinearLayout.LayoutParams siLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 17), UiTheme.dp(this, 17));
        siLp.rightMargin = UiTheme.dp(this, 7);
        schedHeader.addView(schedIcon, siLp);

        TextView schedTitle = createSectionTitle("定时生成");
        schedHeader.addView(schedTitle);

        LinearLayout nextPillWrap = new LinearLayout(this);
        nextPillWrap.setOrientation(LinearLayout.HORIZONTAL);
        nextPillWrap.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        nextPillWrap.setPadding(UiTheme.dp(this, 8), 0, UiTheme.dp(this, 8), 0);

        scheduleNextPill = createStatusPill("未开启", UiTheme.TEXT_SECONDARY, UiTheme.BG_SOFT);
        scheduleNextPill.setSingleLine(true);
        scheduleNextPill.setEllipsize(TextUtils.TruncateAt.END);
        nextPillWrap.addView(scheduleNextPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        schedHeader.addView(nextPillWrap, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        scheduleSwitch = new UiTheme.ToggleSwitchView(this);
        scheduleSwitch.setOnCheckedChangeListener(new UiTheme.ToggleSwitchView.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(boolean checked) {
                scheduleEnabled = checked;
                if (!bindingForm) {
                    markFormDirty();
                }
            }
        });
        schedHeader.addView(scheduleSwitch);
        scheduleCard.addView(schedHeader);

        // Interval number + Unit selector
        LinearLayout intervalRow = new LinearLayout(this);
        intervalRow.setOrientation(LinearLayout.HORIZONTAL);
        intervalRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView everyText = new TextView(this);
        everyText.setText("每隔");
        everyText.setTextColor(UiTheme.TEXT_SECONDARY);
        everyText.setTextSize(13.5f);
        intervalRow.addView(everyText);

        intervalEdit = new EditText(this);
        intervalEdit.setInputType(InputType.TYPE_CLASS_NUMBER);
        intervalEdit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});
        intervalEdit.setGravity(Gravity.CENTER);
        intervalEdit.setSingleLine(true);
        intervalEdit.setHint("1-999");
        intervalEdit.setTextSize(14.5f);
        intervalEdit.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        UiTheme.styleDarkInput(intervalEdit, this, 11f);
        intervalEdit.setPadding(UiTheme.dp(this, 8), UiTheme.dp(this, 6),
                UiTheme.dp(this, 8), UiTheme.dp(this, 6));
        intervalEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!bindingForm) {
                    markFormDirty();
                }
            }
        });
        LinearLayout.LayoutParams intEditLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 64), ViewGroup.LayoutParams.WRAP_CONTENT);
        intEditLp.leftMargin = UiTheme.dp(this, 6);
        intEditLp.rightMargin = UiTheme.dp(this, 8);
        intervalRow.addView(intervalEdit, intEditLp);

        unitFlow = new UiTheme.FlowLayout(this, UiTheme.dp(this, 6), UiTheme.dp(this, 6));
        intervalRow.addView(unitFlow, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        scheduleCard.addView(intervalRow, topMarginParams(11));

        // Concise cost & trigger note
        LinearLayout costBox = new LinearLayout(this);
        costBox.setOrientation(LinearLayout.HORIZONTAL);
        costBox.setGravity(Gravity.CENTER_VERTICAL);
        costBox.setBackground(UiTheme.roundedStroke(
                UiTheme.WARN_BG, UiTheme.WARN_BORDER, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
        costBox.setPadding(UiTheme.dp(this, 10), UiTheme.dp(this, 7),
                UiTheme.dp(this, 10), UiTheme.dp(this, 7));

        ImageView costIcon = new ImageView(this);
        costIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_ALERT, UiTheme.WARN_TEXT, UiTheme.dp(this, 14)));
        LinearLayout.LayoutParams ciLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 14), UiTheme.dp(this, 14));
        ciLp.rightMargin = UiTheme.dp(this, 6);
        costBox.addView(costIcon, ciLp);

        TextView costText = new TextView(this);
        costText.setText("满一个周期首次生成。每次生成一张，按 API 用量计费。");
        costText.setTextColor(UiTheme.WARN_TEXT);
        costText.setTextSize(11.5f);
        costBox.addView(costText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        scheduleCard.addView(costBox, topMarginParams(10));

        addCardWithGap(createScrollBody, scheduleCard, 4);

        createScroll.addView(createScrollBody);
        container.addView(createScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 6. Docked Create Action Bar (always reachable on Screen 1 & while typing)
        View topHairline = new View(this);
        topHairline.setBackground(UiTheme.createNeonHairlineDrawable());
        container.addView(topHairline, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiTheme.dp(this, 1)));

        createActionBar = new LinearLayout(this);
        createActionBar.setOrientation(LinearLayout.HORIZONTAL);
        createActionBar.setGravity(Gravity.CENTER_VERTICAL);
        createActionBar.setBackgroundColor(UiTheme.BG_NAV);
        createActionBar.setPadding(UiTheme.dp(this, 14), UiTheme.dp(this, 9),
                UiTheme.dp(this, 14), UiTheme.dp(this, 9));

        saveBtn = new LinearLayout(this);
        saveBtn.setOrientation(LinearLayout.HORIZONTAL);
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setClickable(true);
        saveBtn.setFocusable(true);
        saveBtn.setBackground(UiTheme.jellyGlass(this, 15f, 0x882DF2FF));
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                if (saveFormInternal(true)) {
                    refreshDynamicState();
                }
            }
        });

        ImageView saveIcon = new ImageView(this);
        saveIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_SAVE, UiTheme.NEON_CYAN, UiTheme.dp(this, 16)));
        LinearLayout.LayoutParams svIconLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 16), UiTheme.dp(this, 16));
        svIconLp.rightMargin = UiTheme.dp(this, 6);
        saveBtn.addView(saveIcon, svIconLp);

        saveBtnText = new TextView(this);
        saveBtnText.setText("保存");
        saveBtnText.setTextColor(UiTheme.TEXT_PRIMARY);
        saveBtnText.setTextSize(14.5f);
        saveBtnText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        saveBtn.addView(saveBtnText);

        unsavedDot = new View(this);
        unsavedDot.setBackground(UiTheme.rounded(UiTheme.NEON_PINK, UiTheme.dpf(this, 999)));
        unsavedDot.setVisibility(View.GONE);
        LinearLayout.LayoutParams uDotLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 7), UiTheme.dp(this, 7));
        uDotLp.leftMargin = UiTheme.dp(this, 6);
        saveBtn.addView(unsavedDot, uDotLp);

        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(0, UiTheme.dp(this, 45), 1f);
        saveLp.rightMargin = UiTheme.dp(this, 10);
        createActionBar.addView(saveBtn, saveLp);

        generateBtn = new LinearLayout(this);
        generateBtn.setOrientation(LinearLayout.HORIZONTAL);
        generateBtn.setGravity(Gravity.CENTER);
        generateBtn.setClickable(true);
        generateBtn.setFocusable(true);
        generateBtn.setBackground(UiTheme.jellyPrimary(this, 15f));
        generateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                handleGenerateNow();
            }
        });

        ImageView sparkIcon = new ImageView(this);
        sparkIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_SPARK, UiTheme.TEXT_ON_JELLY, UiTheme.dp(this, 17)));
        LinearLayout.LayoutParams spIconLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 17), UiTheme.dp(this, 17));
        spIconLp.rightMargin = UiTheme.dp(this, 6);
        generateBtn.addView(sparkIcon, spIconLp);

        generateBtnText = new TextView(this);
        generateBtnText.setText("立即生成");
        generateBtnText.setTextColor(UiTheme.TEXT_ON_JELLY);
        generateBtnText.setTextSize(15f);
        generateBtnText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        generateBtnText.setShadowLayer(UiTheme.dpf(this, 4), 0f, UiTheme.dpf(this, 1), 0x66120828);
        generateBtn.addView(generateBtnText);

        createActionBar.addView(generateBtn, new LinearLayout.LayoutParams(0, UiTheme.dp(this, 45), 1.45f));

        container.addView(createActionBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return container;
    }

    // ==================== Tab 2: Local Wallpaper Gallery ====================

    private View buildGalleryTab() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        galleryHeader = new LinearLayout(this);
        galleryHeader.setOrientation(LinearLayout.HORIZONTAL);
        galleryHeader.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText("画廊");
        title.setTextColor(UiTheme.TEXT_PRIMARY);
        title.setTextSize(20f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleCol.addView(title);

        gallerySubtitle = new TextView(this);
        gallerySubtitle.setText(SAVE_DIR_LABEL);
        gallerySubtitle.setTextColor(UiTheme.TEXT_MUTED);
        gallerySubtitle.setTextSize(12f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = UiTheme.dp(this, 2);
        titleCol.addView(gallerySubtitle, subLp);

        galleryHeader.addView(titleCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout refreshBtn = new LinearLayout(this);
        refreshBtn.setOrientation(LinearLayout.HORIZONTAL);
        refreshBtn.setGravity(Gravity.CENTER_VERTICAL);
        refreshBtn.setClickable(true);
        refreshBtn.setFocusable(true);
        refreshBtn.setPadding(UiTheme.dp(this, 12), UiTheme.dp(this, 7),
                UiTheme.dp(this, 13), UiTheme.dp(this, 7));
        refreshBtn.setBackground(UiTheme.jellyGlass(this, 999f, 0x802DF2FF));
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                engine.refresh();
                showFeedback("正在刷新本地壁纸", false, false);
            }
        });

        ImageView refreshIcon = new ImageView(this);
        refreshIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_REFRESH, UiTheme.NEON_CYAN, UiTheme.dp(this, 14)));
        LinearLayout.LayoutParams rIconLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 14), UiTheme.dp(this, 14));
        rIconLp.rightMargin = UiTheme.dp(this, 5);
        refreshBtn.addView(refreshIcon, rIconLp);

        TextView refreshText = new TextView(this);
        refreshText.setText("刷新");
        refreshText.setTextColor(UiTheme.TEXT_PRIMARY);
        refreshText.setTextSize(12.5f);
        refreshText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        refreshBtn.addView(refreshText);

        galleryHeader.addView(refreshBtn);
        container.addView(galleryHeader, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Compact glass entry bar for Auto-Wallpaper rules (accessible even when gallery is empty)
        LinearLayout autoCard = new LinearLayout(this);
        autoCard.setOrientation(LinearLayout.VERTICAL);
        autoCard.setClickable(true);
        autoCard.setFocusable(true);
        autoCard.setBackground(UiTheme.wrapRipple(
                UiTheme.createGlassCard(this, 14f, UiTheme.NEON_VIOLET),
                UiTheme.CYAN_RIPPLE,
                UiTheme.dpf(this, 14)));
        autoCard.setPadding(UiTheme.dp(this, 12), UiTheme.dp(this, 8),
                UiTheme.dp(this, 10), UiTheme.dp(this, 8));
        autoCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAutoWallpaperDialog();
            }
        });

        LinearLayout autoTopRow = new LinearLayout(this);
        autoTopRow.setOrientation(LinearLayout.HORIZONTAL);
        autoTopRow.setGravity(Gravity.CENTER_VERTICAL);

        galleryAutoIconDrawable = new UiTheme.IconDrawable(
                UiTheme.ICON_WALLPAPER, UiTheme.TEXT_MUTED, UiTheme.dp(this, 15));
        ImageView autoIcon = new ImageView(this);
        autoIcon.setImageDrawable(galleryAutoIconDrawable);
        LinearLayout.LayoutParams aIconLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 15), UiTheme.dp(this, 15));
        aIconLp.rightMargin = UiTheme.dp(this, 6);
        autoTopRow.addView(autoIcon, aIconLp);

        TextView autoTitle = new TextView(this);
        autoTitle.setText("自动更换");
        autoTitle.setTextColor(UiTheme.TEXT_PRIMARY);
        autoTitle.setTextSize(13.5f);
        autoTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        autoTopRow.addView(autoTitle);

        galleryAutoStatusDot = new View(this);
        galleryAutoStatusDot.setBackground(UiTheme.rounded(UiTheme.TEXT_MUTED, UiTheme.dpf(this, 999)));
        LinearLayout.LayoutParams aDotLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 6), UiTheme.dp(this, 6));
        aDotLp.leftMargin = UiTheme.dp(this, 6);
        autoTopRow.addView(galleryAutoStatusDot, aDotLp);

        View autoSpacer = new View(this);
        autoTopRow.addView(autoSpacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView autoActionTv = new TextView(this);
        autoActionTv.setText("规则");
        autoActionTv.setTextColor(UiTheme.NEON_CYAN);
        autoActionTv.setTextSize(11.5f);
        autoActionTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        autoTopRow.addView(autoActionTv);

        ImageView autoChevron = new ImageView(this);
        autoChevron.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_CHEVRON_RIGHT, UiTheme.NEON_CYAN, UiTheme.dp(this, 13)));
        LinearLayout.LayoutParams aChLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 13), UiTheme.dp(this, 13));
        aChLp.leftMargin = UiTheme.dp(this, 2);
        autoTopRow.addView(autoChevron, aChLp);
        autoCard.addView(autoTopRow);

        galleryAutoSummaryText = new TextView(this);
        galleryAutoSummaryText.setText("未开启");
        galleryAutoSummaryText.setTextColor(UiTheme.TEXT_SECONDARY);
        galleryAutoSummaryText.setTextSize(11.5f);
        galleryAutoSummaryText.setMaxLines(2);
        galleryAutoSummaryText.setEllipsize(TextUtils.TruncateAt.END);
        galleryAutoSummaryText.setLineSpacing(UiTheme.dpf(this, 1.5f), 1.0f);
        LinearLayout.LayoutParams aSumLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aSumLp.topMargin = UiTheme.dp(this, 3);
        autoCard.addView(galleryAutoSummaryText, aSumLp);

        LinearLayout.LayoutParams autoCardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        autoCardLp.leftMargin = UiTheme.dp(this, 14);
        autoCardLp.rightMargin = UiTheme.dp(this, 14);
        autoCardLp.bottomMargin = UiTheme.dp(this, 6);
        container.addView(autoCard, autoCardLp);

        FrameLayout contentFrame = new FrameLayout(this);

        galleryGrid = new GridView(this);
        int screenWidthDp = getResources().getConfiguration().screenWidthDp;
        galleryGrid.setNumColumns(screenWidthDp >= 600 ? 3 : 2);
        galleryGrid.setHorizontalSpacing(UiTheme.dp(this, 10));
        galleryGrid.setVerticalSpacing(UiTheme.dp(this, 10));
        galleryGrid.setClipToPadding(false);
        galleryGrid.setPadding(UiTheme.dp(this, 14), UiTheme.dp(this, 4),
                UiTheme.dp(this, 14), UiTheme.dp(this, 18));
        galleryGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        galleryGrid.setSelector(android.R.color.transparent);
        galleryAdapter = new GalleryAdapter();
        galleryGrid.setAdapter(galleryAdapter);
        galleryGrid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < galleryItems.size()) {
                    viewerOverlay.show(galleryItems, position);
                }
            }
        });
        contentFrame.addView(galleryGrid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Empty gallery state
        galleryEmptyView = new LinearLayout(this);
        galleryEmptyView.setOrientation(LinearLayout.VERTICAL);
        galleryEmptyView.setGravity(Gravity.CENTER);
        galleryEmptyView.setPadding(UiTheme.dp(this, 32), UiTheme.dp(this, 32),
                UiTheme.dp(this, 32), UiTheme.dp(this, 48));

        FrameLayout emptyBadge = new FrameLayout(this);
        emptyBadge.setBackground(UiTheme.jellyGlass(this, 999f, 0x88FF4FD8));
        ImageView emptyIcon = new ImageView(this);
        emptyIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_EMPTY_FRAME, UiTheme.NEON_CYAN, UiTheme.dp(this, 32)));
        FrameLayout.LayoutParams eiLp = new FrameLayout.LayoutParams(
                UiTheme.dp(this, 32), UiTheme.dp(this, 32));
        eiLp.gravity = Gravity.CENTER;
        emptyBadge.addView(emptyIcon, eiLp);
        galleryEmptyView.addView(emptyBadge, new LinearLayout.LayoutParams(
                UiTheme.dp(this, 68), UiTheme.dp(this, 68)));

        TextView emptyTitle = new TextView(this);
        emptyTitle.setText("暂无本地壁纸");
        emptyTitle.setTextColor(UiTheme.TEXT_PRIMARY);
        emptyTitle.setTextSize(15.5f);
        emptyTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        etLp.topMargin = UiTheme.dp(this, 14);
        galleryEmptyView.addView(emptyTitle, etLp);

        TextView emptyDesc = new TextView(this);
        emptyDesc.setText("自动保存至 " + SAVE_DIR_LABEL);
        emptyDesc.setTextColor(UiTheme.TEXT_MUTED);
        emptyDesc.setTextSize(12.5f);
        emptyDesc.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams edLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        edLp.topMargin = UiTheme.dp(this, 5);
        galleryEmptyView.addView(emptyDesc, edLp);

        TextView goCreateBtn = new TextView(this);
        goCreateBtn.setText("前往创作");
        goCreateBtn.setTextColor(UiTheme.TEXT_ON_JELLY);
        goCreateBtn.setTextSize(14f);
        goCreateBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        goCreateBtn.setShadowLayer(UiTheme.dpf(this, 4), 0f, UiTheme.dpf(this, 1), 0x66120828);
        goCreateBtn.setPadding(UiTheme.dp(this, 24), UiTheme.dp(this, 10),
                UiTheme.dp(this, 24), UiTheme.dp(this, 10));
        goCreateBtn.setBackground(UiTheme.jellyPrimary(this, 999f));
        goCreateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectTab(TAB_CREATE);
            }
        });
        LinearLayout.LayoutParams gcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gcLp.topMargin = UiTheme.dp(this, 16);
        galleryEmptyView.addView(goCreateBtn, gcLp);

        contentFrame.addView(galleryEmptyView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        container.addView(contentFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return container;
    }

    // ==================== Tab 3: Settings (API Key & Clash Proxy) ====================

    private View buildSettingsTab() {
        settingsScroll = new ScrollView(this);
        settingsScroll.setFillViewport(true);
        settingsScroll.setVerticalScrollBarEnabled(false);

        settingsScrollBody = new LinearLayout(this);
        settingsScrollBody.setOrientation(LinearLayout.VERTICAL);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView pageTitle = new TextView(this);
        pageTitle.setText("设置");
        pageTitle.setTextColor(UiTheme.TEXT_PRIMARY);
        pageTitle.setTextSize(20f);
        pageTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        headerRow.addView(pageTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView scopeHint = createStatusPill("仅作用于本应用", UiTheme.NEON_CYAN, UiTheme.CYAN_SOFT);
        headerRow.addView(scopeHint);

        LinearLayout.LayoutParams hdrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hdrLp.bottomMargin = UiTheme.dp(this, 12);
        settingsScrollBody.addView(headerRow, hdrLp);

        modelPanel = new ModelPanel(this, engine, () -> {
            draftText = draftKey = null;
            refreshDynamicState();
        });
        addCardWithGap(settingsScrollBody, modelPanel, 0);

        // Card 1: OpenAI API Key
        LinearLayout keyCard = createGlassCard(UiTheme.NEON_CYAN);
        LinearLayout keyHeader = new LinearLayout(this);
        keyHeader.setOrientation(LinearLayout.HORIZONTAL);
        keyHeader.setGravity(Gravity.CENTER_VERTICAL);

        ImageView keyIcon = new ImageView(this);
        keyIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_KEY, UiTheme.NEON_CYAN, UiTheme.dp(this, 17)));
        LinearLayout.LayoutParams kiLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 17), UiTheme.dp(this, 17));
        kiLp.rightMargin = UiTheme.dp(this, 7);
        keyHeader.addView(keyIcon, kiLp);

        TextView keyTitle = createSectionTitle("OpenAI API Key");
        keyHeader.addView(keyTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        keyStatusPill = createStatusPill("未设置", UiTheme.TEXT_MUTED, UiTheme.BG_SOFT);
        keyHeader.addView(keyStatusPill);
        keyCard.addView(keyHeader);

        TextView keyNote = new TextView(this);
        keyNote.setText("密钥在本机加密。输入新密钥并保存即可替换。");
        keyNote.setTextColor(UiTheme.TEXT_MUTED);
        keyNote.setTextSize(12f);
        keyCard.addView(keyNote, topMarginParams(6));

        apiKeyEdit = new EditText(this);
        apiKeyEdit.setSingleLine(true);
        apiKeyEdit.setSaveEnabled(false);
        apiKeyEdit.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        apiKeyEdit.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        apiKeyEdit.setHint("输入 OpenAI API Key");
        apiKeyEdit.setTextSize(13.5f);
        UiTheme.styleDarkInput(apiKeyEdit, this, 12f);
        apiKeyEdit.setPadding(UiTheme.dp(this, 12), UiTheme.dp(this, 10),
                UiTheme.dp(this, 12), UiTheme.dp(this, 10));
        apiKeyEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence v, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence v, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable v) {
                if (uiReady) engine.invalidateApiTest();
            }
        });
        keyCard.addView(apiKeyEdit, topMarginParams(10));

        LinearLayout keyBtnRow = new LinearLayout(this);
        keyBtnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView saveKeyBtn = createJellyButton("保存密钥", true);
        saveKeyBtn.setTextSize(13f);
        saveKeyBtn.setSingleLine(true);
        saveKeyBtn.setEllipsize(TextUtils.TruncateAt.END);
        saveKeyBtn.setPadding(UiTheme.dp(this, 4), 0, UiTheme.dp(this, 4), 0);
        saveKeyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                handleSaveKey();
            }
        });
        LinearLayout.LayoutParams skLp = new LinearLayout.LayoutParams(0, UiTheme.dp(this, 42), 1f);
        skLp.rightMargin = UiTheme.dp(this, 8);
        keyBtnRow.addView(saveKeyBtn, skLp);

        testApiBtn = new TextView(this);
        testApiBtn.setText("测试连接");
        testApiBtn.setTextColor(UiTheme.TEXT_PRIMARY);
        testApiBtn.setTextSize(13f);
        testApiBtn.setSingleLine(true);
        testApiBtn.setEllipsize(TextUtils.TruncateAt.END);
        testApiBtn.setGravity(Gravity.CENTER);
        testApiBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        testApiBtn.setPadding(UiTheme.dp(this, 4), 0, UiTheme.dp(this, 4), 0);
        testApiBtn.setBackground(UiTheme.jellyGlass(this, 13f, 0x882DF2FF));
        testApiBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                handleTestApi();
            }
        });
        LinearLayout.LayoutParams taLp = new LinearLayout.LayoutParams(0, UiTheme.dp(this, 42), 1f);
        taLp.rightMargin = UiTheme.dp(this, 8);
        keyBtnRow.addView(testApiBtn, taLp);

        clearKeyBtn = createDangerJellyButton("清除密钥");
        clearKeyBtn.setTextSize(13f);
        clearKeyBtn.setSingleLine(true);
        clearKeyBtn.setEllipsize(TextUtils.TruncateAt.END);
        clearKeyBtn.setPadding(UiTheme.dp(this, 4), 0, UiTheme.dp(this, 4), 0);
        clearKeyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                confirmClearKey();
            }
        });
        keyBtnRow.addView(clearKeyBtn, new LinearLayout.LayoutParams(0, UiTheme.dp(this, 42), 1f));
        keyCard.addView(keyBtnRow, topMarginParams(10));

        // Inline API connection test status
        apiTestStatusBox = new LinearLayout(this);
        apiTestStatusBox.setOrientation(LinearLayout.HORIZONTAL);
        apiTestStatusBox.setGravity(Gravity.CENTER_VERTICAL);
        apiTestStatusBox.setBackground(UiTheme.roundedStroke(
                UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
        apiTestStatusBox.setPadding(UiTheme.dp(this, 11), UiTheme.dp(this, 8),
                UiTheme.dp(this, 11), UiTheme.dp(this, 8));

        apiTestProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        apiTestProgress.setIndeterminateTintList(ColorStateList.valueOf(UiTheme.NEON_CYAN));
        apiTestProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams atpLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 15), UiTheme.dp(this, 15));
        atpLp.rightMargin = UiTheme.dp(this, 8);
        apiTestStatusBox.addView(apiTestProgress, atpLp);

        apiTestStatusText = new TextView(this);
        apiTestStatusText.setText("使用当前输入或已保存密钥测试连接，不保存、不生图");
        apiTestStatusText.setTextColor(UiTheme.TEXT_SECONDARY);
        apiTestStatusText.setTextSize(12f);
        apiTestStatusText.setLineSpacing(UiTheme.dpf(this, 2.5f), 1.0f);
        apiTestStatusBox.addView(apiTestStatusText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        keyCard.addView(apiTestStatusBox, topMarginParams(9));

        addCardWithGap(settingsScrollBody, keyCard, 12);

        // Card 2: Clash HTTPS Proxy Subscription & Nodes
        LinearLayout proxyCard = createGlassCard(UiTheme.NEON_PINK);
        LinearLayout proxyHeader = new LinearLayout(this);
        proxyHeader.setOrientation(LinearLayout.HORIZONTAL);
        proxyHeader.setGravity(Gravity.CENTER_VERTICAL);

        ImageView globeIcon = new ImageView(this);
        globeIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_GLOBE, UiTheme.NEON_PINK, UiTheme.dp(this, 17)));
        LinearLayout.LayoutParams giLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 17), UiTheme.dp(this, 17));
        giLp.rightMargin = UiTheme.dp(this, 7);
        proxyHeader.addView(globeIcon, giLp);

        TextView proxyTitle = createSectionTitle("Clash 代理");
        proxyHeader.addView(proxyTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        subStatusPill = createStatusPill("未配置", UiTheme.TEXT_MUTED, UiTheme.BG_SOFT);
        proxyHeader.addView(subStatusPill);
        proxyCard.addView(proxyHeader);

        // Live proxy status strip
        LinearLayout proxyStatusBox = new LinearLayout(this);
        proxyStatusBox.setOrientation(LinearLayout.HORIZONTAL);
        proxyStatusBox.setGravity(Gravity.CENTER_VERTICAL);
        proxyStatusBox.setBackground(UiTheme.roundedStroke(
                UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
        proxyStatusBox.setPadding(UiTheme.dp(this, 11), UiTheme.dp(this, 8),
                UiTheme.dp(this, 11), UiTheme.dp(this, 8));

        proxyProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        proxyProgress.setIndeterminateTintList(ColorStateList.valueOf(UiTheme.NEON_CYAN));
        proxyProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams ppLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 15), UiTheme.dp(this, 15));
        ppLp.rightMargin = UiTheme.dp(this, 8);
        proxyStatusBox.addView(proxyProgress, ppLp);

        proxyStatusText = new TextView(this);
        proxyStatusText.setText("—");
        proxyStatusText.setTextColor(UiTheme.TEXT_SECONDARY);
        proxyStatusText.setTextSize(12f);
        proxyStatusBox.addView(proxyStatusText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        proxyCard.addView(proxyStatusBox, topMarginParams(9));

        subUrlEdit = new EditText(this);
        subUrlEdit.setSingleLine(true);
        subUrlEdit.setSaveEnabled(false);
        subUrlEdit.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        subUrlEdit.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        subUrlEdit.setHint("输入 Clash HTTPS 订阅链接");
        subUrlEdit.setTextSize(13.5f);
        UiTheme.styleDarkInput(subUrlEdit, this, 12f);
        subUrlEdit.setPadding(UiTheme.dp(this, 12), UiTheme.dp(this, 10),
                UiTheme.dp(this, 12), UiTheme.dp(this, 10));
        proxyCard.addView(subUrlEdit, topMarginParams(10));

        LinearLayout subBtnRow = new LinearLayout(this);
        subBtnRow.setOrientation(LinearLayout.HORIZONTAL);

        updateSubBtn = createJellyButton("更新订阅", true);
        updateSubBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                handleUpdateSubscription();
            }
        });
        LinearLayout.LayoutParams usLp = new LinearLayout.LayoutParams(0, UiTheme.dp(this, 42), 1.25f);
        usLp.rightMargin = UiTheme.dp(this, 10);
        subBtnRow.addView(updateSubBtn, usLp);

        clearSubBtn = createDangerJellyButton("清除订阅");
        clearSubBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                confirmClearSubscription();
            }
        });
        subBtnRow.addView(clearSubBtn, new LinearLayout.LayoutParams(0, UiTheme.dp(this, 42), 1f));
        proxyCard.addView(subBtnRow, topMarginParams(10));

        proxyCard.addView(createDivider(UiTheme.dp(this, 14), UiTheme.dp(this, 12)));

        // Node selection section
        LinearLayout nodeHeader = new LinearLayout(this);
        nodeHeader.setOrientation(LinearLayout.HORIZONTAL);
        nodeHeader.setGravity(Gravity.CENTER_VERTICAL);

        TextView nodeLabel = createFieldLabel("节点选择", 0);
        nodeHeader.addView(nodeLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        currentNodePill = createStatusPill("直连", UiTheme.NEON_CYAN, UiTheme.CYAN_SOFT);
        currentNodePill.setMaxWidth(UiTheme.dp(this, 195));
        currentNodePill.setEllipsize(TextUtils.TruncateAt.END);
        currentNodePill.setSingleLine(true);
        nodeHeader.addView(currentNodePill);
        proxyCard.addView(nodeHeader);

        // Node search box (shown whenever proxy nodes exist)
        nodeSearchRow = new LinearLayout(this);
        nodeSearchRow.setOrientation(LinearLayout.HORIZONTAL);
        nodeSearchRow.setGravity(Gravity.CENTER_VERTICAL);
        nodeSearchRow.setBackground(UiTheme.roundedStroke(
                UiTheme.BG_INPUT, UiTheme.BORDER_GLASS, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
        nodeSearchRow.setPadding(UiTheme.dp(this, 10), UiTheme.dp(this, 2),
                UiTheme.dp(this, 8), UiTheme.dp(this, 2));
        nodeSearchRow.setVisibility(View.GONE);

        ImageView searchIcon = new ImageView(this);
        searchIcon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_SEARCH, UiTheme.NEON_CYAN, UiTheme.dp(this, 15)));
        LinearLayout.LayoutParams sIconLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 15), UiTheme.dp(this, 15));
        sIconLp.rightMargin = UiTheme.dp(this, 8);
        nodeSearchRow.addView(searchIcon, sIconLp);

        nodeFilterEdit = new EditText(this);
        nodeFilterEdit.setSingleLine(true);
        nodeFilterEdit.setBackground(null);
        nodeFilterEdit.setHint("搜索节点名称");
        nodeFilterEdit.setHintTextColor(UiTheme.TEXT_MUTED);
        nodeFilterEdit.setTextColor(UiTheme.TEXT_PRIMARY);
        nodeFilterEdit.setHighlightColor(UiTheme.CYAN_SOFT);
        nodeFilterEdit.setTextSize(13f);
        nodeFilterEdit.setPadding(0, UiTheme.dp(this, 7), 0, UiTheme.dp(this, 7));
        UiTheme.applyNeonCursor(nodeFilterEdit, this);
        nodeFilterEdit.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                nodeSearchRow.setBackground(UiTheme.roundedStroke(
                        hasFocus ? UiTheme.BG_INPUT_FOCUS : UiTheme.BG_INPUT,
                        hasFocus ? UiTheme.BORDER_STRONG : UiTheme.BORDER_GLASS,
                        UiTheme.dp(MainActivity.this, 1),
                        UiTheme.dpf(MainActivity.this, 11)));
            }
        });
        nodeFilterEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                nodeFilterQuery = s != null ? s.toString().trim() : "";
                nodeFilterClearBtn.setVisibility(TextUtils.isEmpty(nodeFilterQuery) ? View.GONE : View.VISIBLE);
                renderNodeList();
            }
        });
        nodeSearchRow.addView(nodeFilterEdit, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        nodeFilterClearBtn = new ImageView(this);
        nodeFilterClearBtn.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_CLOSE, UiTheme.TEXT_MUTED, UiTheme.dp(this, 14)));
        nodeFilterClearBtn.setPadding(UiTheme.dp(this, 6), UiTheme.dp(this, 6),
                UiTheme.dp(this, 4), UiTheme.dp(this, 6));
        nodeFilterClearBtn.setVisibility(View.GONE);
        nodeFilterClearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                nodeFilterEdit.setText("");
            }
        });
        nodeSearchRow.addView(nodeFilterClearBtn);
        proxyCard.addView(nodeSearchRow, topMarginParams(9));

        // Node latency test summary & batch action
        nodeTestBox = new LinearLayout(this);
        nodeTestBox.setOrientation(LinearLayout.HORIZONTAL);
        nodeTestBox.setGravity(Gravity.CENTER_VERTICAL);
        nodeTestBox.setBackground(UiTheme.roundedStroke(
                UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
        nodeTestBox.setPadding(UiTheme.dp(this, 10), UiTheme.dp(this, 7),
                UiTheme.dp(this, 8), UiTheme.dp(this, 7));

        nodeTestProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        nodeTestProgress.setIndeterminateTintList(ColorStateList.valueOf(UiTheme.NEON_CYAN));
        nodeTestProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams ntpLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 14), UiTheme.dp(this, 14));
        ntpLp.rightMargin = UiTheme.dp(this, 7);
        nodeTestBox.addView(nodeTestProgress, ntpLp);

        nodeTestSummaryText = new TextView(this);
        nodeTestSummaryText.setText("到 OpenAI 的 HTTPS 延迟，无需 Key");
        nodeTestSummaryText.setTextColor(UiTheme.TEXT_SECONDARY);
        nodeTestSummaryText.setTextSize(12f);
        nodeTestSummaryText.setLineSpacing(UiTheme.dpf(this, 2f), 1.0f);
        nodeTestBox.addView(nodeTestSummaryText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        batchTestBtn = new TextView(this);
        batchTestBtn.setText("全部测速");
        batchTestBtn.setTextColor(UiTheme.TEXT_PRIMARY);
        batchTestBtn.setTextSize(12f);
        batchTestBtn.setSingleLine(true);
        batchTestBtn.setGravity(Gravity.CENTER);
        batchTestBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        batchTestBtn.setPadding(UiTheme.dp(this, 11), UiTheme.dp(this, 6),
                UiTheme.dp(this, 11), UiTheme.dp(this, 6));
        batchTestBtn.setBackground(UiTheme.jellyGlass(this, 10f, 0x802DF2FF));
        batchTestBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                handleBatchNodeTest();
            }
        });
        LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btLp.leftMargin = UiTheme.dp(this, 8);
        nodeTestBox.addView(batchTestBtn, btLp);
        proxyCard.addView(nodeTestBox, topMarginParams(9));

        nodeListContainer = new LinearLayout(this);
        nodeListContainer.setOrientation(LinearLayout.VERTICAL);
        proxyCard.addView(nodeListContainer, topMarginParams(9));

        addCardWithGap(settingsScrollBody, proxyCard, 8);

        settingsScroll.addView(settingsScrollBody);
        return settingsScroll;
    }

    // ==================== Engine Sync & Actions ====================

    private void onEngineChange() {
        if (!uiReady || engine == null || isDestroyed() || isFinishing()) {
            return;
        }
        boolean nowUpdating = engine.updating();
        if (wasUpdatingSubscription && !nowUpdating) {
            wasUpdatingSubscription = false;
            String pStatus = safeText(engine.proxyStatus(), "订阅状态已更新");
            showFeedback(pStatus, engine.subscriptionFailed(), false);
        } else if (nowUpdating) {
            wasUpdatingSubscription = true;
        }

        if (!formDirty) {
            syncFormFromEngine();
        }
        refreshDynamicState();
    }

    private void onDiagnosticsChange() {
        if (!uiReady || engine == null || isDestroyed() || isFinishing()) {
            return;
        }
        refreshDiagnosticsUi();
    }

    private void syncFormFromEngine() {
        bindingForm = true;
        try {
            String savedPrompt = engine.prompt();
            promptEdit.setText(savedPrompt != null ? savedPrompt : "");
            promptEdit.setSelection(promptEdit.getText().length());
            promptPanel.bind(engine.creative());
            updatePromptMode();

            selectedModel = clampIndex(engine.model(), Engine.MODELS);
            String[] qualities = safeQualities(selectedModel);
            selectedQuality = clampIndex(engine.quality(), qualities);
            selectedComplexity = clampIndex(engine.complexity(), Engine.COMPLEXITIES);
            scheduleEnabled = engine.enabled();
            scheduleSwitch.setChecked(scheduleEnabled, false);

            int savedInterval = engine.interval();
            if (savedInterval < 1 || savedInterval > 999) {
                savedInterval = 1;
            }
            intervalEdit.setText(String.valueOf(savedInterval));
            selectedUnit = clampIndex(engine.unit(), Engine.UNITS);

            renderModelChips();
            renderQualityChips();
            renderComplexityChips();
            renderUnitChips();

            formDirty = false;
            unsavedDot.setVisibility(View.GONE);
        } finally {
            bindingForm = false;
        }
    }

    private void refreshDynamicState() {
        if (engine == null) {
            return;
        }

        // Create tab Hero & live state
        heroView.setResolution(engine.resolution());
        boolean busy = engine.busy();
        heroView.setBusy(busy);

        String status = safeText(engine.status(), "就绪");
        heroView.setStatus(status);
        heroView.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
            .setTitle("生成记录")
            .setMessage(engine.status()+"\n\n下次定时  "+engine.nextRun()+"\n保存目录  "+SAVE_DIR_LABEL)
            .setPositiveButton("关闭", null).show());

        String nextRun = safeText(engine.nextRun(), "未开启");
        heroView.setNextRun(nextRun);
        if (engine.enabled()) {
            updateStatusPill(scheduleNextPill, "下次 " + nextRun, UiTheme.NEON_CYAN, UiTheme.CYAN_SOFT);
        } else {
            updateStatusPill(scheduleNextPill, nextRun, UiTheme.TEXT_MUTED, UiTheme.BG_SOFT);
        }

        boolean hasKey = engine.hasKey();
        keyWarningCard.setVisibility(engine.imageReady() && (!promptPanel.expansionEnabled() || engine.textReady())
                ? View.GONE : View.VISIBLE);
        ServiceProfile imageService=engine.active(true);
        customImageLabel.setVisibility(imageService==null?View.GONE:View.VISIBLE);
        builtinOptions.setVisibility(imageService==null?View.VISIBLE:View.GONE);
        if (imageService!=null) customImageLabel.setText("生图 · "+imageService.name+"  ›\n"+imageService.model
                +"  ·  "+(imageService.size.isEmpty()?"服务默认尺寸":imageService.size));
        promptPanel.refreshService();
        modelPanel.refresh();

        updateGenerateAction();
        promptPanel.refreshQueue();

        // Gallery dynamic state
        List<Uri> latest = engine.pictures();
        galleryItems.clear();
        if (latest != null) {
            galleryItems.addAll(latest);
        }
        gallerySubtitle.setText(SAVE_DIR_LABEL + " · 共 " + galleryItems.size() + " 张");
        boolean autoActive = engine.afterTarget() != 0 || engine.rotationTarget() != 0;
        galleryAutoIconDrawable.setColor(autoActive ? UiTheme.NEON_CYAN : UiTheme.TEXT_MUTED);
        galleryAutoStatusDot.setBackground(UiTheme.rounded(
                autoActive ? UiTheme.SUCCESS_TEXT : 0x668B99C2, UiTheme.dpf(this, 999)));
        galleryAutoSummaryText.setText(safeText(engine.wallpaperSummary(), "未开启"));
        galleryAutoSummaryText.setTextColor(autoActive ? UiTheme.TEXT_SECONDARY : UiTheme.TEXT_MUTED);
        if (autoRuleDialog != null && autoRuleDialog.isShowing()) {
            autoRuleDialog.refreshLiveStatus();
        }
        boolean empty = galleryItems.isEmpty();
        galleryEmptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        galleryGrid.setVisibility(empty ? View.GONE : View.VISIBLE);
        galleryAdapter.notifyDataSetChanged();
        viewerOverlay.updateList(galleryItems);

        // Settings dynamic state (never overwrites apiKeyEdit / subUrlEdit / nodeFilterEdit)
        if (hasKey) {
            updateStatusPill(keyStatusPill, "已加密", UiTheme.SUCCESS_TEXT, UiTheme.SUCCESS_BG);
            apiKeyEdit.setHint(engine.maskedKey());
            apiKeyEdit.setHintTextColor(UiTheme.TEXT_PRIMARY);
        } else {
            updateStatusPill(keyStatusPill, "未设置", UiTheme.TEXT_MUTED, UiTheme.BG_SOFT);
            apiKeyEdit.setHint("输入 OpenAI API Key");
            apiKeyEdit.setHintTextColor(UiTheme.TEXT_MUTED);
        }
        clearKeyBtn.setEnabled(hasKey);
        clearKeyBtn.setAlpha(hasKey ? 1.0f : 0.42f);

        boolean hasSub = engine.hasSubscription();
        boolean updating = engine.updating();
        proxyProgress.setVisibility(updating ? View.VISIBLE : View.GONE);
        proxyStatusText.setText(safeText(engine.proxyStatus(), hasSub ? "已配置订阅" : "当前直连"));

        if (hasSub) {
            updateStatusPill(subStatusPill, "已保存", UiTheme.SUCCESS_TEXT, UiTheme.SUCCESS_BG);
            subUrlEdit.setHint("留空更新将复用已保存订阅，或输入新链接");
        } else {
            updateStatusPill(subStatusPill, "未配置", UiTheme.TEXT_MUTED, UiTheme.BG_SOFT);
            subUrlEdit.setHint("输入 Clash HTTPS 订阅链接");
        }

        updateSubBtn.setEnabled(!updating);
        updateSubBtn.setAlpha(updating ? 0.62f : 1.0f);
        updateSubBtn.setText(updating ? "更新中..." : "更新订阅");

        boolean canClearSub = hasSub && !updating;
        clearSubBtn.setEnabled(canClearSub);
        clearSubBtn.setAlpha(canClearSub ? 1.0f : 0.42f);

        renderNodeList();
        refreshDiagnosticsUi();
    }

    private void refreshDiagnosticsUi() {
        if (!uiReady || engine == null) {
            return;
        }
        boolean updating = engine.updating();
        refreshApiTestUi(updating);
        refreshNodeTestHeaderUi(updating);
        for (Map.Entry<Integer, TextView> entry : nodeLatencyViews.entrySet()) {
            bindLatencyView(entry.getValue(), entry.getKey().intValue(), updating);
        }
    }

    private void refreshApiTestUi(boolean updating) {
        boolean testingApi = engine.testingApi();
        boolean apiFailed = engine.apiFailed();
        boolean canTestApi = !testingApi && !updating;

        testApiBtn.setEnabled(canTestApi);
        testApiBtn.setAlpha(canTestApi ? 1.0f : 0.55f);
        String btnText = testingApi ? "测试中..." : "测试连接";
        if (!TextUtils.equals(testApiBtn.getText(), btnText)) {
            testApiBtn.setText(btnText);
        }

        apiTestProgress.setVisibility(testingApi ? View.VISIBLE : View.GONE);
        String result = safeText(engine.apiResult(), "使用当前输入或已保存密钥测试连接，不保存、不生图");
        if (!TextUtils.equals(apiTestStatusText.getText(), result)) {
            apiTestStatusText.setText(result);
        }

        int visualState = testingApi ? 1 : (apiFailed ? 2 : 0);
        if (visualState != apiTestVisualState) {
            apiTestVisualState = visualState;
            if (visualState == 1) {
                apiTestStatusBox.setBackground(UiTheme.roundedStroke(
                        UiTheme.BG_SOFT, UiTheme.BORDER_STRONG, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
                apiTestStatusText.setTextColor(UiTheme.NEON_CYAN);
            } else if (visualState == 2) {
                apiTestStatusBox.setBackground(UiTheme.roundedStroke(
                        UiTheme.ERROR_BG, UiTheme.ERROR_BORDER, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
                apiTestStatusText.setTextColor(UiTheme.ERROR_TEXT);
            } else {
                apiTestStatusBox.setBackground(UiTheme.roundedStroke(
                        UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
                apiTestStatusText.setTextColor(UiTheme.TEXT_SECONDARY);
            }
        }
    }

    private void refreshNodeTestHeaderUi(boolean updating) {
        boolean testingNodes = engine.testingNodes();
        nodeTestProgress.setVisibility(testingNodes ? View.VISIBLE : View.GONE);

        String summary = safeText(engine.testSummary(), "到 OpenAI 的 HTTPS 延迟，无需 Key");
        if (!TextUtils.equals(nodeTestSummaryText.getText(), summary)) {
            nodeTestSummaryText.setText(summary);
        }

        int visualState = testingNodes ? 1 : 0;
        if (visualState != nodeTestVisualState) {
            nodeTestVisualState = visualState;
            if (testingNodes) {
                nodeTestBox.setBackground(UiTheme.roundedStroke(
                        UiTheme.BG_SOFT, UiTheme.BORDER_STRONG, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
                nodeTestSummaryText.setTextColor(UiTheme.NEON_CYAN);
                batchTestBtn.setTextColor(UiTheme.ERROR_TEXT);
                batchTestBtn.setBackground(UiTheme.jellyDanger(this, 10f));
            } else {
                nodeTestBox.setBackground(UiTheme.roundedStroke(
                        UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, UiTheme.dp(this, 1), UiTheme.dpf(this, 11)));
                nodeTestSummaryText.setTextColor(UiTheme.TEXT_SECONDARY);
                batchTestBtn.setTextColor(UiTheme.TEXT_PRIMARY);
                batchTestBtn.setBackground(UiTheme.jellyGlass(this, 10f, 0x802DF2FF));
            }
        }

        boolean canBatch = testingNodes || (!updating && hasProxyNodes);
        batchTestBtn.setEnabled(canBatch);
        batchTestBtn.setAlpha(canBatch ? 1.0f : 0.42f);
        String batchText = testingNodes ? "停止测速" : (nodeFilterQuery.isEmpty() ? "全部测速" : "测速筛选项");
        if (!TextUtils.equals(batchTestBtn.getText(), batchText)) {
            batchTestBtn.setText(batchText);
        }
    }

    private void bindLatencyView(TextView btn, int index, boolean updating) {
        String label = safeText(engine.latency(index), "测速");
        int state = engine.latencyState(index);
        if (!TextUtils.equals(btn.getText(), label)) {
            btn.setText(label);
        }
        Object tag = btn.getTag();
        if (!(tag instanceof Integer) || ((Integer) tag).intValue() != state) {
            btn.setTag(Integer.valueOf(state));
            int textColor;
            int bgColor;
            int borderColor;
            int rippleColor;
            if (state == 1) {
                textColor = UiTheme.WARN_TEXT;
                bgColor = UiTheme.WARN_BG;
                borderColor = UiTheme.WARN_BORDER;
                rippleColor = UiTheme.CYAN_RIPPLE;
            } else if (state == 2) {
                textColor = UiTheme.SUCCESS_TEXT;
                bgColor = UiTheme.SUCCESS_BG;
                borderColor = UiTheme.SUCCESS_BORDER;
                rippleColor = UiTheme.CYAN_RIPPLE;
            } else if (state == 3) {
                textColor = UiTheme.ERROR_TEXT;
                bgColor = UiTheme.ERROR_BG;
                borderColor = UiTheme.ERROR_BORDER;
                rippleColor = 0x44FF4F9A;
            } else {
                textColor = UiTheme.NEON_CYAN;
                bgColor = UiTheme.CYAN_SOFT;
                borderColor = 0x662DF2FF;
                rippleColor = UiTheme.CYAN_RIPPLE;
            }
            btn.setTextColor(textColor);
            btn.setBackground(UiTheme.rippleStroke(
                    bgColor, borderColor, UiTheme.dp(this, 1), rippleColor, UiTheme.dpf(this, 999)));
        }
        boolean clickable = !updating && !engine.testingNodes();
        btn.setEnabled(clickable);
        btn.setAlpha(updating ? 0.45f : (state == 1 ? 0.88f : 1.0f));
    }

    private void updatePromptMode() {
        int mode = promptPanel.modeIndex();
        boolean main = mode == 0 || mode == 3;
        promptEdit.setVisibility(main ? View.VISIBLE : View.GONE);
        promptCountText.setVisibility(main ? View.VISIBLE : View.GONE);
        promptClearBtn.setVisibility(main && promptEdit.length() > 0 ? View.VISIBLE : View.GONE);
        promptTitle.setText(mode == 3 ? "创作方向" : "提示词");
        promptEdit.setHint(mode == 3 ? "写下偏好的主题、画风和希望保留的元素…" : "描述主体、光影、氛围与构图，支持多行输入…");
    }

    private void updateGenerateAction() {
        if (generateBtnText == null || engine == null) return;
        keyWarningCard.setVisibility(engine.imageReady() && (!promptPanel.expansionEnabled() || engine.textReady())
                ? View.GONE : View.VISIBLE);
        boolean pending = engine.previewing();
        boolean busy = pending || engine.busy();
        generateBtn.setEnabled(!busy);
        generateBtn.setAlpha(busy ? 0.68f : 1f);
        String title = promptPanel.reviewEnabled()
                ? (promptPanel.expansionEnabled() ? "预览扩写" : "预览原文") : "立即生成";
        generateBtnText.setText(pending ? "正在扩写…" : engine.busy() ? "生成中…" : title);
    }

    private void markFormDirty() {
        updateGenerateAction();
        if (!formDirty) {
            formDirty = true;
            unsavedDot.setVisibility(View.VISIBLE);
        }
    }

    private boolean saveFormInternal(boolean showSuccessToast) {
        String prompt = promptEdit.getText() != null ? promptEdit.getText().toString() : "";
        String intervalRaw = intervalEdit.getText() != null ? intervalEdit.getText().toString().trim() : "";

        int intervalVal;
        if (TextUtils.isEmpty(intervalRaw)) {
            if (scheduleEnabled) {
                showFeedback("请填写 1–999 的定时间隔整数", true, false);
                return false;
            }
            int fallback = engine.interval();
            intervalVal = (fallback >= 1 && fallback <= 999) ? fallback : 1;
        } else {
            try {
                intervalVal = Integer.parseInt(intervalRaw);
            } catch (NumberFormatException e) {
                showFeedback("定时间隔需为 1–999 的整数", true, false);
                return false;
            }
            if (intervalVal < 1 || intervalVal > 999) {
                showFeedback("定时间隔需为 1–999 的整数", true, false);
                return false;
            }
        }

        String err = engine.save(
                prompt,
                selectedModel,
                selectedQuality,
                selectedComplexity,
                scheduleEnabled,
                intervalVal,
                selectedUnit, promptPanel.config());
        if (err != null) {
            showFeedback(err, true, false);
            return false;
        }
        syncFormFromEngine();
        if (showSuccessToast) {
            showFeedback("配置与定时计划已保存", false, true);
        }
        return true;
    }

    private void handleGenerateNow() {
        if (engine.busy() || engine.previewing()) {
            showFeedback("已有任务进行中，请稍后再试", true, false);
            return;
        }
        if (promptPanel.reviewEnabled()) {
            previewPrompt(false);
        } else {
            submitImage(null, null);
        }
    }

    private Creative.Pick currentPick(Creative.Config config) throws Transport.Problem {
        return engine.reviewPick(config, promptEdit.getText().toString());
    }

    private boolean matchesDraft(String key) {
        try {
            Creative.Config config = promptPanel.config();
            return key.equals(Inspiration.identity(config, currentPick(config)));
        } catch (Transport.Problem e) { return false; }
    }

    private void previewPrompt(boolean retry) {
        Creative.Config config = promptPanel.config();
        Creative.Pick pick;
        try { pick = currentPick(config); }
        catch (Transport.Problem e) { showFeedback(e.getMessage(), true, false); return; }
        String key = Inspiration.identity(config, pick);
        if (!retry && key.equals(draftKey)) {
            showReview(config, pick, key, draftText);
            return;
        }
        if (!config.expands()) {
            showReview(config, pick, key, pick.text);
            return;
        }
        String error = engine.expand(config, pick, (text, problem) -> {
            if (!uiReady || isFinishing() || isDestroyed()) return;
            updateGenerateAction();
            if (problem != null) { showFeedback(problem, true, false); return; }
            draftKey = key;
            draftText = text;
            if (activeTab != TAB_CREATE || !matchesDraft(key)) {
                showFeedback("扩写已完成，返回原创作方向可查看，尚未生图", false, false);
                return;
            }
            showReview(config, pick, key, text);
        });
        updateGenerateAction();
        if (error != null) showFeedback(error, true, false);
    }

    private void showReview(Creative.Config config, Creative.Pick pick, String key, String text) {
        if (promptReview != null && promptReview.isShowing()) return;
        promptReview = new PromptReviewDialog(this).show(pick.label, text, engine.imageName(selectedModel),
                scheduleEnabled, value -> {
                    if (uiReady) { draftKey = key; draftText = value; }
                }, config.expands() ? () -> previewPrompt(true) : null, value -> submitImage(key, value));
    }

    private boolean submitImage(String key, String text) {
        if (key != null && !matchesDraft(key)) {
            showFeedback("主题或创作方向已变化，请返回后重新预览", true, false);
            return false;
        }
        if (engine.busy() || engine.previewing() || !engine.imageReady() || engine.updating()) {
            showFeedback(!engine.imageReady() ? "请先在设置中配置生图模型和密钥" : "已有任务进行中，请稍后再试", true, false);
            return false;
        }
        if (!saveFormInternal(false)) return false;
        String err = engine.generate(key, text);
        refreshDynamicState();
        if (err != null) {
            showFeedback(err, true, false);
            return false;
        }
        if (key != null) { draftKey = null; draftText = null; }
        showFeedback("已保存配置并提交生成任务", false, true);
        return true;
    }

    private void handleSaveKey() {
        String raw = apiKeyEdit.getText() != null ? apiKeyEdit.getText().toString().trim() : "";
        if (TextUtils.isEmpty(raw)) {
            if (engine.hasKey()) {
                showFeedback("密钥未更改", false, false);
            } else {
                showFeedback("请输入有效的 OpenAI API Key", true, false);
            }
            return;
        }
        String err = engine.setKey(raw);
        if (err != null) {
            showFeedback(err, true, false);
            return;
        }
        apiKeyEdit.setText("");
        apiKeyEdit.clearFocus();
        refreshDynamicState();
        showFeedback("API Key 已加密保存", false, true);
    }

    private void handleTestApi() {
        if (engine == null || engine.testingApi()) {
            return;
        }
        if (engine.updating()) {
            showFeedback("正在更新订阅，请稍后再试", true, false);
            return;
        }
        String inputKey = apiKeyEdit.getText() != null ? apiKeyEdit.getText().toString().trim() : "";
        String err = engine.testApi(inputKey, selectedModel);
        if (err != null) {
            showFeedback(err, true, false);
        }
        refreshDiagnosticsUi();
    }

    private void handleBatchNodeTest() {
        if (engine == null) {
            return;
        }
        if (engine.testingNodes()) {
            engine.cancelTests();
            refreshDiagnosticsUi();
            return;
        }
        if (engine.updating()) {
            showFeedback("正在更新订阅，请稍后再试", true, false);
            return;
        }
        String err = engine.testNodes(-1, nodeFilterQuery);
        if (err != null) {
            showFeedback(err, true, false);
        }
        refreshDiagnosticsUi();
    }

    private void handleSingleNodeTest(int index) {
        if (engine == null) {
            return;
        }
        if (engine.updating()) {
            showFeedback("正在更新订阅，请稍后再试", true, false);
            return;
        }
        String err = engine.testNodes(index, nodeFilterQuery);
        if (err != null) {
            showFeedback(err, true, false);
        }
        refreshDiagnosticsUi();
    }

    private void confirmClearKey() {
        if (!engine.hasKey()) {
            return;
        }
        showCyberConfirmDialog(
                "清除 API Key",
                "清除 OpenAI 密钥后，依赖这把密钥的定时任务将停用。确定继续？",
                "清除",
                new Runnable() {
                    @Override
                    public void run() {
                        String err = engine.setKey("");
                        if (err != null) {
                            showFeedback(err, true, false);
                            return;
                        }
                        apiKeyEdit.setText("");
                        // Sync schedule toggle without discarding unsaved prompt edits
                        bindingForm = true;
                        try {
                            scheduleEnabled = engine.enabled();
                            scheduleSwitch.setChecked(scheduleEnabled, true);
                        } finally {
                            bindingForm = false;
                        }
                        refreshDynamicState();
                        showFeedback("已清除 OpenAI API Key", false, true);
                    }
                });
    }

    private void handleUpdateSubscription() {
        if (engine.updating()) {
            return;
        }
        String url = subUrlEdit.getText() != null ? subUrlEdit.getText().toString().trim() : "";
        if (TextUtils.isEmpty(url) && !engine.hasSubscription()) {
            showFeedback("请先输入 Clash HTTPS 订阅链接", true, false);
            return;
        }
        wasUpdatingSubscription = true;
        engine.updateSubscription(url);
        subUrlEdit.setText("");
        refreshDynamicState();
        showFeedback(TextUtils.isEmpty(url) ? "正在复用已保存订阅更新节点" : "正在拉取订阅并更新节点", false, false);
    }

    private void confirmClearSubscription() {
        if (!engine.hasSubscription() || engine.updating()) {
            return;
        }
        showCyberConfirmDialog(
                "清除代理订阅",
                "清除订阅与节点并切换为直连。如果当前使用代理，定时生成会同时停用。确定继续？",
                "清除",
                new Runnable() {
                    @Override
                    public void run() {
                        engine.clearSubscription();
                        subUrlEdit.setText("");
                        nodeFilterEdit.setText("");
                        refreshDynamicState();
                        showFeedback("已清除订阅并切换为直连", false, true);
                    }
                });
    }

    private void showSetWallpaperDialog(Uri uri) {
        if (uri == null || engine == null || isFinishing() || isDestroyed()) {
            return;
        }
        if (setWallpaperDialog != null && setWallpaperDialog.isShowing()) {
            setWallpaperDialog.dismiss();
        }
        setWallpaperDialog = WallpaperDialogs.showSetWallpaperDialog(this, uri, engine);
    }

    private void openAutoWallpaperDialog() {
        if (engine == null || isFinishing() || isDestroyed()) {
            return;
        }
        if (autoRuleDialog != null && autoRuleDialog.isShowing()) {
            return;
        }
        autoRuleDialog = new WallpaperDialogs.AutoRuleDialog(this, engine,
                new WallpaperDialogs.AutoRuleDialog.OnSavedListener() {
                    @Override
                    public void onSaved() {
                        refreshDynamicState();
                        showFeedback("自动更换规则已保存", false, true);
                    }
                });
        autoRuleDialog.show();
    }

    private void showCyberConfirmDialog(String title, String message, String confirmText,
                                        final Runnable onConfirm) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(UiTheme.createGlassCard(this, 20f, UiTheme.NEON_PINK));
        panel.setPadding(UiTheme.dp(this, 20), UiTheme.dp(this, 18),
                UiTheme.dp(this, 20), UiTheme.dp(this, 18));

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(UiTheme.TEXT_PRIMARY);
        titleTv.setTextSize(17f);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        panel.addView(titleTv);

        TextView msgTv = new TextView(this);
        msgTv.setText(message);
        msgTv.setTextColor(UiTheme.TEXT_SECONDARY);
        msgTv.setTextSize(13.5f);
        msgTv.setLineSpacing(UiTheme.dpf(this, 3.5f), 1.0f);
        panel.addView(msgTv, topMarginParams(10));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView cancelBtn = new TextView(this);
        cancelBtn.setText("取消");
        cancelBtn.setTextColor(UiTheme.TEXT_PRIMARY);
        cancelBtn.setTextSize(14f);
        cancelBtn.setGravity(Gravity.CENTER);
        cancelBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        cancelBtn.setBackground(UiTheme.jellyGlass(this, 13f, 0x668DA8FF));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, UiTheme.dp(this, 42), 1f);
        cLp.rightMargin = UiTheme.dp(this, 10);
        btnRow.addView(cancelBtn, cLp);

        TextView okBtn = new TextView(this);
        okBtn.setText(confirmText);
        okBtn.setTextColor(UiTheme.TEXT_ON_JELLY);
        okBtn.setTextSize(14f);
        okBtn.setGravity(Gravity.CENTER);
        okBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        okBtn.setShadowLayer(UiTheme.dpf(this, 3), 0f, UiTheme.dpf(this, 1), 0x66120828);
        okBtn.setBackground(UiTheme.jellyPink(this, 13f));
        btnRow.addView(okBtn, new LinearLayout.LayoutParams(0, UiTheme.dp(this, 42), 1f));
        panel.addView(btnRow, topMarginParams(18));

        final AlertDialog dialog = new AlertDialog.Builder(
                this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setView(panel)
                .create();

        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        okBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                if (onConfirm != null) {
                    onConfirm.run();
                }
            }
        });

        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
    }

    // ==================== Chip & Node Renderers ====================

    private void renderModelChips() {
        modelFlow.removeAllViews();
        String[] models = Engine.MODELS;
        if (models == null) {
            return;
        }
        for (int i = 0; i < models.length; i++) {
            final int idx = i;
            TextView chip = createOptionChip(models[i], idx == selectedModel, 0);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selectedModel == idx) {
                        return;
                    }
                    String oldQuality = safeQualities(selectedModel)[selectedQuality];
                    engine.invalidateApiTest();
                    selectedModel = idx;
                    String[] options = safeQualities(selectedModel);
                    int match = java.util.Arrays.asList(options).indexOf(oldQuality);
                    selectedQuality = match >= 0 ? match : 2;
                    selectedComplexity = clampIndex(selectedComplexity, Engine.COMPLEXITIES);
                    renderModelChips();
                    renderQualityChips();
                    renderComplexityChips();
                    if (!bindingForm) {
                        markFormDirty();
                    }
                }
            });
            modelFlow.addView(chip);
        }
    }

    private void renderQualityChips() {
        qualityFlow.removeAllViews();
        String[] qualities = safeQualities(selectedModel);
        selectedQuality = clampIndex(selectedQuality, qualities);
        for (int i = 0; i < qualities.length; i++) {
            final int idx = i;
            TextView chip = createOptionChip(qualities[i], idx == selectedQuality, 1);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selectedQuality == idx) {
                        return;
                    }
                    selectedQuality = idx;
                    renderQualityChips();
                    if (!bindingForm) {
                        markFormDirty();
                    }
                }
            });
            qualityFlow.addView(chip);
        }
    }

    private void renderComplexityChips() {
        boolean supported = Engine.hasComplexity(selectedModel);
        complexitySection.setVisibility(supported ? View.VISIBLE : View.GONE);
        complexityFlow.removeAllViews();
        if (!supported || Engine.COMPLEXITIES == null) {
            return;
        }
        selectedComplexity = clampIndex(selectedComplexity, Engine.COMPLEXITIES);
        for (int i = 0; i < Engine.COMPLEXITIES.length; i++) {
            final int idx = i;
            TextView chip = createOptionChip(Engine.COMPLEXITIES[i], idx == selectedComplexity, 2);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selectedComplexity == idx) {
                        return;
                    }
                    selectedComplexity = idx;
                    renderComplexityChips();
                    if (!bindingForm) {
                        markFormDirty();
                    }
                }
            });
            complexityFlow.addView(chip);
        }
    }

    private void renderUnitChips() {
        unitFlow.removeAllViews();
        String[] units = Engine.UNITS;
        if (units == null) {
            return;
        }
        selectedUnit = clampIndex(selectedUnit, units);
        for (int i = 0; i < units.length; i++) {
            final int idx = i;
            TextView chip = createOptionChip(units[i], idx == selectedUnit, 2);
            chip.setPadding(UiTheme.dp(this, 10), UiTheme.dp(this, 6),
                    UiTheme.dp(this, 10), UiTheme.dp(this, 6));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selectedUnit == idx) {
                        return;
                    }
                    selectedUnit = idx;
                    renderUnitChips();
                    if (!bindingForm) {
                        markFormDirty();
                    }
                }
            });
            unitFlow.addView(chip);
        }
    }

    private void renderNodeList() {
        String[] nodes = engine.nodes();
        if (nodes == null || nodes.length == 0) {
            nodes = new String[]{"直连"};
        }
        int activeNode = clampIndex(engine.node(), nodes);
        currentNodePill.setText(nodes[activeNode]);
        hasProxyNodes = nodes.length > 1;
        nodeSearchRow.setVisibility(hasProxyNodes ? View.VISIBLE : View.GONE);

        nodeListContainer.removeAllViews();
        nodeLatencyViews.clear();
        boolean updating = engine.updating();
        String q = hasProxyNodes ? nodeFilterQuery.toLowerCase(Locale.ROOT) : "";
        int matched = 0;

        for (int i = 0; i < nodes.length; i++) {
            final int realIndex = i;
            final String name = nodes[i] != null ? nodes[i] : ("节点 " + i);
            if (!TextUtils.isEmpty(q) && i != 0 && !name.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            matched++;
            boolean selected = (realIndex == activeNode);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setClickable(true);
            row.setFocusable(true);
            row.setPadding(UiTheme.dp(this, 11), UiTheme.dp(this, 10),
                    UiTheme.dp(this, 11), UiTheme.dp(this, 10));
            if (selected) {
                row.setBackground(UiTheme.jellyNavActive(this, 12f));
            } else {
                row.setBackground(UiTheme.rippleStroke(
                        UiTheme.BG_INPUT, UiTheme.BORDER_DIVIDER, UiTheme.dp(this, 1),
                        UiTheme.CYAN_RIPPLE, UiTheme.dpf(this, 12)));
            }
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String err = engine.selectNode(realIndex);
                    if (err != null) {
                        showFeedback(err, true, false);
                    } else {
                        refreshDynamicState();
                        showFeedback("已切换节点：" + name, false, true);
                    }
                }
            });

            // Glowing jelly radio indicator
            FrameLayout radio = new FrameLayout(this);
            if (selected) {
                radio.setBackground(UiTheme.jellyCyan(this, 999f));
                ImageView check = new ImageView(this);
                check.setImageDrawable(new UiTheme.IconDrawable(
                        UiTheme.ICON_CHECK, UiTheme.TEXT_ON_JELLY, UiTheme.dp(this, 11)));
                FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(
                        UiTheme.dp(this, 11), UiTheme.dp(this, 11));
                cLp.gravity = Gravity.CENTER;
                radio.addView(check, cLp);
            } else {
                radio.setBackground(UiTheme.roundedStroke(
                        UiTheme.BG_SOFT, UiTheme.BORDER_GLASS, UiTheme.dp(this, 1), UiTheme.dpf(this, 999)));
            }
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    UiTheme.dp(this, 18), UiTheme.dp(this, 18));
            rLp.rightMargin = UiTheme.dp(this, 9);
            row.addView(radio, rLp);

            TextView nameView = new TextView(this);
            nameView.setText(name);
            nameView.setTextColor(selected ? UiTheme.TEXT_PRIMARY : UiTheme.TEXT_SECONDARY);
            nameView.setTextSize(13.5f);
            nameView.setMaxLines(2);
            nameView.setEllipsize(TextUtils.TruncateAt.END);
            if (selected) {
                nameView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            }
            row.addView(nameView, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (realIndex == 0) {
                TextView directTag = createStatusPill("默认直连",
                        selected ? UiTheme.NEON_CYAN : UiTheme.TEXT_MUTED,
                        selected ? UiTheme.CYAN_SOFT : UiTheme.BG_SOFT);
                LinearLayout.LayoutParams dtLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dtLp.leftMargin = UiTheme.dp(this, 8);
                row.addView(directTag, dtLp);
            }

            TextView latencyBtn = new TextView(this);
            latencyBtn.setTextSize(11.5f);
            latencyBtn.setSingleLine(true);
            latencyBtn.setGravity(Gravity.CENTER);
            latencyBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            latencyBtn.setMinWidth(UiTheme.dp(this, 56));
            latencyBtn.setPadding(UiTheme.dp(this, 9), UiTheme.dp(this, 5),
                    UiTheme.dp(this, 9), UiTheme.dp(this, 5));
            latencyBtn.setClickable(true);
            latencyBtn.setFocusable(true);
            latencyBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    hideKeyboard();
                    handleSingleNodeTest(realIndex);
                }
            });
            LinearLayout.LayoutParams latLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            latLp.leftMargin = UiTheme.dp(this, 8);
            row.addView(latencyBtn, latLp);
            nodeLatencyViews.put(Integer.valueOf(realIndex), latencyBtn);
            bindLatencyView(latencyBtn, realIndex, updating);

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (nodeListContainer.getChildCount() > 0) {
                rowLp.topMargin = UiTheme.dp(this, 7);
            }
            nodeListContainer.addView(row, rowLp);
        }

        if (matched == 0) {
            TextView emptyMatch = new TextView(this);
            emptyMatch.setText("未找到匹配的节点");
            emptyMatch.setTextColor(UiTheme.TEXT_MUTED);
            emptyMatch.setTextSize(12.5f);
            emptyMatch.setGravity(Gravity.CENTER);
            emptyMatch.setPadding(0, UiTheme.dp(this, 12), 0, UiTheme.dp(this, 6));
            nodeListContainer.addView(emptyMatch);
        }
        refreshNodeTestHeaderUi(updating);
    }

    // ==================== Feedback Banner ====================

    private LinearLayout buildFeedbackBanner() {
        LinearLayout banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.HORIZONTAL);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setPadding(UiTheme.dp(this, 14), UiTheme.dp(this, 10),
                UiTheme.dp(this, 14), UiTheme.dp(this, 10));
        banner.setElevation(UiTheme.dpf(this, 10));
        banner.setVisibility(View.GONE);

        feedbackIcon = new ImageView(this);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(
                UiTheme.dp(this, 18), UiTheme.dp(this, 18));
        iLp.rightMargin = UiTheme.dp(this, 9);
        banner.addView(feedbackIcon, iLp);

        feedbackText = new TextView(this);
        feedbackText.setTextSize(13f);
        feedbackText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        banner.addView(feedbackText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        banner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideBanner();
            }
        });
        return banner;
    }

    private void showFeedback(String message, boolean isError, boolean isSuccess) {
        if (TextUtils.isEmpty(message)) {
            return;
        }
        mainHandler.removeCallbacks(hideBannerRunnable);
        int topColor;
        int bottomColor;
        int fgColor;
        int borderColor;
        int iconType;
        if (isError) {
            topColor = 0xEE3C1130;
            bottomColor = 0xEE220B21;
            fgColor = UiTheme.ERROR_TEXT;
            borderColor = UiTheme.ERROR_BORDER;
            iconType = UiTheme.ICON_ALERT;
        } else if (isSuccess) {
            topColor = 0xEE0D2F3B;
            bottomColor = 0xEE0B1E2E;
            fgColor = UiTheme.SUCCESS_TEXT;
            borderColor = UiTheme.SUCCESS_BORDER;
            iconType = UiTheme.ICON_CHECK;
        } else {
            topColor = 0xEE1A204C;
            bottomColor = 0xEE111536;
            fgColor = UiTheme.TEXT_PRIMARY;
            borderColor = UiTheme.BORDER_STRONG;
            iconType = UiTheme.ICON_SPARK;
        }

        feedbackBanner.setBackground(UiTheme.createBannerGlass(
                this, topColor, bottomColor, borderColor, 15f));
        feedbackIcon.setImageDrawable(new UiTheme.IconDrawable(iconType, fgColor, UiTheme.dp(this, 18)));
        feedbackText.setText(message);
        feedbackText.setTextColor(fgColor);

        feedbackBanner.animate().cancel();
        feedbackBanner.setVisibility(View.VISIBLE);
        feedbackBanner.setAlpha(0f);
        feedbackBanner.setTranslationY(-UiTheme.dpf(this, 10));
        feedbackBanner.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(180)
                .start();

        mainHandler.postDelayed(hideBannerRunnable, isError ? 4000 : 3000);
    }

    private void hideBanner() {
        if (feedbackBanner.getVisibility() != View.VISIBLE) {
            return;
        }
        feedbackBanner.animate().cancel();
        feedbackBanner.animate()
                .alpha(0f)
                .translationY(-UiTheme.dpf(this, 8))
                .setDuration(160)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        feedbackBanner.setVisibility(View.GONE);
                    }
                })
                .start();
    }

    // ==================== Gallery Adapter & Portrait Tile ====================

    private final class GalleryAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return galleryItems.size();
        }

        @Override
        public Uri getItem(int position) {
            return galleryItems.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            PortraitTileView tile;
            if (convertView instanceof PortraitTileView) {
                tile = (PortraitTileView) convertView;
            } else {
                tile = new PortraitTileView(MainActivity.this);
            }
            Uri uri = galleryItems.get(position);
            if (uri != null && !uri.equals(tile.boundUri)) {
                tile.boundUri = uri;
                tile.imageView.setImageDrawable(null);
                engine.load(uri, tile.imageView, false);
            }
            return tile;
        }
    }

    private static final class PortraitTileView extends FrameLayout {
        final ImageView imageView;
        Uri boundUri;

        PortraitTileView(Context context) {
            super(context);
            float radius = UiTheme.dpf(context, 16);
            setBackground(UiTheme.roundedStroke(
                    0xFF15193B, UiTheme.BORDER_GLASS, UiTheme.dp(context, 1), radius));
            UiTheme.applyRoundClip(this, radius);

            imageView = new ImageView(context);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            addView(imageView, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            // Subtle glass rim overlay above loaded image
            View rimOverlay = new View(context);
            rimOverlay.setBackground(UiTheme.roundedStroke(
                    Color.TRANSPARENT, 0x558EA8FF, UiTheme.dp(context, 1), radius));
            addView(rimOverlay, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int w = MeasureSpec.getSize(widthMeasureSpec);
            int h = Math.round(w * 1.72f);
            super.onMeasure(
                    MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        }
    }

    // ==================== UI Helpers ====================

    private LinearLayout createGlassCard(int accentGlowColor) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiTheme.createGlassCard(this, 18f, accentGlowColor));
        card.setPadding(UiTheme.dp(this, 14), UiTheme.dp(this, 12),
                UiTheme.dp(this, 14), UiTheme.dp(this, 13));
        return card;
    }

    private void addCardWithGap(LinearLayout parent, View card, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiTheme.dp(this, bottomDp);
        parent.addView(card, lp);
    }

    private TextView createSectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(UiTheme.TEXT_PRIMARY);
        tv.setTextSize(14.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return tv;
    }

    private TextView createFieldLabel(String text, int topMarginDp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(UiTheme.TEXT_SECONDARY);
        tv.setTextSize(12.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        if (topMarginDp > 0) {
            tv.setLayoutParams(topMarginParams(topMarginDp));
        }
        return tv;
    }

    private TextView createOptionChip(String label, boolean selected, int jellyStyle) {
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextSize(13f);
        chip.setSingleLine(true);
        chip.setEllipsize(TextUtils.TruncateAt.END);
        chip.setPadding(UiTheme.dp(this, 13), UiTheme.dp(this, 7),
                UiTheme.dp(this, 13), UiTheme.dp(this, 7));
        if (selected) {
            chip.setTextColor(UiTheme.TEXT_ON_JELLY);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            chip.setShadowLayer(UiTheme.dpf(this, 3.5f), 0f, UiTheme.dpf(this, 1), 0x66120828);
            if (jellyStyle == 0) {
                chip.setBackground(UiTheme.jellyCyan(this, 999f));
            } else if (jellyStyle == 1) {
                chip.setBackground(UiTheme.jellyPrimary(this, 999f));
            } else {
                chip.setBackground(UiTheme.jellyPink(this, 999f));
            }
        } else {
            chip.setTextColor(UiTheme.TEXT_SECONDARY);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setBackground(UiTheme.jellyGlass(this, 999f, 0x558DA8FF));
        }
        return chip;
    }

    private TextView createStatusPill(String text, int textColor, int bgColor) {
        TextView pill = new TextView(this);
        pill.setText(text);
        pill.setTextColor(textColor);
        pill.setTextSize(11f);
        pill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        pill.setPadding(UiTheme.dp(this, 9), UiTheme.dp(this, 3.5f),
                UiTheme.dp(this, 9), UiTheme.dp(this, 3.5f));
        pill.setBackground(UiTheme.roundedStroke(
                bgColor, (textColor & 0x00FFFFFF) | 0x55000000, UiTheme.dp(this, 1), UiTheme.dpf(this, 999)));
        return pill;
    }

    private void updateStatusPill(TextView pill, String text, int textColor, int bgColor) {
        pill.setText(text);
        pill.setTextColor(textColor);
        pill.setBackground(UiTheme.roundedStroke(
                bgColor, (textColor & 0x00FFFFFF) | 0x55000000, UiTheme.dp(this, 1), UiTheme.dpf(this, 999)));
    }

    private TextView createJellyButton(String text, boolean cyanStyle) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(UiTheme.TEXT_ON_JELLY);
        btn.setTextSize(14f);
        btn.setGravity(Gravity.CENTER);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btn.setShadowLayer(UiTheme.dpf(this, 3.5f), 0f, UiTheme.dpf(this, 1), 0x66120828);
        btn.setBackground(cyanStyle ? UiTheme.jellyCyan(this, 13f) : UiTheme.jellyPrimary(this, 13f));
        return btn;
    }

    private TextView createDangerJellyButton(String text) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(UiTheme.ERROR_TEXT);
        btn.setTextSize(14f);
        btn.setGravity(Gravity.CENTER);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btn.setBackground(UiTheme.jellyDanger(this, 13f));
        return btn;
    }

    private View createDivider(int topPx, int bottomPx) {
        View v = new View(this);
        v.setBackground(UiTheme.createNeonHairlineDrawable());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiTheme.dp(this, 1));
        lp.topMargin = topPx;
        lp.bottomMargin = bottomPx;
        v.setLayoutParams(lp);
        return v;
    }

    private LinearLayout.LayoutParams topMarginParams(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiTheme.dp(this, topDp);
        return lp;
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
            focus.clearFocus();
        }
    }

    private static String[] safeQualities(int model) {
        String[] q = Engine.qualities(model);
        return (q != null && q.length > 0) ? q : new String[]{"标准"};
    }

    private static int clampIndex(int index, String[] array) {
        if (array == null || array.length == 0) {
            return 0;
        }
        return Math.max(0, Math.min(index, array.length - 1));
    }

    private static String safeText(String s, String fallback) {
        return TextUtils.isEmpty(s) ? fallback : s;
    }

    private static final class BackCompat {
        static Object register(Activity activity, final Runnable action) {
            OnBackInvokedCallback cb = new OnBackInvokedCallback() {
                @Override
                public void onBackInvoked() {
                    action.run();
                }
            };
            activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_OVERLAY, cb);
            return cb;
        }

        static void unregister(Activity activity, Object callback) {
            activity.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(
                    (OnBackInvokedCallback) callback);
        }
    }
}
