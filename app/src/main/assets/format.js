'use strict';
const faces={Hand:'Handwritten',Mono:'Typewriter',Lora:'Cozy serif',Round:'Rounded',DM:'Clean sans',Fraunces:'Storybook',Play:'Bookplate',Space:'Grotesk'};
const markup=new Set(['B','STRONG','I','EM','DEL','S','STRIKE','U','DIV','P','BR','SPAN','FONT','SUB','SUP','H1','H2','H3','BLOCKQUOTE','UL','OL','LI','HR']);
function clean(html){
 const source=document.createElement('template');source.innerHTML=html||'';
 const dest=document.createElement('div');
 function copy(parent,child){
   if(child.nodeType===3){parent.appendChild(document.createTextNode(child.data));return}
   if(child.nodeType!==1)return;
   if(child.hasAttribute('data-attachment')){
      const id=child.dataset.attachment;
      if(page?.media.some(m=>m.id===id&&m.type!=='audio')){
        const node=document.createElement('span');node.dataset.attachment=id;parent.appendChild(node);
      }
      return;
   }
   if(child.hasAttribute('data-voice')){
      // Persist only a reference to an audio file owned by this page.
      const id=child.dataset.voice;
      if(page?.media.some(m=>m.id===id&&m.type==='audio')){
        const node=document.createElement('span');
        node.dataset.voice=id;parent.appendChild(node);
      }
      return;
   }
   if(!markup.has(child.tagName)){for(const n of child.childNodes)copy(parent,n);return}
   const node=document.createElement(child.tagName);
   for(const k of ['fontWeight','fontStyle','textDecorationLine','color','backgroundColor','fontSize','fontFamily']){
      const value=child.style[k];
      if(value&&/^[a-z0-9# ,.()%'"-]+$/i.test(value)&&!/(var|url|attr|calc)\(/i.test(value))node.style[k]=value;
   }
   if(child.tagName==='BLOCKQUOTE'&&child.dataset.quote==='true')node.dataset.quote='true';
   const align=child.style.textAlign||child.getAttribute('align');
   if(['left','center','right'].includes(align))node.style.textAlign=align;
   if(child.tagName==='FONT'){
     if(faces[child.face])node.face=child.face;
     if(/^[1-7]$/.test(child.size))node.size=child.size;
     if(/^#[a-f0-9]{6}$/i.test(child.color))node.color=child.color;
   }
   for(const n of child.childNodes)copy(node,n);
   parent.appendChild(node);
 }
 for(const n of source.content.childNodes)copy(dest,n);
 return dest.innerHTML;
}

function remember(){
 const body=$('#writing'),sel=getSelection();
 if(body&&document.activeElement===body&&sel.rangeCount&&body.contains(sel.anchorNode)&&body.contains(sel.focusNode))
    savedRange=sel.getRangeAt(0).cloneRange();
}
function writeRange(){
 const body=$('#writing'),range=savedRange;
 if(range&&body.contains(range.commonAncestorContainer))return range.cloneRange();
 const end=document.createRange();end.selectNodeContents(body);end.collapse(false);return end;
}
function selectRange(range){
 const body=$('#writing');
 body.focus({preventScroll:true});
 const sel=getSelection();sel.removeAllRanges();sel.addRange(range);
 savedRange=range.cloneRange();
}
document.addEventListener('selectionchange',remember);
document.addEventListener('pointerdown',e=>{
 if(route!=='editor')return;
 if(e.target.closest('.float-zone,header'))remember();
 else if(e.target.closest('.manuscript'))closeFormat();
});
document.addEventListener('mousedown',e=>{
 if(route==='editor'&&e.target.closest('.float-zone button,header button,.voice button,.wave,.grip'))e.preventDefault();
});
document.addEventListener('keydown',e=>{
 if(route!=='editor'||!$('#overlay').hidden||!(e.ctrlKey||e.metaKey))return;
 const key=e.key.toLowerCase();
 if(key==='z'||key==='y'){e.preventDefault();historyStep(key==='y'||e.shiftKey?1:-1)}
});
function paperColor(value){
 const sheet=$('main');
 if(value&&/^#[a-f0-9]{6}$/i.test(value)){
   const [r,g,b]=value.match(/[a-f\d]{2}/ig).map(h=>parseInt(h,16));
   const text=(299*r+587*g+114*b)>145000?'#27232c':'#fffbf6';
   sheet.style.setProperty('--sheet-bg',value);sheet.style.setProperty('--sheet-text',text);
 }else{sheet.style.removeProperty('--sheet-bg');sheet.style.removeProperty('--sheet-text')}
}
function format(cmd,value=null){
 if(!$('#writing'))return;
 logChange('before');selectRange(writeRange());
 document.execCommand('styleWithCSS',false,true);
 document.execCommand(cmd,false,value);
 remember();dirty=true;logChange('format');updateToggles();
}
function updateToggles(){
 for(const b of $$('#formatPanel [data-act="format"]'))b.setAttribute('aria-pressed',String(document.queryCommandState(b.dataset.v)));
}
function closeFormat(){
 closeMenu();
 $('#formatPanel')?.remove();document.body.classList.remove('tools-open');
 $('[data-act="styles"]')?.setAttribute('aria-expanded','false');
}
function styles(){
 if($('#formatPanel'))return closeFormat();
 const formatters=[['bold','<b>B</b>'],['italic','<i>I</i>'],['strikeThrough','<s>S</s>'],['underline','<u>U</u>']];
 const content=`<div id="formatPanel" aria-label="Text formatting">
 <div class="tools-line inline-tools"><div class="inline-group">
 ${formatters.map(([cmd,name])=>btn('format',name,'','quiet',cmd,`aria-label="${cmd}"`)).join('')}
 </div>${btn('clearType','Clear','','quiet')+ib('styles','close','Close formatting','','quiet circle')}</div>
 <div class="tools-line">
 ${btn('typePicker','Font'+icon('next',16),'','quiet','face','id="face" aria-haspopup="menu"')}
 ${btn('typePicker','Size'+icon('next',16),'','quiet','size','id="size" aria-haspopup="menu"')}</div>
 <div class="tools-line block-tools">${[['h2','Header'],['p','Body'],['blockquote','Footer']].map(([k,label])=>btn('block',label,'','quiet',k)).join('')}</div>
 <div class="tools-line ink-tools">${[['foreColor','Ink'],['hiliteColor','Highlight'],['paper','Background']].map(([k,label],i)=>btn('ink',`<i class="color-dot c${i}"></i>${label}`,'','quiet',k)).join('')}</div></div>`;
 $('.float-zone').insertAdjacentHTML('afterbegin',content);
 document.body.classList.add('tools-open');
 $('[data-act="styles"]').setAttribute('aria-expanded','true');
 updateToggles();requestAnimationFrame(revealCursor);
}
function revealCursor(){
 const main=$('main'),body=$('#writing');
 if(!body||document.activeElement!==body||!savedRange||!body.contains(savedRange.commonAncestorContainer))return;
 const rect=savedRange.getBoundingClientRect(),bound=main.getBoundingClientRect(),tools=$('.float-zone').getBoundingClientRect();
 if(rect.height&&rect.bottom>tools.top-12)main.scrollTop+=rect.bottom-tools.top+18;
 else if(rect.height&&rect.top<bound.top)main.scrollTop-=bound.top-rect.top+6;
}
window.addEventListener('resize',()=>{if(route==='editor')requestAnimationFrame(revealCursor)});
let colorTool='foreColor';
// The disc maps angle to hue and distance to saturation. The slider sets value.
const wheelColors={foreColor:[345,.65,.64],hiliteColor:[48,.42,1]};
function colorWheel(cmd){
 let [h,s,v]=wheelColors[cmd];
 modal(cmd==='foreColor'?'Ink':'Highlight',`
 <div class="wheel" role="group" aria-label="Color wheel"><span></span></div>
 <div class="row wheel-controls"><div class="color-preview"></div>
 <input aria-label="Brightness" type="range" min="0" max="100" id="brightness" value="${Math.round(v*100)}">
 <output id="hex"></output></div>
 <div class="row">${cmd==='hiliteColor'?btn('swatch','Clear highlight','','quiet','transparent'):''}
 ${btn('useWheel','Apply','check','primary grow')}</div>`);
 const disc=$('.wheel'),slider=$('#brightness'),output=$('#hex');
 function hex(value){
   const channel=n=>{
     const k=(n+h/60)%6;
     return Math.round(255*value*(1-s*Math.max(0,Math.min(k,4-k,1)))).toString(16).padStart(2,'0');
   };
   return '#'+[5,3,1].map(channel).join('');
 }
 function draw(){
   const angle=h*Math.PI/180;
   disc.style.setProperty('--shade',1-v);
   disc.firstElementChild.style.cssText=`left:${50+50*s*Math.sin(angle)}%;top:${50-50*s*Math.cos(angle)}%`;
   slider.style.background=`linear-gradient(to right,black,${hex(1)})`;
   output.value=hex(v).toUpperCase();
   $('.color-preview').style.background=output.value;
   for(const el of $$('.wheel input'))el.value=el.name==='hue'?Math.round(h):Math.round(s*100);
 }
 // Provide keyboard and screen reader access to both axes of the disc.
 for(const name of ['hue','saturation']){
   const el=document.createElement('input');
   el.type='range';el.name=name;el.max=name==='hue'?360:100;el.setAttribute('aria-label',name);
   el.oninput=()=>{if(name==='hue')h=+el.value;else s=+el.value/100;draw()};
   disc.append(el);
 }
 function pick(e){
   const rect=disc.getBoundingClientRect(),x=e.clientX-rect.left-rect.width/2,y=e.clientY-rect.top-rect.height/2;
   h=(Math.atan2(x,-y)*180/Math.PI+360)%360;
   s=Math.min(1,2*Math.hypot(x,y)/rect.width);draw();
 }
 disc.onpointerdown=e=>{if(e.isPrimary){e.preventDefault();disc.setPointerCapture(e.pointerId);pick(e)}};
 disc.onpointermove=e=>{if(disc.hasPointerCapture(e.pointerId))pick(e)};
 slider.oninput=()=>{v=+slider.value/100;draw()};
 actions.useWheel=()=>{
   wheelColors[cmd]=[h,s,v];
   const dot=$(`[data-act="ink"][data-v="${cmd}"] i`);
   if(dot)dot.style.background=output.value;
   actions.swatch(output.value);
 };
 draw();
}
function ink(cmd){
 colorTool=cmd;
 if(cmd!=='paper')return colorWheel(cmd);
 const swatches=['#26242d','#774060','#9d3b53','#ab572f','#1e7053','#254c8a','#6133ab','#ffffff','#ffb9c8','#ffd698','#ffed9e','#c6e5bf','#b7dcff','#e4cafa','#fff1e8','#121217'];
 modal('Page background',
 `<div class="swatches">${swatches.map(c=>btn('swatch','','','quiet circle',c,`aria-label="${c}" style="background:${c}"`)).join('')}</div>
 <div class="row"><input type="color" id="customColor" value="#b95978" aria-label="Custom color">${btn('customColor','Use custom color','check','primary grow')}</div>
 ${btn('swatch','Use skin background','','quiet','')}`);
}
Object.assign(actions,{
 styles,ink,format:cmd=>format(cmd),block:value=>format('formatBlock',value),
 clearType:()=>{format('removeFormat');format('formatBlock','p')},
 swatch:c=>{
    dismiss();
    if(colorTool==='paper'){flushHistory();page.paper=c;paperColor(c);logChange('background')}
    else format(colorTool,c);
 },
 customColor:()=>actions.swatch($('#customColor').value),
 history:value=>historyStep(+value)
});

// Keep a bounded history of text and media references. Audio and photo bytes stay on disk.
let changes=[],index=-1,debounce,restoring=false;
function clearHistory(){
 clearTimeout(debounce);debounce=null;changes=[];index=-1;restoring=false;
}
function buttons(){
 const undo=$('header [data-v="-1"]'),redo=$('header [data-v="1"]');
 if(undo)undo.disabled=index<=0&&!debounce;
 if(redo)redo.disabled=!!debounce||index>=changes.length-1;
}
function snapshot(){
 return JSON.stringify({html:clean($('#writing').innerHTML),title:$('#pageTitle').value,
    media:page.media,favorite:page.favorite,cover:page.cover,paper:page.paper});
}
function flushHistory(){
 clearTimeout(debounce);debounce=null;
 if(!page||!$('#writing'))return;
 const data=snapshot();
 if(changes[index]!==data){
    changes.splice(index+1);changes.push(data);
    let size=0;
    for(let i=changes.length-1;i>=0;i--){
       size+=changes[i].length;
       if(changes.length-i>32||(size>1800000&&changes.length-i>2)){changes.splice(0,i+1);break}
    }
    index=changes.length-1;
 }
 buttons();
}
function logChange(kind){
 if(restoring||!page)return;
 if(kind!=='open'&&kind!=='before')dirty=true;
 if(kind==='type'){
    clearTimeout(debounce);debounce=setTimeout(flushHistory,450);
    buttons();requestAnimationFrame(revealCursor);
 }else flushHistory();
}
function historyStep(direction){
 if(!page||recording)return;
 if(debounce)flushHistory();
 if(!changes[index+direction])return;
 restoring=true;savedRange=null;
 const titleActive=document.activeElement===$('#pageTitle');closeMenu();
 const state=JSON.parse(changes[index+=direction]);
 Object.assign(page,state,{cover:state.cover||'',favorite:state.favorite||'',paper:state.paper||''});
 if(tape||pausedVoice){api('stop');tapeDone()}
 $('#pageTitle').value=state.title;$('#writing').innerHTML=state.html;
 mountVoices(false);paintMedia();fitTitle();paperColor(state.paper);
 if(!titleActive)selectRange(writeRange());buttons();dirty=true;restoring=false;
}

