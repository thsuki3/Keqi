package cn.shiguang.due;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Sync extends Activity {
 static final String HOME="https://i.chaoxing.com/";
 WebView web;
 TextView info,host;
 Button scan;
 String script;
 int token,index,failed,read;
 boolean busy;
 final Handler timer=new Handler(Looper.getMainLooper());
 final List<Course> selected=new ArrayList<>();
 final Map<String,Change> changes=new LinkedHashMap<>();
 SharedPreferences db;
 static class Course {
  final String name,url;
  Course(String n,String u){name=n;url=u;}
 }
 static class Change {
  String key,type,title,course;
  boolean exam;
  long end;
  Task old;
  String label(){
   String time=end==0?"":Instant.ofEpochMilli(end).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"));
   return type+" · "+(exam?"考试":"作业")+"  "+title+"\n"+course+"  "+time;
  }
 }
 static void configure(WebView web){
  WebSettings s=web.getSettings();
  s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
  s.setAllowFileAccess(false);s.setAllowContentAccess(false);
  s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
  s.setUserAgentString("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36");
 }
 static boolean trusted(String url){
  if(url==null)return false;
  Uri u=Uri.parse(url);
  String h=u.getHost();
  return "https".equals(u.getScheme())&&h!=null&&(h.equals("chaoxing.com")||h.endsWith(".chaoxing.com"))&&u.getUserInfo()==null&&u.getPort()==-1;
 }
 Button button(LinearLayout row,String name,Runnable run){
  Button b=new Button(this);b.setText(name);b.setTextSize(13);b.setTextColor(0xff16594e);
  b.setOnClickListener(v->run.run());row.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
 }
 protected void onCreate(Bundle state){
  super.onCreate(state);
  db=Task.db(this);
  try(Scanner input=new Scanner(getAssets().open("read.js"),"UTF-8")){
   script=input.useDelimiter("\\A").next().trim();
  }catch(IOException e){finish();return;}
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  host=new TextView(this);host.setBackgroundColor(0xff16594e);host.setTextColor(Color.WHITE);host.setPadding(28,18,28,18);root.addView(host);
  info=new TextView(this);info.setPadding(28,12,28,12);info.setTextColor(0xff16594e);root.addView(info);
  LinearLayout row=new LinearLayout(this);root.addView(row);
  button(row,"课期",this::finish);
  button(row,"课程页",this::home);
  scan=button(row,"读取课程",()->{if(busy)stop();else start();});
  if(!getIntent().getBooleanExtra("manual",false))scan.setVisibility(View.GONE);
  button(row,"退出登录",this::logout);
  web=new WebView(this);root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
  configure(web);
  web.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
    if(!r.isForMainFrame())return false;
    boolean block=!trusted(r.getUrl().toString());
    if(block)info.setText("仅支持超星 HTTPS 网页，请使用超星账号登录。");
    return block;
   }
   public void onPageFinished(WebView w,String url){
    if(!trusted(url)||busy||isFinishing()||getIntent().getBooleanExtra("manual",false))return;
    String h=Uri.parse(url).getHost();
    if(!h.equals("i.chaoxing.com")&&!h.startsWith("mooc"))return;
    detect(w,url,0);
   }
   void detect(WebView w,String url,int tries){
    if(isDestroyed()||isFinishing()||!url.equals(w.getUrl()))return;
    w.evaluateJavascript("!!(document.body && !document.querySelector('input[type=password]') && /课程|个人空间|退出登录|我学的课/.test(document.title+document.body.innerText))",ok->{
     if(!"true".equals(ok)&&tries<20){timer.postDelayed(()->detect(w,url,tries+1),600);return;}
     if(!"true".equals(ok)||busy||isFinishing()||isDestroyed()||!url.equals(w.getUrl()))return;
     CookieManager.getInstance().flush();
     db.edit().putBoolean("auto",true).putBoolean("expired",false).putString("state","等待同步…").apply();
     AutoJob.request(Sync.this,true);finish();
    });
   }
   public void onPageStarted(WebView w,String url,android.graphics.Bitmap icon){
    host.setText(trusted(url)?"学习通  ·  "+Uri.parse(url).getHost():"正在切换页面");
   }
   public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError e){
    if(r.isForMainFrame())info.setText("网页加载失败，请检查网络并重试。");
   }
  });
  home();
 }
 void stop(){
  token++;timer.removeCallbacksAndMessages(null);busy=false;scan.setText("读取课程");web.setAlpha(1f);web.setOnTouchListener(null);
  info.setText(getIntent().getBooleanExtra("manual",false)?"打开单门课程后可手动读取。":"登录后自动读取作业和考试汇总，无需选课。");
 }
 void home(){stop();web.loadUrl(HOME);}
 void logout(){
  new AlertDialog.Builder(this).setMessage("清除此应用内的网页登录状态？已导入的任务会保留。")
   .setNegativeButton("取消",null).setPositiveButton("清除",(d,w)->{
    AutoJob.disable(this);db.edit().remove("names").remove("namesAt").apply();stop();web.stopLoading();web.loadUrl("about:blank");web.clearCache(true);WebStorage.getInstance().deleteAllData();
    CookieManager.getInstance().removeAllCookies(ok->{CookieManager.getInstance().flush();finish();});
   }).show();
 }
 public void onBackPressed(){if(busy)stop();else if(web.canGoBack())web.goBack();else finish();}
 protected void onDestroy(){token++;timer.removeCallbacksAndMessages(null);web.destroy();super.onDestroy();}
 void start(){
  String url=web.getUrl();
  if(!trusted(url)||Uri.parse(url).getHost().startsWith("passport")){info.setText("请先完成登录，再进入课程页。");return;}
  selected.clear();changes.clear();index=failed=read=0;busy=true;scan.setText("停止");
  info.setText("正在识别当前页面的课程…");
  poll("courses",0,0);
 }
 void poll(String mode,int attempt,int depth){
  int id=token;
  timer.postDelayed(()->{
   if(id!=token)return;
   if(attempt>12||depth>3){miss(mode);return;}
   String url=web.getUrl();
   if(!trusted(url)||Uri.parse(url).getHost().startsWith("passport")||web.getProgress()<30){poll(mode,attempt+1,depth);return;}
   web.evaluateJavascript(script+"("+JSONObject.quote(mode)+")",result->{
    if(id!=token)return;
    try{
     JSONObject o=new JSONObject(result);
     if(o.has("courses")){choose(o.getJSONArray("courses"));return;}
     if(o.optBoolean("current")){single(o.optString("name"),url);return;}
     if(o.has("frame")&&trusted(o.getString("frame"))&&!url.equals(o.getString("frame"))){
      web.loadUrl(o.getString("frame"));poll(mode,0,depth+1);return;
     }
     if(o.has("clicked")||o.has("direct")){poll(mode.replace("Click",""),0,depth);return;}
     if(o.has("rows")){
      JSONArray rows=o.getJSONArray("rows");
      for(int j=0;j<rows.length();j++)collect(rows.getJSONObject(j));
      read++;index++;next();return;
     }
    }catch(JSONException ignored){}
    poll(mode,attempt+1,depth);
   });
  },attempt==0?1100:550);
 }
 void miss(String mode){
  if(mode.equals("courses")){
   stop();info.setText("未识别课程链接。请手动进入单门课，看到「作业」「考试」菜单后再点读取课程。");return;
  }
  failed++;index++;next();
 }
 void single(String name,String url){
  if(name.isEmpty()||name.matches("\\d+")){stop();info.setText("未能识别课程名称");return;}
  selected.add(new Course(name,url));next();
 }
 void choose(JSONArray arr)throws JSONException{
  List<Course> options=new ArrayList<>();
  for(int i=0;i<arr.length();i++){
   JSONObject c=arr.getJSONObject(i);
   if(!c.optBoolean("card")&&trusted(c.getString("url")))options.add(new Course(c.getString("name"),c.getString("url")));
  }
  if(options.isEmpty()){miss("courses");return;}
  String[] names=new String[options.size()];boolean[] checks=new boolean[names.length];
  for(int i=0;i<names.length;i++){names[i]=options.get(i).name;checks[i]=db.getBoolean("course:"+names[i],false);}
  new AlertDialog.Builder(this).setTitle("选择本次同步的课程").setMultiChoiceItems(names,checks,(d,i,b)->checks[i]=b)
   .setPositiveButton("开始读取",(d,w)->{
    for(int i=0;i<names.length;i++){
     db.edit().putBoolean("course:"+names[i],checks[i]).apply();
     if(checks[i])selected.add(options.get(i));
    }
    if(selected.isEmpty())stop();else next();
   }).setNegativeButton("取消",(d,w)->stop()).setOnCancelListener(d->stop()).show();
 }
 void next(){
  if(index>=selected.size()*2){preview();return;}
  Course c=selected.get(index/2);
  boolean exam=index%2==1;
  info.setText((index+1)+" / "+selected.size()*2+"    "+c.name+" · "+(exam?"考试":"作业")+"    请保持页面打开");
  web.setAlpha(0.3f);web.setOnTouchListener((v,e)->true);web.loadUrl(c.url);poll(exam?"examClick":"workClick",0,0);
 }
 void collect(JSONObject row)throws JSONException{
  Change x=new Change();
  x.course=selected.get(index/2).name;x.exam=index%2==1;x.title=row.getString("title");
  String status=row.getString("status");
  x.key=ImportRules.key(x.course,x.exam,x.title);
  x.old=Task.read(this,db.getInt(x.key,0));
  long now=System.currentTimeMillis();
  x.end=ImportRules.deadline(row.optString("time"),now);
  x.type=ImportRules.change(x.old!=null,x.old!=null&&x.old.done,x.old==null?0:x.old.due,status,x.end,now);
  if(x.type.equals("核对"))return;
  if(!x.type.isEmpty())changes.put(x.key,x);
 }
 void preview(){
  stop();
  String summary="读取 "+read+" 个列表，失败 "+failed+" 个";
  info.setText(summary+"。只处理已读到的任务。");
  List<Change> items=new ArrayList<>(changes.values());
  String[] labels=new String[items.size()];boolean[] checks=new boolean[items.size()];
  for(int i=0;i<items.size();i++){
   Change x=items.get(i);labels[i]=x.label();checks[i]=!x.type.equals("恢复");
  }
  AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(summary);
  if(items.isEmpty()){b.setMessage("没有识别到变更。未读取的列表请回到学习通核对。").setPositiveButton("知道了",null).show();return;}
  b.setTitle(summary+"\n倒计时为估算值，请核对")
   .setMultiChoiceItems(labels,checks,(d,i,v)->checks[i]=v)
   .setNegativeButton("取消",null).setPositiveButton("应用所选",(d,w)->{
    int count=0;
    for(int i=0;i<items.size();i++)if(checks[i]){
     Change x=items.get(i);
      Task t=x.old;
      if(t==null)t=new Task(Task.allocate(this),x.title,x.course,x.exam,x.end,false);
      t.done=x.type.equals("完成");if(!t.done)t.due=x.end;
      t.save(this);db.edit().putInt(x.key,t.id).remove("q"+x.key).apply();
     count++;
    }
    if(count>0)db.edit().putLong("syncTime",System.currentTimeMillis()).apply();
    Toast.makeText(this,"已处理 "+count+" 项",Toast.LENGTH_LONG).show();finish();
   }).show();
 }
}






