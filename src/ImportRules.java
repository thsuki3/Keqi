package cn.shiguang.due;
import java.time.*;

import java.util.regex.*;

class ImportRules {
 static String key(String course,boolean exam,String title){
  return "cx:"+java.util.UUID.nameUUIDFromBytes((course+"\n"+exam+"\n"+title).getBytes(java.nio.charset.StandardCharsets.UTF_8));
 }
 static boolean placeholder(String course,long due,long end){
  return course.matches("\\d+")&&Math.abs(due-end)<=120000;
 }
 static final Pattern LEFT=Pattern.compile("剩余\\s*(?:(\\d{1,4})天)?\\s*(?:(\\d{1,5})小时)?\\s*(?:(\\d{1,2})分(?:钟)?)?");
 static boolean sameTitle(String a,String b){return a.replaceAll("\\s+","").equals(b.replaceAll("\\s+",""));}
 static boolean closed(String s){return s.matches("已结束|已过期|已截止");}
 static boolean complete(String s){return s.matches("已完成|待批阅|已批阅|已提交|已交|已做|待批改|已批改");}
 static long deadline(String text,long now){
  LocalDateTime local=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDateTime();
  if(text.matches(".*(截止|结束时间|交卷时间).*")){
   LocalDateTime date=Rules.guess(text,local.toLocalDate());
   if(date!=null)return date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
  }
  Matcher m=LEFT.matcher(text);
  if(!m.find()||m.group(3)==null||text.contains("距开始")||text.contains("后开始"))return 0;
  int mins=Integer.parseInt(m.group(3));
  if(mins>=60)return 0;
  if(m.group(2)!=null)mins+=60*Integer.parseInt(m.group(2));
  if(m.group(1)!=null)mins+=1440*Integer.parseInt(m.group(1));
  return (now/60000+mins)*60000;
 }
 static String change(boolean present,boolean done,long due,String status,long end,long now){
  if(complete(status))return present&&!done?"完成":"";
  if(closed(status))return "";
  if(end<=now)return present?"":"核对";
  if(!present)return "新增";
  if(done)return "恢复";
  return Math.abs(due-end)>120000?"改期":"";
 }
}




