package cn.shiguang.due;
import android.app.job.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.View;
import android.webkit.*;
import org.json.*;
import java.io.*;
import java.util.*;

public class AutoJob extends JobService {
 static final int PERIOD=401,NOW=402;
 static Engine running;
 JobParameters active;
 static boolean enabled(Context c){
  SharedPreferences d=Task.db(c);
  return d.getBoolean("auto",d.contains("syncTime"));
 }
 static JobScheduler scheduler(Context c){return c.getSystemService(JobScheduler.class);}
 static JobInfo.Builder job(Context c,int id){
  return new JobInfo.Builder(id,new ComponentName(c,AutoJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
 }
 static final int WARN=2147483646;
 static android.app.PendingIntent monitor(Context c){
  return android.app.PendingIntent.getBroadcast(c,0,new Intent(c,Alarm.class).setAction("cn.shiguang.due.CHECK"),android.app.PendingIntent.FLAG_IMMUTABLE);
 }
 static void warn(Context c,String text){
  SharedPreferences d=Task.db(c);
  long now=System.currentTimeMillis();
  if(now-d.getLong("warnTime",0)<6*Rules.H)return;
  Alarm.notifyUser(c,WARN,"课期同步异常",text);
  d.edit().putLong("warnTime",now).apply();
 }
 static void watch(Context c){
  SharedPreferences d=Task.db(c);
  long now=System.currentTimeMillis();
  if(!d.contains("watchStart"))d.edit().putLong("watchStart",now).apply();
  long last=d.getLong("healthy",d.getLong("watchStart",now));
  c.getSystemService(android.app.AlarmManager.class).setAndAllowWhileIdle(0,Math.max(last+2*Rules.H,now+Rules.H/2),monitor(c));
 }
 static void check(Context c){
  if(!enabled(c))return;
  SharedPreferences d=Task.db(c);
  if(System.currentTimeMillis()-d.getLong("healthy",d.getLong("watchStart",0))>=2*Rules.H){
   warn(c,"超过两小时未完整同步，请核对学习通。");
   request(c,true);watch(c);
  }else watch(c);
 }
 static void ensure(Context c){
  if(!enabled(c))return;
  if(!Task.db(c).contains("watchStart"))watch(c);
  if(scheduler(c).getPendingJob(PERIOD)==null)
   scheduler(c).schedule(job(c,PERIOD).setPeriodic(30*60000L).setPersisted(true).build());
 }
 static void request(Context c,boolean force){
  if(!enabled(c))return;
  ensure(c);
  if(running!=null||(!force&&System.currentTimeMillis()-Task.db(c).getLong("attempt",0)<300000))return;
  if(scheduler(c).getPendingJob(NOW)==null)scheduler(c).schedule(job(c,NOW).build());
 }
 static void disable(Context c){
  Task.db(c).edit().putBoolean("auto",false).putString("state","自动同步已关闭").apply();
  c.getSystemService(android.app.AlarmManager.class).cancel(monitor(c));
  Task.db(c).edit().remove("watchStart").remove("healthy").apply();
  Alarm.manager(c).cancel(WARN);
  scheduler(c).cancel(PERIOD);scheduler(c).cancel(NOW);
  if(running!=null)running.cancel();
 }
 public boolean onStartJob(JobParameters p){
  if(!enabled(this)||running!=null)return false;
  active=p;
  running=new Engine(this);
  running.handler.post(running::begin);
  return true;
 }
 public boolean onStopJob(JobParameters p){
  if(active!=null&&active.getJobId()==p.getJobId()&&running!=null){
   active=null;running.cancel();
   Task.db(this).edit().putString("state","同步中断，等待系统重试").apply();
  }
  return enabled(this);
 }
 void done(){if(active!=null){jobFinished(active,false);active=null;}}
 static class Engine {
  final AutoJob c;
  final SharedPreferences db;
  final Handler handler=new Handler(Looper.getMainLooper());
  final List<WebView> views=new ArrayList<>();
  final StringBuilder report=new StringBuilder();
  final long start=SystemClock.elapsedRealtime();
  final Map<String,JSONArray> results=new HashMap<>();
  static final String HOST="https://mooc1-api.chaoxing.com";
  String js;
  int remaining,added,updated,skipped,active,withTime;
  final boolean periodic;
  boolean login;
  Engine(AutoJob ctx){c=ctx;db=Task.db(c);periodic=c.active.getJobId()==PERIOD;}
  void cancel(){
   if(running!=this)return;
   running=null;handler.removeCallbacksAndMessages(null);
   for(WebView view:views){view.stopLoading();view.destroy();}
   views.clear();c.done();
  }
  void begin(){
   if(running!=this)return;
   if(periodic)db.edit().putLong("periodAttempt",System.currentTimeMillis()).apply();
   db.edit().putLong("attempt",System.currentTimeMillis()).putBoolean("issue",false)
     .putString("state","正在读取作业和考试汇总…").apply();
   try(Scanner in=new Scanner(c.getAssets().open("summary.js"),"UTF-8")){
    js=in.useDelimiter("\\A").next().trim();
    boolean names=System.currentTimeMillis()-db.getLong("namesAt",0)>24*Rules.H;
    remaining=names?3:2;
    new Page("work","/work/stu-work");
    new Page("exam","/exam-ans/exam/phone/examcode");
    if(names)new Page("names","/mycourse/backclazzdata?view=json&mcode=&rss=1");
   }catch(IOException|RuntimeException e){
    report.append("网页组件初始化失败\n");finish();
   }
  }
  class Page extends WebViewClient {
   final String kind,label;
   final WebView view;
   boolean done;
   Page(String k,String path){
    kind=k;label=k.equals("work")?"作业":k.equals("exam")?"考试":"课程名称";
    view=new WebView(c);views.add(view);
    Sync.configure(view);
    view.getSettings().setBlockNetworkImage(true);
    view.getSettings().setCacheMode(WebSettings.LOAD_NO_CACHE);
    view.measure(View.MeasureSpec.makeMeasureSpec(1280,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1600,View.MeasureSpec.EXACTLY));
    view.layout(0,0,1280,1600);view.setWebViewClient(this);
    handler.postDelayed(()->end("未识别页面或加载过慢"),k.equals("names")?5000:12000);
    view.loadUrl(HOST+path);
    handler.postDelayed(this::read,350);
   }
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
    return r.isForMainFrame()&&!Sync.trusted(r.getUrl().toString());
   }
   public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){
    views.remove(v);v.destroy();end("网页组件停止");return true;
   }
   public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
    if(r.isForMainFrame())end("网页错误 "+e.getErrorCode());
   }
   public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse response){
    if(r.isForMainFrame())end("HTTP "+response.getStatusCode());
   }
   void read(){
    if(done||running!=Engine.this)return;
    String url=view.getUrl();
    if(!Sync.trusted(url)){later();return;}
    if(Uri.parse(url).getHost().startsWith("passport")){
     if(!kind.equals("names"))login=true;
     end("需要登录");return;
    }
    if(!url.startsWith(HOST+"/")){later();return;}
    view.evaluateJavascript(js+"("+JSONObject.quote(kind)+")",raw->{
     if(done||running!=Engine.this)return;
     try{
      JSONObject data=new JSONObject(raw==null?"{}":raw);
      if(data.optBoolean("login")){
       if(!kind.equals("names"))login=true;
       end("需要登录");return;
      }
      JSONObject names=data.optJSONObject("names");
      if(names!=null&&names.length()>0){
       db.edit().putString("names",names.toString()).putLong("namesAt",System.currentTimeMillis()).apply();
       end("匹配表 "+names.length()+" 门");return;
      }
      JSONArray rows=data.optJSONArray("rows");
      if(rows!=null){
       int missed=data.optInt("skipped");
       if(rows.length()==0&&missed>0){later();return;}
       results.put(kind,rows);skipped+=missed;
       end("读到 "+rows.length()+" 条"+(missed>0?"，未识别 "+missed+" 条":""));return;
      }
     }catch(JSONException ignored){}
     later();
    });
   }
   void later(){handler.postDelayed(this::read,400);}
   void end(String msg){
    if(done||running!=Engine.this)return;
    done=true;report.append(label).append(" · ").append(msg).append("\n");
    if(--remaining==0)handler.post(Engine.this::finish);
   }
  }
  void finish(){
   if(running!=this)return;
   long now=System.currentTimeMillis();
   JSONObject names=new JSONObject();
   try{names=new JSONObject(db.getString("names","{}"));}catch(JSONException ignored){}
   for(String kind:new String[]{"work","exam"}){
    JSONArray rows=results.get(kind);if(rows==null)continue;
    for(int i=0;i<rows.length();i++){
     try{
      JSONObject row=rows.getJSONObject(i);
      String cid=row.optString("courseId"),cls=row.optString("classId");
      String name=names.optString(cid,row.optString("name"));
      if(name.isEmpty())name=kind.equals("exam")?"学习通考试":"学习通作业";
      JSONObject course=new JSONObject().put("name",name).put("id",cid.isEmpty()?"":cid+"-"+cls);
      merge(course,kind.equals("exam"),row);
     }catch(JSONException bad){skipped++;}
    }
   }
   boolean issue=results.size()!=2||skipped>0;
   String summary=(login?"请重新登录学习通":issue?"汇总读取不完整":"已读取作业和考试")+" · "+Math.max(1,(SystemClock.elapsedRealtime()-start)/1000)+" 秒";
   if(!results.isEmpty())summary+="\n未完成 "+active+" 项 · 有时限 "+withTime+" 项\n新增 "+added+" · 更新 "+updated;
   SharedPreferences.Editor e=db.edit().putBoolean("issue",issue).putBoolean("expired",login)
    .putString("report",summary+"\n"+report+"未提供明确截止时间的记录不新增待办。");
   if(!results.isEmpty())e.putLong("syncTime",now);
   if(!issue)e.putLong("healthy",now);
   if(!issue&&periodic)e.putLong("periodSuccess",now);
   e.putString("state",summary).apply();
   if(issue)warn(c,login?"请重新登录学习通":"汇总读取不完整，请查看同步详情");
   else {Alarm.manager(c).cancel(WARN);db.edit().remove("warnTime").apply();watch(c);}
   if(added>0)Alarm.notifyUser(c,0,"学习通有新任务","新增 "+added+" 项待办");
   cancel();
  }
  void merge(JSONObject course,boolean exam,JSONObject row)throws JSONException{
   String name=course.getString("name"),id=course.optString("id"),title=row.getString("title"),status=row.getString("status");
   String ref=row.optString("ref");
   String oldKey=ImportRules.key(id.isEmpty()?name:"id:"+id,exam,title);
   String key=ref.isEmpty()?oldKey:ImportRules.key("ref:"+id,exam,ref);
   String legacy=ImportRules.key(name,exam,title);
   long now=System.currentTimeMillis(),end=ImportRules.deadline(row.optString("time"),now);
   if(!ImportRules.complete(status)&&!ImportRules.closed(status)){
    active++;if(end>now)withTime++;
   }
   int previous=db.getInt(oldKey,db.getInt(legacy,0));
   if(previous>0&&!db.getString("binding:"+previous,key).equals(key))previous=0;
   Task task=Task.read(c,db.getInt(key,previous));
   if(task==null&&end>now&&!ImportRules.complete(status)&&!ImportRules.closed(status)){
    Task found=null;
    for(Task t:Task.all(c)){
     if(t.exam!=exam||!ImportRules.sameTitle(t.title,title)||!ImportRules.placeholder(t.course,t.due,end))continue;
     if(db.getInt(ImportRules.key(t.course,exam,t.title),0)!=t.id)continue;
     if(found!=null){found=null;break;}found=t;
    }
    task=found;
   }
   if(task!=null){
    db.edit().putInt(key,task.id).putInt(legacy,task.id).putString("binding:"+task.id,key).apply();
    if(!name.matches("课程 \\d+")&&(task.course.matches("\\d+")||task.course.endsWith("...")||task.course.endsWith("…")||task.course.startsWith("学习通"))&&!task.course.equals(name)){
     task.course=name;task.persist(c);updated++;
    }
   }
   String type=ImportRules.change(task!=null,task!=null&&task.done,task==null?0:task.due,status,end,now);
   if(ImportRules.complete(status)||ImportRules.closed(status)||task!=null)db.edit().remove("q"+key).remove("q"+oldKey).remove("q"+legacy).apply();
   if(type.isEmpty()||type.equals("恢复"))return;
   if(type.equals("核对"))return;
   if(task==null){task=new Task(Task.allocate(c),title,name,exam,end,false);added++;}
   else updated++;
   task.done=type.equals("完成");
   if(!task.done)task.due=end;
   task.save(c);
   db.edit().putInt(key,task.id).putInt(legacy,task.id).putString("binding:"+task.id,key).remove("q"+oldKey).remove("q"+legacy).remove("q"+key).apply();
  }
 }
}










