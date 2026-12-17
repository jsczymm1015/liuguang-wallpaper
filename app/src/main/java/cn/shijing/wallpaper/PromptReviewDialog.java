package cn.shijing.wallpaper;

import android.app.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.view.*;
import android.widget.*;

// This editor is deliberately separate from the saved direction used by scheduled jobs.
final class PromptReviewDialog {
    interface Submit {boolean send(String text);}
    private final Activity host;
    private int dp(int n){return UiTheme.dp(host,n);}
    private TextView label(String text,int color,float size){
        TextView v=new TextView(host);
        v.setText(text);v.setTextColor(color);v.setTextSize(size);
        v.setLineSpacing(dp(2),1);
        return v;
    }
    private LinearLayout.LayoutParams line(int top){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(top);return lp;
    }
    PromptReviewDialog(Activity host){this.host=host;}

    AlertDialog show(String source,String value,String model,boolean scheduled,
                     java.util.function.Consumer<String> remember,Runnable retry,Submit submit){
        LinearLayout body=new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(17),dp(16),dp(17),dp(16));
        body.setBackground(UiTheme.createGlassCard(host,19f,UiTheme.NEON_CYAN));
        TextView title=label(retry==null?"确认提示词":"扩写预览",UiTheme.TEXT_PRIMARY,18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        body.addView(title);
        TextView caption=label(source+"  ·  "+model,UiTheme.NEON_CYAN,12);
        caption.setMaxLines(2);
        body.addView(caption,line(5));

        EditText editor=new EditText(host);
        editor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        editor.setGravity(Gravity.TOP|Gravity.START);
        editor.setTextSize(14);editor.setMinLines(3);editor.setMaxLines(9);
        editor.setLineSpacing(dp(3),1);editor.setSaveEnabled(false);
        UiTheme.styleDarkInput(editor,host,12f);
        editor.setPadding(dp(12),dp(10),dp(12),dp(10));
        editor.setText(value);
        LinearLayout.LayoutParams box=line(12);box.weight=1f;
        body.addView(editor,box);
        String hint="可直接修改，仅用于本张。确认后"+(scheduled?"保存定时设置并":"保存设置并")+"生成 1 张，按图片计费。"
                +(scheduled?"定时仍按原始创作方向自动生成。":"");
        body.addView(label(hint,UiTheme.TEXT_SECONDARY,12),line(9));
        AlertDialog dialog=new AlertDialog.Builder(host,android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setView(body).create();
        if(retry!=null){
            TextView again=label("重新扩写 · 另计一次文本费用",UiTheme.NEON_CYAN,12);
            again.setGravity(Gravity.CENTER);again.setMinHeight(dp(38));
            again.setOnClickListener(v->{dialog.dismiss();retry.run();});
            body.addView(again,line(3));
        }
        LinearLayout row=new LinearLayout(host);
        TextView cancel=label("暂不生图",UiTheme.TEXT_PRIMARY,14);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(UiTheme.jellyGlass(host,13f,0x668DA8FF));
        cancel.setOnClickListener(v->dialog.dismiss());
        row.addView(cancel,new LinearLayout.LayoutParams(0,dp(44),1));
        TextView send=label("确认生图",UiTheme.TEXT_ON_JELLY,14);
        send.setGravity(Gravity.CENTER);send.setTypeface(Typeface.DEFAULT_BOLD);
        send.setBackground(UiTheme.jellyPrimary(host,13f));
        LinearLayout.LayoutParams sendLp=new LinearLayout.LayoutParams(0,dp(44),1.3f);
        sendLp.leftMargin=dp(9);
        row.addView(send,sendLp);
        body.addView(row,line(8));
        boolean[] sent={false};
        send.setOnClickListener(v->{
            if(sent[0])return;
            String text=editor.getText().toString().trim();
            if(text.isEmpty()||text.length()>16000){editor.setError("请输入 1–16000 字");return;}
            sent[0]=submit.send(text);
            dialog.dismiss();
        });
        dialog.setOnDismissListener(d->{if(!sent[0])remember.accept(editor.getText().toString());});
        dialog.show();
        Window window=dialog.getWindow();
        if(window!=null){
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
            window.setLayout(Math.min(dp(430),host.getResources().getDisplayMetrics().widthPixels-dp(32)),-2);
        }
        return dialog;
    }
}
