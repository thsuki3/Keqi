package cn.shiguang.due;
import android.app.*;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

class Task {
 int id;
 String title,course;
 boolean exam,done;
 long due;
 Task(int id,String title,String course,boolean exam,long due,boolean done){
  this.id=id;this.title=title;this.course=course;this.exam=exam;this.due=due;this.done=done;
 }
 String when(){
  return Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"));
 }
 static SharedPreferences db(Context c){return c.getSharedPreferences("local",0);}
 static int allocate(Context c){
  int id=db(c).getInt("seq",1);
  db(c).edit().putInt("seq",id+1).apply();return id;
 }
 static Task read(Context c,int id){
  try{
   JSONArray a=new JSONArray(db(c).getString("t"+id,"[]"));
   return new Task(id,a.getString(0),a.getString(1),a.getBoolean(2),a.getLong(3),a.getBoolean(4));
  }catch(JSONException e){return null;}
 }
 static List<Task> all(Context c){
  List<Task> list=new ArrayList<>();
  for(String key:db(c).getAll().keySet())if(key.startsWith("t")){
   Task t=read(c,Integer.parseInt(key.substring(1)));if(t!=null)list.add(t);
  }
  list.sort(Comparator.comparingLong(t->t.due));return list;
 }
 void persist(Context c){
  db(c).edit().putString("t"+id,new JSONArray().put(title).put(course).put(exam).put(due).put(done).toString()).apply();
 }
 void save(Context c){
  persist(c);
  Alarm.manager(c).cancel(id);
  Alarm.schedule(c,this);
  if(!done&&Rules.urgent(due,System.currentTimeMillis()))Alarm.deliver(c,this);
 }
}
public class Alarm extends BroadcastReceiver {
 static NotificationManager manager(Context c){
  NotificationManager n=c.getSystemService(NotificationManager.class);
  n.createNotificationChannel(new NotificationChannel("due","任务提醒",NotificationManager.IMPORTANCE_HIGH));
  return n;
 }
 static void notifyUser(Context c,int id,String title,String body){
  NotificationManager n=manager(c);
  if(!n.areNotificationsEnabled())return;
  PendingIntent p=PendingIntent.getActivity(c,id,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  n.notify(id,new Notification.Builder(c,"due").setSmallIcon(R.drawable.small).setContentTitle(title).setContentText(body)
   .setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(p).setAutoCancel(true).build());
 }
 static boolean exact(Context c){
  return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
 }
 static void deliver(Context c,Task t){
  notifyUser(c,t.id,(t.exam?"考试":"作业")+"即将截止 · "+t.title,t.course+"  "+t.when()+" 截止");
 }
 static void restore(Context c){
  for(Task t:Task.all(c)){
   long prev=Task.db(c).getLong("alarm"+t.id,0),now=System.currentTimeMillis();
   if(!t.done&&prev>0&&prev<=now&&now<t.due)deliver(c,t);
   schedule(c,t);
  }
 }
 static void schedule(Context c,Task t){
  AlarmManager a=c.getSystemService(AlarmManager.class);
  long at=Rules.next(t.due,System.currentTimeMillis());
  PendingIntent p=PendingIntent.getBroadcast(c,t.id,new Intent(c,Alarm.class).putExtra("id",t.id).putExtra("at",at),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  a.cancel(p);
  Task.db(c).edit().putLong("alarm"+t.id,t.done?0:at).apply();
  if(t.done){manager(c).cancel(t.id);return;}
  if(at<=0)return;
  if(exact(c))try{
   a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,p);return;
  }catch(SecurityException revoked){ /* Permission changed during scheduling. */ }
  a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,p);
 }
 public void onReceive(Context c,Intent i){
  if("cn.shiguang.due.CHECK".equals(i.getAction())){AutoJob.check(c);return;}
  if(i.getAction()!=null){restore(c);AutoJob.ensure(c);if(AutoJob.enabled(c))AutoJob.watch(c);return;}
  Task t=Task.read(c,i.getIntExtra("id",0));
  long now=System.currentTimeMillis();
  if(t==null||t.done)return;
  long planned=i.getLongExtra("at",0);
  if(planned<=0||planned!=Task.db(c).getLong("alarm"+t.id,0))return;
  if(now>=planned){
   Task.db(c).edit().putLong("lastAlarm",now).apply();
   if(now<t.due)deliver(c,t);
   else if(now-t.due<Rules.H)notifyUser(c,t.id,"提醒延迟 · 已截止",t.title+" · "+t.when());
  }
  schedule(c,t);
 }
}




