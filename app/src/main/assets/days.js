'use strict';
// The two tabs remember their selected dates independently. No future journal entries.
const chosenDay={home:'',todo:''};
let calendarMonth='',taskRevision=0;
function selected(tab=route){
 return chosenDay[tab]||stamp.today;
}
function dateStrip(tab){
 const d=selected(tab);
 const current=d===stamp.today;
 const text=fmt(d,{weekday:'short',month:'short',day:'numeric',year:'numeric'});
 return `<div class="date-strip">
 ${ib('stepDay','prev','Previous day',-1)}
 ${btn('calendar',esc(text),'calendar','date-key',d,'aria-label="Choose date, '+text+'"')}
 ${btn('stepDay','','next','circle txt',1,'aria-label="Next day" '+(tab==='home'&&current?'disabled':''))}
 </div>`;
}
function setDay(d){
 if(!['home','todo'].includes(route)||!/^\d{4}-\d{2}-\d{2}$/.test(d)||iso(dt(d))!==d)return;
 if(route==='home'&&d>stamp.today)return;
 chosenDay[route]=d===stamp.today?'':d;
 $('.date-strip').outerHTML=dateStrip(route);
 if(route==='home'){$('.hero').outerHTML=journalHero();return}
 else return loadTasks();
}
function pickDate(month){
 const start=month+'-01',d=dt(start),offset=(d.getDay()+6)%7,n=new Date(d.getFullYear(),d.getMonth()+1,0).getDate();
 calendarMonth=month;
 const future=route==='home'&&month>=stamp.today.slice(0,7);
 modal('Choose a day',`<div class="spread">
 ${ib('browseMonth','prev','Previous month',-1)}
 <button class="month-picker">${fmt(start,{month:'long',year:'numeric'})}<input id="jumpDate" type="date" aria-label="Jump to a date" value="${selected()}" ${route==='home'?'max="'+stamp.today+'"':''}></button>
 ${btn('browseMonth','','next','txt circle',1,'aria-label="Next month" '+(future?'disabled':''))}
 </div><div class="calendar-grid">${[...'MTWTFSS'].map(c=>'<small>'+c+'</small>').join('')}${'<span></span>'.repeat(offset)}
 ${Array.from({length:n},(_,idx)=>{
    const day=shift(start,idx);
    return btn('chooseDay',idx+1,'',(day===selected()?'chosen ':'')+(day===stamp.today?'today':''),day,
       'aria-label="'+day+'" '+(day>stamp.today&&route==='home'?'disabled':''));
 }).join('')}</div>${btn('chooseDay','Today','calendar','full',stamp.today)}`);
 $('#jumpDate').onclick=e=>{
    if(e.target.showPicker){try{e.target.showPicker();e.preventDefault()}catch{}}
 };
 $('#jumpDate').onchange=e=>{if(e.target.value)actions.chooseDay(e.target.value)};
}
function journalHero(){
 const d=selected('home');
 const label=d===stamp.today?(stamp.late?tag('After midnight','moon'):''):tag('Past memory','calendar');
 return `<section class="hero card"><div>${label}<h1>${d===stamp.today?'A page<br>for today':'A day to<br>remember'}</h1>
 ${btn('new','Write my day','pen','primary')}</div>${art()}</section>`;
}
function home(){
 return dateStrip('home')+journalHero()+
 `${btn('milestone',icon('flag',22)+'<span class="grow">Add a milestone</span>'+icon('plus',19),'','card milestone full left')}`+btn('recent','<h2>Recent memories</h2>'+icon('next',20),'','quiet full recent','','aria-controls="feed" aria-expanded="'+!pref.folded+'"')+
 `<div class="col" id="feed" ${pref.folded?'hidden':''}></div>`;
}
actions.recent=async(_,button)=>{
 pref.folded=!pref.folded;
 $('#feed').hidden=pref.folded;
 button.setAttribute('aria-expanded',String(!pref.folded));
 await savePrefs();
};
const priorities=['URGENT','HIGH','MEDIUM','LOW'];
const priorityDot=p=>priorities.includes(p)?`<i class="priority ${p}" role="img" aria-label="${p} priority"></i>`:'';
let draftPriorities={},taskList=[],hold;
function priorityOptions(active){
 return `<div class="levels">${[...priorities,''].map(p=>btn('level',priorityDot(p)+(p||'No priority'),'','',p,'aria-pressed="'+(p===active)+'"')).join('')}</div>`;
}
function priorityButton(){
 const p=draftPriorities[selected('todo')];
 return btn('pickPriority',priorityDot(p)||icon('flag',19),'','quiet circle','','aria-label="Choose priority'+(p?', '+p:'')+'"');
}
function taskSheet(item){
 const day=selected('todo');
 let level=(item?item.priority:draftPriorities[day])||'';
 modal(item?'Edit to-do':'Priority',(item?`<textarea aria-label="Edit task" id="editTask" rows="3" maxlength="500">${esc(item.label)}</textarea><small>Priority</small>`:'')+
   priorityOptions(level)+(item?btn('saveTask','Save changes','check','primary full'):''));
 actions.level=p=>{
   level=p;
   if(item){$('.levels').outerHTML=priorityOptions(p);return}
   draftPriorities[day]=p;dismiss();
   $('#taskForm [data-act=pickPriority]').outerHTML=priorityButton();
   $('#newTask').focus();
 };
 actions.saveTask=async()=>{
   const label=$('#editTask').value.trim();
   if(!label)return say('Enter a task.');
   if(route!=='todo'||day!==selected('todo'))return dismiss();
   await loadTasks('edit',{id:item.id,label,priority:level,previous:item.label,oldPriority:item.priority||''});
   dismiss();
 };
}
actions.pickPriority=()=>taskSheet(null);
actions.taskBin=async()=>{
 const data=await api('aiRecovery');
 if(route!=='todo')return;
 const items=data.trash.filter(x=>x.k.startsWith('todo:'));
 modal('To-do bin',items.map(x=>`<div class="line bin-item">
  <div class="grow"><b>${esc(x.label)}</b><small>${esc(fmt(x.day,{day:'numeric',month:'short',year:'numeric'}))}</small>
  ${priorityDot(x.priority)?`<small class="bin-level">${priorityDot(x.priority)}${esc(x.priority)}</small>`:''}
  ${x.removed?`<small>Deleted ${esc(new Date(x.removed).toLocaleDateString())}</small>`:''}</div>
  ${btn('restoreTodo','Restore','undo','quiet',x.k)}</div>`).join('')||'<p>No deleted to-dos.</p>');
 actions.restoreTodo=async k=>{
   const t=items.find(x=>x.k===k);
   await api('aiResolve',{choice:'restore',k});dismiss();
   if(route==='todo')await setDay(t.day);
   say('To-do restored');
 };
};
function cancelHold(){if(hold)clearTimeout(hold.timer);hold=null}
function openTask(label){
 const item=taskList.find(t=>t.id===label.dataset.editId);
 if(item&&label.isConnected&&$('#overlay').hidden)taskSheet(item);
}
document.addEventListener('pointerdown',e=>{
 cancelHold();
 const label=e.target.closest('[data-edit-id]');
 if(!label||e.button!==0)return;
 hold={x:e.clientX,y:e.clientY,timer:setTimeout(()=>{cancelHold();openTask(label)},480)};
});
document.addEventListener('pointermove',e=>{
 if(hold&&Math.hypot(e.clientX-hold.x,e.clientY-hold.y)>10)cancelHold();
});
for(const event of ['pointerup','pointercancel','scroll'])window.addEventListener(event,cancelHold,true);
window.addEventListener('blur',cancelHold);
document.addEventListener('contextmenu',e=>{
 const label=e.target.closest('[data-edit-id]');
 if(label){e.preventDefault();cancelHold();openTask(label)}
});
document.addEventListener('keydown',e=>{
 const label=e.target.closest('[data-edit-id]');
 if(label&&e.key==='Enter'){e.preventDefault();openTask(label)}
});
document.addEventListener('click',e=>{
 if(e.target.closest('[data-edit-id]')&&!$('#overlay').hidden){e.preventDefault();e.stopPropagation()}
},true);
function todoView(){
 return dateStrip('todo')+`<section class="card tasks">
 <form id="taskForm" class="row"><input id="newTask" class="grow" maxlength="500" autocomplete="off" enterkeyhint="done" placeholder="Add a task…" aria-label="New task">
 ${priorityButton()}<button class="circle primary" aria-label="Add task" type="submit">${icon('plus')}</button></form>
 <div id="tasks" aria-live="polite"></div></section>`;
}
let draftTasks={};
async function loadTasks(op='list',extra={}){
 const day=selected('todo'),rev=++taskRevision;
 const input=$('#newTask');
 if(op==='list'){
   $('#taskForm [data-act=pickPriority]').outerHTML=priorityButton();
   input.value=draftTasks[day]||'';
   input.oninput=()=>{draftTasks[day]=input.value};
   $('#tasks').replaceChildren();
 }
 const list=await api('tasks',{op,day,...extra});
 if(op==='add'&&draftTasks[day]?.trim()===extra.label){
   delete draftTasks[day];delete draftPriorities[day];
   if(route==='todo'&&day===selected('todo'))$('#newTask').value='';
 }
 if(rev!==taskRevision||route!=='todo'||day!==selected('todo'))return;
 taskList=list;
 if(op==='add')$('#taskForm [data-act=pickPriority]').outerHTML=priorityButton();
 $('#tasks').innerHTML=list.map(t=>`<div class="item row">
 <label class="row grow" data-edit-id="${esc(t.id)}" title="Hold to edit"><input type="checkbox" data-task="${esc(t.id)}" ${t.done?'checked':''}>
 ${priorityDot(t.priority)}<span>${esc(t.label)}</span></label>
 ${ib('removeTask','trash','Delete '+t.label,t.id,'quiet circle')}</div>`).join('');
}
document.addEventListener('submit',async e=>{
 if(e.target.id!=='taskForm')return;
 e.preventDefault();
 const input=$('#newTask'),label=input.value.trim();
 if(!label||e.target.dataset.busy)return;
 e.target.dataset.busy='1';
 try{await loadTasks('add',{label,priority:draftPriorities[selected('todo')]||''})}
 catch(err){say(err.message)}
 finally{delete e.target.dataset.busy}
});
document.addEventListener('change',async e=>{
 if(!e.target.matches('[data-task]'))return;
 try{await loadTasks('tick',{id:e.target.dataset.task,done:e.target.checked})}
 catch(err){e.target.checked=!e.target.checked;say(err.message)}
});
function completionText({total,done}){
 return total?Math.round(done*100/total)+'%':'—';
}
async function paintCompletion(){
 const el=$('#taskProgress'),m=month;
 if(!el)return;
 const info=await api('completion',{month:m});
 if(!el.isConnected||m!==month)return;
 el.innerHTML=`<div class="spread"><div><h3>To-dos</h3><small>${info.total?info.done+' of '+info.total+' completed':'No tasks this month'}</small></div><h2>${completionText(info)}</h2></div>
 <progress value="${info.done}" max="${info.total||1}" aria-label="Monthly task completion"></progress>`;
}
Object.assign(actions,{
 stepDay:v=>setDay(shift(selected(),+v)),
 calendar:()=>pickDate(selected().slice(0,7)),
 browseMonth:v=>{const d=dt(calendarMonth+'-01');d.setMonth(d.getMonth()+Number(v));pickDate(iso(d).slice(0,7))},
 chooseDay:d=>{dismiss();return setDay(d)},
 removeTask:id=>loadTasks('remove',{id})
});

actions.milestone=()=>edit('',selected('home'),true);
