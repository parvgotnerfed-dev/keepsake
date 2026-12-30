'use strict';
let pausedVoice='',meterTimer,progressTimer,levels=[],meterStep=1,meterCount=0,meterMax=0,started=0;
function voiceElement(id){return $$('#writing [data-voice]').find(v=>v.dataset.voice===id)}
function waveform(m){
 // Imported files and older clips have no recorded amplitude envelope.
 const peaks=m.peaks||[];
 const bars=39,lines=[];
 for(let i=0;i<bars;i++){
   const start=Math.floor(i*peaks.length/bars),end=Math.max(start+1,Math.floor((i+1)*peaks.length/bars));
   const high=peaks.length?Math.max(...peaks.slice(start,end)):38+Math.sin(i*.47)*17+Math.sin(i*1.7)*12;
   const h=Math.min(30,Math.max(3,Math.round(high*.30)));
   lines.push(`<path d="M${2+i*4} ${16-h/2}v${h}"/>`);
 }
 return `<svg viewBox="0 0 156 32" aria-hidden="true" stroke="currentColor" stroke-width="2.45" stroke-linecap="round">${lines.join('')}</svg>`;
}
function voiceNode(m){
 const voice=document.createElement('span');
 voice.setAttribute('contenteditable','false');voice.dataset.voice=m.id;voice.className='voice';
 const wave=waveform(m);
 voice.innerHTML=ib('play','play','Play voice note',m.id,'quiet circle')+
  `<span class="wave" tabindex="0" role="button" aria-label="Drag to move voice note, tap for options">${wave}<span class="played">${wave}</span></span>`;
 return voice;
}
function mountVoices(legacy=true){
 const seen=new Set();
 for(const node of $$('#writing [data-voice]')){
   const m=page.media.find(m=>m.id===node.dataset.voice&&m.type==='audio');
   if(!m||seen.has(m.id)){node.remove();continue}
   seen.add(m.id);node.replaceWith(voiceNode(m));
 }
 if(legacy)for(const m of page.media)if(m.type==='audio'&&!seen.has(m.id))$('#writing').append(voiceNode(m));
}
function insertVoice(m){insertInline(voiceNode(m))}
function insertInline(node){
 const range=writeRange();range.collapse(false);
 range.insertNode(node);afterInline(node,range);
 node.scrollIntoView({block:'nearest'});requestAnimationFrame(revealCursor);
}
function recordUI(){
 const button=$('#record');if(!button)return;
 button.classList.toggle('listening',recording);
 button.setAttribute('aria-label',recording?'Finish recording':'Record voice note');
 button.innerHTML=icon(recording?'stop':'mic')+(recording?'<span id="elapsed">0:00</span>':'');
}
function endCapture(){
 if(!voiceCapture)return;
 voiceCapture=false;
 if(playing)syncAudio();
}
function stopMeter(){clearInterval(meterTimer);meterTimer=null}
function startMeter(){
 levels=[];meterStep=1;meterCount=0;meterMax=0;started=Date.now();
 const session=editorId;
 let busy=false;
 meterTimer=setInterval(async()=>{
   if(busy||!recording)return;busy=true;
   try{
    const v=await api('peak');
    if(!recording||session!==editorId)return;
    meterMax=Math.max(meterMax,Math.round(Math.sqrt(v/32768)*100));
    if(++meterCount===meterStep){
       levels.push(meterMax);meterCount=meterMax=0;
       if(levels.length===312){
          levels=levels.filter((_,i)=>i%2===0).map((x,i)=>Math.max(x,levels[i*2+1]));meterStep*=2;
       }
    }
    const elapsed=$('#elapsed'),n=Math.floor((Date.now()-started)/1000);
    if(elapsed)elapsed.textContent=Math.floor(n/60)+':'+String(n%60).padStart(2,'0');
   }catch{stopMeter()}finally{busy=false}
 },100);
}
function stopProgress(){clearInterval(progressTimer);progressTimer=null;pausedVoice=''}
function playbackUI(){
 for(const node of $$('#writing .voice')){
    const id=node.dataset.voice,b=$('button',node),active=tape===id;
    b.innerHTML=icon(active?'pause':'play');
    b.setAttribute('aria-label',active?'Pause voice note':'Play voice note');
    if(!active&&pausedVoice!==id)node.style.removeProperty('--played');
 }
}
window.tapeDone=id=>{
 if(id&&id!==tape)return;
 tape='';stopProgress();playbackUI();
};
Object.assign(actions,{
 record:async()=>{
    const active=page;
    closeFormat();
    if(recording){
       stopMeter();
       try{
          const m=await api('finish');if(active!==page)return;
          flushHistory();m.peaks=levels.slice();page.media.push(m);insertVoice(m);logChange('record');
          say('Drag the wave to move it. Tap for options.');
       }finally{recording=false;recordUI();endCapture()}
    }else{
       voiceCapture=true;
       tapeDone();
       try{
          if(playing)await syncAudio();
          await api('record');
          if(active!==page){await api('cancelRec');return}
       }catch(err){endCapture();throw err}
       recording=true;recordUI();startMeter();
    }
 },
 play:async id=>{
    if(recording)return say('Finish recording first.');
    const active=page;
    const result=await api('play',{id});if(active!==page)return;
    stopProgress();tape=result?id:'';pausedVoice=result?'':id;
    playbackUI();
    if(result){
       let busy=false;
       progressTimer=setInterval(async()=>{
          if(busy)return;busy=true;
          try{
             const position=await api('position',{id});
             if(tape===id)voiceElement(id)?.style.setProperty('--played',Math.min(100,position*100)+'%');
          }catch{stopProgress()}finally{busy=false}
       },240);
    }
 },
 cutVoice:id=>{dismiss();flushHistory();return actions.removeMedia(id)},
 reposition:id=>{
    dismiss();const node=voiceElement(id)||mediaElement(id),r=writeRange();
    if(!node||node.contains(r.startContainer))return;
    r.collapse(true);moveInline(node,r);
 }
});
function voiceOptions(id){
 modal('Voice note',btn('reposition','Move to cursor','pen','full',id)+btn('view','Open in another app','next','full',id)+btn('cutVoice','Remove recording','trash','full',id));
}
// A non-editable inline span travels with the surrounding paragraph. Only the wave
// captures touch events, so the rest of the page remains scrollable while editing.
let drag=null,dragged=false;
function endDrag(){
 if(!drag)return;
 drag.node.classList.remove('moving');drag.marker.remove();drag=null;
}
function afterInline(node,range){
 if(node.dataset.attachment&&!node.nextSibling?.textContent&&!node.nextElementSibling)node.after(document.createElement('br'));
 range.setStartAfter(node);range.collapse(true);selectRange(range);
}
function inlineOptions(node){
 if(node.dataset.voice)return voiceOptions(node.dataset.voice);
 const id=node.dataset.attachment;
 modal('Attachment',btn('reposition','Move to cursor','pen','full',id)+btn('writeBelow','Write below','next','full',id));
}
actions.writeBelow=id=>{
 dismiss();const node=mediaElement(id);if(!node)return;
 afterInline(node,new Range());requestAnimationFrame(revealCursor);
};
function moveInline(node,range){
 if(!range||node.contains(range.startContainer))return;
 flushHistory();node.remove();range.insertNode(node);afterInline(node,range);
 logChange('move');requestAnimationFrame(revealCursor);
}
function dropRange(x,y,node){
 const body=$('#writing'),rect=body.getBoundingClientRect();
 x=Math.min(Math.max(rect.left+1,x),rect.right-1);
 let r=document.caretRangeFromPoint(x,y);
 if(!r&&document.caretPositionFromPoint){
    const pos=document.caretPositionFromPoint(x,y);
    if(pos){r=document.createRange();r.setStart(pos.offsetNode,pos.offset);r.collapse(true)}
 }
 if(r&&body.contains(r.startContainer)&&!node.contains(r.startContainer)){
    const target=(r.startContainer.nodeType===1?r.startContainer:r.startContainer.parentElement)?.closest('[data-voice],[data-attachment]');
    if(target){r.setStartAfter(target);r.collapse(true)}
    return r;
 }
 if(y<rect.top||y>rect.bottom){
    r=document.createRange();r.selectNodeContents(body);r.collapse(y<rect.top);return r;
 }
 return null;
}
document.addEventListener('pointerdown',e=>{
 const wave=e.target.closest('.wave,.grip');if(!wave||!e.isPrimary||e.button!==0)return;
 dragged=false;e.preventDefault();wave.setPointerCapture(e.pointerId);
 const marker=document.createElement('i');marker.className='insert-mark';marker.hidden=true;
 document.body.append(marker);
 drag={node:wave.closest('.voice,.media-card'),pointer:e.pointerId,x:e.clientX,y:e.clientY,started:false,marker};
});
document.addEventListener('pointermove',e=>{
 if(!drag||e.pointerId!==drag.pointer)return;
 if(!drag.started&&Math.hypot(e.clientX-drag.x,e.clientY-drag.y)<6)return;
 drag.started=true;drag.node.classList.add('moving');
 const main=$('main'),y=e.clientY,x=e.clientX;
 if(y<main.getBoundingClientRect().top+28)main.scrollTop-=14;
 if(y>$('.float-zone').getBoundingClientRect().top-22)main.scrollTop+=14;
 drag.range=dropRange(x,y,drag.node);
 const rect=drag.range?.getBoundingClientRect();
 drag.marker.hidden=!drag.range;
 if(drag.range)Object.assign(drag.marker.style,{left:(rect?.height?rect.left:x)+'px',top:(rect?.height?rect.top:y-12)+'px'});
});
document.addEventListener('pointerup',e=>{
 if(!drag||e.pointerId!==drag.pointer)return;
 const {node,started,range}=drag;endDrag();
 dragged=started;
 if(started&&range)moveInline(node,range);
});
// Wait for the tap to finish so its click cannot dismiss the new sheet.
document.addEventListener('click',e=>{
 const handle=e.target.closest('.wave,.grip');
 if(handle&&!dragged)inlineOptions(handle.closest('.voice,.media-card'));
});
document.addEventListener('pointercancel',endDrag);
document.addEventListener('contextmenu',e=>{if(e.target.closest('.wave,.grip'))e.preventDefault()});
document.addEventListener('keydown',e=>{
 if(e.target.closest('.wave,.grip')&&['Enter',' '].includes(e.key)){e.preventDefault();inlineOptions(e.target.closest('.voice,.media-card'))}
});

