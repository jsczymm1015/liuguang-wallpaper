package cn.shijing.wallpaper;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;

final class UiTheme {

    // Deep midnight indigo-violet canvas & glass surfaces
    static final int BG_DEEP = 0xFF080A1A;
    static final int BG_MID = 0xFF11102E;
    static final int BG_BOTTOM = 0xFF19123B;

    static final int BG_GLASS_TOP = 0xD21F244D;
    static final int BG_GLASS_BOTTOM = 0xBF121533;
    static final int BG_SOFT = 0xB8181C3E;
    static final int BG_INPUT = 0xCC0D1028;
    static final int BG_INPUT_FOCUS = 0xE013193B;
    static final int BG_NAV = 0xED0E112A;
    static final int BG_OVERLAY = 0xF5070918;

    // High-contrast luminous text colors
    static final int TEXT_PRIMARY = 0xFFF4F7FF;
    static final int TEXT_SECONDARY = 0xFFC5D2F0;
    static final int TEXT_MUTED = 0xFF8B99C2;
    static final int TEXT_ON_JELLY = 0xFFFFFFFF;

    // Neon Cyan / Pink / Violet accents
    static final int NEON_CYAN = 0xFF2DF2FF;
    static final int NEON_CYAN_MID = 0xFF00B8E6;
    static final int NEON_PINK = 0xFFFF4FD8;
    static final int NEON_PINK_MID = 0xFFE0289E;
    static final int NEON_VIOLET = 0xFF9E6BFF;
    static final int NEON_VIOLET_MID = 0xFF6B3DF0;

    static final int CYAN_SOFT = 0x2E2DF2FF;
    static final int PINK_SOFT = 0x2EFF4FD8;
    static final int VIOLET_SOFT = 0x309E6BFF;
    static final int LIGHT_RIPPLE = 0x48FFFFFF;
    static final int CYAN_RIPPLE = 0x402DF2FF;

    // Glass rims & dividers
    static final int BORDER_GLASS = 0x4D8DA8FF;
    static final int BORDER_STRONG = 0x7A2DF2FF;
    static final int BORDER_DIVIDER = 0x2E8DA8FF;

    // Dark-adapted semantic colors
    static final int SUCCESS_TEXT = 0xFF72FFE4;
    static final int SUCCESS_BG = 0x3314D9B8;
    static final int SUCCESS_BORDER = 0x8036F5D2;
    static final int ERROR_TEXT = 0xFFFF8EC0;
    static final int ERROR_BG = 0x38FF2E7E;
    static final int ERROR_BORDER = 0x8CFF549E;
    static final int WARN_TEXT = 0xFFFFDC82;
    static final int WARN_BG = 0x30FFB84D;
    static final int WARN_BORDER = 0x7DFFC45C;

    // Icon types
    static final int ICON_CREATE = 1;
    static final int ICON_GALLERY = 2;
    static final int ICON_SETTINGS = 3;
    static final int ICON_SPARK = 4;
    static final int ICON_SAVE = 5;
    static final int ICON_CLOCK = 6;
    static final int ICON_KEY = 7;
    static final int ICON_GLOBE = 8;
    static final int ICON_REFRESH = 9;
    static final int ICON_SHARE = 10;
    static final int ICON_WALLPAPER = 11;
    static final int ICON_CHECK = 12;
    static final int ICON_ALERT = 13;
    static final int ICON_CLOSE = 14;
    static final int ICON_CHEVRON_LEFT = 15;
    static final int ICON_CHEVRON_RIGHT = 16;
    static final int ICON_SEARCH = 17;
    static final int ICON_EMPTY_FRAME = 18;

    private UiTheme() {
    }

