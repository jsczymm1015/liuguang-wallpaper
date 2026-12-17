package cn.shijing.wallpaper;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

final class SceneryHeroView extends FrameLayout {

    // Sky, aurora, cosmos paints
    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint horizonGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint auroraCyanPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint auroraPinkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shootPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Planet paints
    private final Paint planetGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint planetBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint planetRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringBackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringFrontPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint moonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // City & neon paints
    private final Paint beamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint farCityPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint midCityPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cityRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint windowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint neonSignPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint neonStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Ground / water reflection & grid paints
    private final Paint groundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint reflectPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Floating 3D candy jellies paints (4 jellies, local-space shaders)
    private final Paint[] jellyAuraPaints = new Paint[4];
    private final Paint[] jellyBodyPaints = new Paint[4];
    private final Paint jellyGlossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint jellyCausticPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint jellyRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint jellySpotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Interactive ripple, scanline, outer glass frame
    private final Paint ripplePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scanlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint frameRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint frameSpecularPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Reusable paths & rects
    private final Path auroraPath = new Path();
    private final Path starPath = new Path();
    private final Path beamPath = new Path();
    private final Path farCityPath = new Path();
    private final RectF ringRect = new RectF();
    private final RectF tempRect = new RectF();
    private final RectF frameRect = new RectF();

    // Deterministic starfield (xFrac, yFrac, sizeMul, phaseOffset)
    private static final float[][] STARS = {
            {0.06f, 0.14f, 1.0f, 0.1f}, {0.13f, 0.28f, 0.7f, 1.4f}, {0.22f, 0.12f, 1.3f, 2.2f},
            {0.31f, 0.22f, 0.8f, 0.8f}, {0.39f, 0.10f, 1.4f, 3.1f}, {0.48f, 0.18f, 0.9f, 4.0f},
            {0.56f, 0.11f, 1.1f, 1.9f}, {0.63f, 0.26f, 0.8f, 5.2f}, {0.77f, 0.13f, 1.3f, 2.7f},
            {0.84f, 0.24f, 0.9f, 0.4f}, {0.91f, 0.16f, 1.2f, 3.9f}, {0.95f, 0.33f, 0.8f, 1.1f},
            {0.18f, 0.41f, 0.7f, 4.6f}, {0.46f, 0.34f, 0.8f, 2.5f}, {0.88f, 0.39f, 1.0f, 5.5f}
    };

    // Deterministic mid-ground skyscrapers: {xStartFrac, widthFrac, heightFrac, accentType(0=cyan,1=pink,2=violet)}
    private static final float[][] TOWERS = {
            {0.00f, 0.075f, 0.26f, 0f},
            {0.065f, 0.068f, 0.34f, 1f},
            {0.135f, 0.082f, 0.22f, 2f},
            {0.215f, 0.060f, 0.30f, 0f},
            {0.280f, 0.088f, 0.39f, 1f},
            {0.372f, 0.056f, 0.25f, 0f},
            {0.445f, 0.078f, 0.33f, 2f},
            {0.530f, 0.064f, 0.28f, 1f},
            {0.600f, 0.085f, 0.36f, 0f},
            {0.692f, 0.070f, 0.24f, 2f},
            {0.768f, 0.082f, 0.35f, 1f},
            {0.854f, 0.068f, 0.29f, 0f},
            {0.924f, 0.080f, 0.33f, 1f}
    };

    // Floating jelly base positions & radii: {xFrac, yFrac, radiusDp, bobSpeed, phase}
    private static final float[][] JELLIES = {
            {0.27f, 0.42f, 12.0f, 1.0f, 0.2f},
            {0.84f, 0.46f, 10.5f, 1.2f, 2.1f},
            {0.52f, 0.23f, 8.2f, 1.5f, 4.0f},
            {0.12f, 0.52f, 7.2f, 1.3f, 5.2f}
    };

    // Interactive touch ripple pool (zero per-frame alloc)
    private static final int MAX_RIPPLES = 3;
    private final float[] rippleX = new float[MAX_RIPPLES];
    private final float[] rippleY = new float[MAX_RIPPLES];
    private final float[] rippleAge = new float[]{-1f, -1f, -1f};
    private int nextRippleSlot;
    private float jellyBounce;
    private float tapMeteorProgress = -1f;
    private float tapMeteorStartX;
    private float tapMeteorStartY;

    // Animation state
    private float animTime;
    private long lastFrameNs;
    private boolean busy;
    private ValueAnimator ambientAnimator;

    // Overlay views
    private final TextView resolutionPill;
    private final View statusDot;
    private final TextView statusValueText;
    private final TextView nextRunText;

    private final float cornerRadiusPx;
    private final float dp1;
    private float planetRadius;

