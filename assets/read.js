(function(mode){
 const all=q=>Array.from(document.querySelectorAll(q)).filter(e=>e.getClientRects().length);
 const text=e=>(e&&(e.innerText||e.title)||'').trim();
 const frames=all('iframe').map(e=>e.src).filter(Boolean);
 const page=location.pathname;
 // A comma-separated selector returns document order: the li precedes its own link.
 const nav=name=>{
   const matches=e=>text(e)===name||e.title===name;
   for(const selector of ['[id^="nav_"] a','a','[role=tab]','li']){
     const item=all(selector).find(matches);
     if(item)return item;
   }
 };
 const here=(nav('作业')||nav('考试'))&&/course|mooc2-ans/i.test(page);
 const clean=s=>(s||'').split('\n').map(v=>v.trim()).find(v=>v&&!/^\d+$|^(课程|课程门户|首页|进入课程|学习中|已结课)$/.test(v))||'';
 const currentName=()=>clean(document.title)||all('.courseName,.course-name,.course_name,h1,.course-info h3').map(e=>clean(text(e))).find(Boolean)||'';
 if(mode==='portal'){
   if(all('input[type=password]').length)return {login:true};
   const frame=frames.find(s=>/\/(?:visit\/courses|course\/|mycourse\/|space\/index|courseList)/i.test(s));
   if(frame)return {frame};
   const link=nav('课程')||nav('我的课程')||all('a,span,div').find(e=>text(e)==='课程');
   if(link){link.click();return {opened:true};}
   return {};
 }
 if(mode==='courses'||mode.indexOf('card:')===0){
   
   const courses=[];
   for(const a of all('a[href]').concat(all('[data-url]').map(e=>{
     let url;try{url=new URL(e.getAttribute('data-url'),location.href).href;}catch(_){return null;}
     return {href:url,title:e.title,innerText:e.innerText,closest:q=>e.closest(q)};
   }).filter(Boolean))){
     if(!/\/(?:mycourse\/(?:stu(?:dentcourse)?|student)|course\/stu|visit\/stucoursemiddle)(?:[/?]|$)/i.test(a.href))continue;
     const card=a.closest('.course,.course-item,.courseItem,.course-list-item,li');
     const heading=card&&card.querySelector('.course-name,.courseName,.course-name a,h3');
     const name=clean(heading&&heading.title)||clean(text(heading))||clean(a.title)||clean(text(a))||clean(text(card));
     const ids=key=>(a.href.match(new RegExp('[?&]'+key+'=(\\d+)','i'))||[])[1]||'';
     const id=ids('courseid')?ids('courseid')+'-'+ids('(?:clazzid|classid)'):'';
     if(!courses.some(c=>c.url===a.href||(id&&id===c.id)))courses.push({name:(name||'课程 '+(courses.length+1)).slice(0,100),url:a.href,id});
   }
   if(courses.length)return {courses};
   if(!here){
     const cards=all('.course-list .course, .course-item, .courseItem, .course-list-item, .course-list li, .course-cover');
     for(const card of cards){
       const outer=card.closest('.course,.course-item,.courseItem,.course-list-item,li')||card;
       const heading=outer.querySelector('.course-name,.courseName,h3,.course-title');
       const name=clean(heading&&heading.title)||clean(text(heading));
       const link=outer.querySelector('.course-cover a,.course-name a,h3 a')||outer.querySelector('.course-cover');
       if(!name||!link||courses.some(c=>c.name===name))continue;
       if(mode==='card:'+name){
         if(link.tagName==='A')link.target='_self';
         // Course tiles often open a separate tab. Resolve that navigation in the same reader.
         const original=window.open;
         let target='';
         try{
           window.open=url=>{
             const dest=new URL(url,location.href);
             if(dest.protocol==='https:'&&/\.chaoxing\.com$/i.test(dest.hostname)&&/course|mooc2-ans/i.test(dest.pathname))target=dest.href;
             return null;
           };
           link.click();
         }finally{window.open=original;}
         return target?{target}:{entered:true};
       }
       courses.push({name,url:location.href,card:true});
     }
     if(courses.length)return {courses};
   }
   const frame=frames.find(s=>/\/(?:visit\/courses|course\/|mycourse\/|space\/index|courseList)/i.test(s));
   if(frame&&!/mycourse\/stu/i.test(page))return {frame};
   if(here)return {current:true,name:currentName()};
   return {};
 }
 const exam=mode.indexOf('exam')===0;
 const kind=exam?'考试':'作业';
 const match=exam?/\/exam(?:s|ination|-ans)?(?:\/|list)|\/test\/list/i:/\/work(?:\/|list)|\/homework/i;
 const isList=s=>{
   try{const u=new URL(s,location.href);return u.protocol==='https:'&&/\.chaoxing\.com$/i.test(u.hostname)&&match.test(u.pathname);}
   catch(_){return false;}
 };
 const listFrame=()=>Array.from(document.querySelectorAll('iframe')).map(e=>e.src).find(isList);
 const frame=listFrame();
 if(mode.endsWith('Click')){
   if(frame)return {frame};
   const link=here&&nav(kind);
   if(link){
     if(document.readyState==='loading')return {};
     if(isList(link.href))return {frame:link.href};
     link.click();
     const opened=listFrame();
     if(opened)return {frame:opened};
     return {clicked:true,name:currentName(),element:link.tagName};
   }
   if(match.test(page))return {direct:true};
   return {};
 }
 if(frame)return {frame};
 if(here){
   // A named iframe can navigate without changing its src attribute.
   const entries=window.performance&&window.performance.getEntriesByType?window.performance.getEntriesByType('resource'):[];
   const loaded=entries.reverse().find(e=>e.initiatorType==='iframe'&&isList(e.name));
   if(loaded)return {frame:loaded.name};
   return {waiting:true,frames:document.querySelectorAll('iframe').length};
 }
 if(!match.test(page))return {};
 const body=text(document.body);
 if(!body)return {};
 const lines=body.split(/\n+/).map(s=>s.trim()).filter(Boolean);
 const status=/^(未交|未提交|未完成|待完成|未开始|未参加|未考|进行中|待考试|已完成|待批阅|已批阅|已提交|已交|已结束|已过期)$/;
 const rows=[];
 for(let i=1;i<lines.length;i++){
   if(!status.test(lines[i])||/^(全部|已完成|未完成|筛选|筛选：|筛选:)$/.test(lines[i-1]))continue;
   let name=lines[i-1],details=[];
   if(/^(剩余|截止|开始时间|考试时间)/.test(name)&&i>=2){details.push(name);name=lines[i-2];}
   if(status.test(name)||name.length>160)continue;
   for(let j=i+1;j<lines.length&&j<=i+6&&!status.test(lines[j]);j++){
     if(status.test(lines[j+1]||''))break;
     details.push(lines[j]);
   }
   rows.push({title:name,status:lines[i],time:details.join(' ').slice(0,400)});
 }
 return rows.length||/暂无|没有相关|还没有|无相关|尚无|没有[任何]*[作考][业试]/.test(body)?{rows}:{};
})

