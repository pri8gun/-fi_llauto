package com.smartsubmit.test;
import android.app.*;
import android.os.*;
import android.content.*;
import android.widget.*;
public class MainActivity extends Activity {
 EditText name; TextView status;
 Handler h=new Handler(Looper.getMainLooper());
 Runnable refreshLoop=new Runnable(){public void run(){refresh();h.postDelayed(this,1000);}};
 @Override public void onCreate(Bundle b){
 super.onCreate(b);ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,32,24,24);scroll.addView(l);setContentView(scroll);
 TextView title=new TextView(this);title.setText("SmartSubmit Diagnostic — NO SUBMIT");title.setTextSize(22);l.addView(title);
 name=new EditText(this);name.setHint("Worker name");name.setSingleLine();name.setText(getSharedPreferences("test",0).getString("name",""));l.addView(name);
 button(l,"TEST ORIGINAL 1.1",()->runTest(false));
 button(l,"TEST FIREFOX BOOKMARKLET",()->runTest(true));
 button(l,"COPY REPORT",()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("SmartSubmit diagnostic",status.getText()));});
 status=new TextView(this);status.setTextIsSelectable(true);l.addView(status);refresh();
 if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
 }
 void runTest(boolean bookmarklet){String n=name.getText().toString().trim();if(n.isEmpty()){name.setError("Enter name");return;}getSharedPreferences("test",0).edit().putString("name",n).putString("result","Running "+(bookmarklet?"Firefox bookmarklet":"Original 1.1")+"...").apply();startForegroundService(new Intent(this,TestService.class).putExtra("bookmarklet",bookmarklet));refresh();}
 void button(LinearLayout l,String text,Runnable r){Button b=new Button(this);b.setText(text);b.setOnClickListener(v->r.run());l.addView(b);}
 void refresh(){if(status!=null)status.setText(getSharedPreferences("test",0).getString("result","No tests yet"));}
 @Override protected void onResume(){super.onResume();h.post(refreshLoop);}
 @Override protected void onPause(){h.removeCallbacks(refreshLoop);super.onPause();}
}
