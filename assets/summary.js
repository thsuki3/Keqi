(function(kind){
 const norm=v=>String(v||'').replace(/\s+/g,' ').trim();
 const txt=e=>norm(e&&e.textContent);
 const body=document.body;
 if(!body||document.readyState==='loading')return {};
 if(document.querySelector('input[type=password]')||/请先登录|请重新登录|登录已失效/.test(txt(body).slice(0,250)))return {login:true};
 if(kind==='names'){
   let data;
   try{data=JSON.parse(txt(document.querySelector('pre')||body));}catch(_){return {};}
   const names={};
   for(const ch of data.channelList||(data.data&&data.data.channelList)||[]){
     const v=ch.content||{},course=v.course&&v.course.data&&v.course.data[0];
     if(course&&/^\d+$/.test(course.id)&&norm(course.name||v.name))
       names[course.id]=norm(course.name||v.name);
   }
   return {names};
 }
 const exam=kind==='exam';
 const items=Array.from(document.querySelectorAll(exam?'ul.ks_list>li,li[onclick*="goTask"]':'ul.nav>li,li[onclick*="goTask"]'));
 const rows=[],ids=new Set();
 let skipped=0;
 const statusRE=/^(未交|未提交|待做|未做|未完成|待完成|未开始|尚未开始|未参加|未考|进行中|待考试|已完成|已交|已提交|待批阅|待批改|已批阅|已批改|已做|已过期|已结束|已截止)$/;
 function field(label,start,end){
   const i=label.indexOf(start);
   return i<0?'':label.slice(i+start.length).split(end)[0].replace(/^[：: ]+/,'').replace(/[;； ]+$/,'');
 }
 for(const li of items){
   const root=li.querySelector(exam?'dl':'[role=option]')||li;
   const attr=[li,...li.querySelectorAll('[aria-label]')].map(e=>norm(e.getAttribute('aria-label'))).find(s=>s.includes(exam?'考试状态':'作业状态'))||'';
   const title=field(attr,exam?'考试名称':'作业名称',exam?'考试状态':'作业状态')||txt(root.querySelector(exam?'dt':'p'))||norm(li.title);
   const spans=Array.from(root.querySelectorAll('span')).map(txt);
   const status=[field(attr,exam?'考试状态':'作业状态',/[;；]|所属课程|剩余时间/),txt(li.querySelector(exam?'.ks_state':'.status')),...spans].find(s=>statusRE.test(s));
   if(!title||!statusRE.test(status)){skipped++;continue;}
   const data=li.getAttribute('data')||'';
   const num=key=>(data.match(new RegExp('[?&](?:'+key+')=(\\d+)','i'))||[])[1]||'';
   const courseId=num('courseId'),classId=num('clazzId|classId'),ref=num('taskrefId|examId|workId');
   const label=spans.find(s=>/^《.+》$/.test(s))||field(attr,'所属课程',/剩余时间|[;；]/);
   const name=label.replace(/^《|》$/g,'');
   let time=field(attr,'剩余时间',/[;；]/)||txt(root.querySelector(exam?'dd':'.fr'));
   if(exam&&((time.match(/\d{1,2}[-/.月]\d{1,2}日?\s+\d{1,2}[:：]\d\d/g)||[]).length>=2))time='截止 '+time;
   const identity=[courseId||name,classId,ref||title].join('/');
   if(ids.has(identity))continue;
   ids.add(identity);
   rows.push({courseId,classId,ref,title,status,name,time});
 }
 if(!items.length&&!/暂无(?:相关)?(?:作业|考试|数据)|没有(?:相关)?(?:作业|考试)/.test(txt(body)))return {};
 return {rows,skipped};
})

