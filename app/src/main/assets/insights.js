'use strict';
let month='';
const tiles=['#9bb6e3','#c0a6da','#f5cf76','#ff9c78','#f46a7c'];
function statsView(){
 const day=month+'-01',d=dt(day),start=(d.getDay()+6)%7,count=new Date(d.getFullYear(),d.getMonth()+1,0).getDate();
 const entries=rows.filter(r=>r.day.startsWith(month)),days=daily(entries),written=daily(entries.filter(e=>!e.moodOnly)),s=streak(rows,stamp.today);
 const notes=insights(rows,stamp.today);
 const prev=quarter(stamp.today,-1);
 const ready=pref.seen!==prev.start&&rows.some(e=>e.day>=prev.start&&e.day<=prev.end);
 return title('Gentle insights',tag(s.active+' day streak','flame'))+
 `<div class="col"><div class="card col">
 <div class="spread">${ib('month','prev','Previous month',-1)}<h3>${fmt(day,{month:'long',year:'numeric'})}</h3>${month<stamp.today.slice(0,7)?ib('month','next','Next month',1):'<div style="width:42px"></div>'}</div>
 <div class="mosaic">${[...'MTWTFSS'].map(n=>`<small>${n}</small>`).join('')}${'<span></span>'.repeat(start)}
 ${Array.from({length:count},(_,i)=>{
   const date=shift(day,i),e=days.find(v=>v.day===date);
   return btn('day',i+1,'',e?.rate?'':'blank',date,`aria-label="${date} ${moods[e?.rate-1]||''}" ${date>stamp.today?'disabled':''} style="${e?.rate?'background:'+tiles[e.rate-1]:''}"`);
 }).join('')}</div>
 <div class="spread wrap">${moods.map((m,i)=>`<small><b style="color:${tiles[i]}">●</b> ${m}</small>`).join('')}</div></div>
 <div class="card" id="taskProgress" aria-live="polite"></div>
 <div class="grid">${[[written.length,'Days this month'],[entries.reduce((a,b)=>a+b.words,0),'Words this month'],[s.best,'Best streak'],[rows.filter(e=>e.chapter).length,'Milestones']].map(([n,t])=>`<div class="card"><h1>${n.toLocaleString()}</h1><small>${t}</small></div>`).join('')}</div>
 ${notes.length?`<div class="card col"><h3>Little patterns</h3>${notes.map(n=>`<div class="row">${icon('spark')}<p>${esc(n)}</p></div>`).join('')}</div>`:empty('Patterns take time','As you write, this is where your habits and happiest weekdays will appear.')}
 ${btn('go','Core Memories','core','full','core')}
 ${ready?btn('wrapped',prev.name+' Wrapped','spark','full',-1):''}
 ${btn('wrapped','Preview my quarter','spark','primary',0)}</div>`;
}
function chapterCard(s){
 return btn('edit',`<div class="row">${icon('core')}<span class="cap">${fmt(s.day,{day:'numeric',month:'long',year:'numeric'})}</span></div>
 ${s.cover||s.photo?photo(s.cover||s.photo):art()}<h2>${esc(s.chapter)}</h2><p>${esc(s.title||s.excerpt)}</p>`,'','card chapter',s.id);
}
async function wrapped(v){
 const by=Number(v),q=quarter(stamp.today,by),a=recap(rows,q);
 if(by===-1){pref.seen=q.start;await savePrefs()}
 const slides=[];
 const add=(label,visual,headline,caption)=>slides.push(`<section class="slide"><div class="card col"><div class="cap">${label}</div><div>${visual}</div><h1>${esc(headline)}</h1><p>${esc(caption)}</p></div></section>`);
 add('KeepSake · '+q.name,art(),a.days.length+' days kept',by===0?'Your quarter so far':'From '+fmt(q.start)+' to '+fmt(q.end));
 if(a.pages.length||a.mood){
   if(a.pages.length)add('In your own words',icon('pen',64),a.words.toLocaleString()+' words','Across '+a.pages.length+(a.pages.length===1?' page.':' pages.'));
   if(a.mood)add('Your most frequent mood',token(a.mood,pref.skin,119),moods[a.mood-1],a.count+(a.count===1?' day':' days')+(a.tag?' · '+a.tag:''));
   if(skins[a.skin])add('Your favorite look',`<div style="${colors(a.skin)}">${art(a.skin)}</div>`,skins[a.skin][0],'Your most-used skin on saved pages.');
   const featured=[...a.chapters.slice(0,4),...a.pics];
   for(const r of new Map(featured.map(p=>[p.id,p])).values())await api('open',{id:r.id});
   for(const c of a.chapters.slice(0,4))add('Milestone',c.cover?photo(c.cover):icon('core',80),c.chapter,fmt(c.day,{day:'numeric',month:'long'}));
   if(a.pics.length)add('The little things',`<div class="grid">${a.pics.map(p=>photo(p.favorite||p.photo)).join('')}</div>`,'In pictures','Favorite photos first, then recent snapshots.');
 }else add('A blank chapter',token(4,pref.skin,86),'Room to grow','Your regular journal pages for this quarter will appear here.');
 const o=$('#overlay');
 o.innerHTML=`<div class="story"><div class="spread">${ib('wrapped','prev','Earlier quarter',by-1)}<b>${q.name}</b>${by<0?ib('wrapped','next','Later quarter',by+1):''}${ib('dismiss','close','Close recap')}</div>
 <div class="slides">${slides.join('')}</div><div class="spread">${ib('slide','prev','Previous story',-1)}<span id="position">1 / ${slides.length} · Swipe</span>${ib('slide','next','Next story',1)}</div></div>`;
 o.hidden=false;
 const rail=$('.slides'),pos=$('#position'),index=()=>Math.round(rail.scrollLeft/rail.clientWidth);
 rail.onscroll=()=>{pos.textContent=(index()+1)+' / '+slides.length};
 actions.slide=value=>{if(index()===slides.length-1&&+value===1)return dismiss();rail.scrollTo({left:(index()+Number(value))*rail.clientWidth,behavior:pref.lite?'auto':'smooth'})};
}
Object.assign(actions,{wrapped,month:v=>{
 const d=dt(month+'-01');d.setMonth(d.getMonth()+Number(v));month=iso(d).slice(0,7);$('main').innerHTML=statsView();return paintCompletion();
}});
