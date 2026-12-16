package com.smartsubmit.test;
import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

public class MainActivity extends Activity {
 EditText name; TextView status;
 @Override public void onCreate(Bundle b) {
 super.onCreate(b);
 LinearLayout l=new LinearLayout(this); l.setOrientation(1); l.setPadding(28,36,28,28); ScrollView scroll=new ScrollView(this);scroll.addView(l);setContentView(scroll);
 TextView title=new TextView(this); title.setText("SmartSubmit LIVE — 1.5\nBattery: keep Optimized."); title.setTextSize(22); l.addView(title);
 name=new EditText(this); name.setHint("Worker name"); name.setSingleLine(); name.setText(getPreferences(0).getString("name","")); l.addView(name);
 status=new TextView(this); l.addView(status);
 button(l,"Allow exact alarms",()->{if(Build.VERSION.SDK_INT>=31 && !getSystemService(AlarmManager.class).canScheduleExactAlarms()) startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));});
 button(l,"WORK SCHEDULE",()->showPeriods());
 button(l,"ENABLE AUTO SUBMIT",()->{if(!save())return; new AlertDialog.Builder(this).setTitle("Enable real submission?").setMessage("Disable Termux cron first. Enter your real worker name. Submit on the working dates saved in WORK SCHEDULE.").setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,w)->{getSharedPreferences("test",0).edit().putBoolean("enabled",true).commit();Schedule.next(this);refresh();}).show();});
 button(l,"FILL & SUBMIT NOW",()->{if(!save())return;String day=java.time.LocalDate.now(Schedule.Z).toString();SharedPreferences prefs=getSharedPreferences("test",0);if(day.equals(prefs.getString("attempt",""))){new AlertDialog.Builder(this).setMessage(day.equals(prefs.getString("sent",""))?"Already confirmed today.":"Submission was attempted today; verify receipt before any retry.").setPositiveButton("OK",null).show();return;}new AlertDialog.Builder(this).setTitle("Submit today now?").setMessage("Confirm you are working today, the name is correct, and no form has already been sent by Termux or manually. This sends a real form even outside the automatic time window.").setNegativeButton("Cancel",null).setPositiveButton("Submit",(d,w)->startForegroundService(new Intent(this,TestService.class).putExtra("manual",true))).show();});
 button(l,"DISABLE AUTO SUBMIT",()->{getSharedPreferences("test",0).edit().putBoolean("enabled",false).commit();Schedule.cancel(this);refresh();});
 button(l,"Optional test in 2 minutes (no Submit)",()->{if(!save())return; AlarmManager a=getSystemService(AlarmManager.class); if(Build.VERSION.SDK_INT>=31&&!a.canScheduleExactAlarms()){status.setText("Allow exact alarms first");return;} PendingIntent p=PendingIntent.getBroadcast(this,1,new Intent(this,AlarmReceiver.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE); try{a.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,SystemClock.elapsedRealtime()+120000,p);status.setText("Test scheduled in 2 minutes. Lock phone.");}catch(SecurityException e){status.setText("Alarm permission denied");}});
 button(l,"Refresh result",()->refresh());
 if(Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
 }
 static final DateTimeFormatter PERIOD_FORMAT=DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.ENGLISH);
 String periodLabel(Schedule.Period p){return p.start.format(PERIOD_FORMAT)+" — "+p.end.format(PERIOD_FORMAT);}
 void showPeriods(){
  List<Schedule.Period> list=Schedule.periods(this);
  String[] labels=new String[list.size()];for(int i=0;i<list.size();i++)labels[i]=periodLabel(list.get(i));
  AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle("WORK SCHEDULE").setPositiveButton("ADD PERIOD",(d,w)->editPeriod(list,-1)).setNegativeButton("CLOSE",null);
  if(list.isEmpty())b.setMessage("No working dates. Add a period.");
  else b.setItems(labels,(d,w)->editPeriod(list,w));
  b.show();
 }
 void pickDate(LocalDate initial,Consumer<LocalDate> set){
  new DatePickerDialog(this,(v,y,m,d)->set.accept(LocalDate.of(y,m+1,d)),initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth()).show();
 }
 void editPeriod(List<Schedule.Period> list,int index){
  boolean editing=index>=0;
  LocalDate today=LocalDate.now(Schedule.Z);
  LocalDate[] dates=editing?new LocalDate[]{list.get(index).start,list.get(index).end}:new LocalDate[]{today,today};
  LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(32,16,32,16);
  Button start=new Button(this),end=new Button(this);
  Runnable render=()->{start.setText("START: "+dates[0].format(PERIOD_FORMAT));end.setText("END: "+dates[1].format(PERIOD_FORMAT));};
  start.setOnClickListener(v->pickDate(dates[0],d->{dates[0]=d;if(dates[1].isBefore(d))dates[1]=d;render.run();}));
  end.setOnClickListener(v->pickDate(dates[1],d->{dates[1]=d;render.run();}));
  l.addView(start);l.addView(end);TextView note=new TextView(this);note.setText("Both dates included. Daily auto submit 07:25–07:50 Vancouver.");l.addView(note);render.run();
  AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(editing?"EDIT WORK PERIOD":"ADD WORK PERIOD").setView(l).setPositiveButton("SAVE",null).setNegativeButton("CANCEL",(d,w)->showPeriods());
  if(editing)b.setNeutralButton("DELETE",(d,w)->new AlertDialog.Builder(this).setTitle("Delete work period?").setMessage(periodLabel(list.get(index))).setNegativeButton("CANCEL",(x,y)->showPeriods()).setPositiveButton("DELETE",(x,y)->{List<Schedule.Period> updated=new ArrayList<>(list);updated.remove(index);if(storePeriods(updated))showPeriods();}).show());
  AlertDialog dialog=b.create();dialog.show();
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(dates[1].isBefore(dates[0])){Toast.makeText(this,"End must be on or after start",Toast.LENGTH_LONG).show();return;}
   List<Schedule.Period> updated=new ArrayList<>(list);Schedule.Period period=new Schedule.Period(dates[0],dates[1]);if(editing)updated.set(index,period);else updated.add(period);
   if(storePeriods(updated)){dialog.dismiss();showPeriods();}
  });
 }
 boolean storePeriods(List<Schedule.Period> updated){
  if(!Schedule.savePeriods(this,updated)){Toast.makeText(this,"Could not save schedule",Toast.LENGTH_LONG).show();return false;}
  Schedule.next(this);refresh();return true;
 }
 boolean save(){String n=name.getText().toString().trim();if(n.isEmpty()){status.setText("Enter worker name");return false;}getPreferences(0).edit().putString("name",n).apply();getSharedPreferences("test",0).edit().putString("name",n).apply();return true;}
 void button(LinearLayout l,String text,Runnable r){Button b=new Button(this);b.setText(text);b.setOnClickListener(v->r.run());l.addView(b);}
 void refresh(){status.setText((getSharedPreferences("test",0).getBoolean("enabled",false)?getSharedPreferences("test",0).getString("next_display","No alarm scheduled; enable again"):"Disabled")+"\n"+getSharedPreferences("test",0).getString("result","No submissions yet"));}
 @Override public void onResume(){super.onResume();if(status!=null)refresh();}
}
