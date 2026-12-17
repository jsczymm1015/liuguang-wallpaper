package cn.shijing.wallpaper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

final class PromptPanel extends LinearLayout {

    private static final String[] MODES = {"固定", "主题轮换", "动态变量", "AI 创作"};
    private static final float[] MODE_W = {0.78f, 1.08f, 1.08f, 1.06f};
    private static final String[] ORDERS = {"随机", "顺序", "加权随机"};
    private static final int[] TICKS = {0, 25, 50, 75, 100};
    private static final String[] TICK_TEXT = {"0原文", "25细节", "50场景", "75自由", "100偏好"};
    private static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface BOLD = Typeface.create("sans-serif-medium", Typeface.BOLD);

    private final Activity act;
    private final Engine engine;
    private final EditText promptEdit;
    private final Runnable dirty;
    private final ArrayList<Creative.Entry> entries = new ArrayList<>();
    private final TextView[] modeTabs = new TextView[4], orderChips = new TextView[3], tickViews = new TextView[5];

    private int mode, order;
    private boolean binding;
    private LinearLayout fixedBar, detailBox, libPane, varPane, aiPane, entryList;
    private TextView previewBtn, queueTv, weightHintTv, libCountTv, aiIntroTv, strengthTv, aiCostNote;
    private UiTheme.ToggleSwitchView uniqueSw, expandSw;
    private EditText tplEdit, varsEdit, modelEdit;
    private TextView modelTitle;
    void refreshService() {
        ServiceProfile text = engine.active(false);
        modelTitle.setText(text==null?"文本模型 ID":"扩写 · "+text.name+" · "+text.model+"（在设置中切换）");
        modelEdit.setVisibility(text==null?VISIBLE:GONE);
    }
    private SeekBar strengthBar;
    private AlertDialog activeDlg, confirmDlg;

    PromptPanel(Activity activity, Engine engine, EditText promptEdit, Runnable dirty) {
        super(activity);
        this.act = activity;
        this.engine = engine;
        this.promptEdit = promptEdit;
        this.dirty = dirty;
        setOrientation(VERTICAL);
        buildUi();
        if (promptEdit != null) addView(promptEdit, 1, topLp(8));
        bind(new Creative.Config());
    }

    void bind(Creative.Config saved) {
        binding = true;
        try {
            Creative.Config def = new Creative.Config(), src = saved != null ? saved : def;
            mode = clamp(src.mode, 0, 3);
            order = clamp(src.order, 0, 2);
            uniqueSw.setChecked(src.unique, false);
            expandSw.setChecked(src.expandLibrary, false);
            strengthBar.setProgress(clamp(src.strength, 0, 100));
            tplEdit.setText(safe(src.template));
            varsEdit.setText(src.variables != null ? src.variables : safe(def.variables));
            modelEdit.setText(src.textModel != null ? src.textModel : safe(def.textModel));
            entries.clear();
            if (src.entries != null) {
                for (Creative.Entry e : src.entries) {
                    if (e != null) entries.add(new Creative.Entry(safe(e.name), safe(e.text), clamp(e.weight, 1, 100)));
                }
            }
            refreshModeUi();
            refreshOrderUi();
            refreshEntriesUi();
            refreshStrengthUi(strengthBar.getProgress());
        } finally {
            binding = false;
        }
    }

    int modeIndex() { return mode; }
    boolean reviewEnabled() { return mode == 3 || (mode == 1 && expandSw.isChecked()); }
    boolean expansionEnabled() { return reviewEnabled() && strengthBar.getProgress() > 0; }

    void refreshQueue() {
        if (queueTv == null || mode != 1) return;
        String q = engine != null ? engine.upcoming(config()) : null;
        if (TextUtils.isEmpty(q)) {
            queueTv.setText(entries.isEmpty() ? "请先添加主题条目" : "暂无待轮换队列");
            queueTv.setTextColor(UiTheme.TEXT_MUTED);
        } else {
            queueTv.setText(q);
            queueTv.setTextColor(UiTheme.TEXT_PRIMARY);
        }
    }

    Creative.Config config() {
        Creative.Config c = new Creative.Config();
        c.mode = mode;
        c.order = order;
        c.unique = uniqueSw.isChecked();
        c.expandLibrary = expandSw.isChecked();
        c.strength = strengthBar.getProgress();
        c.template = str(tplEdit);
        c.variables = str(varsEdit);
        c.textModel = str(modelEdit).trim();
        if (engine.active(false)!=null && !c.textModel.matches("[A-Za-z0-9][A-Za-z0-9_.:-]{0,127}")) c.textModel = Creative.MODEL;
        c.entries = new ArrayList<>(entries.size());
        for (Creative.Entry e : entries) c.entries.add(new Creative.Entry(e.name, e.text, clamp(e.weight, 1, 100)));
        return c;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        dismissQuiet(confirmDlg);
        dismissQuiet(activeDlg);
        confirmDlg = activeDlg = null;
    }

