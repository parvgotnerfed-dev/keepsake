'use strict';
let dirty=false,recording=false,tape='',savedRange=null,origin='home',saving=false,editorId=0;
function topTools(){
 return ib('leave','back','Back','','quiet circle')+'<span class="grow"></span>'+
   ib('history','undo','Undo',-1,'quiet circle')+ib('history','redo','Redo',1,'quiet circle')+
   (page.id?ib('options','dots','Page options','','quiet circle'):'')+
   btn('save','Save','','primary');
}
function floatingTools(){
 return `<div class="float-zone"><div class="floating" role="toolbar" aria-label="Writing tools">
 ${btn('styles','Aa','','quiet circle','','aria-label="Text formatting" aria-expanded="false"')}
 <i></i>${btn('record','','mic','quiet circle','','id="record" aria-label="Record voice note"')}
 <i></i>${ib('attach','plus','Add an attachment','','quiet circle')}</div></div>`;
}
function attachments(){
 return page.media.filter(m=>m.type!=='audio').map(m=>{
   const id=esc(m.id),image=m.type==='image';
   const caption=`<input aria-label="${image?'Caption':'Custom title'}" data-caption="${id}" maxlength="240" class="caption ${image?'':'filetitle'}" placeholder="Add a caption…" value="${esc(image?m.caption:m.title)}">`;
   const controls=`<div class="spread wrap">${ib('removeMedia','trash','Detach',id)}
   ${image?btn('favorite',page.favorite===id?'Favorite':'Favorite?','heart',page.favorite===id?'chosen':'',id):tag((m.size/1048576).toFixed(2)+' MB')}
   ${btn('view','Open','next','',id)}</div>
   ${image&&page.milestone?btn('cover',page.cover===id?'Cover photo':'Use as cover','photo',page.cover===id?'chosen full':'full',id):''}`;
   if(image)return `<div class="polaroid">${photo(id)}${caption}${controls}</div>`;
   return `<div class="folder"><div class="row">${icon('file',31)}${tag((m.ext||'file').toUpperCase())}</div>${caption}${controls}</div>`;
 }).join('');
}
function paintMedia(){if($('#attachments'))$('#attachments').innerHTML=attachments()}
function disposeEditor(){
 api('editing',{on:false});
 editorId++;savedRange=null;stopMeter();stopProgress();clearHistory();endDrag();
 recording=false;tape='';document.body.classList.remove('tools-open');
 if($('main'))$('main').removeAttribute('style');
}
async function edit(id,day=stamp.today,milestone=false){
 const token=++editorId,hidden=privateMode;
 if(route!=='editor')origin=route;
 await api('editing',{on:true});
 let data;
 try{
 data=id?await api('open',{id,hidden}):{day,rate:0,title:'',html:'',media:[],tags:[],chapter:'',milestone,sound:playing?pref.sound:'silent',skin:pref.skin};
 if(!id&&!hidden&&!milestone){
   const old=await api('mood',{day});data.rate=old.rate||0;data.tags=old.tags||[];
 }
 }catch(err){await api('editing',{on:false});throw err}
 if(hidden!==privateMode||token!==editorId)return;
 clearTimeout(timer);$('#note').hidden=true;
 page=data;route='editor';dirty=false;recording=false;savedRange=null;
 document.body.classList.add('editor');
 $('header').innerHTML=topTools();
 $('main').innerHTML=`<div class="manuscript">
 <div class="folio">${icon(page.milestone?'flag':'pen',18)}
 <b>${page.milestone?'Milestone':'My day'}</b><i></i><time>${fmt(page.day,{weekday:'short',day:'numeric',month:'short',year:'numeric'})}</time></div>
 <input id="pageTitle" placeholder="${page.milestone?'Milestone title':'Title'}" maxlength="240" value="${esc(page.title)}" aria-label="Page title" autocomplete="off" enterkeyhint="next">
 <div id="writing" data-prompt="${page.milestone?'What made this moment special?':'A thought, a feeling, a little detail…'}" role="textbox" aria-label="Note" aria-multiline="true" contenteditable="true" spellcheck="true"></div>
 <div id="attachments" class="media col">${attachments()}</div></div>${floatingTools()}`;
 const body=$('#writing');
 body.innerHTML=clean(page.html);
 mountVoices();paperColor(page.paper);clearHistory();
 body.onpaste=e=>{e.preventDefault();document.execCommand('insertText',false,e.clipboardData.getData('text/plain'))};
 body.ondrop=e=>e.preventDefault();
 $('#pageTitle').onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();body.focus()}};
 $('main').oninput=e=>{
   if(!page||e.target.closest('#formatPanel'))return;
   if(e.target.id==='writing'&&(tape||pausedVoice)&&!voiceElement(tape||pausedVoice)){api('stop');tapeDone()}
   if(e.target.hasAttribute('data-caption')){
     const m=page.media.find(x=>x.id===e.target.dataset.caption);
     if(m)m[m.type==='image'?'caption':'title']=e.target.value;
   }
   dirty=true;
   if(!e.isComposing)logChange('type');
 };
 body.oncompositionend=()=>logChange('type');
 $('main').scrollTop=0;window.scrollTo(0,0);
 logChange('open');(page.milestone&&!page.title?$('#pageTitle'):body).focus({preventScroll:true});
}
function collect(){
 page.title=$('#pageTitle').value.trim();
 if(page.milestone)page.chapter=page.title;
 page.html=clean($('#writing').innerHTML);
 page.plain=$('#writing').innerText.trim();
 if(!page.id||dirty){page.skin=pref.skin;page.sound=playing?pref.sound:'silent'}
 return page.rate||page.title||page.plain||page.chapter||page.tags.length||page.media.some(m=>m.type!=='audio')||$('#writing [data-voice]');
}
function askSave(){
 if(saving)return;
 if(recording)return say('Finish your voice note first.');
 closeFormat();
 collect();
 $('#writing').blur();$('#pageTitle').blur();
 if(page.milestone&&!page.title){$('#pageTitle').focus();return say('Give your milestone a title.')}

 const privatePage=privateMode;
 modal(page.milestone?'Save milestone':'Save my day',`<div class="save-options col">
 ${page.milestone?'':`<section class="feeling"><div class="spread"><h3>How was your day?</h3><small>Optional</small></div>
 <div id="dayMood">${rateBar(page.rate)}</div>
 <input id="tags" maxlength="240" aria-label="Mood tags" placeholder="Tags, separated by commas" value="${esc(page.tags.join(', '))}"></section>`}
 ${privatePage?
    btn('keepPrivate','Keep in vault','lock','primary full')+btn('unseal','Remove PIN and move to Journal','unlock','full'):
    btn('journalSave','Save to Journal','book','primary full')+btn('secureSave','Protect with PIN','lock','full')}
 </div>`);
}
actions.rate=v=>{
 page.rate=+v===page.rate?0:+v;dirty=true;
 $('#dayMood').innerHTML=rateBar(page.rate);
};
document.addEventListener('input',e=>{
 if(e.target.id==='tags'&&page){page.tags=readTags();dirty=true}
});
function readTags(){return [...new Set($('#tags').value.split(',').map(t=>t.trim()).filter(Boolean))]}
function finishDay(secure){
 if($('#tags')){
   page.tags=readTags();
   page.moodChosen=true;
 }
 if(!collect())return say('Add a mood, a few words or a keepsake.');
 return secure?pinPrompt(true):save(privateMode);
}
async function save(hidden=privateMode,pin=''){
 if(saving||!page)return;
 const active=page,source=privateMode,move=hidden!==source;
 saving=true;
 try{
   const inline=new Set($$('#writing [data-voice]').map(v=>v.dataset.voice));
   const data={...page,media:page.media.filter(m=>m.type!=='audio'||inline.has(m.id))};
   await api('save',{hidden,fromPrivate:source,page:data,pin});
   if(active!==page)return;
   dismiss();dirty=false;await api('stop');tape='';
   if(move){await api('lock');privateMode=false}
   await go(move?'home':privateMode?'vault':origin);
   say(move?(hidden?'Saved in your vault':'Moved to Journal'):active.milestone?'Milestone saved':'Memory saved');
 }finally{saving=false}
}
function leaveEditor(){
 if(saving)return;
 const leave=async()=>{
   if(recording)await api('cancelRec');
   recording=false;await api('stop');tape='';await go(privateMode?'vault':origin);
 };
 if(dirty||recording)confirmAction('Leave this page?','Unsaved changes will be discarded.','Discard changes',leave);
 else return leave();
}
function pinRemoval(vault){
 modal(vault?'Remove vault PIN?':'Remove PIN protection?',`<p>${vault?'Enter your current PIN. The vault must be empty.':'Enter your current PIN to move this page into Journal. It will appear in search, Insights and Wrapped.'}</p>
 <input id="pin" type="password" inputmode="numeric" autocomplete="off" maxlength="16" placeholder="Current PIN">
 ${btn('verifyRemoval',vault?'Remove vault PIN':'Move to Journal','unlock','primary',vault?'vault':'page')}`);
 $('#pin').focus();
}
Object.assign(actions,{
 save:askSave,leave:leaveEditor,
 journalSave:()=>finishDay(false),secureSave:()=>finishDay(true),keepPrivate:()=>finishDay(false),
 unseal:()=>{if($('#tags'))page.tags=readTags();pinRemoval(false)},removePin:()=>pinRemoval(true),
 verifyRemoval:async(mode,b)=>{
   const pin=$('#pin').value;
   if(!/^\d{6,16}$/.test(pin))return say('Enter the current PIN.');
   const label=b.innerHTML;
   $('#overlay').dataset.busy='yes';b.textContent='Checking…';
   try{
      if(mode==='vault'){await api('removePin',{pin});await go('settings');say('Vault PIN removed')}
      else if(privateMode&&page)await save(false,pin);
      delete $('#overlay').dataset.busy;dismiss();
   }catch(err){if($('#pin'))$('#pin').value='';say(err.message)}
   finally{delete $('#overlay').dataset.busy;b.innerHTML=label}
 },
 options:()=>modal('Page options',btn('delete','Delete this page','trash','full')),
 attach:()=>{
   if(recording)return say('Finish your voice note first.');
   closeFormat();
   modal('Add to your page',btn('pick','Photo','photo','full','image')+btn('pick','Any file','clip','full','file'));
 },
 pick:async purpose=>{
   dismiss();const active=page,m=await api('pick',{purpose});if(!page||page!==active)return;
   flushHistory();page.media.push(m);
   if(m.type==='audio')insertVoice(m);
   else{
     if(page.milestone&&m.type==='image'&&!page.cover)page.cover=m.id;
     paintMedia();$('#attachments').lastElementChild?.scrollIntoView({block:'center'});
   }
   logChange('add');
 },
 favorite:id=>{flushHistory();page.favorite=page.favorite===id?'':id;paintMedia();logChange('favorite')},
 cover:id=>{flushHistory();page.cover=id;paintMedia();logChange('cover')},
 removeMedia:async id=>{
   if(id===tape||id===pausedVoice){await api('stop');tapeDone()}
   if(!page)return;
   flushHistory();page.media=page.media.filter(m=>m.id!==id);
   voiceElement(id)?.remove();
   if(id===page.cover)page.cover=page.media.find(m=>m.type==='image')?.id||'';
   if(id===page.favorite)page.favorite='';
   paintMedia();logChange('remove');
 },
 view:id=>confirmAction('Open in another app?',privateMode?'The viewer receives a readable copy. Save changes first. Leaving KeepSake locks the vault.':'Your chosen viewer receives a readable copy of this file.','Open file',()=>api('view',{id})),
 delete:()=>confirmAction('Delete this memory?','This also removes the attached files from this device.','Delete permanently',async()=>{
  if(recording)await api('cancelRec');
  await api('delete',{id:page.id,hidden:privateMode});await go(privateMode?'vault':origin);
 })
});
