'use strict';
let launcher=0,studioTab='skins';
function studio(){
 const tabs=[['skins','Skins'],['icons','App icons'],['grounds','Backgrounds']];
 const controls=tabs.map(([key,label])=>btn('studioTab',label,'','quiet',key,'aria-pressed="'+(studioTab===key)+'"')).join('');
 let choices;
 if(studioTab==='skins')choices=skins.map((s,i)=>skinPreview(i)).join('');
 if(studioTab==='icons')choices=covers.map(([name,bg,angle,paths],i)=>{
   const art=`<svg aria-hidden="true" class="cover" viewBox="0 0 108 108"><rect width="108" height="108" fill="${bg}"/><g transform="rotate(${angle} 54 54)">${paths.map(([fill,d])=>`<path fill="${fill}" d="${d}"/>`).join('')}</g></svg>`;
   return option('iconChoice',i,launcher===i,name,art);
 }).join('');
 if(studioTab==='grounds'){
   const selected=pref.bg<0?skins[pref.skin][10]:pref.bg;
   choices=grounds.map((label,i)=>{
    if(i===13&&!pref.wall)return '';
    const bg=i===13?'style="background-image:url(/wall?v='+Number(pref.wall)+');background-size:cover"':'';
    return option('ground',i,selected===i,label,`<span class="swatch g${i}" ${bg}></span>`);
   }).join('');
 }
 return `<div class="row studio-title">${ib('go','back','Back to Settings','settings')}<h1>Studio</h1></div>
 <div class="segments">${controls}</div>
 ${studioTab==='grounds'?btn('wall','Use my own wallpaper','photo','full'):''}
 <div class="grid gallery ${studioTab}">${choices}</div>`;
}
function option(action,id,on,name,content){
 return btn(action,`<span class="preview">${content}${on?'<span class="badge">'+icon('check',14)+'</span>':''}</span><b>${esc(name)}</b>`,'','choice quiet',id,`aria-pressed="${on}" aria-label="${esc(name)}"`);
}
function skinPreview(i){
 const [name,,,,,,,,,,pattern]=skins[i];
 const date=fmt(stamp.today,{weekday:'short',day:'numeric',month:'short'});
 const panel=`<span aria-hidden="true" style="${colors(i)}" class="sample-screen g${pattern}" data-theme="${i}">
  <span class="sample-head">${token(5,i,15)}KeepSake<span class="grow"></span>${icon('find',10,i)}${icon('music',10,i)}</span>
  <span class="sample-date">${icon('prev',9,i)}${date}${icon('next',9,i)}</span>
  <span class="sample-hero"><span>How was<br>your day?<em>Write My Day</em></span>${art(i)}</span>
  <span class="sample-title">Recent memories</span>
  <span class="sample-line">${token(4,i,21)}<span></span></span>
 </span>`;
 return option('skin',i,pref.skin===i,name,panel);
}
Object.assign(actions,{
 studioTab:key=>{studioTab=key;$('main').innerHTML=studio();window.scrollTo(0,0)},
 iconChoice:async i=>{
   if(launcher===+i)return;
   launcher=await api('icon',{index:+i});
   if(route==='studio')$('main').innerHTML=studio();
   say('Your launcher may take a moment to update.');
 }
});
