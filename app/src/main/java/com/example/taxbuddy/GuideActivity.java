package com.example.taxbuddy;

import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

public final class GuideActivity extends AppCompatActivity {
    static final String NOTES="https://ef.hasil.gov.my/eBE2026/Pdf/Nota_BE_e.pdf";
    private static final String[][] TOPICS={
        {"Who uses Form BE?","For YA 2025, this guide covers Malaysian resident individuals with non-business income. Use your EA or EC statement for employment figures."},
        {"Which income should I enter?","Enter statutory income for each source once. Use the eligible Malaysian dividend amount before the annual exclusion. For foreign income, enter only the taxable amount received in Malaysia after checking the Part E notes. Exempt foreign income is disclosed separately."},
        {"What can I claim?","Select a relief you qualify for and enter the eligible expense. Limits and shared limits can reduce the amount used. Keep evidence of eligibility as well as the receipt."},
        {"Reliefs, rebates and credits","A relief reduces chargeable income. A rebate reduces the tax charged. A tax credit reflects an allowable deduction or tax already borne. Use the confirmed worksheet amount for a credit."},
        {"What is PCB?","PCB is the monthly income tax deduction made by your employer. Enter your total eligible PCB for 2025 once in the payments stage."},
        {"Why is there a balance?","Compare tax payable with payments already made. A payment surplus and tax repayable before payments are shown separately. HASiL determines the final settlement."},
        {"Common mistakes","Enter the number of children as a count. Record an expense once, check the assessment year and avoid adding PCB to reliefs."}
    };
    @Override protected void onCreate(Bundle state){super.onCreate(state);
        if(AccountStore.get(this).session()==null){AccountScreen.goToLogin(this,0);return;}
        ScrollView scroll=new ScrollView(this);LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        int pad=Shell.dp(this,20);body.setPadding(pad,pad*2,pad,pad);scroll.addView(body);setContentView(scroll);
        TextView title=new TextView(this);title.setText("Tax Guide");title.setTextSize(30);body.addView(title);
        for(String[] topic:TOPICS){TextView answer=new TextView(this);answer.setText(topic[1]);answer.setTextSize(16);answer.setPadding(pad,0,pad,pad);answer.setVisibility(android.view.View.GONE);
            body.addView(Shell.action(this,topic[0],()->answer.setVisibility(answer.getVisibility()==android.view.View.VISIBLE?android.view.View.GONE:android.view.View.VISIBLE)));body.addView(answer);}
        body.addView(Shell.action(this,"HASiL · YA 2025 explanatory notes",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(NOTES)))));
        body.addView(Shell.action(this,"Nota Penerangan BE 2025 · Bahasa Melayu",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://ef.hasil.gov.my/eBE2026/Pdf/Nota_BE.pdf")))));
        body.addView(Shell.action(this,"HASiL · Individual income tax rates",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.hasil.gov.my/en/individu/kadar-cukai/")))));
        body.addView(Shell.action(this,"HASiL · Tax relief eligibility",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.hasil.gov.my/en/individu/pelepasan-cukai/")))));
        Shell.attach(this,3);
    }
}