    private void buildUi() {
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { notifyDirty(); }
        };

        LinearLayout rail = row();
        rail.setBackground(UiTheme.roundedStroke(UiTheme.BG_INPUT, UiTheme.BORDER_GLASS, dp(1), dpf(13)));
        pad(rail, 3, 3);
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView tab = pill(MODES[i], UiTheme.TEXT_SECONDARY, null, false, 11.5f);
            pad(tab, 2, 6);
            tab.setOnClickListener(v -> { if (mode != idx) { mode = idx; refreshModeUi(); if (mode == 1) refreshQueue(); notifyDirty(); } });
            modeTabs[i] = tab;
            LayoutParams lp = wLp(MODE_W[i]);
            if (i > 0) lp.leftMargin = dp(2);
            rail.addView(tab, lp);
        }
        addView(rail, topLp(8));

        fixedBar = row();
        fixedBar.addView(tv("每次使用相同的提示词", UiTheme.TEXT_MUTED, 11.5f, false), wLp(1f));
        fixedBar.addView(chipBtn("最近创作", UiTheme.NEON_CYAN, UiTheme.jellyGlass(act, 999f, 0x702DF2FF), v -> showHistoryDialog()));
        addView(fixedBar, topLp(6));

        detailBox = col();
        detailBox.setBackground(UiTheme.roundedStroke(UiTheme.BG_SOFT, UiTheme.BORDER_DIVIDER, dp(1), dpf(13)));
        detailBox.setPadding(dp(10), dp(9), dp(10), dp(10));
        addView(detailBox, topLp(8));

        buildLibPane();
        buildVarPane(watcher);
        buildAiPane(watcher);

        LinearLayout actions = row();
        previewBtn = pill("免费预览", UiTheme.TEXT_ON_JELLY, UiTheme.jellyCyan(act, 11f), true, 12.5f);
        previewBtn.setOnClickListener(v -> showPreviewDialog());
        LayoutParams pLp = new LayoutParams(0, dp(34), 1f);
        pLp.rightMargin = dp(8);
        actions.addView(previewBtn, pLp);

        TextView histBtn = pill("最近创作", UiTheme.TEXT_PRIMARY, UiTheme.jellyGlass(act, 11f, 0x708DA8FF), false, 12.5f);
        histBtn.setOnClickListener(v -> showHistoryDialog());
        actions.addView(histBtn, new LayoutParams(0, dp(34), 1f));
        detailBox.addView(actions, topLp(10));
    }

    private void buildLibPane() {
        libPane = col();
        TextView intro = tv("每次生图换一个主题，手动和定时都生效。点主题编辑，改好后点「保存」。", UiTheme.TEXT_MUTED, 11.5f, false);
        intro.setLineSpacing(dpf(2f), 1f);
        libPane.addView(intro);

        LinearLayout qBox = row();
        qBox.setBackground(UiTheme.roundedStroke(UiTheme.CYAN_SOFT, UiTheme.BORDER_STRONG, dp(1), dpf(10)));
        pad(qBox, 9, 6);
        TextView qTag = tv("接下来", UiTheme.NEON_CYAN, 11f, true);
        LayoutParams qTagLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        qTagLp.rightMargin = dp(7);
        qBox.addView(qTag, qTagLp);
        queueTv = tv("", UiTheme.TEXT_PRIMARY, 12f, true);
        queueTv.setMaxLines(2);
        queueTv.setEllipsize(TextUtils.TruncateAt.END);
        queueTv.setLineSpacing(dpf(1.5f), 1f);
        qBox.addView(queueTv, wLp(1f));
        qBox.setOnClickListener(v -> showPreviewDialog());
        qBox.addView(tv("查看 ›", UiTheme.NEON_CYAN, 11f, true));
        libPane.addView(qBox, topLp(7));

        UiTheme.FlowLayout flow = new UiTheme.FlowLayout(act, dp(6), dp(6));
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView chip = pill(ORDERS[i], UiTheme.TEXT_SECONDARY, null, false, 12f);
            pad(chip, 11, 5);
            chip.setOnClickListener(v -> { if (order != idx) { order = idx; refreshOrderUi(); refreshEntriesUi(); notifyDirty(); } });
            orderChips[i] = chip;
            flow.addView(chip);
        }
        libPane.addView(flow, topLp(7));

        LinearLayout uRow = row();
        uRow.addView(tv("一轮内不重复", UiTheme.TEXT_SECONDARY, 12.5f, true), wLp(1f));
        uniqueSw = new UiTheme.ToggleSwitchView(act);
        uniqueSw.setOnCheckedChangeListener(c -> { refreshOrderUi(); refreshQueue(); notifyDirty(); });
        uRow.addView(uniqueSw);
        libPane.addView(uRow, topLp(7));

        weightHintTv = tv("", UiTheme.TEXT_MUTED, 11f, false);
        weightHintTv.setLineSpacing(dpf(2f), 1f);
        libPane.addView(weightHintTv, topLp(4));

        LinearLayout head = row();
        libCountTv = tv("主题列表 0", UiTheme.TEXT_PRIMARY, 12.5f, true);
        head.addView(libCountTv, wLp(1f));
        TextView addFromPromptBtn = chipBtn("导入主提示词", UiTheme.NEON_CYAN, UiTheme.jellyGlass(act, 999f, 0x802DF2FF),
                v -> showEntryDialog(-1, promptEdit != null ? str(promptEdit).trim() : ""));
        pad(addFromPromptBtn, 9, 4);
        LayoutParams afLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        afLp.rightMargin = dp(6);
        head.addView(addFromPromptBtn, afLp);
        TextView addBtn = chipBtn("新增主题", UiTheme.TEXT_ON_JELLY, UiTheme.jellyPink(act, 999f), v -> showEntryDialog(-1, null));
        pad(addBtn, 9, 4);
        head.addView(addBtn);
        libPane.addView(head, topLp(8));

        entryList = col();
        libPane.addView(entryList, topLp(6));

        View sep = new View(act);
        sep.setBackground(UiTheme.createNeonHairlineDrawable());
        LayoutParams sepLp = topLp(10);
        sepLp.height = dp(1);
        libPane.addView(sep, sepLp);

        LinearLayout expRow = row();
        expRow.addView(tv("每个主题都用 AI 扩写", UiTheme.TEXT_SECONDARY, 12.5f, true), wLp(1f));
        expandSw = new UiTheme.ToggleSwitchView(act);
        expandSw.setOnCheckedChangeListener(c -> { refreshModeUi(); refreshQueue(); notifyDirty(); });
        expRow.addView(expandSw);
        libPane.addView(expRow, topLp(8));

        detailBox.addView(libPane);
    }

    private void buildVarPane(TextWatcher watcher) {
        varPane = col();
        varPane.addView(tv("每次按模板组合，优先避开最近用过的选项。", UiTheme.TEXT_MUTED, 11.5f, false));
        LinearLayout head = row();
        head.addView(tv("动态模板", UiTheme.TEXT_SECONDARY, 12.5f, true), wLp(1f));
        head.addView(chipBtn("插入变量", UiTheme.NEON_CYAN, UiTheme.jellyGlass(act, 999f, 0x802DF2FF), v -> showInsertVarDialog()));
        varPane.addView(head, topLp(7));

        tplEdit = editBox("输入独立模板，例如 {风格}，{场景}，{光线}", 2, 4, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        tplEdit.addTextChangedListener(watcher);
        varPane.addView(tplEdit, topLp(6));

        varPane.addView(tv("变量表 每行 名称=选项1|选项2|选项3", UiTheme.TEXT_SECONDARY, 12f, true), topLp(8));
        varsEdit = editBox("风格=赛博霓虹|水彩动漫|胶片质感", 3, 5, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        varsEdit.addTextChangedListener(watcher);
        varPane.addView(varsEdit, topLp(5));
        detailBox.addView(varPane);
    }

    private void buildAiPane(TextWatcher watcher) {
        aiPane = col();
        aiIntroTv = tv("", UiTheme.TEXT_MUTED, 11.5f, false);
        aiIntroTv.setLineSpacing(dpf(2f), 1f);
        aiPane.addView(aiIntroTv);
        LinearLayout head = row();
        head.addView(tv("变化程度", UiTheme.TEXT_SECONDARY, 12.5f, true), wLp(1f));
        strengthTv = tv("", UiTheme.NEON_CYAN, 12f, true);
        head.addView(strengthTv);
        aiPane.addView(head, topLp(8));

        strengthBar = new SeekBar(act);
        strengthBar.setMax(100);
        strengthBar.setSplitTrack(false);
        strengthBar.setProgressTintList(ColorStateList.valueOf(UiTheme.NEON_CYAN));
        strengthBar.setProgressBackgroundTintList(ColorStateList.valueOf(UiTheme.BORDER_GLASS));
        strengthBar.setThumbTintList(ColorStateList.valueOf(UiTheme.NEON_PINK));
        strengthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean u) { refreshStrengthUi(p); if (u) notifyDirty(); }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        });
        aiPane.addView(strengthBar, topLp(4));

        LinearLayout ticks = row();
        for (int i = 0; i < 5; i++) {
            final int val = TICKS[i];
            TextView t = pill(TICK_TEXT[i], UiTheme.TEXT_MUTED, null, false, 10.5f);
            pad(t, 0, 2);
            t.setOnClickListener(v -> { if (strengthBar.getProgress() != val) { strengthBar.setProgress(val); notifyDirty(); } });
            tickViews[i] = t;
            ticks.addView(t, wLp(1f));
        }
        aiPane.addView(ticks, topLp(2));

        aiCostNote = tv("高于 0% 时，预览扩写、重新扩写和定时扩写均按文本计费。会发送创作方向和最多 10 条近期提示词的开头，不上传图片。",
                UiTheme.WARN_TEXT, 11.5f, false);
        aiCostNote.setLineSpacing(dpf(2.5f), 1f);
        pad(aiCostNote, 9, 7);
        aiPane.addView(aiCostNote, topLp(8));

        modelTitle = tv("文本模型 ID", UiTheme.TEXT_SECONDARY, 12f, true);
        aiPane.addView(modelTitle, topLp(8));
        modelEdit = editBox("输入文本模型 ID", 1, 1, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        modelEdit.addTextChangedListener(watcher);
        aiPane.addView(modelEdit, topLp(5));
        detailBox.addView(aiPane);
    }

    private void refreshModeUi() {
        for (int i = 0; i < 4; i++) {
            boolean sel = i == mode;
            modeTabs[i].setSelected(sel);
            modeTabs[i].setTextColor(sel ? UiTheme.TEXT_ON_JELLY : UiTheme.TEXT_SECONDARY);
            modeTabs[i].setTypeface(sel ? BOLD : MED);
            modeTabs[i].setBackground(sel ? UiTheme.jellyPrimary(act, 10f) : null);
        }
        boolean showAi = mode == 3 || (mode == 1 && expandSw.isChecked());
        fixedBar.setVisibility(mode == 0 ? VISIBLE : GONE);
        detailBox.setVisibility(mode == 0 ? GONE : VISIBLE);
        libPane.setVisibility(mode == 1 ? VISIBLE : GONE);
        varPane.setVisibility(mode == 2 ? VISIBLE : GONE);
        aiPane.setVisibility(showAi ? VISIBLE : GONE);
        LayoutParams aiLp = (LayoutParams) aiPane.getLayoutParams();
        if (aiLp != null) {
            int topM = (mode == 1 && showAi) ? dp(8) : 0;
            if (aiLp.topMargin != topM) {
                aiLp.topMargin = topM;
                aiPane.setLayoutParams(aiLp);
            }
        }
        if (aiIntroTv != null) {
            aiIntroTv.setText(mode == 1
                    ? "手动时先预览并编辑下一个主题的扩写。定时任务会自动扩写并生图。"
                    : "手动时先预览，编辑后再确认生图。定时任务按已保存的方向自动生成。");
        }
        previewBtn.setVisibility((mode == 1 || mode == 2) ? VISIBLE : GONE);
        previewBtn.setText(mode == 1 ? "查看下一条" : "免费预览");
    }

    private void refreshOrderUi() {
        ((View) uniqueSw.getParent()).setVisibility(order == 1 ? GONE : VISIBLE);
        if (weightHintTv != null) {
            weightHintTv.setVisibility(order == 2 ? VISIBLE : GONE);
            if (order == 2) {
                weightHintTv.setText(uniqueSw.isChecked()
                        ? "每轮每个主题只用一次，权重越高越可能先出现。"
                        : "权重越高，出现越频繁。允许连续抽到同一主题。");
            }
        }
        for (int i = 0; i < 3; i++) {
            boolean sel = i == order;
            orderChips[i].setSelected(sel);
            orderChips[i].setTextColor(sel ? UiTheme.TEXT_ON_JELLY : UiTheme.TEXT_SECONDARY);
            orderChips[i].setTypeface(sel ? BOLD : MED);
            orderChips[i].setBackground(sel ? UiTheme.jellyCyan(act, 999f) : UiTheme.jellyGlass(act, 999f, 0x558DA8FF));
        }
    }

    private void refreshEntriesUi() {
        libCountTv.setText("主题列表 " + entries.size());
        refreshQueue();
        entryList.removeAllViews();
        if (entries.isEmpty()) {
            TextView emp = tv("暂无主题，点击上方按钮添加提示词", UiTheme.TEXT_MUTED, 12f, false);
            emp.setGravity(Gravity.CENTER);
            pad(emp, 8, 10);
            emp.setBackground(UiTheme.roundedStroke(UiTheme.BG_INPUT, UiTheme.BORDER_DIVIDER, dp(1), dpf(10)));
            entryList.addView(emp, topLp(0));
            return;
        }
        boolean wt = order == 2;
        boolean seq = order == 1 && entries.size() > 1;
        for (int i = 0; i < entries.size(); i++) {
            final int idx = i;
            Creative.Entry e = entries.get(i);
            LinearLayout item = row(), body = col(), top = row();
            item.setBackground(UiTheme.rippleStroke(UiTheme.BG_INPUT, UiTheme.BORDER_DIVIDER, dp(1), UiTheme.CYAN_RIPPLE, dpf(10)));
            item.setPadding(dp(10), dp(7), dp(6), dp(7));
            item.setOnClickListener(v -> showEntryDialog(idx, null));

            top.addView(oneLine(TextUtils.isEmpty(e.name) ? ("主题 " + (idx + 1)) : e.name, UiTheme.TEXT_PRIMARY, 12.5f, true), wLp(1f));
            if (wt) {
                TextView wTv = tv("权重 " + clamp(e.weight, 1, 100), UiTheme.NEON_CYAN, 10.5f, true);
                pad(wTv, 6, 1);
                wTv.setBackground(UiTheme.rounded(UiTheme.CYAN_SOFT, dpf(999)));
                LayoutParams wLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                wLp.leftMargin = dp(6);
                top.addView(wTv, wLp);
            }
            body.addView(top);
            body.addView(oneLine(safe(e.text), UiTheme.TEXT_SECONDARY, 11.5f, false), topLp(2));
            item.addView(body, wLp(1f));

            if (seq) {
                LayoutParams mLp = new LayoutParams(dp(34), dp(36));
                mLp.leftMargin = dp(4);
                item.addView(moveBtn("↑", idx > 0, "上移" + safe(e.name), v -> moveEntry(idx, idx - 1)), mLp);
                LayoutParams dLp = new LayoutParams(dp(34), dp(36));
                dLp.leftMargin = dp(4);
                item.addView(moveBtn("↓", idx < entries.size() - 1, "下移" + safe(e.name), v -> moveEntry(idx, idx + 1)), dLp);
            }

            ImageView del = new ImageView(act);
            del.setContentDescription("删除" + safe(e.name));
            del.setImageDrawable(new UiTheme.IconDrawable(UiTheme.ICON_CLOSE, UiTheme.ERROR_TEXT, dp(14)));
            pad(del, 7, 8);
            del.setOnClickListener(v -> showConfirm("删除主题", "确定删除该主题条目？", "删除", () -> {
                if (idx >= 0 && idx < entries.size()) { entries.remove(idx); refreshEntriesUi(); notifyDirty(); }
            }));
            item.addView(del);
            entryList.addView(item, topLp(i == 0 ? 0 : 6));
        }
    }

    private void moveEntry(int from, int to) {
        if (from < 0 || to < 0 || from >= entries.size() || to >= entries.size() || from == to) return;
        Creative.Entry cur = entries.remove(from);
        entries.add(to, cur);
        refreshEntriesUi();
        notifyDirty();
    }

    private TextView moveBtn(String sym, boolean enabled, String desc, OnClickListener click) {
        TextView b = pill(sym, enabled ? UiTheme.NEON_CYAN : 0x448B99C2,
                enabled ? UiTheme.rippleStroke(UiTheme.BG_SOFT, UiTheme.BORDER_GLASS, dp(1), UiTheme.CYAN_RIPPLE, dpf(7))
                        : UiTheme.roundedStroke(0x40181C3E, 0x228DA8FF, dp(1), dpf(7)),
                true, 12f);
        b.setContentDescription(desc);
        b.setEnabled(enabled);
        if (enabled) b.setOnClickListener(click);
        return b;
    }

    private void refreshStrengthUi(int p) {
        int tk = p == 0 ? 0 : (p <= 25 ? 1 : (p <= 50 ? 2 : (p <= 75 ? 3 : 4)));
        String[] tags = {"0% 原文", p + "% 细节", p + "% 场景", p + "% 自由", p + "% 核心偏好"};
        strengthTv.setText(tags[tk]);
        strengthTv.setTextColor(p == 0 ? UiTheme.SUCCESS_TEXT : UiTheme.NEON_CYAN);
        for (int i = 0; i < 5; i++) {
            tickViews[i].setTextColor(i == tk ? UiTheme.NEON_CYAN : UiTheme.TEXT_MUTED);
            tickViews[i].setTypeface(i == tk ? BOLD : MED);
        }
        aiCostNote.setTextColor(p == 0 ? UiTheme.TEXT_SECONDARY : UiTheme.WARN_TEXT);
        aiCostNote.setBackground(UiTheme.roundedStroke(
                p == 0 ? UiTheme.BG_INPUT : UiTheme.WARN_BG,
                p == 0 ? UiTheme.BORDER_DIVIDER : UiTheme.WARN_BORDER, dp(1), dpf(9)));
    }

    private void showEntryDialog(final int editIdx, final String prefillText) {
        Creative.Entry orig = editIdx >= 0 && editIdx < entries.size() ? entries.get(editIdx) : null;
        final boolean showWeight = order == 2;
        LinearLayout form = col();
        form.addView(tv("主题名称", UiTheme.TEXT_SECONDARY, 12f, true));
        EditText nameEd = editBox("输入主题名称，最多 80 字", 1, 1, InputType.TYPE_CLASS_TEXT);
        if (orig != null) nameEd.setText(safe(orig.name));
        form.addView(nameEd, topLp(5));

        final EditText wtEd;
        if (showWeight) {
            form.addView(tv("权重 1-100", UiTheme.TEXT_SECONDARY, 12f, true), topLp(8));
            wtEd = editBox("1-100", 1, 1, InputType.TYPE_CLASS_NUMBER);
            wtEd.setText(String.valueOf(orig != null ? clamp(orig.weight, 1, 100) : 1));
            form.addView(wtEd, topLp(5));
        } else {
            wtEd = null;
        }

        form.addView(tv("提示词内容", UiTheme.TEXT_SECONDARY, 12f, true), topLp(8));
        EditText txtEd = editBox("输入该主题的完整提示词", 3, 6, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        if (orig != null) txtEd.setText(safe(orig.text));
        else if (prefillText != null) txtEd.setText(prefillText);
        form.addView(txtEd, topLp(5));

        TextView errTv = tv("", UiTheme.ERROR_TEXT, 11.5f, true);
        errTv.setVisibility(GONE);
        form.addView(errTv, topLp(5));

        String title = orig != null ? "编辑主题" : (prefillText != null ? "导入主提示词" : "新增主题");
        String note = orig == null && prefillText != null
                ? (prefillText.isEmpty() ? "主输入框当前为空，可直接填写后确认添加，不会清空主输入框。"
                        : "已预填主输入框内容，请填写主题名称并确认添加，不会清空主输入框。")
                : null;

        showDialog(title, note, form, UiTheme.NEON_CYAN, false, "取消", null, "完成", d -> {
            String content = str(txtEd).trim();
            if (content.isEmpty()) { errTv.setText("请输入提示词内容"); errTv.setVisibility(VISIBLE); return; }
            String name = str(nameEd).trim();
            if (name.isEmpty() || name.length() > 80) { nameEd.setError("名称请填 1–80 字"); nameEd.requestFocus(); return; }
            if (content.length() > 16000) { txtEd.setError("每条最多 16000 字"); txtEd.requestFocus(); return; }
            if (orig == null && entries.size() >= 100) { errTv.setText("最多 100 条"); errTv.setVisibility(VISIBLE); return; }
            for (Creative.Entry e : entries) {
                if (e != orig && content.equals(e.text)) { txtEd.setError("这条提示词已在库中"); txtEd.requestFocus(); return; }
            }
            int weight = orig != null ? clamp(orig.weight, 1, 100) : 1;
            if (showWeight) {
                weight = 0;
                try { weight = Integer.parseInt(str(wtEd).trim()); } catch (NumberFormatException ignored) {}
                if (weight < 1 || weight > 100) { wtEd.setError("权重请填 1–100"); wtEd.requestFocus(); return; }
            }
            Creative.Entry next = new Creative.Entry(name, content, weight);
            if (orig == null) entries.add(next); else entries.set(editIdx, next);
            refreshEntriesUi();
            notifyDirty();
            d.dismiss();
        });
        if (orig == null && !TextUtils.isEmpty(prefillText)) nameEd.requestFocus();
    }

    private void showInsertVarDialog() {
        List<String> names = parseVarNames(str(varsEdit));
        LinearLayout body = col();
        if (names.isEmpty()) {
            body.addView(tv("暂未解析到变量，请先在变量表按 名称=选项1|选项2 填写", UiTheme.TEXT_MUTED, 12.5f, false));
            showDialog("插入变量", null, body, UiTheme.NEON_CYAN, false, null, null, "关闭", AlertDialog::dismiss);
            return;
        }
        UiTheme.FlowLayout flow = new UiTheme.FlowLayout(act, dp(7), dp(7));
        AlertDialog[] holder = new AlertDialog[1];
        for (String name : names) {
            TextView chip = pill("{" + name + "}", UiTheme.TEXT_PRIMARY, UiTheme.jellyGlass(act, 999f, 0x802DF2FF), true, 12.5f);
            pad(chip, 11, 6);
            chip.setOnClickListener(v -> { insertToken("{" + name + "}"); dismissQuiet(holder[0]); });
            flow.addView(chip);
        }
        body.addView(flow);
        holder[0] = showDialog("插入变量", "点击变量名插入到模板当前光标处", body, UiTheme.NEON_CYAN, false, null, null, "关闭", AlertDialog::dismiss);
    }

    private void showPreviewDialog() {
        TextView out = selectableBox(runPreview());
        if (mode == 1) {
            showDialog("下一条提示词", "这里显示下一个主题的原文。查看免费，不会推进轮换。",
                    out, UiTheme.NEON_CYAN, false, null, null, "关闭", AlertDialog::dismiss);
            return;
        }
        showDialog("提示词预览", "随机示意，实际生成时会重新抽取。预览不调用 API。", out, UiTheme.NEON_CYAN, false,
                "再抽一次", d -> out.setText(runPreview()), "关闭", AlertDialog::dismiss);
    }

    private void showHistoryDialog() {
        TextView out = selectableBox(loadHistory());
        showDialog("最近创作",
                "显示最近 10 条创作。相似时仅标记，不自动重试。再次生图会另行计费。",
                out, UiTheme.NEON_VIOLET, false,
                "清空历史", d -> showConfirm("清空最近创作", "清除最近的提示词和图片相似度记录？已保存的图片和词库将保留。", "清空", () -> {
                    if (engine != null) engine.clearCreationHistory();
                    out.setText(loadHistory());
                }),
                "关闭", AlertDialog::dismiss);
    }

    private void showConfirm(String title, String msg, String okText, Runnable onOk) {
        TextView m = tv(msg, UiTheme.TEXT_SECONDARY, 13f, false);
        m.setLineSpacing(dpf(3f), 1f);
        showDialog(title, null, m, UiTheme.NEON_PINK, true, "取消", null, okText, d -> { d.dismiss(); if (onOk != null) onOk.run(); });
    }

    private interface Act { void run(AlertDialog d); }

    private AlertDialog showDialog(String title, String note, View content, int glow, boolean isConfirm,
                                   String lTxt, Act lAct, String rTxt, Act rAct) {
        if (act == null || act.isFinishing() || act.isDestroyed()) return null;
        dismissQuiet(isConfirm ? confirmDlg : activeDlg);
        LinearLayout panel = col();
        panel.setBackground(UiTheme.createGlassCard(act, 18f, glow));
        pad(panel, 16, 15);
        panel.addView(tv(title, UiTheme.TEXT_PRIMARY, 16f, true));
        if (!TextUtils.isEmpty(note)) {
            TextView n = tv(note, UiTheme.TEXT_MUTED, 11.5f, false);
            n.setLineSpacing(dpf(2.5f), 1f);
            panel.addView(n, topLp(5));
        }

        int maxH = Math.round(act.getResources().getDisplayMetrics().heightPixels * 0.52f);
        ScrollView sv = new ScrollView(act) {
            @Override protected void onMeasure(int w, int h) {
                int cap = MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED ? maxH : Math.min(maxH, MeasureSpec.getSize(h));
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
            }
        };
        sv.addView(content, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LayoutParams scrollLp = topLp(10);
        scrollLp.weight = 1f;
        panel.addView(sv, scrollLp);

        LinearLayout btns = row();
        AlertDialog dlg = new AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert).setView(panel).create();
        if (lTxt != null) {
            boolean danger = "清空历史".equals(lTxt);
            TextView lb = pill(lTxt, danger ? UiTheme.ERROR_TEXT : UiTheme.TEXT_PRIMARY,
                    danger ? UiTheme.jellyDanger(act, 12f) : UiTheme.jellyGlass(act, 12f, 0x668DA8FF), danger, 13.5f);
            lb.setOnClickListener(v -> { if (lAct != null) lAct.run(dlg); else dlg.dismiss(); });
            LayoutParams lp = new LayoutParams(0, dp(40), 1f);
            lp.rightMargin = dp(8);
            btns.addView(lb, lp);
        }
        TextView rb = pill(rTxt, UiTheme.TEXT_ON_JELLY, isConfirm ? UiTheme.jellyPink(act, 12f) : UiTheme.jellyCyan(act, 12f), true, 13.5f);
        rb.setOnClickListener(v -> { if (rAct != null) rAct.run(dlg); else dlg.dismiss(); });
        btns.addView(rb, new LayoutParams(0, dp(40), 1f));
        panel.addView(btns, topLp(13));

        dlg.show();
        Window w = dlg.getWindow();
        if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        if (isConfirm) confirmDlg = dlg; else activeDlg = dlg;
        return dlg;
    }

    private EditText editBox(String hint, int minL, int maxL, int type) {
        EditText ed = new EditText(act);
        ed.setHint(hint);
        ed.setTextSize(13f);
        ed.setInputType(type);
        if (maxL == 1) ed.setSingleLine(true);
        else { ed.setGravity(Gravity.TOP | Gravity.START); ed.setMinLines(minL); ed.setMaxLines(maxL); ed.setLineSpacing(dpf(2.5f), 1f); }
        UiTheme.styleDarkInput(ed, act, 10f);
        pad(ed, 10, maxL == 1 ? 7 : 8);
        return ed;
    }

    private TextView selectableBox(String content) {
        TextView box = tv(content, UiTheme.TEXT_PRIMARY, 12.5f, false);
        box.setTextIsSelectable(true);
        box.setLineSpacing(dpf(3f), 1f);
        box.setBackground(UiTheme.roundedStroke(UiTheme.BG_INPUT, UiTheme.BORDER_DIVIDER, dp(1), dpf(11)));
        pad(box, 11, 10);
        return box;
    }

    private void insertToken(String token) {
        Editable ed = tplEdit.getText();
        int s = tplEdit.getSelectionStart(), e = tplEdit.getSelectionEnd();
        if (s < 0 || e < 0) s = e = ed.length();
        ed.replace(Math.min(s, e), Math.max(s, e), token);
    }

    private String runPreview() {
        String r = engine != null ? engine.preview(config()) : null;
        return TextUtils.isEmpty(r) ? "暂无预览内容" : r;
    }

    private String loadHistory() {
        String h = engine != null ? engine.creationHistory() : null;
        return TextUtils.isEmpty(h) ? "暂无近期创作记录" : h;
    }

    private static List<String> parseVarNames(String raw) {
        List<String> list = new ArrayList<>();
        for (String line : safe(raw).split("\\r?\\n")) {
            int eq = line.indexOf('=');
            if (eq > 0) { String n = line.substring(0, eq).trim(); if (!n.isEmpty() && !list.contains(n)) list.add(n); }
        }
        return list;
    }

    private TextView chipBtn(String s, int color, Drawable bg, OnClickListener click) {
        TextView b = pill(s, color, bg, true, 11.5f);
        pad(b, 10, 4);
        b.setOnClickListener(click);
        return b;
    }

    private void notifyDirty() { if (!binding && dirty != null) dirty.run(); }
    private static void dismissQuiet(AlertDialog d) { if (d != null && d.isShowing()) d.dismiss(); }
    private LinearLayout col() { LinearLayout l = new LinearLayout(act); l.setOrientation(VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(act); l.setOrientation(HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private TextView tv(String s, int c, float sp, boolean bold) { TextView t = new TextView(act); t.setText(s); t.setTextColor(c); t.setTextSize(sp); t.setTypeface(bold ? BOLD : MED); return t; }
    private TextView oneLine(String s, int c, float sp, boolean bold) { TextView t = tv(s, c, sp, bold); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); return t; }
    private TextView pill(String s, int c, Drawable bg, boolean bold, float sp) { TextView b = oneLine(s, c, sp, bold); b.setGravity(Gravity.CENTER); b.setBackground(bg); return b; }
    private void pad(View v, float hDp, float vDp) { v.setPadding(dp(hDp), dp(vDp), dp(hDp), dp(vDp)); }
    private LayoutParams topLp(int topDp) { LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT); lp.topMargin = dp(topDp); return lp; }
    private static LayoutParams wLp(float w) { return new LayoutParams(0, LayoutParams.WRAP_CONTENT, w); }
    private int dp(float v) { return UiTheme.dp(act, v); }
    private float dpf(float v) { return UiTheme.dpf(act, v); }
    private static String str(EditText e) { return e.getText() != null ? e.getText().toString() : ""; }
    private static String safe(String s) { return s != null ? s : ""; }
    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(v, hi)); }
}
