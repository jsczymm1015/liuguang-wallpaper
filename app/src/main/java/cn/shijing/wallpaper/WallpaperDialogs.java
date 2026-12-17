package cn.shijing.wallpaper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class WallpaperDialogs {

    private static final String[] TARGET_LABELS = {"关闭", "桌面", "锁屏", "两者"};

    private WallpaperDialogs() {
    }

    static AlertDialog showSetWallpaperDialog(final Activity activity, final Uri uri, final Engine engine) {
        int maxH = Math.round(activity.getResources().getDisplayMetrics().heightPixels * 0.84f);
        DialogShellLayout shell = new DialogShellLayout(activity, maxH);
        shell.setBackground(UiTheme.createBannerGlass(
                activity, 0xF21C224A, 0xEE111432, 0x882DF2FF, 20f));

        // 0. Header
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(UiTheme.dp(activity, 18), UiTheme.dp(activity, 16),
                UiTheme.dp(activity, 18), UiTheme.dp(activity, 12));

        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(activity);
        icon.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_WALLPAPER, UiTheme.NEON_CYAN, UiTheme.dp(activity, 19)));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                UiTheme.dp(activity, 19), UiTheme.dp(activity, 19));
        iconLp.rightMargin = UiTheme.dp(activity, 8);
        titleRow.addView(icon, iconLp);

        TextView titleTv = new TextView(activity);
        titleTv.setText("设为壁纸");
        titleTv.setTextColor(UiTheme.TEXT_PRIMARY);
        titleTv.setTextSize(17f);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleRow.addView(titleTv, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(titleRow);

        TextView subTv = new TextView(activity);
        subTv.setText("选择直接应用的位置，或交由系统裁剪调整");
        subTv.setTextColor(UiTheme.TEXT_MUTED);
        subTv.setTextSize(12f);
        header.addView(subTv, topMarginParams(activity, 4));
        shell.addView(header);

        // 1. Scrollable options body
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiTheme.dp(activity, 16), UiTheme.dp(activity, 2),
                UiTheme.dp(activity, 16), UiTheme.dp(activity, 6));

        final AlertDialog[] dialogRef = new AlertDialog[1];

        body.addView(createSetOptionRow(activity, "仅桌面", "直接应用到主屏幕", false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dismissQuietly(dialogRef[0]);
                        engine.applyWallpaper(uri, 1);
                    }
                }));

        body.addView(createSetOptionRow(activity, "仅锁屏", "直接应用到锁屏界面", false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dismissQuietly(dialogRef[0]);
                        engine.applyWallpaper(uri, 2);
                    }
                }), topMarginParams(activity, 8));

        body.addView(createSetOptionRow(activity, "桌面和锁屏", "同时应用到主屏幕与锁屏", true,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dismissQuietly(dialogRef[0]);
                        engine.applyWallpaper(uri, 3);
                    }
                }), topMarginParams(activity, 8));

        body.addView(createSetOptionRow(activity, "系统裁剪设置", "调用系统界面自由裁剪与定位", false,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dismissQuietly(dialogRef[0]);
                        engine.wallpaper(uri);
                    }
                }), topMarginParams(activity, 8));

        TextView miuiNote = new TextView(activity);
        miuiNote.setText("小米主题或锁屏画报可能限制锁屏更换。");
        miuiNote.setTextColor(UiTheme.TEXT_MUTED);
        miuiNote.setTextSize(11f);
        miuiNote.setLineSpacing(UiTheme.dpf(activity, 2f), 1.0f);
        miuiNote.setPadding(UiTheme.dp(activity, 4), UiTheme.dp(activity, 8),
                UiTheme.dp(activity, 4), UiTheme.dp(activity, 2));
        body.addView(miuiNote);

        scroll.addView(body);
        shell.addView(scroll);

        // 2. Footer (Cancel)
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(UiTheme.dp(activity, 16), UiTheme.dp(activity, 8),
                UiTheme.dp(activity, 16), UiTheme.dp(activity, 14));

        TextView cancelBtn = new TextView(activity);
        cancelBtn.setText("取消");
        cancelBtn.setTextColor(UiTheme.TEXT_PRIMARY);
        cancelBtn.setTextSize(14f);
        cancelBtn.setGravity(Gravity.CENTER);
        cancelBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        cancelBtn.setBackground(UiTheme.jellyGlass(activity, 13f, 0x668DA8FF));
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissQuietly(dialogRef[0]);
            }
        });
        footer.addView(cancelBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiTheme.dp(activity, 42)));
        shell.addView(footer);

        AlertDialog dialog = new AlertDialog.Builder(
                activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setView(shell)
                .create();
        dialogRef[0] = dialog;
        dialog.show();
        styleDialogWindow(activity, dialog, false);
        return dialog;
    }

    private static LinearLayout createSetOptionRow(Context context, String title, String desc,
                                                   boolean highlight, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClickable(true);
        row.setFocusable(true);
        row.setPadding(UiTheme.dp(context, 13), UiTheme.dp(context, 11),
                UiTheme.dp(context, 12), UiTheme.dp(context, 11));
        if (highlight) {
            row.setBackground(UiTheme.jellyNavActive(context, 13f));
        } else {
            row.setBackground(UiTheme.jellyGlass(context, 13f, 0x558DA8FF));
        }
        row.setOnClickListener(listener);

        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView titleTv = new TextView(context);
        titleTv.setText(title);
        titleTv.setTextColor(UiTheme.TEXT_PRIMARY);
        titleTv.setTextSize(14.5f);
        titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        textCol.addView(titleTv);

        TextView descTv = new TextView(context);
        descTv.setText(desc);
        descTv.setTextColor(highlight ? UiTheme.TEXT_SECONDARY : UiTheme.TEXT_MUTED);
        descTv.setTextSize(11.5f);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = UiTheme.dp(context, 2);
        textCol.addView(descTv, dLp);

        row.addView(textCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(context);
        chevron.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_CHEVRON_RIGHT,
                highlight ? UiTheme.NEON_CYAN : UiTheme.TEXT_MUTED,
                UiTheme.dp(context, 16)));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                UiTheme.dp(context, 16), UiTheme.dp(context, 16));
        cLp.leftMargin = UiTheme.dp(context, 8);
        row.addView(chevron, cLp);

        return row;
    }

    // ==================== Auto-Wallpaper Rule Dialog ====================

    static final class AutoRuleDialog {

        interface OnSavedListener {
            void onSaved();
        }

        private final Activity activity;
        private final Engine engine;
        private final OnSavedListener onSavedListener;
        private final AlertDialog dialog;

        private int afterTarget;
        private int rotationTarget;
        private int rotationUnit;
        private boolean separateRandom;
        private final int initialCount;
        private final String[] units;

        private UiTheme.FlowLayout afterFlow;
        private TextView separateHint;
        private UiTheme.FlowLayout rotationFlow;
        private LinearLayout separateBox;
        private UiTheme.FlowLayout separateFlow;
        private LinearLayout intervalRow;
        private EditText intervalEdit;
        private UiTheme.FlowLayout unitFlow;

        private LinearLayout conflictBox;
        private UiTheme.IconDrawable conflictIconDrawable;
        private TextView conflictText;
        private TextView nextRotationValue;
        private TextView recentStatusValue;
        private TextView errorBanner;

        AutoRuleDialog(Activity activity, Engine engine, OnSavedListener onSavedListener) {
            this.activity = activity;
            this.engine = engine;
            this.onSavedListener = onSavedListener;

            this.units = WallpaperPolicy.UNITS;

            this.afterTarget = clampTarget(engine.afterTarget());
            this.rotationTarget = clampTarget(engine.rotationTarget());
            int rawCount = engine.rotationCount();
            this.initialCount = (rawCount >= 1 && rawCount <= 999) ? rawCount : 1;
            this.rotationUnit = clampIndex(engine.rotationUnit(), this.units);
            this.separateRandom = engine.rotationSeparate();

            View root = buildView();
            this.dialog = new AlertDialog.Builder(
                    activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setView(root)
                    .create();
        }

        void show() {
            dialog.show();
            styleDialogWindow(activity, dialog, true);
            refreshLiveStatus();
        }

        boolean isShowing() {
            return dialog != null && dialog.isShowing();
        }

        void dismiss() {
            hideDialogKeyboard();
            dismissQuietly(dialog);
        }

        /** Updates read-only live status without touching unsaved user selections or text input. */
        void refreshLiveStatus() {
            if (engine == null) {
                return;
            }
            String next = safeText(engine.rotationNext(), "未开启");
            nextRotationValue.setText(next);
            boolean activeNext = !"未开启".equals(next);
            nextRotationValue.setTextColor(activeNext ? UiTheme.NEON_CYAN : UiTheme.TEXT_MUTED);

            String status = safeText(engine.wallpaperStatus(), "暂无更换记录");
            recentStatusValue.setText(status);
        }

        private View buildView() {
            int maxH = Math.round(activity.getResources().getDisplayMetrics().heightPixels * 0.86f);
            DialogShellLayout shell = new DialogShellLayout(activity, maxH);
            shell.setBackground(UiTheme.createBannerGlass(
                    activity, 0xF21C224A, 0xEE111432, 0x882DF2FF, 20f));

            // 0. Header (pinned)
            LinearLayout headerWrap = new LinearLayout(activity);
            headerWrap.setOrientation(LinearLayout.VERTICAL);

            LinearLayout headerRow = new LinearLayout(activity);
            headerRow.setOrientation(LinearLayout.HORIZONTAL);
            headerRow.setGravity(Gravity.CENTER_VERTICAL);
            headerRow.setPadding(UiTheme.dp(activity, 16), UiTheme.dp(activity, 14),
                    UiTheme.dp(activity, 12), UiTheme.dp(activity, 11));

            ImageView titleIcon = new ImageView(activity);
            titleIcon.setImageDrawable(new UiTheme.IconDrawable(
                    UiTheme.ICON_WALLPAPER, UiTheme.NEON_CYAN, UiTheme.dp(activity, 18)));
            LinearLayout.LayoutParams tiLp = new LinearLayout.LayoutParams(
                    UiTheme.dp(activity, 18), UiTheme.dp(activity, 18));
            tiLp.rightMargin = UiTheme.dp(activity, 8);
            headerRow.addView(titleIcon, tiLp);

            TextView titleTv = new TextView(activity);
            titleTv.setText("自动更换壁纸");
            titleTv.setTextColor(UiTheme.TEXT_PRIMARY);
            titleTv.setTextSize(16.5f);
            titleTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            headerRow.addView(titleTv, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ImageView closeBtn = new ImageView(activity);
            closeBtn.setImageDrawable(new UiTheme.IconDrawable(
                    UiTheme.ICON_CLOSE, UiTheme.TEXT_MUTED, UiTheme.dp(activity, 16)));
            closeBtn.setPadding(UiTheme.dp(activity, 7), UiTheme.dp(activity, 7),
                    UiTheme.dp(activity, 7), UiTheme.dp(activity, 7));
            closeBtn.setBackground(UiTheme.rippleRounded(
                    Color.TRANSPARENT, UiTheme.CYAN_RIPPLE, UiTheme.dpf(activity, 999)));
            closeBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dismiss();
                }
            });
            headerRow.addView(closeBtn);
            headerWrap.addView(headerRow);

            View topLine = new View(activity);
            topLine.setBackground(UiTheme.createNeonHairlineDrawable());
            headerWrap.addView(topLine, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiTheme.dp(activity, 1)));
            shell.addView(headerWrap);

            // 1. Scrollable Body
            ScrollView scroll = new ScrollView(activity);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

            LinearLayout body = new LinearLayout(activity);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(UiTheme.dp(activity, 14), UiTheme.dp(activity, 12),
                    UiTheme.dp(activity, 14), UiTheme.dp(activity, 12));

            // Mode 1: Auto apply after generation succeeds
            LinearLayout afterCard = createSubCard(activity);
            LinearLayout afterTitleRow = new LinearLayout(activity);
            afterTitleRow.setOrientation(LinearLayout.HORIZONTAL);
            afterTitleRow.setGravity(Gravity.CENTER_VERTICAL);

            ImageView sparkIcon = new ImageView(activity);
            sparkIcon.setImageDrawable(new UiTheme.IconDrawable(
                    UiTheme.ICON_SPARK, UiTheme.NEON_CYAN, UiTheme.dp(activity, 15)));
            LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                    UiTheme.dp(activity, 15), UiTheme.dp(activity, 15));
            spLp.rightMargin = UiTheme.dp(activity, 6);
            afterTitleRow.addView(sparkIcon, spLp);

            TextView afterTitle = new TextView(activity);
            afterTitle.setText("生成成功后自动更换");
            afterTitle.setTextColor(UiTheme.TEXT_PRIMARY);
            afterTitle.setTextSize(14f);
            afterTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            afterTitleRow.addView(afterTitle, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            afterCard.addView(afterTitleRow);

            TextView afterDesc = new TextView(activity);
            afterDesc.setText("手动或定时生成的新图保存后立即应用。");
            afterDesc.setTextColor(UiTheme.TEXT_MUTED);
            afterDesc.setTextSize(11.5f);
            afterCard.addView(afterDesc, topMarginParams(activity, 3));

            afterFlow = new UiTheme.FlowLayout(activity, UiTheme.dp(activity, 7), UiTheme.dp(activity, 7));
            afterCard.addView(afterFlow, topMarginParams(activity, 9));
            body.addView(afterCard);

            // Mode 2: Scheduled local gallery rotation
            LinearLayout rotCard = createSubCard(activity);
            LinearLayout rotTitleRow = new LinearLayout(activity);
            rotTitleRow.setOrientation(LinearLayout.HORIZONTAL);
            rotTitleRow.setGravity(Gravity.CENTER_VERTICAL);

            ImageView clockIcon = new ImageView(activity);
            clockIcon.setImageDrawable(new UiTheme.IconDrawable(
                    UiTheme.ICON_CLOCK, UiTheme.NEON_PINK, UiTheme.dp(activity, 15)));
            LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(
                    UiTheme.dp(activity, 15), UiTheme.dp(activity, 15));
            clLp.rightMargin = UiTheme.dp(activity, 6);
            rotTitleRow.addView(clockIcon, clLp);

            TextView rotTitle = new TextView(activity);
            rotTitle.setText("定时轮播本地画廊");
            rotTitle.setTextColor(UiTheme.TEXT_PRIMARY);
            rotTitle.setTextSize(14f);
            rotTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            rotTitleRow.addView(rotTitle, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView freePill = new TextView(activity);
            freePill.setText("不收费");
            freePill.setTextColor(UiTheme.SUCCESS_TEXT);
            freePill.setTextSize(10.5f);
            freePill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            freePill.setPadding(UiTheme.dp(activity, 7), UiTheme.dp(activity, 2.5f),
                    UiTheme.dp(activity, 7), UiTheme.dp(activity, 2.5f));
            freePill.setBackground(UiTheme.roundedStroke(
                    UiTheme.SUCCESS_BG, UiTheme.SUCCESS_BORDER, UiTheme.dp(activity, 1), UiTheme.dpf(activity, 999)));
            rotTitleRow.addView(freePill);
            rotCard.addView(rotTitleRow);

            TextView rotDesc = new TextView(activity);
            rotDesc.setText("使用本地图片，无需联网或 API 密钥。");
            rotDesc.setTextColor(UiTheme.TEXT_MUTED);
            rotDesc.setTextSize(11.5f);
            rotDesc.setLineSpacing(UiTheme.dpf(activity, 2f), 1.0f);
            rotCard.addView(rotDesc, topMarginParams(activity, 3));

            rotationFlow = new UiTheme.FlowLayout(activity, UiTheme.dp(activity, 7), UiTheme.dp(activity, 7));
            rotCard.addView(rotationFlow, topMarginParams(activity, 9));

            // Dual-screen rotation mode (only shown when rotationTarget == 3)
            separateBox = new LinearLayout(activity);
            separateBox.setOrientation(LinearLayout.VERTICAL);
            separateBox.setPadding(UiTheme.dp(activity, 10), UiTheme.dp(activity, 8),
                    UiTheme.dp(activity, 10), UiTheme.dp(activity, 8));
            separateBox.setBackground(UiTheme.roundedStroke(
                    0x4D101536, UiTheme.BORDER_DIVIDER, UiTheme.dp(activity, 1), UiTheme.dpf(activity, 11)));

            TextView separateLabel = new TextView(activity);
            separateLabel.setText("双屏轮播方式");
            separateLabel.setTextColor(UiTheme.TEXT_SECONDARY);
            separateLabel.setTextSize(12f);
            separateLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            separateBox.addView(separateLabel);

            separateFlow = new UiTheme.FlowLayout(activity, UiTheme.dp(activity, 7), UiTheme.dp(activity, 7));
            separateBox.addView(separateFlow, topMarginParams(activity, 7));

            separateHint = new TextView(activity);
            separateHint.setTextColor(UiTheme.TEXT_MUTED);
            separateHint.setTextSize(11f);
            separateHint.setLineSpacing(UiTheme.dpf(activity, 2f), 1.0f);
            separateBox.addView(separateHint, topMarginParams(activity, 6));

            rotCard.addView(separateBox, topMarginParams(activity, 9));

            // Rotation interval & unit selector
            intervalRow = new LinearLayout(activity);
            intervalRow.setOrientation(LinearLayout.HORIZONTAL);
            intervalRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView everyTv = new TextView(activity);
            everyTv.setText("每隔");
            everyTv.setTextColor(UiTheme.TEXT_SECONDARY);
            everyTv.setTextSize(13f);
            intervalRow.addView(everyTv);

            intervalEdit = new EditText(activity);
            intervalEdit.setInputType(InputType.TYPE_CLASS_NUMBER);
            intervalEdit.setGravity(Gravity.CENTER);
            intervalEdit.setSingleLine(true);
            intervalEdit.setHint("1-999");
            intervalEdit.setTextSize(14f);
            intervalEdit.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            UiTheme.styleDarkInput(intervalEdit, activity, 10f);
            intervalEdit.setPadding(UiTheme.dp(activity, 6), UiTheme.dp(activity, 6),
                    UiTheme.dp(activity, 6), UiTheme.dp(activity, 6));
            intervalEdit.setText(String.valueOf(initialCount));
            intervalEdit.setSelection(intervalEdit.getText().length());
            intervalEdit.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    clearError();
                }
            });
            LinearLayout.LayoutParams ieLp = new LinearLayout.LayoutParams(
                    UiTheme.dp(activity, 58), ViewGroup.LayoutParams.WRAP_CONTENT);
            ieLp.leftMargin = UiTheme.dp(activity, 6);
            ieLp.rightMargin = UiTheme.dp(activity, 7);
            intervalRow.addView(intervalEdit, ieLp);

            unitFlow = new UiTheme.FlowLayout(activity, UiTheme.dp(activity, 6), UiTheme.dp(activity, 6));
            intervalRow.addView(unitFlow, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            rotCard.addView(intervalRow, topMarginParams(activity, 10));

            body.addView(rotCard, topMarginParams(activity, 10));

            // Coexistence / overlap notice
            conflictBox = new LinearLayout(activity);
            conflictBox.setOrientation(LinearLayout.HORIZONTAL);
            conflictBox.setGravity(Gravity.CENTER_VERTICAL);
            conflictBox.setPadding(UiTheme.dp(activity, 10), UiTheme.dp(activity, 7),
                    UiTheme.dp(activity, 10), UiTheme.dp(activity, 7));

            conflictIconDrawable = new UiTheme.IconDrawable(
                    UiTheme.ICON_ALERT, UiTheme.TEXT_MUTED, UiTheme.dp(activity, 14));
            ImageView conflictIcon = new ImageView(activity);
            conflictIcon.setImageDrawable(conflictIconDrawable);
            LinearLayout.LayoutParams ciLp = new LinearLayout.LayoutParams(
                    UiTheme.dp(activity, 14), UiTheme.dp(activity, 14));
            ciLp.rightMargin = UiTheme.dp(activity, 7);
            conflictBox.addView(conflictIcon, ciLp);

            conflictText = new TextView(activity);
            conflictText.setTextSize(11.5f);
            conflictText.setLineSpacing(UiTheme.dpf(activity, 2f), 1.0f);
            conflictBox.addView(conflictText, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            body.addView(conflictBox, topMarginParams(activity, 10));

            // Live Status Box (Next rotation + Recent status)
            LinearLayout statusBox = createSubCard(activity);

            LinearLayout nextRow = new LinearLayout(activity);
            nextRow.setOrientation(LinearLayout.HORIZONTAL);
            nextRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView nextLabel = new TextView(activity);
            nextLabel.setText("下次轮播");
            nextLabel.setTextColor(UiTheme.TEXT_MUTED);
            nextLabel.setTextSize(12f);
            nextRow.addView(nextLabel);

            nextRotationValue = new TextView(activity);
            nextRotationValue.setText("未开启");
            nextRotationValue.setTextColor(UiTheme.TEXT_MUTED);
            nextRotationValue.setTextSize(12f);
            nextRotationValue.setGravity(Gravity.END);
            nextRotationValue.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            LinearLayout.LayoutParams nvLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            nvLp.leftMargin = UiTheme.dp(activity, 10);
            nextRow.addView(nextRotationValue, nvLp);
            statusBox.addView(nextRow);

            View statusDiv = new View(activity);
            statusDiv.setBackgroundColor(UiTheme.BORDER_DIVIDER);
            LinearLayout.LayoutParams sdLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiTheme.dp(activity, 1));
            sdLp.topMargin = UiTheme.dp(activity, 7);
            sdLp.bottomMargin = UiTheme.dp(activity, 7);
            statusBox.addView(statusDiv, sdLp);

            LinearLayout recentRow = new LinearLayout(activity);
            recentRow.setOrientation(LinearLayout.HORIZONTAL);
            recentRow.setGravity(Gravity.TOP);

            TextView recentLabel = new TextView(activity);
            recentLabel.setText("最近更换");
            recentLabel.setTextColor(UiTheme.TEXT_MUTED);
            recentLabel.setTextSize(12f);
            recentRow.addView(recentLabel);

            recentStatusValue = new TextView(activity);
            recentStatusValue.setText("暂无更换记录");
            recentStatusValue.setTextColor(UiTheme.TEXT_SECONDARY);
            recentStatusValue.setTextSize(12f);
            recentStatusValue.setGravity(Gravity.END);
            recentStatusValue.setLineSpacing(UiTheme.dpf(activity, 2f), 1.0f);
            LinearLayout.LayoutParams rvLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            rvLp.leftMargin = UiTheme.dp(activity, 10);
            recentRow.addView(recentStatusValue, rvLp);
            statusBox.addView(recentRow);

            body.addView(statusBox, topMarginParams(activity, 10));

            // Concise tips: save rule only + Xiaomi lockscreen note
            TextView tipsTv = new TextView(activity);
            tipsTv.setText("• 满一个周期后开始轮播。休眠和省电模式可能推迟更换。\n"
                    + "• 小米主题或锁屏画报可能限制锁屏更换。");
            tipsTv.setTextColor(UiTheme.TEXT_MUTED);
            tipsTv.setTextSize(11.5f);
            tipsTv.setLineSpacing(UiTheme.dpf(activity, 3f), 1.0f);
            tipsTv.setPadding(UiTheme.dp(activity, 2), UiTheme.dp(activity, 2),
                    UiTheme.dp(activity, 2), 0);
            body.addView(tipsTv, topMarginParams(activity, 9));

            scroll.addView(body);
            shell.addView(scroll);

            // 2. Footer (pinned)
            LinearLayout footer = new LinearLayout(activity);
            footer.setOrientation(LinearLayout.VERTICAL);

            View bottomLine = new View(activity);
            bottomLine.setBackground(UiTheme.createNeonHairlineDrawable());
            footer.addView(bottomLine, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiTheme.dp(activity, 1)));

            LinearLayout footerInner = new LinearLayout(activity);
            footerInner.setOrientation(LinearLayout.VERTICAL);
            footerInner.setPadding(UiTheme.dp(activity, 14), UiTheme.dp(activity, 10),
                    UiTheme.dp(activity, 14), UiTheme.dp(activity, 13));

            errorBanner = new TextView(activity);
            errorBanner.setTextColor(UiTheme.ERROR_TEXT);
            errorBanner.setTextSize(12f);
            errorBanner.setLineSpacing(UiTheme.dpf(activity, 2f), 1.0f);
            errorBanner.setPadding(UiTheme.dp(activity, 10), UiTheme.dp(activity, 7),
                    UiTheme.dp(activity, 10), UiTheme.dp(activity, 7));
            errorBanner.setBackground(UiTheme.roundedStroke(
                    UiTheme.ERROR_BG, UiTheme.ERROR_BORDER, UiTheme.dp(activity, 1), UiTheme.dpf(activity, 10)));
            errorBanner.setVisibility(View.GONE);
            LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ebLp.bottomMargin = UiTheme.dp(activity, 9);
            footerInner.addView(errorBanner, ebLp);

            LinearLayout btnRow = new LinearLayout(activity);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);

            TextView cancelBtn = new TextView(activity);
            cancelBtn.setText("取消");
            cancelBtn.setTextColor(UiTheme.TEXT_PRIMARY);
            cancelBtn.setTextSize(14f);
            cancelBtn.setGravity(Gravity.CENTER);
            cancelBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            cancelBtn.setBackground(UiTheme.jellyGlass(activity, 13f, 0x668DA8FF));
            cancelBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dismiss();
                }
            });
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, UiTheme.dp(activity, 42), 1f);
            cLp.rightMargin = UiTheme.dp(activity, 10);
            btnRow.addView(cancelBtn, cLp);

            TextView saveBtn = new TextView(activity);
            saveBtn.setText("保存");
            saveBtn.setTextColor(UiTheme.TEXT_ON_JELLY);
            saveBtn.setTextSize(14f);
            saveBtn.setGravity(Gravity.CENTER);
            saveBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            saveBtn.setShadowLayer(UiTheme.dpf(activity, 3.5f), 0f, UiTheme.dpf(activity, 1), 0x66120828);
            saveBtn.setBackground(UiTheme.jellyPrimary(activity, 13f));
            saveBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    handleSave();
                }
            });
            btnRow.addView(saveBtn, new LinearLayout.LayoutParams(0, UiTheme.dp(activity, 42), 1.25f));
            footerInner.addView(btnRow);

            footer.addView(footerInner);
            shell.addView(footer);

            renderAfterChips();
            renderRotationChips();
            renderSeparateChips();
            renderUnitChips();
            updateDynamicFormHints();

            return shell;
        }

        private void renderAfterChips() {
            afterFlow.removeAllViews();
            for (int i = 0; i < TARGET_LABELS.length; i++) {
                final int idx = i;
                TextView chip = createTargetChip(TARGET_LABELS[i], idx == afterTarget, idx == 0, true);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (afterTarget == idx) {
                            return;
                        }
                        afterTarget = idx;
                        clearError();
                        renderAfterChips();
                        updateDynamicFormHints();
                    }
                });
                afterFlow.addView(chip);
            }
        }

        private void renderRotationChips() {
            rotationFlow.removeAllViews();
            for (int i = 0; i < TARGET_LABELS.length; i++) {
                final int idx = i;
                TextView chip = createTargetChip(TARGET_LABELS[i], idx == rotationTarget, idx == 0, false);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (rotationTarget == idx) {
                            return;
                        }
                        rotationTarget = idx;
                        clearError();
                        renderRotationChips();
                        updateDynamicFormHints();
                    }
                });
                rotationFlow.addView(chip);
            }
        }

        private void renderSeparateChips() {
            separateFlow.removeAllViews();
            for (int i = 0; i < 2; i++) {
                final boolean random = i == 1;
                boolean selected = separateRandom == random;
                TextView chip = createTargetChip(random ? "各自随机" : "同一张图", selected, false, false);
                chip.setSelected(selected);
                chip.setOnClickListener(v -> {
                    if (separateRandom == random) return;
                    separateRandom = random;
                    clearError();
                    renderSeparateChips();
                    updateDynamicFormHints();
                });
                separateFlow.addView(chip);
            }
        }

        private void renderUnitChips() {
            unitFlow.removeAllViews();
            rotationUnit = clampIndex(rotationUnit, units);
            for (int i = 0; i < units.length; i++) {
                final int idx = i == 0 ? WallpaperPolicy.MINUTES : i - 1;
                boolean selected = (idx == rotationUnit);
                TextView chip = new TextView(activity);
                chip.setText(units[idx]);
                chip.setTextSize(12.5f);
                chip.setSingleLine(true);
                chip.setPadding(UiTheme.dp(activity, 10), UiTheme.dp(activity, 6),
                        UiTheme.dp(activity, 10), UiTheme.dp(activity, 6));
                if (selected) {
                    chip.setTextColor(UiTheme.TEXT_ON_JELLY);
                    chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                    chip.setShadowLayer(UiTheme.dpf(activity, 3f), 0f, UiTheme.dpf(activity, 1), 0x66120828);
                    chip.setBackground(UiTheme.jellyPink(activity, 999f));
                } else {
                    chip.setTextColor(UiTheme.TEXT_SECONDARY);
                    chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                    chip.setBackground(UiTheme.jellyGlass(activity, 999f, 0x558DA8FF));
                }
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (rotationUnit == idx) {
                            return;
                        }
                        rotationUnit = idx;
                        clearError();
                        renderUnitChips();
                    }
                });
                unitFlow.addView(chip);
            }
        }

        private TextView createTargetChip(String label, boolean selected, boolean isOffOption, boolean cyanStyle) {
            TextView chip = new TextView(activity);
            chip.setText(label);
            chip.setTextSize(12.5f);
            chip.setSingleLine(true);
            chip.setPadding(UiTheme.dp(activity, 12), UiTheme.dp(activity, 6.5f),
                    UiTheme.dp(activity, 12), UiTheme.dp(activity, 6.5f));
            if (selected) {
                chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                if (isOffOption) {
                    chip.setTextColor(UiTheme.TEXT_PRIMARY);
                    chip.setBackground(UiTheme.rippleStroke(
                            0xCC2A3163, 0xCC9EB8FF, UiTheme.dp(activity, 1.2f),
                            UiTheme.CYAN_RIPPLE, UiTheme.dpf(activity, 999)));
                } else {
                    chip.setTextColor(UiTheme.TEXT_ON_JELLY);
                    chip.setShadowLayer(UiTheme.dpf(activity, 3f), 0f, UiTheme.dpf(activity, 1), 0x66120828);
                    chip.setBackground(cyanStyle
                            ? UiTheme.jellyCyan(activity, 999f)
                            : UiTheme.jellyPink(activity, 999f));
                }
            } else {
                chip.setTextColor(UiTheme.TEXT_SECONDARY);
                chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                chip.setBackground(UiTheme.jellyGlass(activity, 999f, 0x508DA8FF));
            }
            return chip;
        }

        private void updateDynamicFormHints() {
            boolean showSeparate = (rotationTarget == 3);
            separateBox.setVisibility(showSeparate ? View.VISIBLE : View.GONE);
            separateHint.setText(separateRandom
                    ? "桌面和锁屏随机选用不同图片。画廊只有一张时共用。"
                    : "按画廊顺序轮播，桌面和锁屏同步显示同一张图。");

            intervalRow.setAlpha(rotationTarget == 0 ? 0.62f : 1.0f);

            boolean overlap = (afterTarget & rotationTarget) != 0;
            if (overlap) {
                conflictBox.setBackground(UiTheme.roundedStroke(
                        UiTheme.WARN_BG, UiTheme.WARN_BORDER, UiTheme.dp(activity, 1), UiTheme.dpf(activity, 11)));
                conflictIconDrawable.setColor(UiTheme.WARN_TEXT);
                conflictText.setTextColor(UiTheme.WARN_TEXT);
                conflictText.setText("两种模式选中了同一屏幕，以最后一次成功更换为准。");
            } else {
                conflictBox.setBackground(UiTheme.roundedStroke(
                        UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, UiTheme.dp(activity, 1), UiTheme.dpf(activity, 11)));
                conflictIconDrawable.setColor(UiTheme.NEON_CYAN);
                conflictText.setTextColor(UiTheme.TEXT_SECONDARY);
                conflictText.setText("两种模式可以同时开启，分别更换桌面和锁屏。");
            }
        }

        private void handleSave() {
            clearError();
            hideDialogKeyboard();

            String raw = intervalEdit.getText() != null ? intervalEdit.getText().toString().trim() : "";
            int countVal = WallpaperPolicy.parseInterval(raw, rotationTarget, initialCount);
            if (countVal == 0) {
                showError("轮播间隔需为 1–999 的整数");
                intervalEdit.requestFocus();
                return;
            }

            String err = engine.saveWallpaper(afterTarget, rotationTarget, countVal, rotationUnit, separateRandom);
            if (err != null) {
                showError(err);
                return;
            }
            dismissQuietly(dialog);
            if (onSavedListener != null) {
                onSavedListener.onSaved();
            }
        }

        private void showError(String msg) {
            errorBanner.setText(msg);
            errorBanner.setVisibility(View.VISIBLE);
        }

        private void clearError() {
            if (errorBanner != null && errorBanner.getVisibility() == View.VISIBLE) {
                errorBanner.setVisibility(View.GONE);
            }
        }

        private void hideDialogKeyboard() {
            if (intervalEdit == null) {
                return;
            }
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(intervalEdit.getWindowToken(), 0);
            }
            intervalEdit.clearFocus();
        }
    }

    // ==================== Shared Dialog Helpers ====================

    private static void styleDialogWindow(Activity activity, AlertDialog dialog, boolean hasInput) {
        Window w = dialog.getWindow();
        if (w == null) {
            return;
        }
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(0.66f);
        if (hasInput) {
            w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        }
        int screenW = activity.getResources().getDisplayMetrics().widthPixels;
        int sideMargin = UiTheme.dp(activity, 18);
        int targetW = Math.min(screenW - sideMargin * 2, UiTheme.dp(activity, 430));
        if (targetW > 0) {
            w.setLayout(targetW, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private static LinearLayout createSubCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(UiTheme.roundedStroke(
                UiTheme.BG_SOFT, UiTheme.BORDER_GLASS, UiTheme.dp(context, 1), UiTheme.dpf(context, 14)));
        card.setPadding(UiTheme.dp(context, 12), UiTheme.dp(context, 10),
                UiTheme.dp(context, 12), UiTheme.dp(context, 11));
        return card;
    }

    private static LinearLayout.LayoutParams topMarginParams(Context context, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiTheme.dp(context, topDp);
        return lp;
    }

    private static int clampTarget(int target) {
        return (target >= 0 && target <= 3) ? target : 0;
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

    private static void dismissQuietly(AlertDialog dialog) {
        if (dialog != null && dialog.isShowing()) {
            try {
                dialog.dismiss();
            } catch (Exception ignored) {
            }
        }
    }

    /**
     * Vertical 3-part dialog shell (header, scrollable body, footer) that wraps content cleanly
     * while guaranteeing header and footer remain visible on short screens or with IME open.
     */
    private static final class DialogShellLayout extends ViewGroup {
        private final int maxHeightPx;

        DialogShellLayout(Context context, int maxHeightPx) {
            super(context);
            this.maxHeightPx = maxHeightPx;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int widthMode = MeasureSpec.getMode(widthMeasureSpec);
            int width = MeasureSpec.getSize(widthMeasureSpec);
            if (widthMode == MeasureSpec.UNSPECIFIED || width <= 0) {
                int screenW = getResources().getDisplayMetrics().widthPixels;
                width = Math.min(screenW - UiTheme.dp(getContext(), 36), UiTheme.dp(getContext(), 430));
            }
            int padL = getPaddingLeft();
            int padR = getPaddingRight();
            int padT = getPaddingTop();
            int padB = getPaddingBottom();
            int contentW = Math.max(0, width - padL - padR);
            int childWSpec = MeasureSpec.makeMeasureSpec(contentW, MeasureSpec.EXACTLY);

            int heightMode = MeasureSpec.getMode(heightMeasureSpec);
            int heightSize = MeasureSpec.getSize(heightMeasureSpec);
            int availH = (heightMode == MeasureSpec.UNSPECIFIED || heightSize <= 0)
                    ? maxHeightPx
                    : Math.min(heightSize, maxHeightPx);
            int contentMaxH = Math.max(0, availH - padT - padB);

            View header = getChildCount() > 0 ? getChildAt(0) : null;
            View body = getChildCount() > 1 ? getChildAt(1) : null;
            View footer = getChildCount() > 2 ? getChildAt(2) : null;

            int usedH = 0;
            if (header != null && header.getVisibility() != GONE) {
                header.measure(childWSpec, MeasureSpec.makeMeasureSpec(contentMaxH, MeasureSpec.AT_MOST));
                usedH += header.getMeasuredHeight();
            }
            if (footer != null && footer.getVisibility() != GONE) {
                int rem = Math.max(0, contentMaxH - usedH);
                footer.measure(childWSpec, MeasureSpec.makeMeasureSpec(rem, MeasureSpec.AT_MOST));
                usedH += footer.getMeasuredHeight();
            }
            if (body != null && body.getVisibility() != GONE) {
                int rem = Math.max(0, contentMaxH - usedH);
                body.measure(childWSpec, MeasureSpec.makeMeasureSpec(rem, MeasureSpec.AT_MOST));
                usedH += body.getMeasuredHeight();
            }

            setMeasuredDimension(width, resolveSize(usedH + padT + padB, heightMeasureSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int x = getPaddingLeft();
            int y = getPaddingTop();
            int count = getChildCount();
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) {
                    continue;
                }
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                child.layout(x, y, x + cw, y + ch);
                y += ch;
            }
        }
    }
}
