package cn.shiguang.due;
import android.service.notification.*;
import android.app.Notification;
import android.os.Bundle;



public class Inbox extends NotificationListenerService {
 public void onNotificationPosted(StatusBarNotification item){
  if(!"com.chaoxing.mobile".equals(item.getPackageName()))return;
  Notification n=item.getNotification();
  if((n.flags & Notification.FLAG_GROUP_SUMMARY)!=0)return;
  Bundle b=n.extras;
  String s=(b.getCharSequence(Notification.EXTRA_TITLE,"")+"\n"+
   b.getCharSequence(Notification.EXTRA_BIG_TEXT,b.getCharSequence(Notification.EXTRA_TEXT,""))).trim();
  if(!Rules.relevant(item.getPackageName(),s))return;
  if(AutoJob.enabled(this))AutoJob.request(this,true);
 }
}
