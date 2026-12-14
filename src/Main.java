package cn.shiguang.due;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

public class Main extends Activity {
 static final int GREEN=0xff16594e,INK=0xff18332e,MUTE=0xff526c67,PAPER=0xfff1f5f2,WHITE=Color.WHITE,RED=0xffb44124;
 LinearLayout page;
 int tab;
 SharedPreferences db;
 SharedPreferences.OnSharedPreferenceChangeListener listen=(p,k)->{if(k!=null&&(k.equals("state")||k.equals("syncTime")))render();};
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 GradientDrawable bg(int color){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(16));return g;}
 LinearLayout box(boolean row){
  LinearLayout v=new LinearLayout(this);v.setOrientation(row?0:1);v.setGravity(Gravity.CENTER_VERTICAL);return v;
 }
 <T extends View> T add(LinearLayout parent,T child){
  boolean row=parent.getOrientation()==0;
  LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(row?0:-1,-2,row?1:0);
  params.setMargins(dp(3),dp(4),dp(3),dp(4));parent.addView(child,params);return child;
 }
 TextView label(LinearLayout p,String s,int size,int color){
  TextView v=add(p,new TextView(this));v.setText(s);v.setTextSize(size);v.setTextColor(color);
  if(size>=18)v.setTypeface(Typeface.DEFAULT_BOLD);return v;
 }
 TextView button(LinearLayout p,String s,boolean active,Runnable action){
  TextView v=label(p,s,14,active?WHITE:GREEN);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(48));v.setBackground(bg(active?GREEN:0xffe1ede7));
  v.setOnClickListener(x->action.run());return v;
 }
 LinearLayout card(){
  LinearLayout v=add(page,box(false));v.setPadding(dp(12),dp(9),dp(12),dp(9));v.setBackground(bg(WHITE));return v;
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 protected void onCreate(Bundle state){
  super.onCreate(state);
  db=Task.db(this);tab=state==null?0:state.getInt("tab",0);
  ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(PAPER);
  page=box(false);page.setGravity(Gravity.TOP);page.setPadding(dp(13),dp(6),dp(13),dp(30));scroll.addView(page);
  scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  setContentView(scroll);
  if(state==null&&Intent.ACTION_SEND.equals(getIntent().getAction())){
   CharSequence s=getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT);
   if(s!=null)edit(null,s.toString());
  }
 }
 protected void onSaveInstanceState(Bundle state){state.putInt("tab",tab);super.onSaveInstanceState(state);}
 final Runnable tick=new Runnable(){
  public void run(){render();page.postDelayed(this,60000-System.currentTimeMillis()%60000);}
 };
 protected void onResume(){super.onResume();page.postDelayed(tick,60000-System.currentTimeMillis()%60000);AutoJob.request(this,false);Alarm.restore(this);db.registerOnSharedPreferenceChangeListener(listen);render();}
 String clock(long at){
  return Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM/dd HH:mm:ss"));
 }
 void exactSettings(){
  try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,android.net.Uri.parse("package:"+getPackageName())));}
  catch(ActivityNotFoundException e){toast("请在系统设置搜索「闹钟和提醒」并允许课期");}
 }
 protected void onPause(){page.removeCallbacks(tick);db.unregisterOnSharedPreferenceChangeListener(listen);super.onPause();}
 boolean enabled(){
  NotificationManager m=Alarm.manager(this);
  return m.areNotificationsEnabled()&&m.getNotificationChannel("due").getImportance()!=0;
 }
 void request(){
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0&&!db.getBoolean("asked",false)){
   db.edit().putBoolean("asked",true).apply();
   requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
  }else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
 }
 void access(){
  new AlertDialog.Builder(this).setTitle("学习通通知触发刷新")
   .setMessage("可选功能。系统通知使用权允许读取所有应用的通知。课期只检查学习通新通知中是否包含“作业”或“考试”，自动同步开启时据此请求刷新，不保存通知文字。关闭后仍可定时同步。")
   .setPositiveButton("打开系统设置",(d,w)->{try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}catch(ActivityNotFoundException e){toast("请在系统设置搜索「通知使用权」");}}).setNegativeButton("取消",null).show();
 }
 String stamp(String key){long at=db.getLong(key,0);return at==0?"暂无记录":clock(at);}
 void details(){
  new AlertDialog.Builder(this).setTitle("同步详情")
   .setMessage(db.getString("report","还没有同步记录")+"\n\n最近定时执行  "+stamp("periodAttempt")+"\n定时同步成功  "+stamp("periodSuccess"))
   .setPositiveButton("知道了",null).show();
 }
 void appSettings(){
  try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}
  catch(ActivityNotFoundException e){toast("请在系统设置中打开课期的应用信息");}
 }
 void settings(){
  ScrollView area=new ScrollView(this);
  LinearLayout v=box(false);area.addView(v);v.setPadding(dp(16),dp(6),dp(16),dp(12));
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("同步与提醒").setView(area).setPositiveButton("关闭",null).create();
  boolean auto=AutoJob.enabled(this);
  boolean registered=AutoJob.scheduler(this).getPendingJob(AutoJob.PERIOD)!=null;
  boolean restricted=Build.VERSION.SDK_INT>=28&&getSystemService(ActivityManager.class).isBackgroundRestricted();
  boolean saver=getSystemService(PowerManager.class).isPowerSaveMode();
  label(v,!auto?"自动同步已暂停":registered?"定时同步已注册":"定时同步未注册",18,auto&&registered?GREEN:RED);
  label(v,"最近定时执行  "+stamp("periodAttempt")+"\n定时同步成功  "+stamp("periodSuccess"),14,INK);
  label(v,(restricted?"系统限制了后台活动。":"")+(saver?"省电模式已开启。":"")+"联网时约每 30 分钟检查一次，系统可能延迟。若长时间未同步，可在应用信息的电池设置中允许后台活动。",14,restricted||saver?RED:MUTE);
  button(v,"查看系统应用信息",false,()->{dialog.dismiss();appSettings();});
  button(v,"查看同步详情",false,this::details);
  if(auto)button(v,"暂停自动同步",false,()->{dialog.dismiss();AutoJob.disable(this);render();});
  else button(v,"登录或恢复同步",true,()->{dialog.dismiss();startActivity(new Intent(this,Sync.class));});
  button(v,"手动读取或退出登录",false,()->{dialog.dismiss();startActivity(new Intent(this,Sync.class).putExtra("manual",true));});
  String listeners=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
  boolean granted=Build.VERSION.SDK_INT>=27?Alarm.manager(this).isNotificationListenerAccessGranted(new ComponentName(this,Inbox.class)):listeners!=null&&listeners.contains(getPackageName()+"/");
  button(v,"学习通通知触发刷新 · "+(granted?"已授权":"可选"),false,()->{dialog.dismiss();access();});
  label(v,"截止提醒",18,INK);
  label(v,(Alarm.exact(this)?"精确提醒已开启":"普通提醒可能延迟")+" · 提前 24 小时、1 小时、10 分钟提醒。",14,MUTE);
  if(!enabled())button(v,"允许通知",true,()->{dialog.dismiss();request();});
  if(!Alarm.exact(this))button(v,"开启精确提醒",true,()->{dialog.dismiss();exactSettings();});
  if(db.contains("lastAlarm"))label(v,"最近触发  "+stamp("lastAlarm"),14,MUTE);
  button(v,"锁屏测试 · 2 分钟后提醒",false,()->{
   dialog.dismiss();
   if(!enabled()){request();return;}
   if(!Alarm.exact(this)){exactSettings();return;}
   long due=System.currentTimeMillis()+720000;
   Task test=new Task(Task.allocate(this),"锁屏测试（可删除）","",false,due,false);
   test.save(this);tab=0;render();toast("请锁屏等待至 "+clock(due-600000));
  });
  button(v,"发送测试通知",false,()->{if(enabled())Alarm.notifyUser(this,0,"课期提醒测试","你可以收到本机通知");else{dialog.dismiss();request();}});
  dialog.show();
 }
 // Flexible text uses the available width. Only short labels and actions wrap to content.
 TextView line(LinearLayout p,String s,int size,int color,boolean flex){
  TextView t=label(p,s,size,color);t.setIncludeFontPadding(false);
  LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)t.getLayoutParams();
  lp.setMargins(0,dp(2),0,dp(2));
  if(p.getOrientation()==LinearLayout.HORIZONTAL&&!flex){lp.weight=0;lp.width=-2;}
  return t;
 }
 TextView action(LinearLayout p,String s,int color,Runnable r){
  TextView t=line(p,s,14,color,false);
  t.setMinWidth(dp(52));t.setMinHeight(dp(48));t.setGravity(Gravity.CENTER);
  t.setTypeface(Typeface.DEFAULT_BOLD);t.setPadding(dp(7),0,dp(7),0);
  t.setOnClickListener(v->r.run());return t;
 }
 LinearLayout strip(LinearLayout v){
  LinearLayout r=box(true);v.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;
 }
 String shortTime(long millis){
  return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM/dd HH:mm",Locale.CHINA));
 }
 void taskCard(Task t,long now){
  LinearLayout v=card();v.setPadding(dp(14),dp(10),dp(10),dp(2));
  long left=t.due-now;
  LinearLayout top=strip(v);
  TextView kind=line(top,t.exam?"考试":"作业",12,t.exam?0xff6348a1:GREEN,false);
  kind.setBackground(bg(t.exam?0xfff0eaff:0xffe4f3eb));kind.setPadding(dp(8),dp(3),dp(8),dp(3));
  TextView course=line(top,t.course,13,MUTE,true);
  course.setSingleLine();course.setEllipsize(android.text.TextUtils.TruncateAt.END);course.setPadding(dp(8),0,dp(6),0);
  TextView remain=line(top,t.done?"已完成":Rules.remaining(left),13,t.done?MUTE:left<=24*Rules.H?RED:GREEN,false);
  remain.setTypeface(Typeface.DEFAULT_BOLD);
  TextView title=line(v,t.title,18,t.done?MUTE:INK,true);title.setPadding(0,dp(4),dp(4),0);
  LinearLayout bottom=strip(v);
  TextView due=line(bottom,shortTime(t.due)+" 截止",13,MUTE,true);
  due.setGravity(Gravity.CENTER_VERTICAL);
  action(bottom,"编辑",MUTE,()->edit(t,""));
  action(bottom,t.done?"恢复":"完成",GREEN,()->{
   Task latest=Task.read(this,t.id);
   if(latest!=null){latest.done=!t.done;latest.save(this);}
   render();
  });
  v.setOnClickListener(x->edit(t,""));
 }
 void render(){
  page.removeAllViews();
  List<Task> tasks=Task.all(this);
  long now=System.currentTimeMillis();
  int soon=0,count=0,expired=0;
  for(Task t:tasks)if(!t.done){count++;if(t.due<=now)expired++;else if(t.due-now<=24*Rules.H)soon++;}
  tasks.sort((a,b)->Rules.compareDeadline(a.due,b.due,now));
  LinearLayout mast=strip(page);
  TextView name=line(mast,"课期",22,INK,false);name.setPadding(dp(5),0,dp(12),0);
  line(mast,LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日  EEE",Locale.CHINA)),14,MUTE,true);
  action(mast,"设置",GREEN,this::settings);
  boolean auto=AutoJob.enabled(this),issue=db.getBoolean("issue",false);
  LinearLayout hero=add(page,box(false));hero.setBackground(bg(GREEN));hero.setPadding(dp(16),dp(12),dp(10),0);
  LinearLayout totals=strip(hero);
  line(totals,count+" 项待办",25,WHITE,true);
  TextView today=line(totals,"24 小时内截止 "+soon+" 项",13,soon>0?0xffffda94:0xffcdece0,true);
  today.setGravity(Gravity.END);today.setPadding(0,0,dp(6),0);
  LinearLayout sync=strip(hero);
  String status=!auto?"自动同步已暂停":AutoJob.running!=null&&db.getString("state","").startsWith("正在")?"正在同步…":issue?"同步异常 · 查看详情":db.contains("syncTime")?"最近同步  "+shortTime(db.getLong("syncTime",0)):"等待首次同步";
  TextView last=line(sync,status,13,issue?0xffffd6aa:0xffd5f0e6,true);
  last.setMinHeight(dp(48));last.setGravity(Gravity.CENTER_VERTICAL);last.setOnClickListener(x->details());
  if(!auto||db.getBoolean("expired",false))action(sync,"登录学习通",WHITE,()->startActivity(new Intent(this,Sync.class)));
  else action(sync,"立即刷新",WHITE,()->{AutoJob.request(this,true);toast(AutoJob.running!=null?"正在同步":"已请求同步，等待系统调度");});
  if(!enabled())button(page,"提醒未开启 · 允许通知",true,this::request);
  if(!Alarm.exact(this))button(page,"可能延迟 · 开启精确提醒",true,this::exactSettings);
  LinearLayout row=add(page,box(true));
  String[] tabs={"待办  "+count,"已完成  "+(tasks.size()-count)};
  for(int k=0;k<2;k++){
   int index=k;
   TextView b=button(row,tabs[k],tab==k,()->{tab=index;render();});
   b.setSelected(tab==k);
  }
  int shown=0;
  for(Task t:tasks){
   if(t.done!=(tab==1))continue;
   if(!t.done&&t.due<=now&&shown==count-expired)label(page,"已过期  "+expired,14,MUTE);
   taskCard(t,now);shown++;
  }
  if(shown==0)label(card(),tab==1?"完成的任务会显示在这里。":auto?"当前没有待办。":"登录学习通后自动导入。",15,MUTE);
 }
 EditText field(LinearLayout v,String hint,String value){
  EditText e=add(v,new EditText(this));e.setHint(hint);e.setText(value);e.setSingleLine();return e;
 }
 void edit(Task old,String raw){
  LinearLayout v=box(false);v.setPadding(dp(12),0,dp(12),0);ScrollView sv=new ScrollView(this);sv.addView(v);
  String s=raw.trim();if(s.length()>2000)s=s.substring(0,2000);
  if(!s.isEmpty())label(v,s,14,MUTE).setMaxLines(5);
  if(old!=null&&!old.done&&db.getLong("alarm"+old.id,0)>0)label(v,"下次提醒  "+stamp("alarm"+old.id),14,GREEN);
  EditText title=field(v,"任务名称",old!=null?old.title:s.split("\n")[0]);
  EditText course=field(v,"课程（选填）",old!=null?old.course:"");
  CheckBox exam=add(v,new CheckBox(this));exam.setText("这是考试");exam.setChecked(old!=null?old.exam:s.contains("考试"));
  LocalDateTime guess=Rules.guess(s,LocalDate.now());
  LocalDateTime[] at={old!=null?Instant.ofEpochMilli(old.due).atZone(ZoneId.systemDefault()).toLocalDateTime():guess!=null?guess:LocalDate.now().atTime(23,59)};
  label(v,old!=null?"截止时间":guess==null?"请选择截止时间（默认今天 23:59）":"已识别时间，请核对是否为截止时间",14,RED);
  LinearLayout row=add(v,box(true));
  TextView date=button(row,"",false,()->{}),time=button(row,"",false,()->{});
  Runnable update=()->{date.setText(at[0].toLocalDate().toString());time.setText(at[0].toLocalTime().toString());};
  update.run();
  date.setOnClickListener(x->new DatePickerDialog(this,(p,y,m,d)->{at[0]=LocalDate.of(y,m+1,d).atTime(at[0].toLocalTime());update.run();},at[0].getYear(),at[0].getMonthValue()-1,at[0].getDayOfMonth()).show());
  time.setOnClickListener(x->new TimePickerDialog(this,(p,h,m)->{at[0]=at[0].withHour(h).withMinute(m);update.run();},at[0].getHour(),at[0].getMinute(),true).show());
  AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(old==null?"添加任务":"编辑任务").setView(sv).setNegativeButton("取消",null).setPositiveButton("确认保存",null);
  if(old!=null)builder.setNeutralButton("删除",(d,w)->new AlertDialog.Builder(this).setMessage("删除这个任务及提醒？").setNegativeButton("取消",null).setPositiveButton("删除",(a,b)->{
   old.done=true;Alarm.schedule(this,old);db.edit().remove("t"+old.id).apply();render();
  }).show());
  AlertDialog dialog=builder.show();
  dialog.getButton(-1).setOnClickListener(x->{
   String name=title.getText().toString().trim();
   long due=at[0].atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
   if(name.isEmpty()){title.setError("请填写名称");return;}
   if(due<=System.currentTimeMillis()&&(old==null||due!=old.due)){toast("请选择未来的时间");return;}
   Task task=new Task(old==null?Task.allocate(this):old.id,name,course.getText().toString().trim(),exam.isChecked(),due,old!=null&&old.done);
   task.save(this);
   tab=task.done?1:0;dialog.dismiss();render();
   if(!task.done&&!enabled())request();
   else if(!task.done&&Rules.urgent(due,System.currentTimeMillis()))toast("已进入最后 10 分钟，请尽快处理");
  });
 }
}










