'use strict';
const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)];
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const pending=new Map(),actions={};
let seq=0,route='home',stamp={},rows=[],page=null,privateMode=false,offset=0,search='',timer,revision=0;
const pref={skin:0,bg:-1,vol:.38,sound:'silent',cut:0,lite:false};
let playing=false;
const api=(op,args={})=>new Promise((resolve,reject)=>{
 pending.set(++seq,{resolve,reject});Keep.call(seq,op,JSON.stringify(args));
});
window.receive=(id,err,result)=>{
 const p=pending.get(id);if(!p)return;
 pending.delete(id);if(err)p.reject(Error(err));else p.resolve(result);
};
function say(message){
 if(!message||message==='Cancelled')return;
 clearTimeout(timer);$('#note').textContent=message;$('#note').hidden=false;
 timer=setTimeout(()=>$('#note').hidden=true,3300);
}
function btn(action,label,ico='',cls='',value='',attrs=''){
 return `<button type="button" data-act="${action}" data-v="${esc(value)}" class="${cls}" ${attrs}>${ico?icon(ico):''}${label}</button>`;
}
const ib=(a,name,label,v='',cls='txt circle')=>btn(a,'',name,cls,v,`aria-label="${esc(label)}" title="${esc(label)}"`);
const chunk=(t,right='')=>`<div class="section"><h2>${t}</h2>${right}</div>`;
const tag=(s,k='')=>`<span class="chip">${k?icon(k,15):''}${esc(s)}</span>`;
const photo=(id,cls='')=>`<img class="${cls}" loading="lazy" src="/photo/${esc(id)}" alt="Memory photo">`;
function modal(t,content){
 $('#overlay').innerHTML=`<div role="dialog" aria-modal="true" class="sheet col"><div class="spread"><h2>${esc(t)}</h2>${ib('dismiss','close','Close')}</div>${content}</div>`;
 $('#overlay').hidden=false;
}
function dismiss(){
 if($('#overlay').dataset.busy)return;
 $('#overlay').hidden=true;$('#overlay').replaceChildren();
}
actions.dismiss=dismiss;
function confirmAction(t,body,label,fn){
 modal(t,`<p>${esc(body)}</p>${btn('confirm',esc(label),'check','primary full')}`);
 actions.confirm=async()=>{dismiss();await fn()};
}
document.addEventListener('click',async e=>{
 const el=e.target.closest('[data-act]');
 if(!el){if(e.target===$('#overlay'))dismiss();return}
 if(el.dataset.busy||$('#overlay').dataset.busy)return;
 try{el.dataset.busy='yes';await actions[el.dataset.act](el.dataset.v,el,e)}
 catch(err){say(err.message)}
 finally{delete el.dataset.busy}
});
window.addEventListener('unhandledrejection',e=>say(e.reason.message));
const colors=i=>{
 const s=skins[i];
 return ['bg','paper','ink','accent','tint','line','dim','head','font'].map((k,j)=>'--'+k+':'+s[j+1]).join(';')+
 ';--base-ink:'+s[3]+';--base-dim:'+s[7]+';--base-accent:'+s[4]+';--radius:'+ [22,23,18,2,18,2,31,18,10,8,0,2,26,9][i]+'px;--contrast:'+(i===3||i===4||i===13?'#161427':'white');
};
function appearance(){
 if(!skins[pref.skin])pref.skin=0;
 const i=pref.skin,g=$('#ground'),bg=pref.bg<0?skins[i][10]:pref.bg;
 document.documentElement.setAttribute('style',colors(i));document.body.dataset.s=i;document.body.classList.toggle('night-paper',bg===15||bg===16);
 document.body.classList.toggle('lite',!!pref.lite);g.className='g'+bg;
 g.style.backgroundImage=bg===13?`url(/wall?v=${Number(pref.wall)})`:'';
 g.innerHTML='';
 if(!pref.lite&&[2,3,4,6,7,9,11].includes(bg))for(let j=0;j<(bg===6?4:7);j++)
   g.insertAdjacentHTML('beforeend',`<i style="left:${(j*43)%100}%;animation-duration:${(bg===9?3:19)+j%6}s;animation-delay:-${j*5}s"></i>`);
 api('color',{skin:i,color:skins[i][1],dark:[3,4,13].includes(i)});
}
async function savePrefs(){stamp=await api('prefs',pref)}
function header(){
 $('header').innerHTML=`<div class="brand">${token(5,pref.skin,37)}KeepSake</div>
 <div class="row">${(route==='home'?ib('search','find','Search journal'):route==='marks'?ib('search','find','Search milestones'):route==='todo'?ib('taskBin','trash','To-do bin'):'')+ib('unlock','lock','Vault')+soundButton()}</div>`;
}
function nav(){
 $('nav').innerHTML=[['home','book','Journal'],['marks','flag','Milestones'],['stats','stats','Insights'],['todo','todo','To-do'],['settings','settings','Settings']].map(([key,k,label])=>
 btn('go',icon(k,23)+label,'','tab '+((route===key||(route==='markSearch'&&key==='marks')||(route==='core'&&key==='stats'))?'on':''),key)).join('');

}
const title=(t,sub='')=>`<div class="spread" style="margin:10px 0 18px"><h1>${t}</h1>${sub}</div>`;
const empty=(t,s)=>`<div class="card empty row">${art()}<div><h3>${t}</h3><p>${s}</p></div></div>`;
function rateBar(rate=0){
 return `<div class="ratings">${moods.map((m,i)=>btn('rate',token(i+1)+m,'','mood '+(rate===i+1?'selected':''),i+1,`aria-pressed="${rate===i+1}"`)).join('')}</div>`;
}
function memory(s){
 return btn('edit',`<div class="spread"><span class="cap">${fmt(s.day,{weekday:'short',month:'short',day:'numeric',year:'numeric'})}</span>
 ${s.rate?token(s.rate,pref.skin,34):icon('book',24)}</div>
 <div class="row"><div class="grow"><h3>${esc(s.title||s.chapter||'My day')}</h3><p class="snippet">${esc(s.excerpt||(s.count?s.count+' attachments':moods[s.rate-1]||'A small moment'))}</p></div>
 ${s.photo?photo(s.photo):''}</div><div class="row wrap">${s.late?tag('After midnight','moon'):''}${!s.earned?tag('Past memory','calendar'):''}${s.chapter?tag(s.chapter,'core'):''}${(s.tags||[]).slice(0,3).map(t=>tag(t)).join('')}</div>`,'','card memory',s.id);
}
async function feed(more=false){
 const target=$('#feed'),r=route,id=++revision;
 if(!target)return;
 if(!more)offset=0;
 const data=await api('list',{offset,hidden:r==='vault',q:r==='search'||r==='markSearch'?search:'',core:r==='core',regular:r==='search',anniversary:r==='anniversary',milestones:r==='marks'||r==='markSearch'});
 const matching=r==='home'&&!more&&await api('hasAnniversary');
 if(id!==revision||route!==r)return;
 if(r==='home'&&!more){
   const header=$('.memory-heading');
   if(header){
     header.querySelector('[data-act=anniversary]')?.remove();
     if(matching)header.insertAdjacentHTML('beforeend',btn('anniversary','On this day','','anniversary-link'));
   }
 }
 if(!more)target.innerHTML='';
 $('#load')?.remove();offset+=data.length;
 if(!offset)target.innerHTML=r==='anniversary'?empty('No memories from earlier years','Come back another day.'):r==='markSearch'?empty('No matching milestones','Try another title or word.'):r==='marks'?'<div class="first-memory">'+icon('flag',30)+'<div><h3>Your first milestone</h3><p>Save a first, a small win or a turning point.</p></div></div>':r==='home'?'<div class="first-memory">'+icon('book',30)+'<div><h3>Your first page awaits</h3><p>Save a thought, photo or voice note.</p></div></div>':r==='search'?empty('No matching pages','Try another word or mood tag.'):r==='vault'?empty('Under lock and key','Private pages stay out of search, insights and Wrapped.'):r==='core'?empty('The start of a chapter','Open Milestones to start your timeline.'):empty('Your first page awaits','A line, a photo or a little voice note is enough.');
 else{
   target.insertAdjacentHTML('beforeend',data.map(r==='marks'||r==='markSearch'?milestoneRow:r==='core'?chapterCard:memory).join(''));
   if(data.length===12)target.insertAdjacentHTML('beforeend',btn('more',r==='marks'||r==='markSearch'?'More milestones':'More memories','next','full','','id="load"'));
 }
}
async function go(to='home'){
 const id=++revision;
 if(privateMode&&to!=='vault'){hideUndo();await api('lock');privateMode=false}
 if(!privateMode)await api('clear');
 if(id!==revision)return;
 if(route==='editor')disposeEditor();
 savedRange=null;page=null;route=to;
 document.body.classList.remove('editor');$('main').oninput=null;
 stamp=await api('clock');
 rows=['core','stats'].includes(to)?await api('list',{stats:true}):[];
 if(id!==revision)return;
 header();nav();let view='';
 if(to==='home'){if(selected('home')>stamp.today)chosenDay.home='';view=home()}
 if(to==='marks'){if(selected('marks')>stamp.today)chosenDay.marks='';view=milestones()}
 if(to==='todo')view=todoView();

 if(to==='anniversary')view=title('On this day',ib('go','back','Back to Journal','home'))+
   '<p>'+esc(fmt(stamp.today,{month:'long',day:'numeric'}))+' in earlier years</p><div id="feed" class="col anniversary-feed"></div>';
 if(to==='settings'){section='';view=settings()}
 if(to==='stats'){month=stamp.today.slice(0,7);view=statsView()}
 if(to==='markSearch')view=title('Find a milestone',ib('go','back','Back to milestones','marks'))+`<input id="query" type="search" aria-label="Search milestones" placeholder="Search milestones" value="${esc(search)}"><div class="col marks-list" id="feed" style="margin-top:18px"></div>`;
 if(to==='search')view=title('Find a memory')+`<input id="query" type="search" placeholder="Words, chapter or tag" value="${esc(search)}"><div class="col" id="feed" style="margin-top:18px"></div>`;
 if(to==='core')view=title('Core Memories',btn('wrapped','Wrapped','spark','',0))+`<p>The days that changed things.</p><div id="feed" class="col timeline"></div>`;
 if(to==='vault'){
    $('header').innerHTML=ib('go','back','Close vault','home')+tag('Private vault','lock')+ib('go','lock','Lock now','home');
    $('nav').innerHTML=btn('new','New private page','pen','primary','', 'style="grid-column:1/-1"');
    view=title('For your eyes only')+'<div id="feed" class="col"></div>';
 }
 $('main').innerHTML=view;window.scrollTo(0,0);
 if(to==='search'||to==='markSearch'){
    let timeout;
    $('#query').oninput=e=>{search=e.target.value;clearTimeout(timeout);timeout=setTimeout(()=>{if(route===to)feed()},180)};
    $('#query').focus();
 }

 if(to==='todo')await loadTasks();
 if(to==='stats')await paintCompletion();
 if(id===revision&&$('#feed'))await feed();
}
Object.assign(actions,{
 go,anniversary:()=>go('anniversary'),more:()=>feed(true),search:()=>{search='';return go(route==='marks'?'markSearch':'search')},
 day:async d=>{
   const entries=await api('list',{day:d,regular:true});
   if(entries.length>1)return modal(fmt(d),entries.map(memory).join(''));
   return edit(entries[0]?.id,d);
 },
 new:()=>privateMode?edit('',stamp.today):actions.day(route==='home'?selected('home'):stamp.today),
 edit:id=>{dismiss();return edit(id)},
});
window.goBack=()=>{
 if(!$('#overlay').hidden)return dismiss();
 if(route==='editor'&&$('#commandMenu'))return closeMenu();
 if(route==='editor')return $('#formatPanel')?closeFormat():leaveEditor();
 if(route==='settings'&&section)return actions.section(sections[section][2]||'');
 if(route==='markSearch')return go('marks');
 if(route==='core')return go('stats');
 if(route!=='home')return go('home');
 api('exit');
};
window.wake=async(resumed=false)=>{
 if(!stamp.today){if(resumed)await boot(true);return}
 if(resumed){lastTouch=Date.now();document.body.classList.remove('resting')}
 if(resumed)api('color',{skin:pref.skin,color:skins[pref.skin][1],dark:[3,4,13].includes(pref.skin)});
 const current=await api('clock'),changed=current.today!==stamp.today||current.late!==stamp.late;
 stamp=current;
 if(changed&&['home','todo','marks','anniversary'].includes(route))await go(route);
 else if(resumed&&$('#overlay').hidden&&!privateMode){
   if(route==='todo')await loadTasks();
   if(route==='home'||route==='core'||route==='marks'||route==='anniversary')await feed();
   if(route==='settings'&&section==='preferences')await refreshReminder();
   if(route==='settings'&&section==='encrypted')await refreshSchedule();
   if(route==='stats')await go('stats');
 }
 if(resumed&&playing)syncAudio();
 if(resumed)await visit();
};
window.sleepApp=async relock=>{
 if(privateMode)hideUndo();
 document.body.classList.add('resting');
 if(recording){stopMeter();recording=false;recordUI();endCapture()}
 if(tape||pausedVoice)tapeDone();
 if(relock)$$('input[type=password]').forEach(el=>el.value='');
 if(relock&&$('#pin')){$('#pin').value='';if($('#again'))$('#again').value=''}
 if(relock&&privateMode){
   disposeEditor();savedRange=null;actions.confirm=null;
   $('#overlay').hidden=true;$('#overlay').replaceChildren();privateMode=false;page=null;
   $('main').replaceChildren();await go();
 }
};
