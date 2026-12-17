package cn.shijing.wallpaper;

import android.content.Context;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

final class WallpaperViewerOverlay extends FrameLayout {

    interface Host {
        void onLoadFull(Uri uri, ImageView target);
        void onSetWallpaper(Uri uri);
        void onShareWallpaper(Uri uri);
        void onViewerVisibilityChanged(boolean visible);
    }

    private final Host host;
    private final ImageView photoView;
    private final LinearLayout topContainer;
    private final LinearLayout topBar;
    private final LinearLayout bottomContainer;
    private final LinearLayout bottomBar;
    private final TextView counterText;
    private final ImageView prevButton;
    private final ImageView nextButton;

    private final List<Uri> items = new ArrayList<>();
    private int currentIndex = -1;
    private int insetTop;
    private int insetBottom;
    private int insetLeft;
    private int insetRight;

    WallpaperViewerOverlay(Context context, Host host) {
        super(context);
        this.host = host;
        setBackgroundColor(UiTheme.BG_OVERLAY);
        setClickable(true);
        setFocusable(true);
        setVisibility(GONE);

        photoView = new ImageView(context);
        photoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(photoView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Top cyber-glass bar
        topContainer = new LinearLayout(context);
        topContainer.setOrientation(LinearLayout.VERTICAL);

        topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(0xCC0C0F26);

        ImageView closeBtn = createCircleIconButton(context, UiTheme.ICON_CLOSE, "关闭预览");
        closeBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        topBar.addView(closeBtn);

        LinearLayout titleGroup = new LinearLayout(context);
        titleGroup.setOrientation(LinearLayout.VERTICAL);
        titleGroup.setGravity(Gravity.CENTER_HORIZONTAL);

        counterText = new TextView(context);
        counterText.setTextColor(UiTheme.TEXT_PRIMARY);
        counterText.setTextSize(15f);
        counterText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleGroup.addView(counterText);

        TextView pathText = new TextView(context);
        pathText.setText("Pictures/流光壁纸");
        pathText.setTextColor(UiTheme.TEXT_SECONDARY);
        pathText.setTextSize(11f);
        titleGroup.addView(pathText);

        topBar.addView(titleGroup, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        View spacer = new View(context);
        topBar.addView(spacer, new LinearLayout.LayoutParams(UiTheme.dp(context, 40), UiTheme.dp(context, 40)));

        topContainer.addView(topBar, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        View topLine = new View(context);
        topLine.setBackground(UiTheme.createNeonHairlineDrawable());
        topContainer.addView(topLine, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, UiTheme.dp(context, 1)));

        LayoutParams topLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        topLp.gravity = Gravity.TOP;
        addView(topContainer, topLp);

        // Prev / Next glass buttons
        prevButton = createCircleIconButton(context, UiTheme.ICON_CHEVRON_LEFT, "上一张");
        prevButton.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentIndex > 0) {
                    showIndex(currentIndex - 1);
                }
            }
        });
        LayoutParams prevLp = new LayoutParams(UiTheme.dp(context, 42), UiTheme.dp(context, 42));
        prevLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        prevLp.leftMargin = UiTheme.dp(context, 12);
        addView(prevButton, prevLp);

        nextButton = createCircleIconButton(context, UiTheme.ICON_CHEVRON_RIGHT, "下一张");
        nextButton.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (currentIndex >= 0 && currentIndex + 1 < items.size()) {
                    showIndex(currentIndex + 1);
                }
            }
        });
        LayoutParams nextLp = new LayoutParams(UiTheme.dp(context, 42), UiTheme.dp(context, 42));
        nextLp.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
        nextLp.rightMargin = UiTheme.dp(context, 12);
        addView(nextButton, nextLp);

        // Bottom cyber-glass action bar
        bottomContainer = new LinearLayout(context);
        bottomContainer.setOrientation(LinearLayout.VERTICAL);

        View bottomLine = new View(context);
        bottomLine.setBackground(UiTheme.createNeonHairlineDrawable());
        bottomContainer.addView(bottomLine, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, UiTheme.dp(context, 1)));

        bottomBar = new LinearLayout(context);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setBackgroundColor(0xD90C0F26);

        LinearLayout shareBtn = createActionPill(context, UiTheme.ICON_SHARE, "系统分享", false);
        shareBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Uri current = currentUri();
                if (current != null) {
                    host.onShareWallpaper(current);
                }
            }
        });
        LinearLayout.LayoutParams shareLp = new LinearLayout.LayoutParams(0, UiTheme.dp(context, 46), 1f);
        shareLp.rightMargin = UiTheme.dp(context, 10);
        bottomBar.addView(shareBtn, shareLp);

        LinearLayout wallpaperBtn = createActionPill(context, UiTheme.ICON_WALLPAPER, "设为壁纸", true);
        wallpaperBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Uri current = currentUri();
                if (current != null) {
                    host.onSetWallpaper(current);
                }
            }
        });
        bottomBar.addView(wallpaperBtn, new LinearLayout.LayoutParams(0, UiTheme.dp(context, 46), 1.15f));

        bottomContainer.addView(bottomBar, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        LayoutParams bottomLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        bottomLp.gravity = Gravity.BOTTOM;
        addView(bottomContainer, bottomLp);

        applyInsetPadding();
    }

    private ImageView createCircleIconButton(Context context, int iconType, String desc) {
        int size = UiTheme.dp(context, 40);
        ImageView btn = new ImageView(context);
        btn.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        btn.setScaleType(ImageView.ScaleType.CENTER);
        btn.setContentDescription(desc);
        btn.setImageDrawable(new UiTheme.IconDrawable(iconType, UiTheme.TEXT_PRIMARY, UiTheme.dp(context, 20)));
        btn.setBackground(UiTheme.jellyGlass(context, 999f, 0x772DF2FF));
        return btn;
    }

    private LinearLayout createActionPill(Context context, int iconType, String label, boolean primary) {
        LinearLayout pill = new LinearLayout(context);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER);
        pill.setClickable(true);
        pill.setFocusable(true);
        if (primary) {
            pill.setBackground(UiTheme.jellyPrimary(context, 16f));
        } else {
            pill.setBackground(UiTheme.jellyGlass(context, 16f, 0x802DF2FF));
        }

        ImageView icon = new ImageView(context);
        icon.setImageDrawable(new UiTheme.IconDrawable(iconType, UiTheme.TEXT_ON_JELLY, UiTheme.dp(context, 18)));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                UiTheme.dp(context, 18), UiTheme.dp(context, 18));
        iconLp.rightMargin = UiTheme.dp(context, 8);
        pill.addView(icon, iconLp);

        TextView text = new TextView(context);
        text.setText(label);
        text.setTextColor(UiTheme.TEXT_ON_JELLY);
        text.setTextSize(14.5f);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        if (primary) {
            text.setShadowLayer(UiTheme.dpf(context, 4), 0f, UiTheme.dpf(context, 1), 0x66120828);
        }
        pill.addView(text);

        return pill;
    }

    void applyInsets(int top, int bottom, int left, int right) {
        this.insetTop = top;
        this.insetBottom = bottom;
        this.insetLeft = left;
        this.insetRight = right;
        applyInsetPadding();
    }

    private void applyInsetPadding() {
        Context c = getContext();
        int h = UiTheme.dp(c, 16);
        int v = UiTheme.dp(c, 10);
        topBar.setPadding(h + insetLeft, v + insetTop, h + insetRight, v);
        bottomBar.setPadding(h + insetLeft, UiTheme.dp(c, 12), h + insetRight, UiTheme.dp(c, 14) + insetBottom);

        LayoutParams prevLp = (LayoutParams) prevButton.getLayoutParams();
        prevLp.leftMargin = UiTheme.dp(c, 12) + insetLeft;
        prevButton.setLayoutParams(prevLp);

        LayoutParams nextLp = (LayoutParams) nextButton.getLayoutParams();
        nextLp.rightMargin = UiTheme.dp(c, 12) + insetRight;
        nextButton.setLayoutParams(nextLp);
    }

    void show(List<Uri> uris, int index) {
        items.clear();
        if (uris != null) {
            items.addAll(uris);
        }
        if (items.isEmpty()) {
            dismiss();
            return;
        }
        int safeIndex = Math.max(0, Math.min(index, items.size() - 1));
        boolean wasVisible = isShowing();
        setVisibility(VISIBLE);
        showIndex(safeIndex);
        if (!wasVisible) {
            setAlpha(0f);
            animate().alpha(1f).setDuration(180).start();
            host.onViewerVisibilityChanged(true);
        }
    }

    void updateList(List<Uri> uris) {
        if (!isShowing()) {
            return;
        }
        Uri active = currentUri();
        items.clear();
        if (uris != null) {
            items.addAll(uris);
        }
        if (items.isEmpty()) {
            dismiss();
            return;
        }
        int found = active != null ? items.indexOf(active) : -1;
        if (found >= 0) {
            currentIndex = found;
            updateChrome();
        } else {
            showIndex(Math.min(Math.max(0, currentIndex), items.size() - 1));
        }
    }

    void dismiss() {
        if (!isShowing()) {
            return;
        }
        animate().cancel();
        setVisibility(GONE);
        photoView.setImageDrawable(null);
        currentIndex = -1;
        host.onViewerVisibilityChanged(false);
    }

    boolean isShowing() {
        return getVisibility() == VISIBLE;
    }

    private Uri currentUri() {
        if (currentIndex >= 0 && currentIndex < items.size()) {
            return items.get(currentIndex);
        }
        return null;
    }

    private void showIndex(int index) {
        currentIndex = index;
        Uri uri = currentUri();
        photoView.setImageDrawable(null);
        if (uri != null) {
            host.onLoadFull(uri, photoView);
        }
        updateChrome();
    }

    private void updateChrome() {
        counterText.setText((currentIndex + 1) + " / " + items.size());
        boolean multi = items.size() > 1;
        prevButton.setVisibility(multi && currentIndex > 0 ? VISIBLE : GONE);
        nextButton.setVisibility(multi && currentIndex + 1 < items.size() ? VISIBLE : GONE);
    }
}
