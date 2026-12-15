package com.example.taxbuddy;

import android.content.*;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

final class Shell {
    static final String[] LABELS = {"Home","History","Calculate Tax","Tax Guide","Profile"};
    static final Class<?>[] PAGES = {HomeActivity.class, HistoryActivity.class, CalculateActivity.class, GuideActivity.class, ProfileActivity.class};
    static final int[] ICONS = {R.drawable.ic_home_nav,R.drawable.ic_history,R.drawable.ic_calculator,R.drawable.ic_book_nav,R.drawable.ic_profile};
    static int dp(Context c, float size) { return Math.round(size * c.getResources().getDisplayMetrics().density); }
    static boolean light(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES;
    }
    static boolean motion(Context c) {
        return android.provider.Settings.Global.getFloat(c.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1) > 0;
    }
    static GradientDrawable surface(Context c, int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(c.getColor(color)); shape.setCornerRadius(dp(c,radius)); return shape;
    }
    static Button action(Context c, String label, Runnable click) {
        Button button = new Button(c);
        button.setAllCaps(false); button.setText(label); button.setOnClickListener(v -> click.run());
        return button;
    }
    static void attach(AppCompatActivity activity, int active) {
        FrameLayout content = activity.findViewById(android.R.id.content);
        View page = content.getChildAt(0);
        content.removeView(page);
        LinearLayout shell = new LinearLayout(activity);
        shell.setOrientation(LinearLayout.VERTICAL); shell.setBackgroundColor(activity.getColor(R.color.tb_bg_bottom));
        content.addView(shell);
        FrameLayout viewport = new FrameLayout(activity);
        shell.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
        int pageWidth=Math.min(activity.getResources().getDisplayMetrics().widthPixels,dp(activity,840));
        viewport.addView(page,new FrameLayout.LayoutParams(pageWidth,-1,Gravity.CENTER_HORIZONTAL));
        FrameLayout dock = new FrameLayout(activity);
        shell.addView(dock,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout bar = new LinearLayout(activity);
        bar.setGravity(Gravity.CENTER); bar.setBackground(surface(activity,R.color.tb_card,24));
        bar.setElevation(dp(activity,4)); bar.setClipChildren(false); dock.setClipChildren(false);
        int width = Math.min(activity.getResources().getDisplayMetrics().widthPixels-dp(activity,20), dp(activity,560));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(width,dp(activity,90),Gravity.CENTER);
        params.setMargins(0,dp(activity,16),0,dp(activity,8)); dock.addView(bar,params);
        for (int i=0;i<LABELS.length;i++) {
            final int index=i; boolean center=i==2, selected=i==active;
            LinearLayout item=new LinearLayout(activity); item.setOrientation(LinearLayout.VERTICAL); item.setGravity(Gravity.CENTER);
            item.setFocusable(true); item.setContentDescription(LABELS[i]); item.setSelected(selected);
            bar.addView(item,new LinearLayout.LayoutParams(0,-1,center?1.5f:1));
            ImageView icon=new ImageView(activity); icon.setImageResource(ICONS[i]);
            icon.setColorFilter(activity.getColor(center?R.color.white:selected?R.color.tb_green:R.color.tb_text_secondary));
            if(center){icon.setBackground(surface(activity,R.color.tb_action,20));int pad=dp(activity,15);icon.setPadding(pad,pad,pad,pad);icon.setElevation(dp(activity,3));}
            item.addView(icon,new LinearLayout.LayoutParams(dp(activity,center?70:24),dp(activity,center?70:24)));
            TextView label=new TextView(activity);label.setText(LABELS[i]);label.setTextSize(11);label.setGravity(Gravity.CENTER);
            label.setTextColor(activity.getColor(R.color.tb_text_primary));label.setAlpha(center||selected?1:0);
            item.addView(label);
            item.setOnHoverListener((v,e)->{if(!center&&!selected) reveal(label,e.getAction()!=MotionEvent.ACTION_HOVER_EXIT);return false;});
            item.setOnFocusChangeListener((v,focus)->{if(!center&&!selected) reveal(label,focus);});
            if(center)item.setOnTouchListener((v,event)->{
                if(motion(activity)){
                    float scale=event.getAction()==MotionEvent.ACTION_DOWN?0.95f:1;
                    icon.animate().scaleX(scale).scaleY(scale).setDuration(150).start();
                }
                return false;
            });
            item.setOnClickListener(v->{if(index!=active){
                activity.startActivity(new Intent(activity,PAGES[index]).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                if(active!=0)activity.finish();
                activity.overridePendingTransition(motion(activity)?android.R.anim.fade_in:0,motion(activity)?android.R.anim.fade_out:0);
            }});
        }
        ViewCompat.setOnApplyWindowInsetsListener(dock,(v,insets)->{
            androidx.core.graphics.Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left,0,bars.right,bars.bottom);return insets;});
        ViewCompat.requestApplyInsets(shell);
    }
    private static void reveal(TextView label,boolean show){
        label.animate().alpha(show?1:0).translationY(show?0:dp(label.getContext(),3))
                .setDuration(motion(label.getContext())?160:0).start();
    }
}