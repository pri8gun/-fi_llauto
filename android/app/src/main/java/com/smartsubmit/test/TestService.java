package com.smartsubmit.test;
import android.app.*;
import android.os.*;
import android.content.*;
import android.webkit.*;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

public class TestService extends Service {
 Handler h=new Handler(Looper.getMainLooper()); WebView web; PowerManager.WakeLock lock; boolean done; String values; boolean bookmarklet; StringBuilder log=new StringBuilder();
 NotificationManager nm; static final String URL="https://app.smartsheet.com/b/form/2bc79c969d504a948791cb84fcf751e7";
 @Override public IBinder onBind(Intent i){return null;}
 Notification notice(String s){return new Notification.Builder(this,"test").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("SmartSubmit Diagnostic").setContentText(s).setStyle(new Notification.BigTextStyle().bigText(s)).build();}
 @Override public int onStartCommand(Intent i,int flags,int id){
 if(web!=null)return START_NOT_STICKY;
 nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("test","SmartSubmit tests",NotificationManager.IMPORTANCE_HIGH));startForeground(1,notice("Processing form"));
 lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"smartsubmit:test");lock.acquire(90000);
 bookmarklet=i!=null&&i.getBooleanExtra("bookmarklet",false); String name=getSharedPreferences("test",0).getString("name",""); log.append(bookmarklet?"FIREFOX BOOKMARKLET":"ORIGINAL 1.1"); android.content.pm.PackageInfo wp=WebView.getCurrentWebViewPackage();log.append("\nWebView: ").append(wp==null?"unknown":wp.versionName);
 if(name.isEmpty()){finish("FAIL: name missing");return START_NOT_STICKY;}
 String date=LocalDate.now(ZoneId.of("America/Vancouver")).format(DateTimeFormatter.ofPattern("MM/dd/yyyy"));
 values=new JSONArray(java.util.Arrays.asList(name,"Dayshift","Craft","Mechanical","7:30",date)).toString();
 web=new WebView(this);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
 web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return !("https".equals(r.getUrl().getScheme())&&"app.smartsheet.com".equals(r.getUrl().getHost()));}});
 web.loadUrl(URL);h.postDelayed(()->poll(0),3000);h.postDelayed(()->finish("FAIL: timeout; no Submit"),75000);
 return START_NOT_STICKY;
 }
 void poll(int attempt){if(done)return;if(attempt>20){finish("FAIL: form fields unavailable");return;}
 web.evaluateJavascript("(function(){return document.querySelectorAll('input[type=text]').length})()",r->{if(done)return;if(r==null||!r.matches("[0-9]+")||Integer.parseInt(r)<6){h.postDelayed(()->poll(attempt+1),2000);return;} snapshot("Before fill",()->{if(bookmarklet)fillBookmarklet();else fill();});});}
 void snapshot(String stage,Runnable next){
 if(done)return;
 web.evaluateJavascript("(function(){const c=Array.from(document.querySelectorAll('[role=combobox]'));const a=Array.from(document.querySelectorAll('input[type=text]'));const name=a[0]?.value||'';const clean=x=>{let v=(x||'').trim();if(name)v=v.split(name).join('[name]');return v.slice(0,200)};const describe=x=>({tag:x.tagName,cls:clean(x.className&&typeof x.className==='string'?x.className:''),role:x.getAttribute('role'),selected:x.getAttribute('aria-selected'),label:clean(x.getAttribute('aria-label')),title:clean(x.getAttribute('title')),text:clean(x.innerText),value:x.matches('input')?clean(x.value):''});return {inputs:a.length,combos:c.map(x=>{let p=x;const chain=[];for(let n=0;n<4&&p;n++,p=p.parentElement){if(n>0&&p.querySelectorAll('[role=combobox]').length>1)break;chain.push({...describe(p),children:Array.from(p.children).slice(0,10).map(describe)});}return {expanded:x.getAttribute('aria-expanded'),chain};}),options:Array.from(document.querySelectorAll('[role=option]')).map(x=>({text:clean(x.textContent),selected:x.getAttribute('aria-selected')})),submitDisabled:Array.from(document.querySelectorAll('button')).find(x=>clean(x.innerText)==='Submit')?.disabled};})()",r->{if(done)return;log.append("\n").append(stage).append(": ").append(r);next.run();});
 }
 void fillBookmarklet(){
 // Exact Firefox events and ordering; use the local name instead of publishing it.
 String js="(function(){document.addEventListener('submit',e=>{e.preventDefault();e.stopImmediatePropagation();},true);function sv(el,v){var d=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value');d.set.call(el,v);el.dispatchEvent(new Event('input',{bubbles:true}));}var t=document.querySelectorAll('input[type=text]');var dt=new Date();var mm=String(dt.getMonth()+1).padStart(2,'0');var dd=String(dt.getDate()).padStart(2,'0');var yyyy=dt.getFullYear();var ds=mm+'/'+dd+'/'+yyyy;var vals="+values+";vals[5]=ds;Object.keys(vals).forEach(function(i){var el=t[i];if(!el)return;el.focus();sv(el,vals[i]);el.dispatchEvent(new Event('change',{bubbles:true}));el.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',bubbles:true}));el.dispatchEvent(new KeyboardEvent('keyup',{key:'Enter',bubbles:true}));el.blur();});return true;})()";
 web.evaluateJavascript(js,r->{if(done)return;log.append("\nBookmarklet JS: ").append(r);h.postDelayed(()->snapshot("After bookmarklet",()->verify()),1000);});
 }
 void fill(){
 String js="(function(){document.addEventListener('submit',e=>{if(!window.__smartSubmitAllowed){e.preventDefault();e.stopImmediatePropagation();}},true);const v="+values+";const a=document.querySelectorAll('input[type=text]');const s=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;for(const i of [0,3,4,5]){const e=a[i];e.focus();s.call(e,v[i]);for(const t of ['input','change'])e.dispatchEvent(new Event(t,{bubbles:true}));e.blur();}return true;})()";
 web.evaluateJavascript(js,r->h.postDelayed(()->selectCombo(0,0),400));
 }
 void selectCombo(int index,int attempt){
 if(done)return;if(index>=2){h.postDelayed(()->snapshot("Final DOM",()->verify()),1000);return;}
 String target=index==0?"Dayshift":"Craft";
 if(attempt==0){
 String js="(function(){const c=document.querySelectorAll('[role=combobox]')["+index+"];if(!c)return false;const e=c.matches('input')?c:(c.querySelector('input')||c);e.focus();e.dispatchEvent(new MouseEvent('mousedown',{bubbles:true}));e.click();return true;})()";
 web.evaluateJavascript(js,r->{log.append("\nOpen ").append(target).append(": ").append(r);h.postDelayed(()->snapshot("After opening "+target,()->selectCombo(index,1)),500);});return;
 }
 String js="(function(){const t="+JSONObject.quote(target)+";const opts=Array.from(document.querySelectorAll('[role=option],[role=listbox] li,[role=listbox] div'));const e=opts.find(x=>x.textContent.trim()===t&&x.getClientRects().length);if(e){e.dispatchEvent(new MouseEvent('mousedown',{bubbles:true}));e.dispatchEvent(new MouseEvent('mouseup',{bubbles:true}));e.click();return true;}return false;})()";
 web.evaluateJavascript(js,r->{if(done)return;if("true".equals(r)||attempt>=8){log.append("\nOption click ").append(target).append(": ").append(r).append(" (attempt ").append(attempt).append(")");h.postDelayed(()->snapshot("After option "+target,()->selectCombo(index+1,0)),500);}else{h.postDelayed(()->selectCombo(index,attempt+1),400);}});
 }
 void verify(){if(done)return;web.evaluateJavascript("(function(){const a=document.querySelectorAll('input[type=text]');const c=document.querySelectorAll('[role=combobox]');return [a[0]?.value.trim(),c[0]?.innerText.trim(),c[1]?.innerText.trim(),a[3]?.value.trim(),a[4]?.value.trim(),a[5]?.value.trim()];})()",r->{try{JSONArray actual=new JSONArray(r), expected=new JSONArray(values);boolean ok=true;for(int j=0;j<6;j++)ok &= expected.getString(j).equals(actual.optString(j));String[] labels={"Name","Dayshift","Craft","Mechanical","Time","Date"}; StringBuilder report=new StringBuilder(ok?"PASS: all 6 fields match; no Submit":"FAIL: field mismatch; no Submit"); for(int j=0;j<6;j++){report.append("\n").append(labels[j]).append(": ").append(expected.getString(j).equals(actual.optString(j))?"OK":(j==0?"MISMATCH (name hidden)":"expected "+expected.getString(j)+", got "+actual.optString(j)));} finish(report.toString());}catch(Exception e){finish("FAIL: cannot verify fields");}});}
 void finish(String result){if(done)return;done=true;String stamp=ZonedDateTime.now(ZoneId.of("America/Vancouver")).toString();getSharedPreferences("test",0).edit().putString("result",stamp+"\n"+result+"\n"+log.toString()).apply();stopForeground(STOP_FOREGROUND_REMOVE);nm.notify(2,notice(result));stopSelf();}
 @Override public void onDestroy(){done=true;h.removeCallbacksAndMessages(null);if(web!=null){web.destroy();web=null;}if(lock!=null&&lock.isHeld())lock.release();super.onDestroy();}
}
