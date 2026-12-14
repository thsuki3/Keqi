package cn.shiguang.due;
import java.time.*;
public class RulesTest {
 public static void main(String[] args){
  LocalDate today=LocalDate.of(2026,12,14);
  LocalDateTime end=today.atTime(23,59);
  for(String text:new String[]{"截止时间：2026-12-14 23:59:00","12月14日 23：59","考试 12/14 12:00 - 12/14 23:59","12.14 23:59","发布 12/13 01:20 截止 12/14 23:59"})
   assert end.equals(Rules.guess(text,today)):text;
  assert Rules.guess("明晚截止",today)==null;
  assert Rules.guess("2月30日 10:00",today)==null;
  assert Rules.relevant("com.chaoxing.mobile","作业");
  assert Rules.relevant("com.chaoxing.mobile","考试");
  assert !Rules.relevant("other","考试");
  assert !Rules.relevant("com.chaoxing.mobile","签到");
  long h=Rules.H;
  assert Rules.next(25*h,0)==h;
  assert Rules.next(25*h,h)==24*h;
  assert Rules.next(25*h,24*h)==25*h-600000;
  assert Rules.next(25*h,25*h-600000)==0;
  assert Rules.next(25*h,26*h)==0;
  assert Rules.urgent(600000,0);
  assert Rules.urgent(599999,0);
  assert !Rules.urgent(600001,0);
  assert !Rules.urgent(0,0);
  assert Rules.next(720000,0)==120000;
  String raw="作业A\n未交\n\ufffc\n剩余108小时17分钟\n作业B\n未交\n剩余60小时17分钟\n作业C\n已完成\n剩余60小时17分钟";
  java.util.List<String> batch=Rules.homework(raw,today.atTime(11,42));
  assert batch.size()==2;
  assert Rules.guess(batch.get(0),today).equals(today.plusDays(4).atTime(23,59));
  assert Rules.guess(batch.get(1),today).equals(today.plusDays(2).atTime(23,59));
  assert Rules.homework("作业A\n未交",end).isEmpty();
  long now=System.currentTimeMillis()/60000*60000;
  assert ImportRules.deadline("剩余60小时17分钟",now)==now+3617*60000L;
  assert ImportRules.deadline("剩余2天12小时17分钟",now)==now+3617*60000L;
  assert ImportRules.deadline("剩余17分钟",now)==now+17*60000;
  assert ImportRules.deadline("剩余12小时",now)==0;
  assert ImportRules.deadline("距开始剩余10分钟",now)==0;
  assert ImportRules.deadline("截止 2026-12-14 23:59",now)==end.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
  assert ImportRules.change(false,false,0,"待批阅",0,now).isEmpty();
  assert ImportRules.change(true,false,now+h,"待批阅",0,now).equals("完成");
  assert ImportRules.change(true,false,now+h,"未交",now+h+60000,now).isEmpty();
  assert ImportRules.change(true,false,now+h,"未交",now+2*h,now).equals("改期");
  assert ImportRules.change(false,false,0,"未交",now+h,now).equals("新增");
  assert ImportRules.change(false,false,0,"未交",0,now).equals("核对");
  assert ImportRules.change(true,true,now+h,"未交",now+h,now).equals("恢复");
  assert ImportRules.placeholder("1",now,now+60000);
  assert !ImportRules.placeholder("高等数学",now,now+60000);
  assert !ImportRules.placeholder("1",now,now+300000);
  assert ImportRules.key("1",false,"A").equals("cx:"+java.util.UUID.nameUUIDFromBytes("1\nfalse\nA".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
  assert !ImportRules.key("1",true,"A").equals(ImportRules.key("1",false,"A"));
  long[] due={now-h,now+3*h,now,now+1,now+2*h,now-2*h,now+h};
  Long[] ordered=java.util.Arrays.stream(due).boxed().toArray(Long[]::new);
  java.util.Arrays.sort(ordered,(a,b)->Rules.compareDeadline(a,b,now));
  assert java.util.Arrays.equals(ordered,new Long[]{now+1,now+h,now+2*h,now+3*h,now,now-h,now-2*h});
  assert Rules.compareDeadline(now+h,now+h,now)==0;
  assert Rules.compareDeadline(now+h,now+2*h,now+h)>0;
  assert Rules.remaining(0).equals("已过期");
  assert Rules.remaining(1).equals("剩 1 分钟");
  assert Rules.remaining(h).equals("剩 1 小时");
  assert Rules.remaining(h+60000).equals("剩 1 小时 1 分");
  assert Rules.remaining(24*h).equals("剩 1 天");
  assert Rules.remaining(26*h).equals("剩 1 天 2 小时");
  assert ImportRules.sameTitle("作业5.1 定积分概念","作业5.1定积分概念");
  assert ImportRules.closed("已截止");
  assert ImportRules.complete("待批改");
  assert ImportRules.change(false,false,0,"待批阅",now+h,now).isEmpty();
  assert ImportRules.change(false,false,0,"未提交",ImportRules.deadline("剩余59小时18分钟",now),now).equals("新增");
  assert ImportRules.change(false,false,0,"未提交",0,now).equals("核对");
  assert ImportRules.change(true,false,now+59*h+19*60000,"未提交",ImportRules.deadline("剩余59小时18分钟",now),now).isEmpty();
  assert ImportRules.deadline("截止 2026-12-20 09:00 至 2026-12-20 11:00",now)==java.time.LocalDateTime.of(2026,12,20,11,0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
  System.out.println("60 checks passed");
 }
}






