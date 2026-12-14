package cn.shiguang.due;
import java.time.*;
import java.util.regex.*;

class Rules {
 static int compareDeadline(long a,long b,long now){
  if(a<=now && b>now)return 1;
  if(b<=now && a>now)return -1;
  return a>now?Long.compare(a,b):Long.compare(b,a);
 }
 static String remaining(long ms){
  if(ms<=0)return "已过期";
  long min=(ms-1)/60000+1;
  if(min<60)return "剩 "+min+" 分钟";
  if(min<1440)return "剩 "+min/60+" 小时"+(min%60==0?"":" "+min%60+" 分");
  return "剩 "+min/1440+" 天"+(min/60%24==0?"":" "+min/60%24+" 小时");
 }
 static boolean urgent(long due,long now){return due>now&&due-now<=600000L;}
 static java.util.List<String> homework(String raw,LocalDateTime now){
  java.util.List<String> list=new java.util.ArrayList<>();
  String[] lines=raw.replace("\ufffc","").split("[\\r\\n]+");
  String title="";
  boolean pending=false;
  for(String line:lines){
   String s=line.trim();
   if(s.isEmpty())continue;
   if(s.equals("未交")){pending=!title.isEmpty();continue;}
   Matcher m=Pattern.compile("剩余\\s*(\\d{1,5})小时\\s*(\\d{1,2})分钟").matcher(s);
   if(pending&&m.matches()&&Integer.parseInt(m.group(2))<60){
    LocalDateTime end=now.plusHours(Integer.parseInt(m.group(1))).plusMinutes(Integer.parseInt(m.group(2)));
    list.add(title+"\n预计截止 "+end.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
   }
   title=s;pending=false;
  }
  return list;
 }
 static final long H=3600000L;
 static boolean relevant(String pkg,String s){
  return "com.chaoxing.mobile".equals(pkg) && (s.contains("作业")||s.contains("考试"));
 }
 static long next(long due,long now){
  for(long offset:new long[]{24*H,H,600000L}) if(due-offset>now)return due-offset;
  return 0;
 }
 static final Pattern date=Pattern.compile("(?<!\\d)(?:(20\\d\\d)[年./-])?(\\d{1,2})[月./-](\\d{1,2})日?\\s*(\\d{1,2})[:：](\\d{2})(?!\\d)");
 static LocalDateTime guess(String s,LocalDate today){
  Matcher label=Pattern.compile("截止|结束|交卷").matcher(s);
  Matcher m=date.matcher(s);
  if(label.find())m.region(label.end(),s.length());
  LocalDateTime result=null;
  while(m.find()){
   try{
    int y=m.group(1)==null?today.getYear():Integer.parseInt(m.group(1));
    result=LocalDateTime.of(y,Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)),Integer.parseInt(m.group(4)),Integer.parseInt(m.group(5)));
   }catch(DateTimeException e){return null;}
  }
  return result;
 }
}



