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
 if(route==='home'){$('.hero').outerHTML=journalHero();return loadMood()}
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
 return `<section class="hero card"><div>${label}<h1>How was<br>your day?</h1>
 ${btn('new','Write My Day','pen','primary')}</div>${art()}</section>`;
}
function home(){
 return dateStrip('home')+journalHero()+
 `<section class="card feeling"><div class="spread"><h3>How did it feel?</h3>${btn('tags','Tags','tag','quiet')}</div>
 <div id="dayMood"></div></section>
 ${btn('milestone',icon('flag',22)+'<span class="grow">Add a milestone</span>'+icon('plus',19),'','card milestone full left')}`+chunk('Recent memories')+'<div class="col" id="feed"></div>';
}
function todoView(){
 return dateStrip('todo')+`<section class="card tasks">
 <form id="taskForm" class="row"><input id="newTask" class="grow" maxlength="500" autocomplete="off" enterkeyhint="done" placeholder="Add a task…" aria-label="New task">
 <button class="circle primary" aria-label="Add task" type="submit">${icon('plus')}</button></form>
 <div id="tasks" aria-live="polite"></div></section>`;
}
let draftTasks={};
async function loadTasks(op='list',extra={}){
 const day=selected('todo'),rev=++taskRevision;
 const input=$('#newTask');
 if(op==='list'){
   input.value=draftTasks[day]||'';
   input.oninput=()=>{draftTasks[day]=input.value};
   $('#tasks').replaceChildren();
 }
 const list=await api('tasks',{op,day,...extra});
 if(op==='add'&&draftTasks[day]?.trim()===extra.label){
   delete draftTasks[day];
   if(route==='todo'&&day===selected('todo'))$('#newTask').value='';
 }
 if(rev!==taskRevision||route!=='todo'||day!==selected('todo'))return;
 $('#tasks').innerHTML=list.map(t=>`<div class="item row">
 <label class="row grow"><input type="checkbox" data-task="${esc(t.id)}" ${t.done?'checked':''}>
 <span>${esc(t.label)}</span></label>
 ${ib('removeTask','trash','Delete '+t.label,t.id,'quiet circle')}</div>`).join('');
}
document.addEventListener('submit',async e=>{
 if(e.target.id!=='taskForm')return;
 e.preventDefault();
 const input=$('#newTask'),label=input.value.trim();
 if(!label||e.target.dataset.busy)return;
 e.target.dataset.busy='1';
 try{await loadTasks('add',{label})}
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

let selectedMood={rate:0,tags:[]}, moodRevision=0;
async function loadMood(patch={}){
 const day=selected('home'),rev=++moodRevision,box=$('#dayMood');
 if(!box)return;
 if(!Object.keys(patch).length){
    selectedMood={rate:0,tags:[]};box.replaceChildren();
    box.setAttribute('aria-busy','true');
 }
 const result=await api('mood',{day,...patch});
 if(rev!==moodRevision||!box.isConnected||day!==selected('home'))return;
 selectedMood=result;box.removeAttribute('aria-busy');
 box.innerHTML=rateBar(result.rate)+(result.tags.length?'<div class="mood-tags row wrap">'+result.tags.map(t=>tag(t)).join('')+'</div>':'');
 const preview=$$('#feed .memory').find(b=>b.dataset.v===result.pageId);
 if(preview&&result.summary)preview.outerHTML=memory(result.summary);
}
Object.assign(actions,{
 rate:v=>loadMood({rate:+v===selectedMood.rate?0:+v}),
 tags:()=>{
   if($('#dayMood').hasAttribute('aria-busy'))return;
   modal('Mood tags',`<input id="tags" aria-label="Mood tags" maxlength="240" value="${esc(selectedMood.tags.join(', '))}" placeholder="Calm, grateful, tired…">
   <small>Separate tags with commas.</small>${btn('applyTags','Done','check','primary')}`);
   $('#tags').focus();
 },
 applyTags:async()=>{
    const tags=[...new Set($('#tags').value.split(',').map(t=>t.trim()).filter(Boolean))];
    await loadMood({tags});dismiss();
 },
 milestone:()=>edit('',selected('home'),true)
});
