package cn.shijing.wallpaper;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ModelPanel extends LinearLayout {

    private static final String BUILTIN_TITLE = "OpenAI 内置（在创作页选模型）";
    private static final String BUILTIN_SHORT = "OpenAI 内置";
    private static final String BUILTIN_SUB = "在创作页选模型";
    private static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface BOLD = Typeface.create("sans-serif-medium", Typeface.BOLD);

    private final Activity act;
    private final Engine engine;
    private final Runnable onChange;
    private final Set<String> testingIds = new HashSet<>();
    private final Map<String, String> testResults = new HashMap<>();

    private TextView imgNameTv, imgSubTv, expNameTv, expSubTv, countBadgeTv, manageSubTv, statusTv;
    private LinearLayout manageList;
    private AlertDialog pickDlg, manageDlg, editDlg, confirmDlg;

    ModelPanel(Activity act, Engine engine, Runnable onChange) {
        super(act);
        this.act = act;
        this.engine = engine;
        this.onChange = onChange;
        setOrientation(VERTICAL);
        setBackground(UiTheme.createGlassCard(act, 18f, UiTheme.NEON_CYAN));
        pad(this, 14, 12);
        buildCard();
        refresh();
    }

    void refresh() {
        List<ServiceProfile> all = loadProfiles();
        String activeImg = loadActiveId(true);
        String activeExp = loadActiveId(false);

        bindSlot(true, findProfile(all, activeImg, true), imgNameTv, imgSubTv);
        bindSlot(false, findProfile(all, activeExp, false), expNameTv, expSubTv);

        int count = all.size();
        countBadgeTv.setText(count + " 个");
        manageSubTv.setText(count == 0 ? "暂无自定义模型，可先添加" : "查看、编辑、测试连接或删除");

        if (manageDlg != null && manageDlg.isShowing() && manageList != null) {
            renderManageList(all, activeImg, activeExp);
        }
    }

    void close() {
        dismissQuiet(confirmDlg);
        dismissQuiet(editDlg);
        dismissQuiet(pickDlg);
        dismissQuiet(manageDlg);
        confirmDlg = editDlg = pickDlg = manageDlg = null;
        manageList = null;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        close();
    }

    // ==================== Card UI ====================

    private void buildCard() {
        LinearLayout header = row();
        ImageView icon = new ImageView(act);
        icon.setImageDrawable(new UiTheme.IconDrawable(UiTheme.ICON_GLOBE, UiTheme.NEON_CYAN, dp(16)));
        icon.setBackground(UiTheme.roundedStroke(UiTheme.CYAN_SOFT, UiTheme.BORDER_STRONG, dp(1), dpf(9)));
        pad(icon, 6, 6);
        LayoutParams iconLp = new LayoutParams(dp(28), dp(28));
        iconLp.rightMargin = dp(8);
        header.addView(icon, iconLp);

        header.addView(oneLine("模型服务", UiTheme.TEXT_PRIMARY, 15.5f, true), wLp(1f));

        TextView addBtn = pill("添加模型", UiTheme.TEXT_ON_JELLY, UiTheme.jellyPink(act, 999f), true, 12f);
        pad(addBtn, 11, 5);
        addBtn.setOnClickListener(v -> showEditDialog(null, true));
        header.addView(addBtn);
        addView(header);

        LinearLayout imgRow = buildSlotRow("壁纸生图", UiTheme.NEON_CYAN, UiTheme.CYAN_SOFT, true);
        addView(imgRow, topLp(10));

        LinearLayout expRow = buildSlotRow("AI 扩写", UiTheme.NEON_PINK, UiTheme.PINK_SOFT, false);
        addView(expRow, topLp(7));

        statusTv = tv("", UiTheme.SUCCESS_TEXT, 11.5f, false);
        statusTv.setLineSpacing(dpf(2f), 1f);
        pad(statusTv, 9, 6);
        statusTv.setVisibility(GONE);
        addView(statusTv, topLp(8));

        View sep = new View(act);
        sep.setBackground(UiTheme.createNeonHairlineDrawable());
        LayoutParams sepLp = topLp(10);
        sepLp.height = dp(1);
        addView(sep, sepLp);

        LinearLayout manageRow = row();
        manageRow.setBackground(UiTheme.rippleStroke(UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, dp(1), UiTheme.CYAN_RIPPLE, dpf(11)));
        pad(manageRow, 10, 8);
        manageRow.setOnClickListener(v -> showManageDialog());

        LinearLayout mLeft = col();
        LinearLayout mTop = row();
        mTop.addView(oneLine("已添加模型", UiTheme.TEXT_PRIMARY, 12.5f, true));
        countBadgeTv = tv("0 个", UiTheme.NEON_CYAN, 10.5f, true);
        countBadgeTv.setBackground(UiTheme.rounded(UiTheme.CYAN_SOFT, dpf(999)));
        pad(countBadgeTv, 6, 1);
        LayoutParams cbLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        cbLp.leftMargin = dp(6);
        mTop.addView(countBadgeTv, cbLp);
        mLeft.addView(mTop);

        manageSubTv = oneLine("", UiTheme.TEXT_MUTED, 11f, false);
        mLeft.addView(manageSubTv, topLp(2));
        manageRow.addView(mLeft, wLp(1f));

        TextView mBtn = pill("管理 ›", UiTheme.NEON_CYAN, UiTheme.jellyGlass(act, 999f, 0x702DF2FF), true, 11.5f);
        pad(mBtn, 10, 4);
        LayoutParams mbLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        mbLp.leftMargin = dp(8);
        manageRow.addView(mBtn, mbLp);
        addView(manageRow, topLp(9));
    }

    private LinearLayout buildSlotRow(String tagText, int tagColor, int tagBg, final boolean image) {
        LinearLayout box = row();
        box.setBackground(UiTheme.rippleStroke(UiTheme.BG_INPUT, UiTheme.BORDER_DIVIDER, dp(1), UiTheme.CYAN_RIPPLE, dpf(12)));
        pad(box, 10, 9);
        box.setOnClickListener(v -> showPickDialog(image));

        LinearLayout left = col();
        LinearLayout top = row();
        TextView tag = tv(tagText, tagColor, 10.5f, true);
        tag.setBackground(UiTheme.rounded(tagBg, dpf(6)));
        pad(tag, 6, 2);
        LayoutParams tLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tLp.rightMargin = dp(7);
        top.addView(tag, tLp);

        TextView nameTv = oneLine(BUILTIN_SHORT, UiTheme.TEXT_PRIMARY, 13f, true);
        top.addView(nameTv, wLp(1f));
        left.addView(top);

        TextView subTv = oneLine(BUILTIN_SUB, UiTheme.TEXT_MUTED, 11.5f, false);
        left.addView(subTv, topLp(3));
        box.addView(left, wLp(1f));

        TextView swBtn = pill("切换 ›", UiTheme.TEXT_PRIMARY, UiTheme.jellyGlass(act, 999f, 0x668DA8FF), true, 11.5f);
        pad(swBtn, 10, 5);
        LayoutParams sLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        sLp.leftMargin = dp(8);
        box.addView(swBtn, sLp);

        if (image) {
            imgNameTv = nameTv;
            imgSubTv = subTv;
        } else {
            expNameTv = nameTv;
            expSubTv = subTv;
        }
        return box;
    }

    private void bindSlot(boolean image, ServiceProfile active, TextView nameTv, TextView subTv) {
        if (active == null) {
            nameTv.setText(BUILTIN_SHORT);
            subTv.setText(BUILTIN_SUB);
            subTv.setTextColor(UiTheme.TEXT_MUTED);
        } else {
            nameTv.setText(displayName(active));
            StringBuilder sb = new StringBuilder();
            String proto = safe(ServiceProfile.label(active.kind));
            if (!proto.isEmpty()) sb.append(proto);
            String model = safe(active.model).trim();
            if (!model.isEmpty()) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(model);
            }
            if (image) {
                String sz = safe(active.size).trim();
                if (!sz.isEmpty()) {
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(sz);
                }
            }
            subTv.setText(sb.length() > 0 ? sb.toString() : "自定义服务");
            subTv.setTextColor(UiTheme.TEXT_SECONDARY);
        }
    }

    private void setCardStatus(String msg, boolean success) {
        if (TextUtils.isEmpty(msg)) {
            statusTv.setVisibility(GONE);
            return;
        }
        statusTv.setText(msg);
        statusTv.setTextColor(success ? UiTheme.SUCCESS_TEXT : UiTheme.NEON_CYAN);
        statusTv.setBackground(UiTheme.roundedStroke(
                success ? UiTheme.SUCCESS_BG : UiTheme.CYAN_SOFT,
                success ? UiTheme.SUCCESS_BORDER : UiTheme.BORDER_STRONG,
                dp(1), dpf(9)));
        statusTv.setVisibility(VISIBLE);
    }

    // ==================== Switch / Pick Dialog ====================

    private void showPickDialog(final boolean image) {
        if (isInvalidActivity()) return;
        dismissQuiet(pickDlg);

        final List<ServiceProfile> all = loadProfiles();
        final List<ServiceProfile> matched = new ArrayList<>();
        for (ServiceProfile p : all) {
            if (p.image == image) matched.add(p);
        }
        final String curActive = loadActiveId(image);
        final boolean builtinActive = findProfile(matched, curActive, image) == null;

        LinearLayout body = col();
        final TextView errTv = errorBanner();
        LayoutParams errLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        errLp.bottomMargin = dp(8);
        body.addView(errTv, errLp);

        final AlertDialog[] holder = new AlertDialog[1];

        body.addView(buildPickOption(BUILTIN_TITLE, "使用 OpenAI Key 与创作页模型设置", builtinActive, v -> {
            applySelection(image, "", BUILTIN_SHORT, curActive.isEmpty(), errTv, holder[0]);
        }));

        if (matched.isEmpty()) {
            TextView empty = tv("暂未添加自定义" + (image ? "生图" : "扩写") + "模型，可点下方「添加模型」新增。",
                    UiTheme.TEXT_MUTED, 11.5f, false);
            empty.setLineSpacing(dpf(2f), 1f);
            empty.setGravity(Gravity.CENTER);
            pad(empty, 10, 10);
            empty.setBackground(UiTheme.roundedStroke(UiTheme.BG_INPUT, UiTheme.BORDER_DIVIDER, dp(1), dpf(10)));
            body.addView(empty, topLp(7));
        } else {
            for (final ServiceProfile p : matched) {
                final boolean sel = !builtinActive && safe(p.id).equals(curActive);
                String sub = profileMeta(p);
                body.addView(buildPickOption(displayName(p), sub, sel, v -> {
                    applySelection(image, safe(p.id), displayName(p), sel, errTv, holder[0]);
                }), topLp(7));
            }
        }

        String title = image ? "切换壁纸生图模型" : "切换 AI 扩写模型";
        String note = image
                ? "点选即刻应用，将用于手动创作和定时任务。"
                : "点选即刻应用，将用于手动创作和定时任务。AI 扩写会将创作方向和近期提示词片段发送给所选服务。";

        holder[0] = showGlassDialog(title, note, body, image ? UiTheme.NEON_CYAN : UiTheme.NEON_PINK,
                0.56f, "添加模型", d -> {
                    dismissQuiet(d);
                    showEditDialog(null, image);
                }, "关闭", AlertDialog::dismiss, false);
        pickDlg = holder[0];
        if (pickDlg != null) {
            pickDlg.setOnDismissListener(di -> { if (pickDlg == holder[0]) pickDlg = null; });
        }
    }

    private LinearLayout buildPickOption(String title, String sub, boolean selected, OnClickListener click) {
        LinearLayout item = row();
        item.setBackground(UiTheme.rippleStroke(
                selected ? UiTheme.CYAN_SOFT : UiTheme.BG_INPUT,
                selected ? UiTheme.BORDER_STRONG : UiTheme.BORDER_DIVIDER,
                dp(1), UiTheme.CYAN_RIPPLE, dpf(11)));
        pad(item, 11, 9);
        item.setOnClickListener(click);

        LinearLayout left = col();
        left.addView(oneLine(title, UiTheme.TEXT_PRIMARY, 13f, true));
        if (!TextUtils.isEmpty(sub)) {
            left.addView(oneLine(sub, selected ? UiTheme.TEXT_SECONDARY : UiTheme.TEXT_MUTED, 11.5f, false), topLp(2));
        }
        item.addView(left, wLp(1f));

        if (selected) {
            TextView badge = tv("使用中", UiTheme.SUCCESS_TEXT, 10.5f, true);
            badge.setBackground(UiTheme.roundedStroke(UiTheme.SUCCESS_BG, UiTheme.SUCCESS_BORDER, dp(1), dpf(999)));
            pad(badge, 7, 2);
            LayoutParams bLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            bLp.leftMargin = dp(8);
            item.addView(badge, bLp);
        }
        return item;
    }

    private void applySelection(boolean image, String targetId, String chosenName, boolean alreadySelected,
                                TextView errTv, AlertDialog dlg) {
        errTv.setVisibility(GONE);
        if (alreadySelected) {
            dismissQuiet(dlg);
            return;
        }
        if (engine == null) {
            showError(errTv, "模型服务未就绪");
            return;
        }
        String err = engine.selectProfile(image, targetId);
        if (err != null) {
            showError(errTv, err);
            return;
        }
        dismissQuiet(dlg);
        if (image) {
            setCardStatus("壁纸生图已切换为「" + chosenName + "」，将用于手动和定时任务。", true);
        } else {
            setCardStatus("AI 扩写已切换为「" + chosenName + "」，将用于手动和定时任务，并发送创作方向与近期提示词片段。", true);
        }
        notifyChanged();
    }

    // ==================== Manage Models Dialog ====================

    private void showManageDialog() {
        if (isInvalidActivity()) return;
        dismissQuiet(manageDlg);

        LinearLayout body = col();
        manageList = col();
        body.addView(manageList);
        renderManageList(loadProfiles(), loadActiveId(true), loadActiveId(false));

        final AlertDialog[] holder = new AlertDialog[1];
        holder[0] = showGlassDialog(
                "已添加模型",
                "测试连接仅读取模型信息。若服务未实现查询接口，仍可尝试直接使用。",
                body, UiTheme.NEON_VIOLET, 0.62f,
                "添加模型", d -> showEditDialog(null, true),
                "关闭", AlertDialog::dismiss, false);
        manageDlg = holder[0];
        if (manageDlg != null) {
            manageDlg.setOnDismissListener(di -> {
                if (manageDlg == holder[0]) {
                    manageDlg = null;
                    manageList = null;
                }
            });
        }
    }

    private void renderManageList(List<ServiceProfile> all, String activeImg, String activeExp) {
        if (manageList == null) return;
        manageList.removeAllViews();
        if (all.isEmpty()) {
            TextView emp = tv("暂无自定义模型，点下方「添加模型」开始配置。", UiTheme.TEXT_MUTED, 12f, false);
            emp.setGravity(Gravity.CENTER);
            emp.setLineSpacing(dpf(2f), 1f);
            pad(emp, 12, 16);
            emp.setBackground(UiTheme.roundedStroke(UiTheme.BG_INPUT, UiTheme.BORDER_DIVIDER, dp(1), dpf(11)));
            manageList.addView(emp);
            return;
        }

        for (int i = 0; i < all.size(); i++) {
            final ServiceProfile p = all.get(i);
            final String pid = safe(p.id);
            final boolean inUse = p.image ? pid.equals(activeImg) : pid.equals(activeExp);
            final boolean busy = testingIds.contains(pid);

            LinearLayout card = col();
            card.setBackground(UiTheme.roundedStroke(
                    UiTheme.BG_INPUT,
                    inUse ? UiTheme.BORDER_STRONG : UiTheme.BORDER_DIVIDER,
                    dp(1), dpf(12)));
            pad(card, 11, 10);

            LinearLayout top = row();
            TextView kindTag = tv(p.image ? "生图" : "扩写",
                    p.image ? UiTheme.NEON_CYAN : UiTheme.NEON_PINK, 10.5f, true);
            kindTag.setBackground(UiTheme.rounded(p.image ? UiTheme.CYAN_SOFT : UiTheme.PINK_SOFT, dpf(6)));
            pad(kindTag, 6, 2);
            LayoutParams ktLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            ktLp.rightMargin = dp(6);
            top.addView(kindTag, ktLp);

            top.addView(oneLine(displayName(p), UiTheme.TEXT_PRIMARY, 13f, true), wLp(1f));

            if (inUse) {
                TextView useTag = tv("使用中", UiTheme.SUCCESS_TEXT, 10f, true);
                useTag.setBackground(UiTheme.roundedStroke(UiTheme.SUCCESS_BG, UiTheme.SUCCESS_BORDER, dp(1), dpf(999)));
                pad(useTag, 6, 1);
                LayoutParams uLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                uLp.leftMargin = dp(6);
                top.addView(useTag, uLp);
            }
            card.addView(top);

            card.addView(oneLine(profileMeta(p), UiTheme.TEXT_SECONDARY, 11.5f, false), topLp(4));

            StringBuilder addr = new StringBuilder(safe(p.base));
            String mask = safe(p.mask).trim();
            if (!mask.isEmpty()) {
                if (addr.length() > 0) addr.append(" · ");
                addr.append(mask);
            }
            if (addr.length() > 0) {
                TextView baseTv = oneLine(addr.toString(), UiTheme.TEXT_MUTED, 11f, false);
                baseTv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                card.addView(baseTv, topLp(2));
            }

            String resText = busy ? "正在测试连接（仅读取模型信息）…" : testResults.get(pid);
            if (!TextUtils.isEmpty(resText)) {
                TextView resTv = tv(resText, busy ? UiTheme.NEON_CYAN : UiTheme.TEXT_SECONDARY, 11f, false);
                resTv.setLineSpacing(dpf(2f), 1f);
                resTv.setBackground(UiTheme.roundedStroke(UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, dp(1), dpf(8)));
                pad(resTv, 8, 6);
                card.addView(resTv, topLp(6));
            }

            LinearLayout btns = row();
            TextView testBtn = pill(busy ? "测试中…" : "测试连接",
                    busy ? UiTheme.TEXT_MUTED : UiTheme.NEON_CYAN,
                    UiTheme.jellyGlass(act, 9f, 0x702DF2FF), true, 11.5f);
            testBtn.setEnabled(!busy);
            if (!busy) testBtn.setOnClickListener(v -> runTest(p));
            LayoutParams b1 = new LayoutParams(0, dp(32), 1.15f);
            b1.rightMargin = dp(6);
            btns.addView(testBtn, b1);

            TextView editBtn = pill("编辑", UiTheme.TEXT_PRIMARY,
                    UiTheme.jellyGlass(act, 9f, 0x668DA8FF), true, 11.5f);
            editBtn.setOnClickListener(v -> showEditDialog(p, p.image));
            LayoutParams b2 = new LayoutParams(0, dp(32), 0.9f);
            b2.rightMargin = dp(6);
            btns.addView(editBtn, b2);

            TextView delBtn = pill("删除", UiTheme.ERROR_TEXT,
                    UiTheme.jellyDanger(act, 9f), true, 11.5f);
            delBtn.setOnClickListener(v -> showDeleteConfirm(p));
            btns.addView(delBtn, new LayoutParams(0, dp(32), 0.9f));

            card.addView(btns, topLp(8));
            manageList.addView(card, topLp(i == 0 ? 0 : 8));
        }
    }

    private void runTest(final ServiceProfile p) {
        if (engine == null || p == null || TextUtils.isEmpty(p.id)) return;
        final String pid = p.id;
        if (testingIds.contains(pid)) return;
        testingIds.add(pid);
        testResults.remove(pid);
        refreshManageIfOpen();
        engine.testProfile(pid, result -> {
            testingIds.remove(pid);
            if (isInvalidActivity()) return;
            testResults.put(pid, TextUtils.isEmpty(result) ? "测试完成" : result);
            refreshManageIfOpen();
        });
    }

    private void showDeleteConfirm(final ServiceProfile p) {
        if (isInvalidActivity() || p == null) return;
        dismissQuiet(confirmDlg);

        final boolean inUse = safe(p.id).equals(loadActiveId(p.image));
        String msg = inUse
                ? "「" + displayName(p) + "」当前正用于" + (p.image ? "壁纸生图" : "AI 扩写")
                        + "。删除前会先切回 OpenAI 内置，确定删除？"
                : "确定删除「" + displayName(p) + "」？删除后无法恢复。";

        LinearLayout body = col();
        TextView msgTv = tv(msg, UiTheme.TEXT_SECONDARY, 13f, false);
        msgTv.setLineSpacing(dpf(3f), 1f);
        body.addView(msgTv);

        final TextView errTv = errorBanner();
        body.addView(errTv, topLp(8));

        final AlertDialog[] holder = new AlertDialog[1];
        holder[0] = showGlassDialog("删除模型", null, body, UiTheme.NEON_PINK, 0.45f,
                "取消", AlertDialog::dismiss, "删除", d -> {
                    errTv.setVisibility(GONE);
                    if (engine == null) {
                        showError(errTv, "模型服务未就绪");
                        return;
                    }
                    boolean currentlyInUse = safe(p.id).equals(loadActiveId(p.image));
                    if (currentlyInUse) {
                        String swErr = engine.selectProfile(p.image, "");
                        if (swErr != null) {
                            showError(errTv, swErr);
                            return;
                        }
                    }
                    String delErr = engine.deleteProfile(safe(p.id));
                    if (delErr != null) {
                        if (currentlyInUse) notifyChanged();
                        showError(errTv, delErr);
                        return;
                    }
                    testingIds.remove(safe(p.id));
                    testResults.remove(safe(p.id));
                    dismissQuiet(d);
                    setCardStatus(currentlyInUse
                            ? "已切回 OpenAI 内置并删除「" + displayName(p) + "」。"
                            : "已删除「" + displayName(p) + "」。", true);
                    notifyChanged();
                }, true);
        confirmDlg = holder[0];
        if (confirmDlg != null) {
            confirmDlg.setOnDismissListener(di -> { if (confirmDlg == holder[0]) confirmDlg = null; });
        }
    }

    // ==================== Add / Edit Dialog ====================

    private void showEditDialog(final ServiceProfile editing, boolean defaultImage) {
        if (isInvalidActivity()) return;
        dismissQuiet(editDlg);

        final boolean isEdit = editing != null;
        final boolean[] curImage = {isEdit ? editing.image : defaultImage};
        final int[] curKind = {isEdit ? editing.kind : firstKind(curImage[0])};
        final boolean[] hasKind = {false};
        final String origBase = isEdit ? safe(editing.base).trim() : "";
        final boolean editingInUse = isEdit && safe(editing.id).equals(loadActiveId(editing.image));

        LinearLayout form = col();

        // Purpose selector
        LinearLayout purposeHead = row();
        purposeHead.addView(tv("用途", UiTheme.TEXT_SECONDARY, 12f, true), wLp(1f));
        if (isEdit) {
            purposeHead.addView(tv("编辑时不可更改", UiTheme.TEXT_MUTED, 11f, false));
        }
        form.addView(purposeHead);

        LinearLayout purposeRail = row();
        purposeRail.setBackground(UiTheme.roundedStroke(UiTheme.BG_INPUT, UiTheme.BORDER_GLASS, dp(1), dpf(11)));
        pad(purposeRail, 3, 3);
        final TextView imgTab = pill("壁纸生图", UiTheme.TEXT_SECONDARY, null, false, 12.5f);
        pad(imgTab, 6, 7);
        final TextView expTab = pill("AI 扩写", UiTheme.TEXT_SECONDARY, null, false, 12.5f);
        pad(expTab, 6, 7);
        LayoutParams tabLp1 = wLp(1f);
        tabLp1.rightMargin = dp(3);
        purposeRail.addView(imgTab, tabLp1);
        purposeRail.addView(expTab, wLp(1f));
        form.addView(purposeRail, topLp(5));

        // Protocol selector
        form.addView(tv("服务协议", UiTheme.TEXT_SECONDARY, 12f, true), topLp(10));
        final UiTheme.FlowLayout protoFlow = new UiTheme.FlowLayout(act, dp(6), dp(6));
        form.addView(protoFlow, topLp(5));

        final TextView protoHelpTv = tv("", UiTheme.TEXT_SECONDARY, 11.5f, false);
        protoHelpTv.setLineSpacing(dpf(2.2f), 1f);
        protoHelpTv.setBackground(UiTheme.roundedStroke(UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, dp(1), dpf(9)));
        pad(protoHelpTv, 9, 7);
        form.addView(protoHelpTv, topLp(6));

        // Display name
        form.addView(tv("显示名称", UiTheme.TEXT_SECONDARY, 12f, true), topLp(10));
        final EditText nameEd = editBox("例如「我的生图服务」", InputType.TYPE_CLASS_TEXT);
        if (isEdit) nameEd.setText(safe(editing.name));
        form.addView(nameEd, topLp(5));

        // Base URL
        form.addView(tv("HTTPS Base URL", UiTheme.TEXT_SECONDARY, 12f, true), topLp(10));
        final EditText baseEd = editBox("https://example.com/v1",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (isEdit) baseEd.setText(safe(editing.base));
        form.addView(baseEd, topLp(5));
        TextView baseTip = tv("填写 HTTPS 地址（含版本路径，不含具体接口方法）。", UiTheme.TEXT_MUTED, 11f, false);
        baseTip.setLineSpacing(dpf(2f), 1f);
        form.addView(baseTip, topLp(3));

        // Model ID
        form.addView(tv("模型 ID", UiTheme.TEXT_SECONDARY, 12f, true), topLp(10));
        final EditText modelEd = editBox("", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (isEdit) modelEd.setText(safe(editing.model));
        form.addView(modelEd, topLp(5));

        // Size (image only)
        final LinearLayout sizeBox = col();
        sizeBox.addView(tv("尺寸（可选）", UiTheme.TEXT_SECONDARY, 12f, true));
        final EditText sizeEd = editBox("留空按协议默认", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (isEdit) sizeEd.setText(safe(editing.size));
        sizeBox.addView(sizeEd, topLp(5));
        final TextView sizeTip = tv("", UiTheme.TEXT_MUTED, 11f, false);
        sizeTip.setLineSpacing(dpf(2f), 1f);
        sizeBox.addView(sizeTip, topLp(3));
        form.addView(sizeBox, topLp(10));

        // API Key (password, no saved state, no autofill)
        form.addView(tv("API Key", UiTheme.TEXT_SECONDARY, 12f, true), topLp(10));
        final EditText keyEd = passwordBox("输入 API Key");
        form.addView(keyEd, topLp(5));
        final TextView keyTip = tv("", UiTheme.TEXT_MUTED, 11f, false);
        keyTip.setLineSpacing(dpf(2f), 1f);
        form.addView(keyTip, topLp(3));

        // Cost & trust notice
        TextView trustTv = tv("提示词会发送给所选服务商并由其计费。请使用可信地址和该平台的专用密钥。",
                UiTheme.WARN_TEXT, 11.5f, false);
        trustTv.setLineSpacing(dpf(2.2f), 1f);
        trustTv.setBackground(UiTheme.roundedStroke(UiTheme.WARN_BG, UiTheme.WARN_BORDER, dp(1), dpf(9)));
        pad(trustTv, 9, 7);
        form.addView(trustTv, topLp(10));

        // Save effect notice
        TextView effectTv = tv(editingInUse
                        ? "此模型当前正在使用，保存修改后将立即生效（含手动和定时任务）。"
                        : "保存后不会自动切换，需在模型服务卡片中点「切换」使用。",
                editingInUse ? UiTheme.NEON_CYAN : UiTheme.TEXT_MUTED, 11.5f, false);
        effectTv.setLineSpacing(dpf(2f), 1f);
        form.addView(effectTv, topLp(6));

        // Validation error box
        final TextView errTv = errorBanner();
        form.addView(errTv, topLp(8));

        final Runnable updateKeyHints = () -> {
            if (!isEdit) {
                keyEd.setHint("输入 API Key");
                keyTip.setVisibility(GONE);
                return;
            }
            boolean baseChanged = editing.kind!=curKind[0] || !origBase.equals(str(baseEd).trim());
            if (baseChanged) {
                keyEd.setHint("地址或协议已更改，请重新输入密钥");
                keyTip.setText("已修改服务地址，为保护密钥安全，保存时必须重新输入 API Key。");
                keyTip.setTextColor(UiTheme.WARN_TEXT);
                keyTip.setVisibility(VISIBLE);
            } else {
                String mask = safe(editing.mask).trim();
                keyEd.setHint(mask.isEmpty() ? "留空保持当前密钥不变" : ("已保存  " + mask + "（留空不变）"));
                keyTip.setText("留空保持已保存的密钥。若修改服务地址需重新输入新密钥。");
                keyTip.setTextColor(UiTheme.TEXT_MUTED);
                keyTip.setVisibility(VISIBLE);
            }
        };

        baseEd.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { if (keyEd.length()>0) keyEd.setText(""); updateKeyHints.run(); }
        });

        final Runnable[] bindProtocolInfoRef = new Runnable[1];
        final Runnable updatePurposeUi = () -> {
            boolean img = curImage[0];
            imgTab.setTextColor(img ? UiTheme.TEXT_ON_JELLY : (isEdit ? 0x558B99C2 : UiTheme.TEXT_SECONDARY));
            imgTab.setTypeface(img ? BOLD : MED);
            imgTab.setBackground(img ? UiTheme.jellyCyan(act, 9f) : null);

            expTab.setTextColor(!img ? UiTheme.TEXT_ON_JELLY : (isEdit ? 0x558B99C2 : UiTheme.TEXT_SECONDARY));
            expTab.setTypeface(!img ? BOLD : MED);
            expTab.setBackground(!img ? UiTheme.jellyPink(act, 9f) : null);

            sizeBox.setVisibility(img ? VISIBLE : GONE);
            modelEd.setHint(img ? "输入生图模型 ID，例如 gpt-image-2" : "输入扩写模型 ID，例如 gpt-6.1-terra");
        };

        final boolean[] initialBind = {true};
        final Runnable rebuildProtocols = () -> {
            protoFlow.removeAllViews();
            int[] kinds = ServiceProfile.kinds(curImage[0]);
            if (kinds == null || kinds.length == 0) {
                hasKind[0] = false;
                protoFlow.addView(tv("当前用途暂无可用协议", UiTheme.TEXT_MUTED, 11.5f, false));
                protoHelpTv.setVisibility(GONE);
                sizeTip.setText("留空按协议默认尺寸生成。");
                return;
            }
            hasKind[0] = true;
            boolean found = false;
            for (int k : kinds) {
                if (k == curKind[0]) { found = true; break; }
            }
            if (!found) curKind[0] = kinds[0];

            for (final int k : kinds) {
                final boolean sel = k == curKind[0];
                String label = safe(ServiceProfile.label(k));
                if (label.isEmpty()) label = "协议 " + k;
                TextView chip = pill(label, sel ? UiTheme.TEXT_ON_JELLY : UiTheme.TEXT_SECONDARY,
                        sel ? UiTheme.jellyCyan(act, 999f) : UiTheme.jellyGlass(act, 999f, 0x558DA8FF),
                        sel, 12f);
                pad(chip, 11, 5);
                chip.setOnClickListener(v -> {
                    if (curKind[0] != k) {
                        curKind[0] = k;
                        sizeEd.setText("");
                        baseEd.setText(safe(ServiceProfile.defaultBase(k)));
                        bindProtocolInfoRef[0].run();
                    }
                });
                protoFlow.addView(chip);
            }

            String defBase = safe(ServiceProfile.defaultBase(curKind[0]));
            baseEd.setHint(defBase.isEmpty() ? "https://example.com/v1" : defBase);
            if (!isEdit && initialBind[0] && str(baseEd).trim().isEmpty() && !defBase.isEmpty()) {
                baseEd.setText(defBase);
            }

            String help = safe(ServiceProfile.help(curKind[0])).trim();
            if (help.isEmpty()) {
                protoHelpTv.setVisibility(GONE);
            } else {
                protoHelpTv.setText(help);
                protoHelpTv.setVisibility(VISIBLE);
            }

            String defSize = safe(ServiceProfile.defaultSize(curKind[0])).trim();
            sizeEd.setHint(defSize.isEmpty() ? "留空按协议默认" : ("默认 " + defSize));
            sizeTip.setText(defSize.isEmpty()
                    ? "可留空，留空将按所选协议默认尺寸生成。"
                    : ("可留空，留空将按协议默认尺寸（" + defSize + "）生成。"));
        };
        bindProtocolInfoRef[0] = rebuildProtocols;

        if (!isEdit) {
            imgTab.setOnClickListener(v -> {
                if (!curImage[0]) {
                    curImage[0] = true;
                    int[] ks = ServiceProfile.kinds(true);
                    curKind[0] = (ks != null && ks.length > 0) ? ks[0] : 0;
                    updatePurposeUi.run();
                    baseEd.setText((ks != null && ks.length > 0) ? safe(ServiceProfile.defaultBase(curKind[0])) : "");
                    rebuildProtocols.run();
                }
            });
            expTab.setOnClickListener(v -> {
                if (curImage[0]) {
                    curImage[0] = false;
                    int[] ks = ServiceProfile.kinds(false);
                    curKind[0] = (ks != null && ks.length > 0) ? ks[0] : 0;
                    updatePurposeUi.run();
                    baseEd.setText((ks != null && ks.length > 0) ? safe(ServiceProfile.defaultBase(curKind[0])) : "");
                    rebuildProtocols.run();
                }
            });
        } else {
            imgTab.setEnabled(false);
            expTab.setEnabled(false);
        }

        updatePurposeUi.run();
        rebuildProtocols.run();
        initialBind[0] = false;
        updateKeyHints.run();

        final ScrollView[] svRef = new ScrollView[1];
        final AlertDialog[] holder = new AlertDialog[1];
        holder[0] = showGlassDialog(
                isEdit ? "编辑模型" : "添加模型",
                null, form, UiTheme.NEON_CYAN, 0.64f,
                "取消", AlertDialog::dismiss,
                "保存", d -> {
                    errTv.setVisibility(GONE);
                    if (engine == null) {
                        showErrorAndScroll(errTv, "模型服务未就绪", svRef[0]);
                        return;
                    }
                    if (!hasKind[0]) {
                        showErrorAndScroll(errTv, "当前用途暂无可用协议", svRef[0]);
                        return;
                    }
                    String id = isEdit ? safe(editing.id) : "";
                    String name = str(nameEd).trim();
                    String base = str(baseEd).trim();
                    String model = str(modelEd).trim();
                    String size = curImage[0] ? str(sizeEd).trim() : "";
                    String rawKey = str(keyEd).trim();

                    String err = engine.saveProfile(id, curImage[0], curKind[0], name, base, model, size, rawKey);
                    if (err != null) {
                        showErrorAndScroll(errTv, err, svRef[0]);
                        return;
                    }
                    keyEd.setText("");
                    if (isEdit) testResults.remove(id);
                    dismissQuiet(d);

                    String shownName = name.isEmpty() ? (model.isEmpty() ? "模型" : model) : name;
                    boolean activeNow = isEdit && id.equals(loadActiveId(curImage[0]));
                    if (activeNow) {
                        setCardStatus("已更新正在使用的「" + shownName + "」，修改立即生效。", true);
                    } else {
                        setCardStatus("已保存「" + shownName + "」，请在上方点「切换」应用。", false);
                    }
                    notifyChanged();
                }, false, svRef);

        editDlg = holder[0];
        if (editDlg != null) {
            editDlg.setOnDismissListener(di -> {
                keyEd.setText("");
                if (editDlg == holder[0]) editDlg = null;
            });
        }
    }

    // ==================== Dialog Infrastructure ====================

    private interface DialogAction {
        void run(AlertDialog d);
    }

    private AlertDialog showGlassDialog(String title, String note, View content, int glow, float maxHeightRatio,
                                        String leftText, DialogAction leftAction,
                                        String rightText, DialogAction rightAction, boolean dangerRight) {
        return showGlassDialog(title, note, content, glow, maxHeightRatio,
                leftText, leftAction, rightText, rightAction, dangerRight, null);
    }

    private AlertDialog showGlassDialog(String title, String note, View content, int glow, float maxHeightRatio,
                                        String leftText, DialogAction leftAction,
                                        String rightText, DialogAction rightAction,
                                        boolean dangerRight, ScrollView[] outScrollView) {
        if (isInvalidActivity()) return null;

        LinearLayout panel = col();
        panel.setBackground(UiTheme.createGlassCard(act, 18f, glow));
        pad(panel, 15, 14);
        panel.addView(tv(title, UiTheme.TEXT_PRIMARY, 16f, true));
        if (!TextUtils.isEmpty(note)) {
            TextView n = tv(note, UiTheme.TEXT_MUTED, 11.5f, false);
            n.setLineSpacing(dpf(2.5f), 1f);
            panel.addView(n, topLp(5));
        }

        final int maxH = Math.round(act.getResources().getDisplayMetrics().heightPixels * maxHeightRatio);
        ScrollView sv = new ScrollView(act) {
            @Override
            protected void onMeasure(int w, int h) {
                int cap = MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED
                        ? maxH : Math.min(maxH, MeasureSpec.getSize(h));
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
            }
        };
        sv.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        sv.addView(content, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        if (outScrollView != null && outScrollView.length > 0) outScrollView[0] = sv;

        LayoutParams scrollLp = topLp(10);
        scrollLp.weight = 1f;
        panel.addView(sv, scrollLp);

        LinearLayout btns = row();
        final AlertDialog dlg = new AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setView(panel)
                .create();

        if (leftText != null) {
            TextView lb = pill(leftText, UiTheme.TEXT_PRIMARY,
                    UiTheme.jellyGlass(act, 12f, 0x668DA8FF), false, 13.5f);
            lb.setOnClickListener(v -> {
                if (leftAction != null) leftAction.run(dlg);
                else dlg.dismiss();
            });
            LayoutParams lp = new LayoutParams(0, dp(40), 1f);
            lp.rightMargin = dp(8);
            btns.addView(lb, lp);
        }
        TextView rb = pill(rightText,
                dangerRight ? UiTheme.ERROR_TEXT : UiTheme.TEXT_ON_JELLY,
                dangerRight ? UiTheme.jellyDanger(act, 12f) : UiTheme.jellyCyan(act, 12f),
                true, 13.5f);
        rb.setOnClickListener(v -> {
            if (rightAction != null) rightAction.run(dlg);
            else dlg.dismiss();
        });
        btns.addView(rb, new LayoutParams(0, dp(40), 1f));
        panel.addView(btns, topLp(12));

        dlg.show();
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
            int screenW = act.getResources().getDisplayMetrics().widthPixels;
            int targetW = Math.min(Math.max(screenW - dp(24), dp(260)), dp(420));
            w.setLayout(targetW, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        return dlg;
    }

    // ==================== Helpers ====================

    private void notifyChanged() {
        if (onChange != null) onChange.run();
        refresh();
    }

    private void refreshManageIfOpen() {
        if (manageDlg != null && manageDlg.isShowing() && manageList != null) {
            renderManageList(loadProfiles(), loadActiveId(true), loadActiveId(false));
        }
    }

    private List<ServiceProfile> loadProfiles() {
        List<ServiceProfile> out = new ArrayList<>();
        if (engine == null) return out;
        List<ServiceProfile> raw = engine.profiles();
        if (raw != null) {
            for (ServiceProfile p : raw) {
                if (p != null) out.add(p);
            }
        }
        return out;
    }

    private String loadActiveId(boolean image) {
        if (engine == null) return "";
        return safe(engine.activeId(image));
    }

    private static ServiceProfile findProfile(List<ServiceProfile> list, String id, boolean image) {
        if (TextUtils.isEmpty(id) || list == null) return null;
        for (ServiceProfile p : list) {
            if (p != null && p.image == image && id.equals(p.id)) return p;
        }
        return null;
    }

    private static int firstKind(boolean image) {
        int[] ks = ServiceProfile.kinds(image);
        return (ks != null && ks.length > 0) ? ks[0] : 0;
    }

    private static String displayName(ServiceProfile p) {
        if (p == null) return BUILTIN_SHORT;
        String n = safe(p.name).trim();
        if (!n.isEmpty()) return n;
        String m = safe(p.model).trim();
        if (!m.isEmpty()) return m;
        String l = safe(ServiceProfile.label(p.kind)).trim();
        return l.isEmpty() ? "未命名模型" : l;
    }

    private static String profileMeta(ServiceProfile p) {
        StringBuilder sb = new StringBuilder();
        String label = safe(ServiceProfile.label(p.kind)).trim();
        if (!label.isEmpty()) sb.append(label);
        String model = safe(p.model).trim();
        if (!model.isEmpty()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(model);
        }
        if (p.image) {
            String sz = safe(p.size).trim();
            if (!sz.isEmpty()) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(sz);
            }
        }
        return sb.toString();
    }

    private EditText editBox(String hint, int inputType) {
        EditText ed = new EditText(act);
        ed.setHint(hint);
        ed.setTextSize(13f);
        ed.setSingleLine(true);
        ed.setInputType(inputType);
        UiTheme.styleDarkInput(ed, act, 10f);
        pad(ed, 10, 7);
        return ed;
    }

    private EditText passwordBox(String hint) {
        EditText ed = new EditText(act);
        ed.setHint(hint);
        ed.setTextSize(13f);
        ed.setSingleLine(true);
        ed.setHorizontallyScrolling(true);
        ed.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        ed.setTransformationMethod(PasswordTransformationMethod.getInstance());
        ed.setSaveEnabled(false);
        ed.setSaveFromParentEnabled(false);
        ed.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        ed.setPrivateImeOptions("nm");
        UiTheme.styleDarkInput(ed, act, 10f);
        pad(ed, 10, 7);
        return ed;
    }

    private TextView errorBanner() {
        TextView tv = tv("", UiTheme.ERROR_TEXT, 11.5f, true);
        tv.setLineSpacing(dpf(2f), 1f);
        tv.setBackground(UiTheme.roundedStroke(UiTheme.ERROR_BG, UiTheme.ERROR_BORDER, dp(1), dpf(9)));
        pad(tv, 9, 7);
        tv.setVisibility(GONE);
        return tv;
    }

    private void showError(TextView errTv, String msg) {
        errTv.setText(TextUtils.isEmpty(msg) ? "操作失败" : msg);
        errTv.setVisibility(VISIBLE);
    }

    private void showErrorAndScroll(TextView errTv, String msg, final ScrollView sv) {
        showError(errTv, msg);
        if (sv != null) sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
    }

    private boolean isInvalidActivity() {
        return act == null || act.isFinishing() || act.isDestroyed();
    }

    private static void dismissQuiet(AlertDialog d) {
        if (d != null && d.isShowing()) d.dismiss();
    }

    private LinearLayout col() {
        LinearLayout l = new LinearLayout(act);
        l.setOrientation(VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(act);
        l.setOrientation(HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private TextView tv(String s, int c, float sp, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextColor(c);
        t.setTextSize(sp);
        t.setTypeface(bold ? BOLD : MED);
        return t;
    }

    private TextView oneLine(String s, int c, float sp, boolean bold) {
        TextView t = tv(s, c, sp, bold);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private TextView pill(String s, int c, Drawable bg, boolean bold, float sp) {
        TextView b = oneLine(s, c, sp, bold);
        b.setGravity(Gravity.CENTER);
        b.setBackground(bg);
        return b;
    }

    private void pad(View v, float hDp, float vDp) {
        v.setPadding(dp(hDp), dp(vDp), dp(hDp), dp(vDp));
    }

    private LayoutParams topLp(int topDp) {
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        return lp;
    }

    private static LayoutParams wLp(float w) {
        return new LayoutParams(0, LayoutParams.WRAP_CONTENT, w);
    }

    private int dp(float v) { return UiTheme.dp(act, v); }
    private float dpf(float v) { return UiTheme.dpf(act, v); }
    private static String str(EditText e) { return e.getText() != null ? e.getText().toString() : ""; }
    private static String safe(String s) { return s != null ? s : ""; }
}