    SceneryHeroView(Context context) {
        super(context);
        setWillNotDraw(false);
        dp1 = UiTheme.dpf(context, 1);
        cornerRadiusPx = UiTheme.dpf(context, 22);
        UiTheme.applyRoundClip(this, cornerRadiusPx);
        setElevation(UiTheme.dpf(context, 4));

        initPaints();
        int padH = UiTheme.dp(context, 14);

        // Top overlay row: Brand title + Resolution pill
        LinearLayout topRow = new LinearLayout(context);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleGroup = new LinearLayout(context);
        titleGroup.setOrientation(LinearLayout.HORIZONTAL);
        titleGroup.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleView = new TextView(context);
        titleView.setText("流光壁纸");
        titleView.setTextColor(0xFFF6FAFF);
        titleView.setTextSize(19.5f);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleView.setLetterSpacing(0.06f);
        titleView.setShadowLayer(UiTheme.dpf(context, 6), 0f, 0f, 0xCC2DF2FF);
        titleGroup.addView(titleView);

        TextView tagPill = new TextView(context);
        tagPill.setText("CYBER");
        tagPill.setTextColor(0xFFFFB5EE);
        tagPill.setTextSize(9.5f);
        tagPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tagPill.setLetterSpacing(0.08f);
        tagPill.setPadding(UiTheme.dp(context, 6), UiTheme.dp(context, 2),
                UiTheme.dp(context, 6), UiTheme.dp(context, 2));
        tagPill.setBackground(UiTheme.roundedStroke(
                0x52FF4FD8, 0x99FF8AE4, UiTheme.dp(context, 1), UiTheme.dpf(context, 999)));
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tagLp.leftMargin = UiTheme.dp(context, 7);
        titleGroup.addView(tagPill, tagLp);

        topRow.addView(titleGroup, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        resolutionPill = new TextView(context);
        resolutionPill.setText("—");
        resolutionPill.setTextColor(0xFFD6FBFF);
        resolutionPill.setTextSize(11f);
        resolutionPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        resolutionPill.setBackground(UiTheme.roundedStroke(
                0x8C0D1230, 0x992DF2FF, UiTheme.dp(context, 1), UiTheme.dpf(context, 999)));
        resolutionPill.setPadding(UiTheme.dp(context, 9), UiTheme.dp(context, 3.5f),
                UiTheme.dp(context, 9), UiTheme.dp(context, 3.5f));
        resolutionPill.setSingleLine(true);
        topRow.addView(resolutionPill);

        LayoutParams topLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        topLp.gravity = Gravity.TOP;
        topLp.setMargins(padH, UiTheme.dp(context, 12), padH, 0);
        addView(topRow, topLp);

        // Bottom integrated cyber status strip (replaces redundant separate status card)
        LinearLayout bottomStrip = new LinearLayout(context);
        bottomStrip.setOrientation(LinearLayout.HORIZONTAL);
        bottomStrip.setGravity(Gravity.CENTER_VERTICAL);
        bottomStrip.setBackgroundColor(0xAD0A0D24);
        bottomStrip.setPadding(padH, UiTheme.dp(context, 6), padH, UiTheme.dp(context, 7));

        statusDot = new View(context);
        statusDot.setBackground(UiTheme.rounded(UiTheme.NEON_CYAN, UiTheme.dpf(context, 999)));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                UiTheme.dp(context, 7), UiTheme.dp(context, 7));
        dotLp.rightMargin = UiTheme.dp(context, 6);
        bottomStrip.addView(statusDot, dotLp);

        statusValueText = new TextView(context);
        statusValueText.setText("就绪");
        statusValueText.setTextColor(UiTheme.TEXT_PRIMARY);
        statusValueText.setTextSize(11.5f);
        statusValueText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        statusValueText.setSingleLine(true);
        statusValueText.setEllipsize(TextUtils.TruncateAt.END);
        bottomStrip.addView(statusValueText, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        ImageView clockMini = new ImageView(context);
        clockMini.setImageDrawable(new UiTheme.IconDrawable(
                UiTheme.ICON_CLOCK, UiTheme.NEON_PINK, UiTheme.dp(context, 12)));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                UiTheme.dp(context, 12), UiTheme.dp(context, 12));
        cLp.leftMargin = UiTheme.dp(context, 8);
        cLp.rightMargin = UiTheme.dp(context, 4);
        bottomStrip.addView(clockMini, cLp);

        nextRunText = new TextView(context);
        nextRunText.setText("未开启");
        nextRunText.setTextColor(0xFFD5DDF7);
        nextRunText.setTextSize(11f);
        nextRunText.setMaxWidth(UiTheme.dp(context, 136));
        nextRunText.setSingleLine(true);
        nextRunText.setEllipsize(TextUtils.TruncateAt.END);
        bottomStrip.addView(nextRunText);

        LayoutParams stripLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        stripLp.gravity = Gravity.BOTTOM;
        addView(bottomStrip, stripLp);
    }

