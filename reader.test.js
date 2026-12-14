const vm=require('node:vm'),assert=require('node:assert/strict');
const source=require('node:fs').readFileSync('assets/read.js','utf8');
const mockWindow={};function run(mode,pathname,innerText,items={}){
 return vm.runInNewContext(source,{URL,window:mockWindow,location:{pathname,href:'https://mooc1.chaoxing.com'+pathname},document:{body:{innerText},querySelectorAll:q=>(items[q]||[]).map(o=>({getClientRects:()=>[1],closest:()=>null,...o}))}})(mode);
}
let body='筛选：\n全部\n已完成\n未完成\n23/26\n作业5.3 定积分的计算\n未交\n剩余108小时17分钟\n作业5.2 微积分基本公式\n未交\n剩余108小时17分钟\n作业5.1 定积分概念\n未交\n剩余60小时17分钟\n作业4.4 有理函数积分法\n已完成\n智能分析';
let rows=run('work','/mooc2/work/list',body).rows;
assert.equal(rows.length,4);
assert.equal(rows[2].time,'剩余60小时17分钟');
assert.equal(rows[3].status,'已完成');
assert.equal(run('exam','/mooc2/work/list',body).rows,undefined);
assert.equal(run('exam','/exam/list','第一次考试\n待批阅\n第二次考试\n已完成').rows.length,2);
assert.equal(run('work','/mooc2/work/list','加载中').rows,undefined);
assert.equal(run('courses','/','',{iframe:[{src:'https://mooc1.chaoxing.com/visit/courses/study'}]}).frame,'https://mooc1.chaoxing.com/visit/courses/study');
const a={innerText:'高数',href:'https://mooc1.chaoxing.com/visit/stucoursemiddle?courseid=1'};
assert.equal(run('courses','/','',{'a[href]':[a,a]}).courses.length,1);
console.log('reader tests passed');
const title={innerText:'【26秋】高等数学（1）上'};
const cover={click(){this.clicked=true;}};
const card={closest:()=>null,querySelector:q=>q.startsWith('.course-name')?title:cover};
const cards={'.course-list .course, .course-item, .courseItem, .course-list-item, .course-list li, .course-cover':[card]};
assert.equal(run('courses','/visit/courses/study','',cards).courses[0].name,title.innerText);
assert.equal(run('card:'+title.innerText,'/visit/courses/study','',cards).entered,true);
assert.equal(cover.clicked,true);
const portal={'a,span,div':[{innerText:'课程',click(){}}]};
assert.equal(run('portal','/base','',portal).opened,true);
assert.equal(run('portal','/base','',{'input[type=password]':[{}]}).login,true);
const more={href:a.href+'&clazzid=23',innerText:'1',closest:()=>card};
assert.equal(run('courses','/','',{'a[href]':[more]}).courses[0].name,title.innerText);
assert.equal(run('courses','/','',{'a[href]':[more]}).courses[0].id,'1-23');
console.log('auto discovery tests passed');

cover.click=()=>mockWindow.open('/visit/stucoursemiddle?courseid=15');
assert.equal(run('card:'+title.innerText,'/visit/courses/study','',cards).target,'https://mooc1.chaoxing.com/visit/stucoursemiddle?courseid=15');
assert.equal(mockWindow.open,undefined);
cover.click=()=>mockWindow.open('https://example.org/course/');
assert.equal(run('card:'+title.innerText,'/visit/courses/study','',cards).target,undefined);
const frame='https://mooc1.chaoxing.com/mooc2/work/list';
assert.equal(run('workClick','/mycourse/stu','',{iframe:[{src:frame}]}).frame,frame);
let clicked=false;
const menu={'a':[{innerText:'作业',click:()=>clicked=true}]};
assert.ok(run('workClick','/mycourse/stu','',menu).clicked&&clicked);
assert.equal(run('examClick','/mycourse/stu','',menu).clicked,undefined);
console.log('navigation tests passed');

