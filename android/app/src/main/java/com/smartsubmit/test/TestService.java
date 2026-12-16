package com.smartsubmit.test;
import android.app.*;
import android.os.*;
import android.content.*;
import android.webkit.*;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

public class TestService extends Service {
 Handler h=new Handler(Looper.getMainLooper()); WebView web; PowerManager.WakeLock lock; boolean done; String values; boolean live; boolean manual; String day; boolean clicked; int reloads; int fillRounds; boolean bookmarkletChecked; String loadError="";
 NotificationManager nm; static final String URL="https://app.smartsheet.com/b/form/2bc79c969d504a948791cb84fcf751e7";
 @Override public IBinder onBind(Intent i){return null;}
 Notification notice(String s){return new Notification.Builder(this,"test").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(live?"SmartSubmit LIVE":"SmartSubmit TEST").setContentText(s).setStyle(new Notification.BigTextStyle().bigText(s)).build();}
 @Override public int onStartCommand(Intent i,int flags,int id){
 if(web!=null)return START_NOT_STICKY;
 nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("test","SmartSubmit tests",NotificationManager.IMPORTANCE_HIGH));startForeground(1,notice("Processing form"));
 lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"smartsubmit:test");lock.acquire(180000);
 manual=i!=null&&i.getBooleanExtra("manual",false); live=manual||(i!=null&&i.getBooleanExtra("live",false)); day=LocalDate.now(ZoneId.of("America/Vancouver")).toString(); if(live&&((!manual&&(!Schedule.allowed(this)||!Schedule.window()))||getSharedPreferences("test",0).getString("attempt","").equals(day))){finish("BLOCKED: already attempted or outside schedule; check result");return START_NOT_STICKY;} String name=getSharedPreferences("test",0).getString("name","");
 if(name.isEmpty()){finish("FAIL: name missing");return START_NOT_STICKY;}
 String date=LocalDate.now(ZoneId.of("America/Vancouver")).format(DateTimeFormatter.ofPattern("MM/dd/yyyy"));
 values=new JSONArray(java.util.Arrays.asList(name,"Dayshift","Craft","Mechanical","7:30",date)).toString();
 web=new WebView(this);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
 web.setWebViewClient(new WebViewClient(){@Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())loadError="Network error "+e.getErrorCode();} @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(r.isForMainFrame())loadError="HTTP "+e.getStatusCode();} @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !("https".equals(r.getUrl().getScheme())&&"app.smartsheet.com".equals(r.getUrl().getHost()));}});
 web.loadUrl(URL);h.postDelayed(()->poll(0),3000);h.postDelayed(()->finish(clicked?"UNKNOWN: check Smartsheet manually; retry blocked":"FAIL: timeout"),165000);
 return START_NOT_STICKY;
 }
 void poll(int attempt){if(done)return;if(attempt>22){if(reloads++==0){web.reload();h.postDelayed(()->poll(0),4000);}else finish("FAIL: form fields unavailable; "+loadError);return;}
 web.evaluateJavascript("(function(){return document.querySelectorAll('[role=combobox]').length>=2?document.querySelectorAll('input[type=text]').length:0})()",r->{if(done)return;if(r==null||!r.matches("[0-9]+")||Integer.parseInt(r)<6){h.postDelayed(()->poll(attempt+1),2000);return;}fill();});}
 void fill(){
 if(done)return;
 String js="(function(){if(!window.__smartSubmitGuard){window.__smartSubmitGuard=true;document.addEventListener('submit',e=>{if(!window.__smartSubmitAllowed){e.preventDefault();e.stopImmediatePropagation();}},true);}const v="+values+";const a=Array.from(document.querySelectorAll('input[type=text]'));if(a.length<v.length)return false;const s=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;for(let i=0;i<v.length;i++){const e=a[i];e.focus();s.call(e,v[i]);e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));e.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true}));e.dispatchEvent(new KeyboardEvent('keyup',{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true}));e.blur();}return true;})()";
 web.evaluateJavascript(js,r->{if(done)return;if(!"true".equals(r)){diagnose("FAIL: bookmarklet field layout differs; no Submit; JS="+r);return;}h.postDelayed(()->verify(),2000);});
 }
 void selectCombo(int index,int attempt){
 if(done)return;if(index>=2){h.postDelayed(()->verify(),1500);return;}
 String target=index==0?"Dayshift":"Craft";
 String js="(function(){const t="+JSONObject.quote(target)+";const c=document.querySelectorAll('[role=combobox]')["+index+"];if(!c)return 'missing';const norm=x=>(x||'').trim();if(norm(c.innerText)===t)return 'selected';const e=c.matches('input')?c:(c.querySelector('input')||c);const opts=Array.from(document.querySelectorAll('[role=option],[role=listbox] li,[role=listbox] div'));const o=opts.find(x=>norm(x.textContent)===t&&x.getClientRects().length);if(o){o.dispatchEvent(new MouseEvent('mousedown',{bubbles:true}));o.dispatchEvent(new MouseEvent('mouseup',{bubbles:true}));o.click();return 'clicked';}if("+attempt+"%5===0){e.focus();e.dispatchEvent(new MouseEvent('mousedown',{bubbles:true}));e.click();if(e!==c&&c.getAttribute('aria-expanded')!=='true')c.click();}return 'waiting';})()";
 web.evaluateJavascript(js,r->{if(done)return;if("\"selected\"".equals(r)){h.postDelayed(()->selectCombo(index+1,0),500);}else if(attempt>=24){h.postDelayed(()->selectCombo(index+1,0),500);}else h.postDelayed(()->selectCombo(index,attempt+1),650);});
 }
 void verify(){if(done)return;web.evaluateJavascript("(function(){const a=document.querySelectorAll('input[type=text]');const c=document.querySelectorAll('[role=combobox]');return [a[0]?.value.trim(),c[0]?.innerText.trim(),c[1]?.innerText.trim(),a[3]?.value.trim(),a[4]?.value.trim(),a[5]?.value.trim()];})()",r->{try{JSONArray actual=new JSONArray(r), expected=new JSONArray(values);boolean ok=true;for(int j=0;j<6;j++)ok &= expected.getString(j).equals(actual.optString(j));String[] labels={"Name","Dayshift","Craft","Mechanical","Time","Date"}; StringBuilder report=new StringBuilder(ok?"PASS: all 6 fields match; no Submit":"FAIL: field mismatch; no Submit"); for(int j=0;j<6;j++){report.append("\n").append(labels[j]).append(": ").append(expected.getString(j).equals(actual.optString(j))?"OK":(j==0?"MISMATCH (name hidden)":"expected "+expected.getString(j)+", got "+actual.optString(j)));} if(!ok&&!bookmarkletChecked){bookmarkletChecked=true;h.postDelayed(()->selectCombo(0,0),300);return;}if(!ok&&fillRounds++==0){h.postDelayed(()->fill(),1000);return;}if(ok&&live){submit();}else if(ok)finish(report.toString()+"\nMethod: "+(bookmarkletChecked?"bookmarklet + dropdown fallback":"bookmarklet"));else diagnose(report.toString()+"\nMethod: "+(bookmarkletChecked?"bookmarklet + dropdown fallback":"bookmarklet"));}catch(Exception e){finish("FAIL: cannot verify fields");}});}
 void diagnose(String report){
 if(done)return;
 web.evaluateJavascript("(function(){const a=Array.from(document.querySelectorAll('input[type=text]'));const c=Array.from(document.querySelectorAll('[role=combobox]'));return JSON.stringify({inputs:a.length,combos:c.length,fields:a.slice(0,12).map(x=>({role:x.getAttribute('role'),placeholder:x.getAttribute('placeholder'),readOnly:x.readOnly})),comboState:c.map(x=>({tag:x.tagName,expanded:x.getAttribute('aria-expanded'),hasInput:!!x.querySelector('input'),text:x.innerText.trim()})),options:Array.from(document.querySelectorAll('[role=option]')).slice(0,12).map(x=>x.textContent.trim())});})()",r->{if(!done)finish(report+"\nDOM: "+r);});
 }
 void submit(){
 if(done||(!manual&&(!Schedule.allowed(this)||!Schedule.window()))||!day.equals(LocalDate.now(Schedule.Z).toString())){finish("FAIL: outside schedule");return;}
 android.content.SharedPreferences p=getSharedPreferences("test",0);
 if(p.getString("attempt","").equals(day)){finish("BLOCKED: already attempted today");return;}
 if(!p.edit().putString("attempt",day).commit()){finish("FAIL: cannot save duplicate guard");return;}
 clicked=true;
 web.evaluateJavascript("(function(){const b=Array.from(document.querySelectorAll('button')).find(x=>x.innerText.trim()==='Submit'&&!x.disabled&&x.getClientRects().length);if(!b)return false;window.__smartSubmitAllowed=true;b.click();return true;})()",r->{if(done)return;if("false".equals(r)){clicked=false;p.edit().remove("attempt").commit();finish("FAIL: Submit unavailable");}else h.postDelayed(()->confirm(0),1500);});
 }
 void confirm(int n){if(done)return;web.evaluateJavascript("(function(){return location.href.includes('?confirm=true')&&document.body.innerText.includes('Success!')&&document.body.innerText.includes(\"We've captured your response.\");})()",r->{if(done)return;if("true".equals(r)){getSharedPreferences("test",0).edit().putString("sent",day).commit();finish("SUCCESS: Smartsheet confirmed "+day);}else if(n>=15)finish("UNKNOWN: check Smartsheet manually; retry blocked");else h.postDelayed(()->confirm(n+1),1500);});}
 void finish(String result){if(done)return;done=true;String stamp=ZonedDateTime.now(ZoneId.of("America/Vancouver")).toString();getSharedPreferences("test",0).edit().putString("result",stamp+"\n"+result).apply();if(live)Schedule.next(this);stopForeground(STOP_FOREGROUND_REMOVE);nm.notify(2,notice(result));stopSelf();}
 @Override public void onDestroy(){done=true;h.removeCallbacksAndMessages(null);if(web!=null){web.destroy();web=null;}if(lock!=null&&lock.isHeld())lock.release();super.onDestroy();}
}
