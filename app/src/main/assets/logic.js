'use strict';
const moods=['Rough','Low','Okay','Good','Lovely'];
const dt=d=>new Date(d+'T12:00:00');
const iso=d=>[d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-');
const shift=(day,by)=>{const d=dt(day);d.setDate(d.getDate()+by);return iso(d)};
const fmt=(day,opts={month:'short',day:'numeric'})=>dt(day).toLocaleDateString('en-US',opts);
function quarter(day,by=0){
 const d=dt(day),m=Math.floor(d.getMonth()/3)*3+by*3;
 const start=new Date(d.getFullYear(),m,1,12),end=new Date(d.getFullYear(),m+3,0,12);
 return {start:iso(start),end:iso(end),name:'Q'+(1+start.getMonth()/3)+' · '+start.getFullYear()};
}
function streak(rows,today){
 const valid=new Set(rows.filter(e=>e.earned&&e.day<=today).map(e=>e.day));
 let d=valid.has(today)?today:shift(today,-1),active=0,best=0;
 while(valid.has(d)){active++;d=shift(d,-1)}
 for(const day of valid)if(!valid.has(shift(day,-1))){
   let n=1;while(valid.has(shift(day,n)))n++;best=Math.max(best,n);
 }
 return {active,best};
}
function mostCommon(keys){
 const counts=new Map();
 for(const k of keys) counts.set(k,(counts.get(k)||0)+1);
 return [...counts].sort((a,b)=>b[1]-a[1])[0]||[];
}
function daily(rows){
 const days=new Map();
 for(const r of rows)if(!days.has(r.day)||!days.get(r.day).rate)days.set(r.day,r);
 return [...days.values()];
}
function recap(rows,q){
 const entries=rows.filter(e=>e.day>=q.start&&e.day<=q.end),pages=entries.filter(e=>!e.moodOnly),days=daily(pages);
 const [mood,count]=mostCommon(daily(entries).filter(e=>e.rate).map(e=>e.rate));
 const [skin]=mostCommon(pages.map(e=>e.skin));
 return {pages,days,words:pages.reduce((n,e)=>n+e.words,0),mood,count,skin,
   tag:mostCommon(entries.flatMap(e=>e.tags||[]))[0],chapters:pages.filter(e=>e.chapter),
   pics:pages.filter(e=>e.favorite||e.photo).sort((a,b)=>Number(!!b.favorite)-Number(!!a.favorite)).slice(0,4)};
}
function insights(rows,day){
 const days=daily(rows),byDay=Array.from({length:7},()=>[]);
 for(const e of days)if(e.rate)byDay[dt(e.day).getDay()].push(e.rate);
 const mean=a=>a.reduce((s,n)=>s+n,0)/a.length;
 let notes=[];
 const ranks=byDay.map((a,i)=>({i,n:a.length,m:mean(a)})).filter(v=>v.n>=2).sort((a,b)=>b.m-a.m);
 if(ranks.length>1&&ranks[0].m>ranks[1].m)notes.push('Your highest ratings tend to fall on '+['Sundays','Mondays','Tuesdays','Wednesdays','Thursdays','Fridays','Saturdays'][ranks[0].i]+'.');
 const rainy=rows.filter(e=>e.sound==='rain'),other=rows.filter(e=>!e.moodOnly&&e.sound!=='rain');
 if(rainy.length>=3&&other.length>=3&&mean(rainy.map(e=>e.words))>mean(other.map(e=>e.words))*1.1)
    notes.push('You tend to write longer pages with the rain playing.');
 const n=daily(rows.filter(e=>!e.moodOnly)).filter(e=>e.day>shift(day,-7)&&e.day<=day).length;
 if(n)notes.push('You kept a memory on '+n+(n===1?' day':' days')+' this past week.');
 const late=rows.filter(e=>e.late).length;
 if(late>1)notes.push(late+' of your pages came together after midnight.');
 return notes;
}
if(typeof module!=='undefined')module.exports={shift,quarter,streak,recap,insights,daily};