    static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }

    static float dpf(Context context, float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics());
    }

    static GradientDrawable rounded(int fillColor, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(radiusPx);
        return d;
    }

    static GradientDrawable roundedStroke(int fillColor, int strokeColor, int strokeWidthPx, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setStroke(strokeWidthPx, strokeColor);
        d.setCornerRadius(radiusPx);
        return d;
    }

    static Drawable rippleRounded(int fillColor, int rippleColor, float radiusPx) {
        GradientDrawable content = rounded(fillColor, radiusPx);
        GradientDrawable mask = rounded(0xFFFFFFFF, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    static Drawable rippleStroke(int fillColor, int strokeColor, int strokeWidthPx, int rippleColor, float radiusPx) {
        GradientDrawable content = roundedStroke(fillColor, strokeColor, strokeWidthPx, radiusPx);
        GradientDrawable mask = rounded(0xFFFFFFFF, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    static Drawable wrapRipple(Drawable content, int rippleColor, float radiusPx) {
        GradientDrawable mask = rounded(0xFFFFFFFF, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    // ==================== Cyber Glass & Candy-Jelly Drawable Factories ====================

    static Drawable createCyberBackdropDrawable(Context context) {
        return new CyberBackdropDrawable(context);
    }

    static Drawable createGlassCard(Context context, float radiusDp, int accentGlowColor) {
        return new GlassCardDrawable(
                BG_GLASS_TOP,
                BG_GLASS_BOTTOM,
                accentGlowColor,
                0x7090B4FF,
                0x35FF6BE0,
                dpf(context, radiusDp),
                dpf(context, 1.0f));
    }

    static Drawable createBannerGlass(Context context, int topColor, int bottomColor, int borderColor, float radiusDp) {
        return new GlassCardDrawable(
                topColor,
                bottomColor,
                borderColor,
                borderColor,
                borderColor,
                dpf(context, radiusDp),
                dpf(context, 1.1f));
    }

    static Drawable createNeonHairlineDrawable() {
        return new NeonHairlineDrawable();
    }

    /** Primary 3D glossy candy-jelly button (vivid Cyan -> Violet -> Pink) */
    static Drawable jellyPrimary(Context context, float radiusDp) {
        float r = dpf(context, radiusDp);
        JellyDrawable jelly = new JellyDrawable(
                new int[]{0xFF00C2EE, 0xFF7B42F6, 0xFFE62EA8},
                0xDDFFFFFF,
                0xAAFF99EC,
                0x997BFFFF,
                r,
                dpf(context, 1.15f),
                true);
        return wrapRipple(jelly, LIGHT_RIPPLE, r);
    }

    /** Glossy cyan-indigo candy-jelly chip/button */
    static Drawable jellyCyan(Context context, float radiusDp) {
        float r = dpf(context, radiusDp);
        JellyDrawable jelly = new JellyDrawable(
                new int[]{0xFF00C8EC, 0xFF2E6AF6, 0xFF6B42F5},
                0xD0FFFFFF,
                0xAA6BF7FF,
                0x9980FAFF,
                r,
                dpf(context, 1.1f),
                true);
        return wrapRipple(jelly, LIGHT_RIPPLE, r);
    }

    /** Glossy sakura-pink to amethyst candy-jelly chip */
    static Drawable jellyPink(Context context, float radiusDp) {
        float r = dpf(context, radiusDp);
        JellyDrawable jelly = new JellyDrawable(
                new int[]{0xFFFF46B8, 0xFFB940F2, 0xFF7642F5},
                0xD0FFFFFF,
                0xAAFFA6EE,
                0x99FF94DF,
                r,
                dpf(context, 1.1f),
                true);
        return wrapRipple(jelly, LIGHT_RIPPLE, r);
    }

    /** Translucent dark-crystal jelly chip / secondary button */
    static Drawable jellyGlass(Context context, float radiusDp, int rimBottomColor) {
        float r = dpf(context, radiusDp);
        JellyDrawable jelly = new JellyDrawable(
                new int[]{0xCC242959, 0xBA161A3D},
                0x66A8C5FF,
                rimBottomColor,
                0x442DF2FF,
                r,
                dpf(context, 1.0f),
                false);
        return wrapRipple(jelly, CYAN_RIPPLE, r);
    }

    /** Translucent danger rose-jelly button */
    static Drawable jellyDanger(Context context, float radiusDp) {
        float r = dpf(context, radiusDp);
        JellyDrawable jelly = new JellyDrawable(
                new int[]{0x666E1B49, 0x553B1030},
                0x99FF8EC0,
                0x77FF4494,
                0x55FF6BB2,
                r,
                dpf(context, 1.0f),
                false);
        return wrapRipple(jelly, 0x44FF4F9A, r);
    }

    /** Active bottom nav translucent glowing jelly capsule */
    static Drawable jellyNavActive(Context context, float radiusDp) {
        float r = dpf(context, radiusDp);
        JellyDrawable jelly = new JellyDrawable(
                new int[]{0x522DF2FF, 0x428A54FF, 0x40FF4FD8},
                0x887DF9FF,
                0x66FF74E0,
                0x552DF2FF,
                r,
                dpf(context, 1.0f),
                false);
        return wrapRipple(jelly, CYAN_RIPPLE, r);
    }

    static void applyNeonCursor(EditText edit, Context context) {
        if (Build.VERSION.SDK_INT >= 29) {
            GradientDrawable cursor = new GradientDrawable();
            cursor.setColor(NEON_CYAN);
            cursor.setSize(dp(context, 2), dp(context, 18));
            cursor.setCornerRadius(dpf(context, 1));
            edit.setTextCursorDrawable(cursor);
        }
    }

    static void styleDarkInput(final EditText edit, final Context context, final float radiusDp) {
        edit.setTextColor(TEXT_PRIMARY);
        edit.setHintTextColor(TEXT_MUTED);
        edit.setHighlightColor(CYAN_SOFT);
        applyNeonCursor(edit, context);
        final float r = dpf(context, radiusDp);
        final int strokeNormal = dp(context, 1);
        final int strokeFocus = Math.max(2, dp(context, 1.3f));
        edit.setBackground(roundedStroke(BG_INPUT, BORDER_GLASS, strokeNormal, r));
        edit.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    edit.setBackground(roundedStroke(BG_INPUT_FOCUS, BORDER_STRONG, strokeFocus, r));
                } else {
                    edit.setBackground(roundedStroke(BG_INPUT, BORDER_GLASS, strokeNormal, r));
                }
            }
        });
    }

    static void applyRoundClip(View view, final float radiusPx) {
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radiusPx);
            }
        });
        view.setClipToOutline(true);
    }

    static int blendColor(int from, int to, float ratio) {
        float inv = 1f - ratio;
        int a = Math.round(((from >>> 24) & 0xFF) * inv + ((to >>> 24) & 0xFF) * ratio);
        int r = Math.round(((from >>> 16) & 0xFF) * inv + ((to >>> 16) & 0xFF) * ratio);
        int g = Math.round(((from >>> 8) & 0xFF) * inv + ((to >>> 8) & 0xFF) * ratio);
        int b = Math.round((from & 0xFF) * inv + (to & 0xFF) * ratio);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    // ==================== Custom Cyber Backdrop Drawable ====================

    private static final class CyberBackdropDrawable extends Drawable {
        private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowCyanPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPinkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowVioletPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float gridStep;
        private final float dotRadius;

        CyberBackdropDrawable(Context context) {
            gridStep = dpf(context, 28);
            dotRadius = dpf(context, 0.9f);
            dotPaint.setColor(0x168EB4FF);
        }

        @Override
        protected void onBoundsChange(Rect b) {
            int w = b.width();
            int h = b.height();
            if (w <= 0 || h <= 0) {
                return;
            }
            basePaint.setShader(new LinearGradient(
                    0f, 0f, w * 0.25f, h,
                    new int[]{BG_DEEP, BG_MID, BG_BOTTOM, 0xFF0E0D26},
                    new float[]{0f, 0.36f, 0.72f, 1f},
                    Shader.TileMode.CLAMP));

            glowCyanPaint.setShader(new RadialGradient(
                    w * 0.10f, h * 0.14f, Math.max(w, h) * 0.55f,
                    new int[]{0x2E00E5FF, 0x1000B8FF, 0x0000B8FF},
                    new float[]{0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP));

            glowPinkPaint.setShader(new RadialGradient(
                    w * 0.92f, h * 0.52f, Math.max(w, h) * 0.52f,
                    new int[]{0x2BFF3EC9, 0x10B038FF, 0x00B038FF},
                    new float[]{0f, 0.48f, 1f},
                    Shader.TileMode.CLAMP));

            glowVioletPaint.setShader(new RadialGradient(
                    w * 0.28f, h * 0.88f, Math.max(w, h) * 0.48f,
                    new int[]{0x287E4DFF, 0x0D39D6FF, 0x0039D6FF},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) {
                return;
            }
            canvas.drawRect(b, basePaint);
            canvas.drawRect(b, glowCyanPaint);
            canvas.drawRect(b, glowPinkPaint);
            canvas.drawRect(b, glowVioletPaint);

            // Ultra-subtle cyber tech dot matrix
            float startX = b.left + gridStep * 0.5f;
            float startY = b.top + gridStep * 0.5f;
            for (float y = startY; y < b.bottom; y += gridStep) {
                for (float x = startX; x < b.right; x += gridStep) {
                    canvas.drawCircle(x, y, dotRadius, dotPaint);
                }
            }
        }

        @Override
        public void setAlpha(int alpha) {
            basePaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            basePaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }

    // ==================== Glassmorphic Gradient Card with Top Specular ====================

    private static final class GlassCardDrawable extends Drawable {
        private final int topColor;
        private final int bottomColor;
        private final int accentGlow;
        private final int rimTopColor;
        private final int rimBottomColor;
        private final float radius;
        private final float strokeWidth;

        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint washPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint specularPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bodyRect = new RectF();
        private final RectF borderRect = new RectF();

        GlassCardDrawable(int topColor, int bottomColor, int accentGlow,
                          int rimTopColor, int rimBottomColor, float radius, float strokeWidth) {
            this.topColor = topColor;
            this.bottomColor = bottomColor;
            this.accentGlow = accentGlow;
            this.rimTopColor = rimTopColor;
            this.rimBottomColor = rimBottomColor;
            this.radius = radius;
            this.strokeWidth = strokeWidth;
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(strokeWidth);
            specularPaint.setStyle(Paint.Style.STROKE);
            specularPaint.setStrokeCap(Paint.Cap.ROUND);
            specularPaint.setStrokeWidth(Math.max(1.5f, strokeWidth * 1.15f));
        }

        @Override
        protected void onBoundsChange(Rect b) {
            float w = b.width();
            float h = b.height();
            if (w <= 0f || h <= 0f) {
                return;
            }
            bodyRect.set(b.left, b.top, b.right, b.bottom);
            float half = strokeWidth * 0.5f;
            borderRect.set(b.left + half, b.top + half, b.right - half, b.bottom - half);

            fillPaint.setShader(new LinearGradient(
                    b.left, b.top, b.left + w * 0.45f, b.bottom,
                    topColor, bottomColor, Shader.TileMode.CLAMP));

            int washStart = (accentGlow & 0x00FFFFFF) | 0x1A000000;
            int washEnd = (accentGlow & 0x00FFFFFF);
            washPaint.setShader(new LinearGradient(
                    b.left, b.top, b.left + w * 0.7f, b.top + h * 0.55f,
                    washStart, washEnd, Shader.TileMode.CLAMP));

            borderPaint.setShader(new LinearGradient(
                    b.left, b.top, b.left + w * 0.3f, b.bottom,
                    new int[]{rimTopColor, 0x337E94DB, rimBottomColor},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP));

            float inset = Math.min(w * 0.16f, radius * 0.9f);
            specularPaint.setShader(new LinearGradient(
                    b.left + inset, b.top, b.right - inset, b.top,
                    new int[]{0x00FFFFFF, 0xA8FFFFFF, 0xD48EF8FF, 0xA8FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.22f, 0.50f, 0.78f, 1f},
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) {
                return;
            }
            canvas.drawRoundRect(bodyRect, radius, radius, fillPaint);
            canvas.drawRoundRect(bodyRect, radius, radius, washPaint);
            canvas.drawRoundRect(borderRect, radius, radius, borderPaint);

            // Crisp top glass specular highlight hairline
            float inset = Math.min(b.width() * 0.16f, radius * 0.85f);
            float specY = b.top + strokeWidth * 0.95f;
            if (b.right - inset > b.left + inset) {
                canvas.drawLine(b.left + inset, specY, b.right - inset, specY, specularPaint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
            borderPaint.setAlpha(alpha);
            specularPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // ==================== 3D Glossy Translucent Candy-Jelly Drawable ====================

    private static final class JellyDrawable extends Drawable {
        private final int[] bodyColors;
        private final int rimTopColor;
        private final int rimBottomColor;
        private final int causticColor;
        private final float requestedRadius;
        private final float strokeWidth;
        private final boolean vibrant;

        private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint causticPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final RectF bodyRect = new RectF();
        private final RectF glossRect = new RectF();
        private final RectF causticRect = new RectF();
        private final RectF rimRect = new RectF();
        private float effectiveRadius;

        JellyDrawable(int[] bodyColors, int rimTopColor, int rimBottomColor, int causticColor,
                      float requestedRadius, float strokeWidth, boolean vibrant) {
            this.bodyColors = bodyColors;
            this.rimTopColor = rimTopColor;
            this.rimBottomColor = rimBottomColor;
            this.causticColor = causticColor;
            this.requestedRadius = requestedRadius;
            this.strokeWidth = strokeWidth;
            this.vibrant = vibrant;
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(strokeWidth);
            dotPaint.setColor(vibrant ? 0xD8FFFFFF : 0x55FFFFFF);
        }

        @Override
        protected void onBoundsChange(Rect b) {
            float w = b.width();
            float h = b.height();
            if (w <= 0f || h <= 0f) {
                return;
            }
            effectiveRadius = Math.min(requestedRadius, Math.min(w, h) * 0.5f);
            bodyRect.set(b.left, b.top, b.right, b.bottom);
            float half = strokeWidth * 0.5f;
            rimRect.set(b.left + half, b.top + half, b.right - half, b.bottom - half);

            // Candy body diagonal luminous gradient
            bodyPaint.setShader(new LinearGradient(
                    b.left, b.top, b.right, b.bottom,
                    bodyColors, null, Shader.TileMode.CLAMP));

            // Curved upper liquid-glass gloss capsule
            float gxInset = Math.max(strokeWidth * 2.2f, Math.min(effectiveRadius * 0.35f, w * 0.08f));
            float gyInset = strokeWidth * 1.4f;
            float glossH = h * (vibrant ? 0.44f : 0.40f);
            glossRect.set(b.left + gxInset, b.top + gyInset, b.right - gxInset, b.top + gyInset + glossH);
            int gTop = vibrant ? 0x9EFFFFFF : 0x36FFFFFF;
            int gMid = vibrant ? 0x2EFFFFFF : 0x10FFFFFF;
            glossPaint.setShader(new LinearGradient(
                    0f, glossRect.top, 0f, glossRect.bottom,
                    new int[]{gTop, gMid, 0x00FFFFFF},
                    new float[]{0f, 0.58f, 1f},
                    Shader.TileMode.CLAMP));

            // Internal bottom translucent caustic light bounce
            float cxInset = Math.max(strokeWidth * 3f, w * 0.12f);
            float causticH = h * 0.24f;
            causticRect.set(b.left + cxInset, b.bottom - causticH - strokeWidth,
                    b.right - cxInset, b.bottom - strokeWidth * 1.2f);
            int cClear = causticColor & 0x00FFFFFF;
            causticPaint.setShader(new LinearGradient(
                    0f, causticRect.top, 0f, causticRect.bottom,
                    cClear, causticColor, Shader.TileMode.CLAMP));

            // Crisp translucent glass rim
            rimPaint.setShader(new LinearGradient(
                    b.left, b.top, b.left, b.bottom,
                    new int[]{rimTopColor, 0x44FFFFFF, rimBottomColor},
                    new float[]{0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) {
                return;
            }
            canvas.drawRoundRect(bodyRect, effectiveRadius, effectiveRadius, bodyPaint);

            // Soft bottom caustic glow through the jelly
            float cRad = Math.min(effectiveRadius * 0.75f, causticRect.height() * 0.5f);
            canvas.drawRoundRect(causticRect, cRad, cRad, causticPaint);

            // Top glossy candy specular pill
            float gRad = Math.min(effectiveRadius * 0.82f, glossRect.height() * 0.5f);
            canvas.drawRoundRect(glossRect, gRad, gRad, glossPaint);

            // Tiny crisp candy pinpoint specular highlight on top-left
            if (b.width() > 36 && b.height() > 22) {
                float spotX = glossRect.left + Math.min(effectiveRadius * 0.55f, b.width() * 0.14f);
                float spotY = glossRect.top + glossRect.height() * 0.28f;
                float spotR = Math.max(1.8f, Math.min(3.0f, b.height() * 0.055f));
                canvas.drawOval(spotX - spotR * 1.6f, spotY - spotR * 0.65f,
                        spotX + spotR * 1.6f, spotY + spotR * 0.65f, dotPaint);
            }

            // Glass rim border
            canvas.drawRoundRect(rimRect, effectiveRadius, effectiveRadius, rimPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            bodyPaint.setAlpha(alpha);
            glossPaint.setAlpha(alpha);
            causticPaint.setAlpha(alpha);
            rimPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            bodyPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // ==================== Neon Gradient Hairline Divider ====================

    private static final class NeonHairlineDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        protected void onBoundsChange(Rect b) {
            if (b.width() <= 0) {
                return;
            }
            paint.setShader(new LinearGradient(
                    b.left, 0f, b.right, 0f,
                    new int[]{0x002DF2FF, 0x802DF2FF, 0x999E6BFF, 0x80FF4FD8, 0x00FF4FD8},
                    new float[]{0f, 0.22f, 0.50f, 0.78f, 1f},
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (!b.isEmpty()) {
                canvas.drawRect(b, paint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // ==================== Responsive FlowLayout ====================

    static final class FlowLayout extends ViewGroup {
        private final int hGap;
        private final int vGap;

        FlowLayout(Context context, int hGapPx, int vGapPx) {
            super(context);
            this.hGap = hGapPx;
            this.vGap = vGapPx;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int maxWidth = MeasureSpec.getSize(widthMeasureSpec);
            int widthMode = MeasureSpec.getMode(widthMeasureSpec);
            int usableWidth = maxWidth - getPaddingLeft() - getPaddingRight();
            if (widthMode == MeasureSpec.UNSPECIFIED || usableWidth <= 0) {
                usableWidth = Integer.MAX_VALUE;
            }

            int x = 0;
            int y = 0;
            int rowHeight = 0;
            int maxLineWidth = 0;

            int count = getChildCount();
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) {
                    continue;
                }
                int childWSpec = MeasureSpec.makeMeasureSpec(usableWidth,
                        usableWidth == Integer.MAX_VALUE ? MeasureSpec.UNSPECIFIED : MeasureSpec.AT_MOST);
                int childHSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                child.measure(childWSpec, childHSpec);
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();

                if (x > 0 && x + hGap + cw > usableWidth) {
                    maxLineWidth = Math.max(maxLineWidth, x);
                    x = 0;
                    y += rowHeight + vGap;
                    rowHeight = 0;
                }
                if (x > 0) {
                    x += hGap;
                }
                x += cw;
                rowHeight = Math.max(rowHeight, ch);
            }
            maxLineWidth = Math.max(maxLineWidth, x);
            int totalHeight = y + rowHeight + getPaddingTop() + getPaddingBottom();
            int totalWidth = (widthMode == MeasureSpec.EXACTLY)
                    ? maxWidth
                    : Math.min(maxWidth, maxLineWidth + getPaddingLeft() + getPaddingRight());
            setMeasuredDimension(resolveSize(totalWidth, widthMeasureSpec),
                    resolveSize(totalHeight, heightMeasureSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int usableWidth = (r - l) - getPaddingLeft() - getPaddingRight();
            int x = getPaddingLeft();
            int y = getPaddingTop();
            int rowHeight = 0;
            int rightLimit = getPaddingLeft() + usableWidth;

            int count = getChildCount();
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) {
                    continue;
                }
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                if (x > getPaddingLeft() && x + cw > rightLimit) {
                    x = getPaddingLeft();
                    y += rowHeight + vGap;
                    rowHeight = 0;
                }
                child.layout(x, y, x + cw, y + ch);
                x += cw + hGap;
                rowHeight = Math.max(rowHeight, ch);
            }
        }
    }

    // ==================== Glossy Neon Jelly Toggle Switch ====================

    static final class ToggleSwitchView extends View {
        interface OnCheckedChangeListener {
            void onCheckedChanged(boolean checked);
        }

        private final Paint trackOffPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trackOnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbSpotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF trackRect = new RectF();
        private final RectF glossRect = new RectF();
        private boolean checked;
        private float progress;
        private ValueAnimator animator;
        private OnCheckedChangeListener listener;

        ToggleSwitchView(Context context) {
            super(context);
            setClickable(true);
            setFocusable(true);
            trackOffPaint.setColor(0xCC1B2047);
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(dpf(context, 1.1f));
            thumbPaint.setColor(0xFFF6FAFF);
            thumbSpotPaint.setColor(0xCCFFFFFF);
            setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    setChecked(!checked, true);
                    if (listener != null) {
                        listener.onCheckedChanged(checked);
                    }
                }
            });
        }

        void setOnCheckedChangeListener(OnCheckedChangeListener listener) {
            this.listener = listener;
        }

        boolean isChecked() {
            return checked;
        }

        void setChecked(boolean value, boolean animate) {
            this.checked = value;
            float target = value ? 1f : 0f;
            if (animator != null) {
                animator.cancel();
            }
            if (animate) {
                animator = ValueAnimator.ofFloat(progress, target);
                animator.setDuration(200);
                animator.setInterpolator(new DecelerateInterpolator());
                animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator animation) {
                        progress = (Float) animation.getAnimatedValue();
                        invalidate();
                    }
                });
                animator.start();
            } else {
                progress = target;
                invalidate();
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w <= 0 || h <= 0) {
                return;
            }
            trackOnPaint.setShader(new LinearGradient(
                    0f, 0f, w, h,
                    new int[]{0xFF00D6FA, 0xFF8B4BFF, 0xFFFF3EC9},
                    null, Shader.TileMode.CLAMP));
            glossPaint.setShader(new LinearGradient(
                    0f, 0f, 0f, h * 0.48f,
                    0x75FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(dp(getContext(), 50), dp(getContext(), 28));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float r = h * 0.5f;
            float halfStroke = rimPaint.getStrokeWidth() * 0.5f;
            trackRect.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke);

            // Base off track + crossfaded glowing neon-jelly on track
            canvas.drawRoundRect(trackRect, r, r, trackOffPaint);
            if (progress > 0.01f) {
                trackOnPaint.setAlpha(Math.round(progress * 255f));
                canvas.drawRoundRect(trackRect, r, r, trackOnPaint);
            }

            // Track upper jelly sheen
            glossRect.set(r * 0.35f, dpf(getContext(), 1.5f), w - r * 0.35f, h * 0.48f);
            canvas.drawRoundRect(glossRect, glossRect.height() * 0.5f, glossRect.height() * 0.5f, glossPaint);

            // Rim border shifts from lavender glass to bright neon cyan
            rimPaint.setColor(blendColor(0x558EA6FF, 0xCC7DF9FF, progress));
            canvas.drawRoundRect(trackRect, r, r, rimPaint);

            // Glowing crystal thumb
            float pad = dpf(getContext(), 3.2f);
            float thumbR = (h - pad * 2f) * 0.5f;
            float cx = pad + thumbR + (w - pad * 2f - thumbR * 2f) * progress;
            float cy = h * 0.5f;

            if (progress > 0.05f) {
                glowPaint.setColor((Math.round(progress * 96f) << 24) | 0x2DF2FF);
                canvas.drawCircle(cx, cy, thumbR + dpf(getContext(), 2.2f), glowPaint);
            }
            thumbPaint.setColor(blendColor(0xFFBCC8EA, 0xFFFFFFFF, progress));
            canvas.drawCircle(cx, cy, thumbR, thumbPaint);
            canvas.drawCircle(cx - thumbR * 0.28f, cy - thumbR * 0.28f, thumbR * 0.28f, thumbSpotPaint);
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (animator != null) {
                animator.cancel();
            }
        }
    }

    // ==================== Crisp Vector Icon Drawable ====================

    static final class IconDrawable extends Drawable {
        private final int type;
        private final int sizePx;
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rectF = new RectF();
        private int color;

        IconDrawable(int type, int color, int sizePx) {
            this.type = type;
            this.color = color;
            this.sizePx = sizePx;
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            strokePaint.setColor(color);
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(color);
            setBounds(0, 0, sizePx, sizePx);
        }

        void setColor(int newColor) {
            this.color = newColor;
            strokePaint.setColor(newColor);
            fillPaint.setColor(newColor);
            invalidateSelf();
        }

        @Override
        public int getIntrinsicWidth() {
            return sizePx;
        }

        @Override
        public int getIntrinsicHeight() {
            return sizePx;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float s = Math.min(b.width(), b.height());
            if (s <= 0f) {
                return;
            }
            float ox = b.left + (b.width() - s) * 0.5f;
            float oy = b.top + (b.height() - s) * 0.5f;
            float u = s / 24f;
            strokePaint.setStrokeWidth(Math.max(1.5f, 1.85f * u));

            canvas.save();
            canvas.translate(ox, oy);
            path.reset();

            switch (type) {
                case ICON_CREATE:
                    // Cyber wand / twin anime stars + wave arc
                    path.moveTo(11.0f * u, 3.2f * u);
                    path.quadTo(11.6f * u, 10.6f * u, 19.0f * u, 11.2f * u);
                    path.quadTo(11.6f * u, 11.8f * u, 11.0f * u, 19.2f * u);
                    path.quadTo(10.4f * u, 11.8f * u, 3.0f * u, 11.2f * u);
                    path.quadTo(10.4f * u, 10.6f * u, 11.0f * u, 3.2f * u);
                    path.close();
                    canvas.drawPath(path, strokePaint);
                    canvas.drawCircle(18.5f * u, 5.2f * u, 1.4f * u, fillPaint);
                    canvas.drawCircle(17.8f * u, 18.2f * u, 1.2f * u, fillPaint);
                    break;

                case ICON_GALLERY:
                    drawRoundSquare(canvas, 3.2f * u, 3.2f * u, 7.6f * u, 2.4f * u);
                    drawRoundSquare(canvas, 13.2f * u, 3.2f * u, 7.6f * u, 2.4f * u);
                    drawRoundSquare(canvas, 3.2f * u, 13.2f * u, 7.6f * u, 2.4f * u);
                    drawRoundSquare(canvas, 13.2f * u, 13.2f * u, 7.6f * u, 2.4f * u);
                    break;

                case ICON_SETTINGS:
                    canvas.drawLine(3.5f * u, 6.5f * u, 20.5f * u, 6.5f * u, strokePaint);
                    canvas.drawLine(3.5f * u, 12.0f * u, 20.5f * u, 12.0f * u, strokePaint);
                    canvas.drawLine(3.5f * u, 17.5f * u, 20.5f * u, 17.5f * u, strokePaint);
                    fillPaint.setColor(color);
                    canvas.drawCircle(9.0f * u, 6.5f * u, 2.2f * u, fillPaint);
                    canvas.drawCircle(15.5f * u, 12.0f * u, 2.2f * u, fillPaint);
                    canvas.drawCircle(10.5f * u, 17.5f * u, 2.2f * u, fillPaint);
                    break;

                case ICON_SPARK:
                    path.moveTo(11.5f * u, 2.8f * u);
                    path.quadTo(12.2f * u, 11.3f * u, 20.6f * u, 12.0f * u);
                    path.quadTo(12.2f * u, 12.7f * u, 11.5f * u, 21.2f * u);
                    path.quadTo(10.8f * u, 12.7f * u, 2.4f * u, 12.0f * u);
                    path.quadTo(10.8f * u, 11.3f * u, 11.5f * u, 2.8f * u);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    canvas.drawCircle(19.0f * u, 5.0f * u, 1.45f * u, fillPaint);
                    break;

                case ICON_SAVE:
                    rectF.set(4.0f * u, 3.5f * u, 20.0f * u, 20.5f * u);
                    canvas.drawRoundRect(rectF, 2.6f * u, 2.6f * u, strokePaint);
                    path.moveTo(8.0f * u, 3.5f * u);
                    path.lineTo(8.0f * u, 9.0f * u);
                    path.lineTo(16.0f * u, 9.0f * u);
                    path.lineTo(16.0f * u, 3.5f * u);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawLine(8.0f * u, 15.5f * u, 16.0f * u, 15.5f * u, strokePaint);
                    break;

                case ICON_CLOCK:
                    canvas.drawCircle(12.0f * u, 12.0f * u, 8.8f * u, strokePaint);
                    path.moveTo(12.0f * u, 7.2f * u);
                    path.lineTo(12.0f * u, 12.2f * u);
                    path.lineTo(15.6f * u, 14.2f * u);
                    canvas.drawPath(path, strokePaint);
                    break;

                case ICON_KEY:
                    canvas.drawCircle(8.0f * u, 12.0f * u, 4.0f * u, strokePaint);
                    canvas.drawLine(12.0f * u, 12.0f * u, 21.0f * u, 12.0f * u, strokePaint);
                    canvas.drawLine(17.5f * u, 12.0f * u, 17.5f * u, 15.5f * u, strokePaint);
                    canvas.drawLine(20.5f * u, 12.0f * u, 20.5f * u, 15.0f * u, strokePaint);
                    break;

                case ICON_GLOBE:
                    canvas.drawCircle(12.0f * u, 12.0f * u, 8.8f * u, strokePaint);
                    rectF.set(8.2f * u, 3.2f * u, 15.8f * u, 20.8f * u);
                    canvas.drawOval(rectF, strokePaint);
                    canvas.drawLine(3.4f * u, 12.0f * u, 20.6f * u, 12.0f * u, strokePaint);
                    break;

                case ICON_REFRESH:
                    rectF.set(4.2f * u, 4.2f * u, 19.8f * u, 19.8f * u);
                    canvas.drawArc(rectF, -50f, 290f, false, strokePaint);
                    path.moveTo(19.6f * u, 4.4f * u);
                    path.lineTo(19.8f * u, 9.2f * u);
                    path.lineTo(15.2f * u, 9.0f * u);
                    canvas.drawPath(path, strokePaint);
                    break;

                case ICON_SHARE:
                    canvas.drawCircle(17.5f * u, 5.8f * u, 2.3f * u, strokePaint);
                    canvas.drawCircle(6.5f * u, 12.0f * u, 2.3f * u, strokePaint);
                    canvas.drawCircle(17.5f * u, 18.2f * u, 2.3f * u, strokePaint);
                    canvas.drawLine(8.6f * u, 10.8f * u, 15.4f * u, 7.0f * u, strokePaint);
                    canvas.drawLine(8.6f * u, 13.2f * u, 15.4f * u, 17.0f * u, strokePaint);
                    break;

                case ICON_WALLPAPER:
                    rectF.set(6.2f * u, 2.6f * u, 17.8f * u, 21.4f * u);
                    canvas.drawRoundRect(rectF, 2.4f * u, 2.4f * u, strokePaint);
                    path.moveTo(7.4f * u, 17.4f * u);
                    path.lineTo(10.8f * u, 12.8f * u);
                    path.lineTo(13.2f * u, 15.6f * u);
                    path.lineTo(14.8f * u, 13.6f * u);
                    path.lineTo(16.8f * u, 17.4f * u);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawCircle(14.5f * u, 7.8f * u, 1.3f * u, fillPaint);
                    break;

                case ICON_CHECK:
                    path.moveTo(5.0f * u, 12.4f * u);
                    path.lineTo(9.8f * u, 17.2f * u);
                    path.lineTo(19.2f * u, 7.2f * u);
                    canvas.drawPath(path, strokePaint);
                    break;

                case ICON_ALERT:
                    canvas.drawCircle(12.0f * u, 12.0f * u, 8.8f * u, strokePaint);
                    canvas.drawLine(12.0f * u, 7.5f * u, 12.0f * u, 13.0f * u, strokePaint);
                    canvas.drawCircle(12.0f * u, 16.3f * u, 1.0f * u, fillPaint);
                    break;

                case ICON_CLOSE:
                    canvas.drawLine(6.0f * u, 6.0f * u, 18.0f * u, 18.0f * u, strokePaint);
                    canvas.drawLine(18.0f * u, 6.0f * u, 6.0f * u, 18.0f * u, strokePaint);
                    break;

                case ICON_CHEVRON_LEFT:
                    path.moveTo(14.8f * u, 5.5f * u);
                    path.lineTo(8.5f * u, 12.0f * u);
                    path.lineTo(14.8f * u, 18.5f * u);
                    canvas.drawPath(path, strokePaint);
                    break;

                case ICON_CHEVRON_RIGHT:
                    path.moveTo(9.2f * u, 5.5f * u);
                    path.lineTo(15.5f * u, 12.0f * u);
                    path.lineTo(9.2f * u, 18.5f * u);
                    canvas.drawPath(path, strokePaint);
                    break;

                case ICON_SEARCH:
                    canvas.drawCircle(10.6f * u, 10.6f * u, 6.2f * u, strokePaint);
                    canvas.drawLine(15.2f * u, 15.2f * u, 20.0f * u, 20.0f * u, strokePaint);
                    break;

                case ICON_EMPTY_FRAME:
                    strokePaint.setStrokeWidth(Math.max(1.5f, 1.4f * u));
                    rectF.set(3.0f * u, 4.0f * u, 21.0f * u, 20.0f * u);
                    canvas.drawRoundRect(rectF, 3.0f * u, 3.0f * u, strokePaint);
                    path.moveTo(5.2f * u, 17.2f * u);
                    path.lineTo(10.2f * u, 11.4f * u);
                    path.lineTo(13.6f * u, 15.0f * u);
                    path.lineTo(16.0f * u, 12.6f * u);
                    path.lineTo(19.0f * u, 17.2f * u);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawCircle(16.2f * u, 8.6f * u, 1.7f * u, strokePaint);
                    break;

                default:
                    break;
            }

            canvas.restore();
        }

        private void drawRoundSquare(Canvas canvas, float x, float y, float size, float r) {
            rectF.set(x, y, x + size, y + size);
            canvas.drawRoundRect(rectF, r, r, strokePaint);
        }

        @Override
        public void setAlpha(int alpha) {
            strokePaint.setAlpha(alpha);
            fillPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            strokePaint.setColorFilter(colorFilter);
            fillPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