    private void initPaints() {
        ringBackPaint.setStyle(Paint.Style.STROKE);
        ringBackPaint.setStrokeCap(Paint.Cap.ROUND);
        ringBackPaint.setStrokeWidth(dp1 * 2.1f);
        ringBackPaint.setColor(0x702DF2FF);

        ringFrontPaint.setStyle(Paint.Style.STROKE);
        ringFrontPaint.setStrokeCap(Paint.Cap.ROUND);
        ringFrontPaint.setStrokeWidth(dp1 * 2.5f);

        planetRimPaint.setStyle(Paint.Style.STROKE);
        planetRimPaint.setStrokeWidth(dp1 * 1.2f);
        planetRimPaint.setColor(0x8899FAFF);

        moonPaint.setColor(0xFFFF92E8);

        farCityPaint.setColor(0xFF1D1547);
        midCityPaint.setColor(0xFF111031);

        cityRimPaint.setStyle(Paint.Style.STROKE);
        cityRimPaint.setStrokeWidth(dp1 * 1.15f);

        neonStrokePaint.setStyle(Paint.Style.STROKE);
        neonStrokePaint.setStrokeWidth(dp1 * 1.0f);

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(dp1 * 0.8f);
        gridPaint.setColor(0x2E2DF2FF);

        trainPaint.setStyle(Paint.Style.STROKE);
        trainPaint.setStrokeCap(Paint.Cap.ROUND);
        trainPaint.setStrokeWidth(dp1 * 2.0f);

        shootPaint.setStyle(Paint.Style.STROKE);
        shootPaint.setStrokeCap(Paint.Cap.ROUND);
        shootPaint.setStrokeWidth(dp1 * 1.7f);

        for (int i = 0; i < 4; i++) {
            jellyAuraPaints[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
            jellyBodyPaints[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
        }
        jellyRimPaint.setStyle(Paint.Style.STROKE);
        jellyRimPaint.setStrokeWidth(dp1 * 1.0f);
        jellySpotPaint.setColor(0xEEFFFFFF);

        ripplePaint.setStyle(Paint.Style.STROKE);
        ripplePaint.setStrokeCap(Paint.Cap.ROUND);

        frameRimPaint.setStyle(Paint.Style.STROKE);
        frameRimPaint.setStrokeWidth(dp1 * 1.15f);

        frameSpecularPaint.setStyle(Paint.Style.STROKE);
        frameSpecularPaint.setStrokeCap(Paint.Cap.ROUND);
        frameSpecularPaint.setStrokeWidth(dp1 * 1.5f);
    }

    void setResolution(String res) {
        String text = TextUtils.isEmpty(res) ? "竖屏" : res;
        resolutionPill.setText(text);
    }

    void setStatus(String status) {
        statusValueText.setText(TextUtils.isEmpty(status) ? "就绪" : status);
    }

    void setNextRun(String nextRun) {
        nextRunText.setText(TextUtils.isEmpty(nextRun) ? "未开启" : nextRun);
    }

    void setBusy(boolean isBusy) {
        this.busy = isBusy;
        statusDot.setBackground(UiTheme.rounded(
                isBusy ? UiTheme.NEON_PINK : UiTheme.NEON_CYAN, UiTheme.dpf(getContext(), 999)));
        if (!isBusy) {
            statusDot.setAlpha(1f);
        }
        invalidate();
    }

    void stopShimmer() {
        if (ambientAnimator != null) {
            ambientAnimator.cancel();
            ambientAnimator = null;
        }
    }

    private void startAmbientLoop() {
        if (ambientAnimator != null && ambientAnimator.isRunning()) {
            return;
        }
        lastFrameNs = System.nanoTime();
        ambientAnimator = ValueAnimator.ofFloat(0f, 1f);
        ambientAnimator.setDuration(1000);
        ambientAnimator.setRepeatCount(ValueAnimator.INFINITE);
        ambientAnimator.setInterpolator(new LinearInterpolator());
        ambientAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                long now = System.nanoTime();
                float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameNs) / 1_000_000_000f));
                lastFrameNs = now;

