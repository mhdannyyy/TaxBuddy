package com.example.taxbuddy;

import android.content.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import org.json.*;
import java.util.*;

final class Inbox {
    static void openRecord(CloudActivity a,long id) {
        a.startActivity(new Intent(a,HistoryActivity.class).putExtra(HistoryActivity.EXTRA_TAB,HistoryActivity.TAB_RECORDS)
                .putExtra("recordId",id));
    }
    static int unread(CloudActivity a) {
        int count=0;
        for(TaxRecord r: TaxRecordStore.listAll(a)){
            JSONObject n=notice(a,r);
            if(n!=null&&!n.optBoolean("read")&&!n.optBoolean("hidden"))count++;
        }
        return count;
    }
    private static JSONObject notice(CloudActivity a,TaxRecord r){
        JSONObject record=a.cloud.group("history").optJSONObject("r"+r.id);
        return record==null?null:record.optJSONObject("notification");
    }
    static void show(CloudActivity a,View anchor,Runnable refresh){
        LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);int pad=Shell.dp(a,16);list.setPadding(pad,pad,pad,pad);
        ScrollView scroll=new ScrollView(a);scroll.addView(list);
        Runnable close,open;
        if(a.getResources().getConfiguration().screenWidthDp>=600){
            PopupWindow popup=new PopupWindow(scroll,Shell.dp(a,340),Math.min(Shell.dp(a,440),a.getResources().getDisplayMetrics().heightPixels/2),true);
            popup.setBackgroundDrawable(Shell.surface(a,R.color.tb_card,18));popup.setOutsideTouchable(true);
            popup.setElevation(Shell.dp(a,8));close=popup::dismiss;
            open=()->popup.showAsDropDown(anchor,anchor.getWidth()-popup.getWidth(),0);
        }else{
            BottomSheetDialog sheet=new BottomSheetDialog(a);sheet.setContentView(scroll);
            close=sheet::dismiss;open=sheet::show;
        }
        List<TaxRecord> records=TaxRecordStore.listAll(a);
        JSONObject all=new JSONObject();
        for(TaxRecord r:records){
            JSONObject n=notice(a,r);if(n==null||n.optBoolean("hidden"))continue;
            String path="records/history/r"+r.id+"/notification/";
            boolean read=n.optBoolean("read");
            if(!read)try{all.put(path+"read",true);}catch(JSONException e){throw new IllegalStateException(e);}
            TextView title=new TextView(a);title.setText((read?"":"Unread · ")+"Tax calculation completed");title.setTextSize(17);list.addView(title);
            TextView detail=new TextView(a);detail.setText(r.year+" · "+java.text.DateFormat.getDateTimeInstance().format(new Date(r.savedMillis)));list.addView(detail);
            list.addView(Shell.action(a,"View results",()->{close.run();a.saveCloud(()->new JSONObject().put(path+"read",true),()->{refresh.run();openRecord(a,r.id);});}));
            if(!read)list.addView(Shell.action(a,"Mark as read",()->{close.run();a.saveCloud(()->new JSONObject().put(path+"read",true),refresh);}));
            list.addView(Shell.action(a,"Dismiss notification",()->{close.run();a.saveCloud(()->new JSONObject().put(path+"hidden",true),refresh);}));
        }
        if(list.getChildCount()==0){TextView empty=new TextView(a);empty.setText("No notifications yet. Your completed calculations will appear here.");list.addView(empty);}
        if(all.length()>0)list.addView(Shell.action(a,"Mark all as read",()->{close.run();a.saveCloud(()->all,refresh);}));
        open.run();
    }
}