package com.example.taxbuddy;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public final class RedesignFlowTest {
    private final Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private static TextView find(View v,String text){
        if(v instanceof TextView && v.getVisibility()==View.VISIBLE && (((TextView)v).getText().toString().equals(text)||text.contentEquals(v.getContentDescription()==null?"":v.getContentDescription())))return (TextView)v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            TextView child=find(((ViewGroup)v).getChildAt(i),text);if(child!=null)return child;
        }
        return null;
    }
    private static <T extends android.app.Activity> void waitFor(ActivityScenario<T> scene,String label) throws Exception {
        AtomicBoolean found=new AtomicBoolean();
        for(int i=0;i<100;i++){
            scene.onActivity(a->found.set(find(a.findViewById(android.R.id.content),label)!=null));
            if(found.get())return;
            Thread.sleep(200);
        }
        fail("Screen did not display "+label);
    }
    private android.widget.EditText firstInput(View v){
        if(v instanceof android.widget.EditText)return (android.widget.EditText)v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            android.widget.EditText input=firstInput(((ViewGroup)v).getChildAt(i));
            if(input!=null)return input;
        }
        return null;
    }
    private android.view.accessibility.AccessibilityNodeInfo visibleNode(String label) throws Exception {
        android.app.UiAutomation ui=InstrumentationRegistry.getInstrumentation().getUiAutomation();
        for(int i=0;i<100;i++){
            android.view.accessibility.AccessibilityNodeInfo root=ui.getRootInActiveWindow();
            if(root!=null)for(android.view.accessibility.AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(label)){
                if(label.equalsIgnoreCase(String.valueOf(node.getText())) && node.isVisibleToUser())return node;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Active window did not show "+label);
    }
    private void picture(android.app.Activity a,String name){
        View view=a.getWindow().getDecorView();
        Bitmap bitmap=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        try(FileOutputStream out=new FileOutputStream(new File(context.getExternalFilesDir(null),name+".png"))){
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));
        }catch(IOException e){throw new AssertionError(e);}finally{bitmap.recycle();}
    }
    @Test public void completeAndReopenEstimate() throws Exception {
        assumeTrue("Explicit test on clean emulator", "true".equals(InstrumentationRegistry.getArguments().getString("redesign")));
        FirebaseAuth auth=FirebaseAuth.getInstance();
        assertNull("Use isolated emulator",auth.getCurrentUser());
        String email="ui-"+UUID.randomUUID()+"@example.com",pass=UUID.randomUUID().toString();
        FirebaseUser user=Tasks.await(auth.createUserWithEmailAndPassword(email,pass)).getUser();
        CloudAccount account=new CloudAccount(user.getUid());
        try{
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->TaxBuddyApp.theme(context,AppCompatDelegate.MODE_NIGHT_NO));
            try(ActivityScenario<HomeActivity> scene=ActivityScenario.launch(HomeActivity.class)){
                waitFor(scene,"No completed estimate yet");
                scene.onActivity(a->picture(a,"home-light"));
                scene.onActivity(a->a.saveCloud(()->{throw new IOException("Simulated interruption");},
                        ()->fail("Unconfirmed save must not report success")));
                visibleNode("Save could not be confirmed");
                assertTrue(visibleNode("OK").performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK));
                assertFalse(account.load(context).has("history"));
            }
            android.content.Intent edit=new android.content.Intent(context,EntryActivity.class).putExtra(EntryActivity.EXTRA_ITEM,"b1");
            try(ActivityScenario<EntryActivity> scene=ActivityScenario.launch(edit)){
                for(int i=0;i<100;i++){
                    AtomicBoolean ready=new AtomicBoolean();
                    scene.onActivity(a->{
                        android.widget.EditText field=firstInput(a.findViewById(android.R.id.content));
                        if(field!=null){field.setText("54500");ready.set(true);}
                    });
                    if(ready.get())break;
                    Thread.sleep(200);
                }
                waitFor(scene,"Draft saved");
            }
            assertEquals("54500",account.load(context).getJSONObject("inputs").getString("b1"));
            account.write(new JSONObject().put("records/inputs/b3","5000"));
            try(ActivityScenario<CalculateActivity> scene=ActivityScenario.launch(CalculateActivity.class)){
                waitFor(scene,"Step 1 of 5 · Income");
                scene.onActivity(a->find(a.findViewById(android.R.id.content),"Rental income (B3)").performClick());
                for(int i=0;i<100 && account.load(context).optJSONObject("draft")==null;i++)Thread.sleep(200);
                assertFalse(account.load(context).getJSONObject("draft").getBoolean("include_b3"));
                String[] titles={"Income","Personal information","Tax reliefs","Payments and rebates","Review your estimate"};
                for(int i=1;i<titles.length;i++){
                    scene.onActivity(a->find(a.findViewById(android.R.id.content),"Continue").performClick());
                    waitFor(scene,"Step "+(i+1)+" of 5 · "+titles[i]);
                    if(i==1){
                        scene.onActivity(a->find(a.findViewById(android.R.id.content),"Back").performClick());
                        waitFor(scene,"Step 1 of 5 · Income");
                        scene.onActivity(a->find(a.findViewById(android.R.id.content),"Continue").performClick());
                        waitFor(scene,"Step 2 of 5 · Personal information");
                    }
                }
            }
            try(ActivityScenario<CalculateActivity> scene=ActivityScenario.launch(CalculateActivity.class)){
                waitFor(scene,"Step 5 of 5 · Review your estimate");
                scene.onActivity(a->a.findViewById(R.id.btnCalculate).performClick());
                waitFor(scene,"Dismiss");
                scene.onActivity(a->find(a.findViewById(android.R.id.content),"Dismiss").performClick());
                waitFor(scene,"Open saved result");
                scene.onActivity(a->a.findViewById(R.id.btnCalculate).performClick());
                waitFor(scene,"Open saved result");
            }
            JSONObject history=account.load(context).getJSONObject("history");
            assertEquals(1,history.length());
            String id=history.keys().next();
            JSONObject row=history.getJSONObject(id);
            assertEquals("54500",row.getJSONObject("inputs").getString("b1"));
            assertFalse(row.getJSONObject("notification").getBoolean("read"));
            assertEquals(0,new java.math.BigDecimal("1230").compareTo(new java.math.BigDecimal(row.getString("b28"))));
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->TaxBuddyApp.theme(context,AppCompatDelegate.MODE_NIGHT_YES));
            try(ActivityScenario<HomeActivity> scene=ActivityScenario.launch(HomeActivity.class)){
                waitFor(scene,"Notifications · 1 unread");
                scene.onActivity(a->{
                    picture(a,"home-dark");
                    find(a.findViewById(android.R.id.content),"Notifications \u00b7 1 unread").performClick();
                });
                assertTrue(visibleNode("View results").performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK));
                visibleNode("YA 2025 estimate");
                visibleNode("Inputs used in this estimate");
                InstrumentationRegistry.getInstrumentation().getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                InstrumentationRegistry.getInstrumentation().getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);
            }
            assertTrue(account.load(context).getJSONObject("history").getJSONObject(id).getJSONObject("notification").getBoolean("read"));
            try(ActivityScenario<HomeActivity> scene=ActivityScenario.launch(HomeActivity.class)){waitFor(scene,"Notifications · 0 unread");}
            account.write(new JSONObject().put("records/history/"+id,JSONObject.NULL));
            try(ActivityScenario<HomeActivity> scene=ActivityScenario.launch(HomeActivity.class)){waitFor(scene,"No completed estimate yet");}
        }finally{
            account.deleteAll();Tasks.await(user.delete());auth.signOut();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->TaxBuddyApp.theme(context,AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
        }
    }
}