                animTime += dt * (busy ? 1.85f : 1.0f);
                if (jellyBounce > 0f) {
                    jellyBounce = Math.max(0f, jellyBounce - dt * 1.9f);
                }
                for (int i = 0; i < MAX_RIPPLES; i++) {
                    if (rippleAge[i] >= 0f) {
                        rippleAge[i] += dt * 1.35f;
                        if (rippleAge[i] >= 1f) {
                            rippleAge[i] = -1f;
                        }
                    }
                }
                if (tapMeteorProgress >= 0f) {
                    tapMeteorProgress += dt * 1.6f;
                    if (tapMeteorProgress >= 1f) {
                        tapMeteorProgress = -1f;
                    }
                }
                if (busy) {
                    float pulse = 0.45f + 0.55f * (float) Math.sin(animTime * 6.0);
                    statusDot.setAlpha(pulse);
                }
                invalidate();
            }
        });
        ambientAnimator.start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getVisibility() == VISIBLE) {
            startAmbientLoop();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopShimmer();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE && isAttachedToWindow()) {
            startAmbientLoop();
        } else {
            stopShimmer();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            triggerInteractivePulse(event.getX(), event.getY());
        }
        // Return false so vertical scrolling on parent ScrollView is never blocked
        return false;
    }

    private void triggerInteractivePulse(float x, float y) {
        rippleX[nextRippleSlot] = x;
        rippleY[nextRippleSlot] = y;
        rippleAge[nextRippleSlot] = 0f;
        nextRippleSlot = (nextRippleSlot + 1) % MAX_RIPPLES;
        jellyBounce = 1.0f;
        tapMeteorProgress = 0f;
        tapMeteorStartX = Math.max(getWidth() * 0.15f, Math.min(getWidth() * 0.85f, x + dp1 * 28));
        tapMeteorStartY = Math.max(getHeight() * 0.08f, Math.min(getHeight() * 0.35f, y - dp1 * 18));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            return;
        }
        float horizon = h * 0.74f;
        float px = w * 0.69f;
        float py = h * 0.36f;
        planetRadius = Math.min(w, h) * 0.175f;

        // 1. Cyber twilight sky gradient
        skyPaint.setShader(new LinearGradient(
                0f, 0f, w * 0.15f, horizon,
                new int[]{0xFF07081C, 0xFF14103B, 0xFF2D165E, 0xFF5A1D7A},
                new float[]{0f, 0.38f, 0.75f, 1f},
                Shader.TileMode.CLAMP));

        // 2. Neon pink-cyan horizon mist glow
        horizonGlowPaint.setShader(new RadialGradient(
                w * 0.48f, horizon, w * 0.58f,
                new int[]{0x6EFF4FD8, 0x382DF2FF, 0x0015103B},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));

        // 3. Aurora ribbons
        auroraCyanPaint.setShader(new LinearGradient(
                0f, 0f, w, h * 0.45f,
                new int[]{0x002DF2FF, 0x422DF2FF, 0x359E6BFF, 0x002DF2FF},
                new float[]{0f, 0.32f, 0.68f, 1f},
                Shader.TileMode.CLAMP));
        auroraPinkPaint.setShader(new LinearGradient(
                w * 0.1f, h * 0.08f, w * 0.95f, h * 0.52f,
                new int[]{0x00FF4FD8, 0x38FF4FD8, 0x2C7B5BFF, 0x00FF4FD8},
                new float[]{0f, 0.38f, 0.72f, 1f},
                Shader.TileMode.CLAMP));

        // 4. Giant holographic planet shaders
        planetGlowPaint.setShader(new RadialGradient(
                px, py, planetRadius * 2.25f,
                new int[]{0x662DF2FF, 0x33FF4FD8, 0x00120F34},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));

        planetBodyPaint.setShader(new LinearGradient(
                px - planetRadius, py - planetRadius, px + planetRadius, py + planetRadius,
                new int[]{0xFF9DFBFF, 0xFF7B5CFF, 0xFF3E186F, 0xFF1E0D42},
                new float[]{0f, 0.36f, 0.74f, 1f},
                Shader.TileMode.CLAMP));

        ringFrontPaint.setShader(new LinearGradient(
                -planetRadius * 2.0f, 0f, planetRadius * 2.0f, 0f,
                new int[]{0x222DF2FF, 0xDD2DF2FF, 0xEEFFFFFF, 0xDDFF5AD9, 0x22FF5AD9},
                new float[]{0f, 0.25f, 0.50f, 0.75f, 1f},
                Shader.TileMode.CLAMP));

        // 5. Reflective cyber ground/water surface
        groundPaint.setShader(new LinearGradient(
                0f, horizon, 0f, h,
                new int[]{0xFF141338, 0xFF0A0D24, 0xFF07091A},
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP));

        // 6. Far city silhouette path (includes neo-Tokyo spire & dome arcology)
        farCityPath.reset();
        farCityPath.moveTo(0f, horizon);
        farCityPath.lineTo(0f, horizon - h * 0.20f);
        farCityPath.lineTo(w * 0.08f, horizon - h * 0.20f);
        farCityPath.lineTo(w * 0.08f, horizon - h * 0.30f);
        farCityPath.lineTo(w * 0.14f, horizon - h * 0.30f);
        farCityPath.lineTo(w * 0.14f, horizon - h * 0.22f);
        // Futuristic dome
        farCityPath.quadTo(w * 0.19f, horizon - h * 0.36f, w * 0.24f, horizon - h * 0.22f);
        farCityPath.lineTo(w * 0.31f, horizon - h * 0.22f);
        farCityPath.lineTo(w * 0.31f, horizon - h * 0.35f);
        farCityPath.lineTo(w * 0.36f, horizon - h * 0.35f);
        farCityPath.lineTo(w * 0.36f, horizon - h * 0.25f);
        // Cyber Skytree needle spire
        farCityPath.lineTo(w * 0.415f, horizon - h * 0.25f);
        farCityPath.lineTo(w * 0.427f, horizon - h * 0.54f);
        farCityPath.lineTo(w * 0.433f, horizon - h * 0.54f);
        farCityPath.lineTo(w * 0.445f, horizon - h * 0.25f);
        farCityPath.lineTo(w * 0.52f, horizon - h * 0.25f);
        farCityPath.lineTo(w * 0.52f, horizon - h * 0.39f);
        farCityPath.lineTo(w * 0.59f, horizon - h * 0.39f);
        farCityPath.lineTo(w * 0.59f, horizon - h * 0.28f);
        farCityPath.lineTo(w * 0.72f, horizon - h * 0.28f);
        farCityPath.lineTo(w * 0.72f, horizon - h * 0.42f);
        farCityPath.lineTo(w * 0.79f, horizon - h * 0.42f);
        farCityPath.lineTo(w * 0.79f, horizon - h * 0.31f);
        farCityPath.lineTo(w * 0.89f, horizon - h * 0.31f);
        farCityPath.lineTo(w * 0.89f, horizon - h * 0.38f);
        farCityPath.lineTo(w, horizon - h * 0.34f);
        farCityPath.lineTo(w, horizon);
        farCityPath.close();

        // 7. Local-space 3D jelly shaders (zero allocation in onDraw)
        int[][] jellyPalettes = {
                {0xCC4CF7FF, 0xBB19A6FF, 0xCC7248FF}, // Cyan-violet orb
                {0xCCFF7CE5, 0xBBFF35B8, 0xCC9542FF}, // Sakura-pink gem
                {0xCCB98EFF, 0xBB8448FF, 0xCC3DD9FF}, // Amethyst pearl
                {0xCC7CFFE8, 0xBB25D6FF, 0xCC7B5EFF}  // Mint-aqua droplet
        };
        int[] auraColors = {0x522DF2FF, 0x52FF4FD8, 0x4A9E6BFF, 0x4C52FFEA};
        for (int i = 0; i < 4; i++) {
            float jr = JELLIES[i][2] * dp1;
            jellyAuraPaints[i].setShader(new RadialGradient(
                    0f, 0f, jr * 1.95f,
                    new int[]{auraColors[i], 0x00000000},
                    new float[]{0.2f, 1f},
                    Shader.TileMode.CLAMP));
            jellyBodyPaints[i].setShader(new LinearGradient(
                    -jr, -jr, jr, jr,
                    jellyPalettes[i], null, Shader.TileMode.CLAMP));
        }

        // 8. Scanline + glass viewport frame
        scanlinePaint.setShader(new LinearGradient(
                0f, 0f, w * 0.24f, 0f,
                new int[]{0x002DF2FF, 0x482DF2FF, 0x66FF4FD8, 0x00FF4FD8},
                new float[]{0f, 0.45f, 0.65f, 1f},
                Shader.TileMode.CLAMP));

        float half = frameRimPaint.getStrokeWidth() * 0.5f;
        frameRect.set(half, half, w - half, h - half);
        frameRimPaint.setShader(new LinearGradient(
                0f, 0f, w * 0.3f, h,
                new int[]{0x997DF9FF, 0x449E6BFF, 0x88FF4FD8},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));

        float specInset = cornerRadiusPx * 0.85f;
        frameSpecularPaint.setShader(new LinearGradient(
                specInset, 0f, w - specInset, 0f,
                new int[]{0x00FFFFFF, 0xCCFFFFFF, 0xEE80FAFF, 0xCCFFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.22f, 0.50f, 0.78f, 1f},
                Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float horizon = h * 0.74f;

        // 1. Deep cyber twilight sky & horizon neon mist
        canvas.drawRect(0f, 0f, w, horizon + 1f, skyPaint);
        canvas.drawRect(0f, horizon - h * 0.55f, w, horizon + 1f, horizonGlowPaint);

        // 2. Flowing anime aurora ribbons
        drawAurora(canvas, w, h);

        // 3. Twinkling stars & shooting star
        drawStarsAndMeteor(canvas, w, h);

        // 4. Giant holographic ringed planet
        drawPlanet(canvas, w, h);

        // 5. Sweeping city searchlights
        drawSearchlights(canvas, w, h, horizon);

        // 6. Far megacity silhouette + Skytree beacon
        canvas.drawPath(farCityPath, farCityPaint);
        float spireX = w * 0.43f;
        float spireTopY = horizon - h * 0.54f;
        float beaconPulse = 0.45f + 0.55f * (float) Math.sin(animTime * 4.2);
        neonSignPaint.setColor((Math.round(beaconPulse * 255f) << 24) | 0xFF4FD8);
        canvas.drawCircle(spireX, spireTopY, dp1 * 2.2f, neonSignPaint);
        neonSignPaint.setColor((Math.round(beaconPulse * 110f) << 24) | 0xFF4FD8);
        canvas.drawCircle(spireX, spireTopY, dp1 * 5.2f, neonSignPaint);
        // Observation rings on cyber spire
        cityRimPaint.setColor(0xAA2DF2FF);
        canvas.drawLine(spireX - dp1 * 4.5f, spireTopY + h * 0.10f,
                spireX + dp1 * 4.5f, spireTopY + h * 0.10f, cityRimPaint);
        canvas.drawLine(spireX - dp1 * 6.0f, spireTopY + h * 0.17f,
                spireX + dp1 * 6.0f, spireTopY + h * 0.17f, cityRimPaint);

        // 7. Mid-ground cyberpunk skyscrapers, lit windows & neon signboards
        drawMidCity(canvas, w, h, horizon);

        // 8. Foreground cyber plaza / reflective water + perspective grid + streaking rail lights
        drawForegroundReflection(canvas, w, h, horizon);

        // 9. Floating translucent 3D candy jellies
        drawFloatingJellies(canvas, w, h);

        // 10. Interactive neon ripple waves & burst star-sparks
        drawTouchRipples(canvas);

        // 11. Busy holographic scanline sweep
        if (busy) {
            float sweepX = ((animTime * 0.55f) % 1.35f - 0.25f) * w;
            canvas.save();
            canvas.translate(sweepX, 0f);
            canvas.drawRect(0f, 0f, w * 0.24f, h, scanlinePaint);
            canvas.restore();
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        // Draw crisp glass viewport border & top specular highlight over everything
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        canvas.drawRoundRect(frameRect, cornerRadiusPx, cornerRadiusPx, frameRimPaint);
        float specInset = cornerRadiusPx * 0.85f;
        if (w - specInset > specInset) {
            canvas.drawLine(specInset, dp1 * 1.1f, w - specInset, dp1 * 1.1f, frameSpecularPaint);
        }
    }

    private void drawAurora(Canvas canvas, int w, int h) {
        float drift = (float) Math.sin(animTime * 0.75) * h * 0.04f;

        auroraPath.reset();
        auroraPath.moveTo(0f, h * 0.19f + drift);
        auroraPath.cubicTo(w * 0.26f, h * 0.06f - drift, w * 0.54f, h * 0.30f + drift, w, h * 0.13f - drift);
        auroraPath.lineTo(w, h * 0.26f - drift);
        auroraPath.cubicTo(w * 0.56f, h * 0.42f + drift, w * 0.26f, h * 0.18f - drift, 0f, h * 0.32f + drift);
        auroraPath.close();
        canvas.drawPath(auroraPath, auroraCyanPaint);

        auroraPath.reset();
        auroraPath.moveTo(w * 0.08f, h * 0.34f - drift);
        auroraPath.cubicTo(w * 0.38f, h * 0.20f + drift, w * 0.68f, h * 0.44f - drift, w, h * 0.27f + drift);
        auroraPath.lineTo(w, h * 0.37f + drift);
        auroraPath.cubicTo(w * 0.66f, h * 0.52f - drift, w * 0.38f, h * 0.30f + drift, w * 0.08f, h * 0.42f - drift);
        auroraPath.close();
        canvas.drawPath(auroraPath, auroraPinkPaint);
    }

    private void drawStarsAndMeteor(Canvas canvas, int w, int h) {
        for (int i = 0; i < STARS.length; i++) {
            float sx = w * STARS[i][0];
            float sy = h * STARS[i][1];
            float size = dp1 * (1.1f + STARS[i][2] * 0.85f);
            float tw = 0.42f + 0.58f * (float) Math.sin(animTime * 2.2 + STARS[i][3]);
            int alpha = Math.round(tw * 230f);
            int rgb = (i % 3 == 0) ? 0x8CF9FF : ((i % 3 == 1) ? 0xFFD4F5 : 0xFFFFFF);
            starPaint.setColor((alpha << 24) | rgb);

            if (STARS[i][2] >= 1.2f) {
                drawAnimeSparkle(canvas, sx, sy, size * 2.2f, starPaint);
            } else {
                canvas.drawCircle(sx, sy, size * 0.65f, starPaint);
            }
        }

        // Ambient periodic shooting star + interactive tap shooting star
        float cycle = (animTime * 0.24f) % 1.0f;
        if (cycle < 0.22f) {
            float p = cycle / 0.22f;
            float mx = w * (0.86f - p * 0.30f);
            float my = h * (0.09f + p * 0.22f);
            drawMeteor(canvas, mx, my, p, 0x2DF2FF);
        }
        if (tapMeteorProgress >= 0f) {
            float p = tapMeteorProgress;
            float mx = tapMeteorStartX - w * 0.26f * p;
            float my = tapMeteorStartY + h * 0.22f * p;
            drawMeteor(canvas, mx, my, p, 0xFF66E2);
        }
    }

    private void drawMeteor(Canvas canvas, float mx, float my, float p, int rgb) {
        float fade = (float) Math.sin(p * Math.PI);
        int alpha = Math.round(fade * 220f);
        shootPaint.setColor((alpha << 24) | rgb);
        canvas.drawLine(mx, my, mx + dp1 * 24f, my - dp1 * 13f, shootPaint);
        starPaint.setColor((alpha << 24) | 0xFFFFFF);
        canvas.drawCircle(mx, my, dp1 * 1.9f, starPaint);
    }

    private void drawPlanet(Canvas canvas, int w, int h) {
        float px = w * 0.69f;
        float py = h * 0.36f;
        float r = planetRadius;

        // Soft planetary halo
        canvas.drawCircle(px, py, r * 2.2f, planetGlowPaint);

        // Back half of tilted holographic orbit ring
        canvas.save();
        canvas.translate(px, py);
        canvas.rotate(-17f);
        ringRect.set(-r * 1.95f, -r * 0.44f, r * 1.95f, r * 0.44f);
        canvas.drawArc(ringRect, 180f, 180f, false, ringBackPaint);
        canvas.restore();

        // Planet sphere
        canvas.drawCircle(px, py, r, planetBodyPaint);
        // Crescent rim light on upper-left edge
        tempRect.set(px - r, py - r, px + r, py + r);
        canvas.drawArc(tempRect, 192f, 88f, false, planetRimPaint);

        // Front half of tilted orbit ring
        canvas.save();
        canvas.translate(px, py);
        canvas.rotate(-17f);
        canvas.drawArc(ringRect, 0f, 180f, false, ringFrontPaint);

        // Orbiting candy-pink mini moon
        double angle = animTime * 0.85;
        float moonX = (float) Math.cos(angle) * r * 1.95f;
        float moonY = (float) Math.sin(angle) * r * 0.44f;
        if (Math.sin(angle) >= -0.15) {
            moonPaint.setColor(0x55FF4FD8);
            canvas.drawCircle(moonX, moonY, dp1 * 4.6f, moonPaint);
            moonPaint.setColor(0xFFFFB2F0);
            canvas.drawCircle(moonX, moonY, dp1 * 2.4f, moonPaint);
        }
        canvas.restore();
    }

    private void drawSearchlights(Canvas canvas, int w, int h, float horizon) {
        float sway1 = (float) Math.sin(animTime * 0.65) * w * 0.06f;
        float sway2 = (float) Math.cos(animTime * 0.55) * w * 0.05f;

        beamPaint.setColor(0x162DF2FF);
        beamPath.reset();
        beamPath.moveTo(w * 0.24f, horizon);
        beamPath.lineTo(w * 0.12f + sway1, 0f);
        beamPath.lineTo(w * 0.23f + sway1, 0f);
        beamPath.close();
        canvas.drawPath(beamPath, beamPaint);

        beamPaint.setColor(0x14FF4FD8);
        beamPath.reset();
        beamPath.moveTo(w * 0.78f, horizon);
        beamPath.lineTo(w * 0.68f + sway2, 0f);
        beamPath.lineTo(w * 0.77f + sway2, 0f);
        beamPath.close();
        canvas.drawPath(beamPath, beamPaint);
    }

    private void drawMidCity(Canvas canvas, int w, int h, float horizon) {
        float winW = dp1 * 2.2f;
        float winH = dp1 * 1.5f;
        float stepX = dp1 * 4.4f;
        float stepY = dp1 * 4.6f;

        for (int i = 0; i < TOWERS.length; i++) {
            float bx = w * TOWERS[i][0];
            float bw = w * TOWERS[i][1];
            float bh = h * TOWERS[i][2];
            float top = horizon - bh;
            int accentType = (int) TOWERS[i][3];

            // Building body
            canvas.drawRect(bx, top, bx + bw, horizon, midCityPaint);

            // Neon top & side rim light
            int rimColor = accentType == 0 ? 0xAA2DF2FF : (accentType == 1 ? 0xAAFF4FD8 : 0x999E6BFF);
            cityRimPaint.setColor(rimColor);
            canvas.drawLine(bx, top, bx + bw, top, cityRimPaint);
            canvas.drawLine(bx, top, bx, top + bh * 0.35f, cityRimPaint);

            // Rooftop antenna on selected towers
            if (i == 1 || i == 4 || i == 8 || i == 10) {
                float ax = bx + bw * 0.5f;
                cityRimPaint.setColor(0x668EA8FF);
                canvas.drawLine(ax, top, ax, top - dp1 * 7f, cityRimPaint);
                neonSignPaint.setColor(accentType == 1 ? 0xEEFF4FD8 : 0xEE2DF2FF);
                canvas.drawCircle(ax, top - dp1 * 7.5f, dp1 * 1.4f, neonSignPaint);
            }

            // Micro-window light matrix
            int col = 0;
            for (float wx = bx + dp1 * 3.0f; wx + winW < bx + bw - dp1 * 2.5f; wx += stepX) {
                int row = 0;
                for (float wy = top + dp1 * 4.5f; wy + winH < horizon - dp1 * 3.5f; wy += stepY) {
                    int hash = (i * 31 + col * 17 + row * 13) & 15;
                    if (hash < 7) {
                        int winColor;
                        if (hash == 0 || hash == 1) {
                            winColor = 0xCC2DF2FF;
                        } else if (hash == 2 || hash == 3) {
                            winColor = 0xBBFF6AE0;
                        } else if (hash == 4) {
                            winColor = 0xAAFFE49E;
                        } else {
                            winColor = 0x779E88FF;
                        }
                        windowPaint.setColor(winColor);
                        canvas.drawRect(wx, wy, wx + winW, wy + winH, windowPaint);
                    }
                    row++;
                }
                col++;
            }

            // Vertical Japanese cyberpunk neon kanban signboards on key towers
            if (i == 4 || i == 8 || i == 10) {
                float sx = bx + bw * 0.14f;
                float sy = top + bh * 0.18f;
                float sw = dp1 * 5.5f;
                float sh = Math.min(bh * 0.48f, dp1 * 22f);
                int sBg = (i == 8) ? 0x552DF2FF : 0x55FF4FD8;
                int sBorder = (i == 8) ? 0xEE5CF8FF : 0xEEFF7AE4;
                neonSignPaint.setColor(sBg);
                tempRect.set(sx, sy, sx + sw, sy + sh);
                canvas.drawRoundRect(tempRect, dp1 * 1.5f, dp1 * 1.5f, neonSignPaint);
                neonStrokePaint.setColor(sBorder);
                canvas.drawRoundRect(tempRect, dp1 * 1.5f, dp1 * 1.5f, neonStrokePaint);
                // Stylized neon katakana-like micro-bars inside signboard
                for (float gy = sy + dp1 * 3.5f; gy < sy + sh - dp1 * 3f; gy += dp1 * 4.2f) {
                    canvas.drawLine(sx + dp1 * 1.5f, gy, sx + sw - dp1 * 1.5f, gy, neonStrokePaint);
                }
            }
        }
    }

    private void drawForegroundReflection(Canvas canvas, int w, int h, float horizon) {
        canvas.drawRect(0f, horizon, w, h, groundPaint);

        // Luminous horizon neon edge line
        cityRimPaint.setColor(0x992DF2FF);
        canvas.drawLine(0f, horizon, w, horizon, cityRimPaint);

        // Perspective cyber grid lines on reflective plaza
        float vanishX = w * 0.5f;
        for (int i = -5; i <= 5; i++) {
            float topX = vanishX + i * (w * 0.09f);
            float botX = vanishX + i * (w * 0.22f);
            canvas.drawLine(topX, horizon, botX, h, gridPaint);
        }
        float[] hFracs = {0.22f, 0.48f, 0.78f};
        for (float f : hFracs) {
            float y = horizon + (h - horizon) * f;
            canvas.drawLine(0f, y, w, y, gridPaint);
        }

        // Shimmering vertical neon tower reflections
        float shimmer = (float) Math.sin(animTime * 2.8) * dp1 * 1.8f;
        for (int i = 0; i < TOWERS.length; i += 2) {
            float rx = w * (TOWERS[i][0] + TOWERS[i][1] * 0.5f);
            int type = (int) TOWERS[i][3];
            int rgb = type == 0 ? 0x2DF2FF : (type == 1 ? 0xFF4FD8 : 0x9E6BFF);
            reflectPaint.setColor(0x38000000 | rgb);
            float rw = w * TOWERS[i][1] * 0.55f;
            canvas.drawRoundRect(rx - rw * 0.5f + shimmer, horizon + dp1 * 3f,
                    rx + rw * 0.5f + shimmer, horizon + (h - horizon) * 0.52f,
                    dp1 * 3f, dp1 * 3f, reflectPaint);
        }

        // Streaking cyber monorail / traffic light trails along horizon
        float railY = horizon + dp1 * 2.2f;
        float t1 = ((animTime * 0.34f) % 1.3f - 0.15f) * w;
        trainPaint.setColor(0xDD52F8FF);
        canvas.drawLine(t1 - dp1 * 24f, railY, t1, railY, trainPaint);

        float t2 = (1.15f - ((animTime * 0.26f + 0.45f) % 1.3f)) * w;
        trainPaint.setColor(0xCCFF62DC);
        canvas.drawLine(t2, railY + dp1 * 3.5f, t2 + dp1 * 18f, railY + dp1 * 3.5f, trainPaint);
    }

    private void drawFloatingJellies(Canvas canvas, int w, int h) {
        for (int i = 0; i < JELLIES.length; i++) {
            float baseX = w * JELLIES[i][0];
            float baseY = h * JELLIES[i][1];
            float r = JELLIES[i][2] * dp1;
            float speed = JELLIES[i][3];
            float phase = JELLIES[i][4];

            float bobY = (float) Math.sin(animTime * speed * 1.5 + phase) * dp1 * 4.5f;
            float bobX = (float) Math.cos(animTime * speed * 0.9 + phase) * dp1 * 2.0f;
            float bounceLift = -jellyBounce * dp1 * (5.5f + (i % 2) * 2.5f);
            float scale = 1.0f + jellyBounce * 0.14f * (float) Math.sin(jellyBounce * Math.PI);

            float cx = baseX + bobX;
            float cy = baseY + bobY + bounceLift;

            canvas.save();
            canvas.translate(cx, cy);
            canvas.scale(scale, scale);

            // Soft outer neon aura
            canvas.drawCircle(0f, 0f, r * 1.9f, jellyAuraPaints[i]);

            if (i == 1) {
                // Rounded glossy candy-jelly gem (tilted translucent squircle)
                canvas.rotate(-14f + (float) Math.sin(animTime + phase) * 5f);
                tempRect.set(-r, -r * 0.88f, r, r * 0.88f);
                float rr = r * 0.46f;
                canvas.drawRoundRect(tempRect, rr, rr, jellyBodyPaints[i]);

                // Bottom caustic bounce
                jellyCausticPaint.setColor(0x70FFE0FA);
                canvas.drawOval(-r * 0.58f, r * 0.28f, r * 0.58f, r * 0.72f, jellyCausticPaint);

                // Top liquid-glass highlight
                jellyGlossPaint.setColor(0x9CFFFFFF);
                canvas.drawOval(-r * 0.62f, -r * 0.68f, r * 0.52f, -r * 0.12f, jellyGlossPaint);

                // Rim & pinpoint shine
                jellyRimPaint.setColor(0xCCFFFFFF);
                canvas.drawRoundRect(tempRect, rr, rr, jellyRimPaint);
                canvas.drawCircle(-r * 0.36f, -r * 0.42f, r * 0.15f, jellySpotPaint);
            } else {
                // Crystal-clear translucent 3D jelly orb / droplet
                canvas.drawCircle(0f, 0f, r, jellyBodyPaints[i]);

                // Internal bottom translucent caustic glow
                jellyCausticPaint.setColor(i == 2 ? 0x70D4B8FF : 0x78A8FFFF);
                canvas.drawOval(-r * 0.58f, r * 0.28f, r * 0.58f, r * 0.80f, jellyCausticPaint);

                // Curved glossy upper candy highlight
                jellyGlossPaint.setColor(0xAAFFFFFF);
                canvas.drawOval(-r * 0.62f, -r * 0.76f, r * 0.48f, -r * 0.12f, jellyGlossPaint);

                // Luminous translucent glass rim
                jellyRimPaint.setColor(0xBBFFFFFF);
                canvas.drawCircle(0f, 0f, r, jellyRimPaint);

                // Crisp pinpoint candy specular dot
                canvas.drawCircle(-r * 0.34f, -r * 0.44f, r * 0.16f, jellySpotPaint);
            }

            canvas.restore();
        }
    }

    private void drawTouchRipples(Canvas canvas) {
        for (int i = 0; i < MAX_RIPPLES; i++) {
            float age = rippleAge[i];
            if (age < 0f) {
                continue;
            }
            float ease = 1f - (1f - age) * (1f - age);
            float maxR = dp1 * 56f;
            float r1 = dp1 * 6f + ease * maxR;
            int alpha1 = Math.round((1f - age) * 210f);

            ripplePaint.setStrokeWidth(dp1 * (2.2f - age * 1.4f));
            ripplePaint.setColor((alpha1 << 24) | 0x2DF2FF);
            canvas.drawCircle(rippleX[i], rippleY[i], r1, ripplePaint);

            if (age > 0.12f) {
                float r2 = dp1 * 4f + ease * maxR * 0.65f;
                int alpha2 = Math.round((1f - age) * 165f);
                ripplePaint.setStrokeWidth(dp1 * 1.3f);
                ripplePaint.setColor((alpha2 << 24) | 0xFF4FD8);
                canvas.drawCircle(rippleX[i], rippleY[i], r2, ripplePaint);
            }

            // 6 bursting anime diamond sparkles
            int sparkAlpha = Math.round((1f - age) * 240f);
            float dist = dp1 * 8f + ease * dp1 * 44f;
            float sparkSize = dp1 * (3.6f * (1f - age * 0.6f));
            for (int k = 0; k < 6; k++) {
                double ang = (Math.PI * 2.0 / 6.0) * k + i * 0.5;
                float sx = rippleX[i] + (float) Math.cos(ang) * dist;
                float sy = rippleY[i] + (float) Math.sin(ang) * dist;
                starPaint.setColor((sparkAlpha << 24) | ((k % 2 == 0) ? 0x8CF9FF : 0xFF9CEB));
                drawAnimeSparkle(canvas, sx, sy, sparkSize, starPaint);
            }
        }
    }

    private void drawAnimeSparkle(Canvas canvas, float cx, float cy, float r, Paint paint) {
        starPath.reset();
        starPath.moveTo(cx, cy - r);
        starPath.quadTo(cx, cy, cx + r, cy);
        starPath.quadTo(cx, cy, cx, cy + r);
        starPath.quadTo(cx, cy, cx - r, cy);
        starPath.quadTo(cx, cy, cx, cy - r);
        starPath.close();
        canvas.drawPath(starPath, paint);
    }
}
