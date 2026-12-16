package com.smartsubmit.test;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;
import java.util.*;

public class Schedule {
 static final ZoneId Z=ZoneId.of("America/Vancouver");
 static final String KEY="work_periods";
 static final String DEFAULT="2026-11-25/2026-12-01;2026-12-09/2026-12-22";
 static final class Period {
  final LocalDate start,end;
  Period(LocalDate start,LocalDate end){if(end.isBefore(start))throw new IllegalArgumentException("End before start");this.start=start;this.end=end;}
  boolean includes(LocalDate d){return !d.isBefore(start)&&!d.isAfter(end);}
  String encode(){return start+"/"+end;}
 }
 static List<Period> periods(Context c){
  String raw=c.getSharedPreferences("test",0).getString(KEY,DEFAULT);
  List<Period> result=new ArrayList<>();
  if(raw==null||raw.isEmpty())return result;
  try{for(String item:raw.split(";")){String[] pair=item.split("/",-1);if(pair.length!=2)throw new IllegalArgumentException();result.add(new Period(LocalDate.parse(pair[0]),LocalDate.parse(pair[1])));}}
  catch(RuntimeException ex){return new ArrayList<>();}
  result.sort(Comparator.comparing(x->x.start));return result;
 }
 static boolean savePeriods(Context c,List<Period> periods){
  StringJoiner out=new StringJoiner(";");for(Period p:periods)out.add(p.encode());
  return c.getSharedPreferences("test",0).edit().putString(KEY,out.toString()).commit();
 }
 static boolean work(Context c,LocalDate d){for(Period p:periods(c))if(p.includes(d))return true;return false;}
 static boolean allowed(Context c){return c.getSharedPreferences("test",0).getBoolean("enabled",false)&&work(c,LocalDate.now(Z));}
 static boolean window(){LocalTime t=LocalTime.now(Z);return !t.isBefore(LocalTime.of(7,25))&&t.isBefore(LocalTime.of(7,51));}
 static PendingIntent pending(Context c){return PendingIntent.getBroadcast(c,42,new Intent(c,AlarmReceiver.class).putExtra("live",true),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static void cancel(Context c){c.getSystemService(AlarmManager.class).cancel(pending(c));}
 static ZonedDateTime nextTime(List<Period> periods,ZonedDateTime now,String attempt){
  ZonedDateTime best=null;
  for(Period p:periods){
   LocalDate d=p.start.isAfter(now.toLocalDate())?p.start:now.toLocalDate();
   for(;!d.isAfter(p.end);d=d.plusDays(1)){
    if(attempt.equals(d.toString()))continue;
    ZonedDateTime candidate=null;
    for(int m=25;m<=50;m+=5){ZonedDateTime t=d.atTime(7,m,5).atZone(Z);if(t.isAfter(now)){candidate=t;break;}}
    if(candidate!=null){if(best==null||candidate.isBefore(best))best=candidate;break;}
   }
  }
  return best;
 }
 static String display(Context c,String label){c.getSharedPreferences("test",0).edit().putString("next_display",label).apply();return label;}
 static String next(Context c){
  AlarmManager a=c.getSystemService(AlarmManager.class);cancel(c);
  SharedPreferences prefs=c.getSharedPreferences("test",0);prefs.edit().remove("next_display").apply();
  if(!prefs.getBoolean("enabled",false))return "Disabled";
  if(Build.VERSION.SDK_INT>=31&&!a.canScheduleExactAlarms())return display(c,"Exact alarms permission required");
  ZonedDateTime t=nextTime(periods(c),ZonedDateTime.now(Z),prefs.getString("attempt",""));
  if(t==null)return display(c,"No upcoming work dates. Edit WORK SCHEDULE.");
  try{a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t.toInstant().toEpochMilli(),pending(c));return display(c,"Next: "+t.toLocalDate()+" "+t.toLocalTime()+" Vancouver");}
  catch(SecurityException ex){return display(c,"Exact alarms permission denied");}
 }
}
