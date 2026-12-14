const {JSDOM}=require('./build/domcheck/node_modules/jsdom');
const fs=require('node:fs'),assert=require('node:assert/strict');
const src=fs.readFileSync(process.argv[2]||'assets/read.js','utf8');
function fixture(){
 const dom=new JSDOM('<ul><li id="nav_5673"><a title="作业" href="javascript:void(0)"><span>作业</span></a></li><li id="nav_5674"><a title="考试" href="javascript:void(0)">考试</a></li></ul><iframe></iframe>',{runScripts:'outside-only',url:'https://mooc2-ans.chaoxing.com/mooc2-ans/mycourse/stu'});
 const w=dom.window;
 // jsdom has no layout. Emulate visible menu elements and a hidden loading frame.
 w.HTMLElement.prototype.getClientRects=function(){return this.hidden?[]:[{}]};
 Object.defineProperty(w.HTMLElement.prototype,'innerText',{get(){return this.textContent}});
 Object.defineProperty(w.document,"readyState",{value:"complete"});
 const read=w.eval(src),frame=w.document.querySelector('iframe');
 return {w,frame,read};
}
const tasks='https://mooc1.chaoxing.com/mooc2/work/list', exams='https://mooc1.chaoxing.com/exam-ans/exam/list';
for(const hidden of [false,true]){
 const {w,frame,read}=fixture();
 frame.hidden=hidden;
 for(const [kind,label,url] of [['work','作业',tasks],['exam','考试',exams]]){
  const a=w.document.querySelector('a[title="'+label+'"]');
  a.onclick=e=>{e.preventDefault();frame.src=url;};
  const result=read(kind+'Click');
  console.log(label,hidden?'hidden':'visible',JSON.stringify(result),'frame set:',frame.src===url);
  assert.equal(frame.src,url,'must activate the inner anchor');
  assert.equal(result.frame||read(kind).frame,url);
 }
 w.close();
}
console.log('nested course menu passed');

{
 const {w,read,frame}=fixture();
 const anchor=w.document.querySelector('#nav_5673 a');
 let hits=0;
 anchor.onclick=()=>{hits++;if(hits===2)frame.src=tasks;};
 assert.equal(read('workClick').clicked,true);
 assert.equal(read('work').waiting,true);
 assert.equal(read('workClick').frame,tasks);
 assert.equal(hits,2);
 w.close();
}
{
 const {w,read}=fixture();
 w.performance.getEntriesByType=()=>[
  {initiatorType:'iframe',name:'https://example.org/mooc2/work/list'},
  {initiatorType:'iframe',name:tasks},
  {initiatorType:'script',name:'https://mooc1.chaoxing.com/mooc2/work/list.js'}
 ];
 assert.equal(read('work').frame,tasks);
 assert.equal(read('exam').waiting,true);
 w.close();
}
{
 const {w,read}=fixture();
 w.document.querySelector('#nav_5673 a').href=tasks;
 assert.equal(read('workClick').frame,tasks);
 w.close();
}
console.log('retry, named frames and direct links passed');
