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
function mediaCard(m){
   const id=esc(m.id),image=m.type==='image';
   const caption=`<input aria-label="${image?'Caption':'Custom title'}" data-caption="${id}" maxlength="240" class="caption ${image?'':'filetitle'}" placeholder="Add a caption…" value="${esc(image?m.caption:m.title)}">`;
   const controls=`<span class="spread wrap">${ib('removeMedia','trash','Detach',id)}
   ${image?btn('favorite',page.favorite===id?'Favorite':'Favorite?','heart',page.favorite===id?'chosen':'',id):tag((m.size/1048576).toFixed(2)+' MB')}
   ${btn('view','Open','next','',id)}</span>
   ${image&&page.milestone?btn('cover',page.cover===id?'Cover photo':'Use as cover','photo',page.cover===id?'chosen full':'full',id):''}`;
   const node=document.createElement('span');
   node.dataset.attachment=m.id;
   node.contentEditable='false';node.className='media media-card '+(image?'polaroid':'folder');
   const handle=`<span class="grip" tabindex="0" role="button" aria-label="Drag to move, tap for options"><svg width="36" height="16" viewBox="0 0 36 16" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M6 5h24M6 11h24"/></svg></span>`;
   node.innerHTML=handle+(image?photo(id):`<span class="row">${icon('file',26)}${tag((m.ext||'file').toUpperCase())}</span>`)+caption+controls;
   return node;
}
function mediaElement(id){
 return $$('#writing [data-attachment]').find(node=>node.dataset.attachment===id);
}
function paintMedia(legacy=false){
 const seen=new Set();
 for(const node of $$('#writing [data-attachment]')){
   const m=page.media.find(m=>m.id===node.dataset.attachment&&m.type!=='audio');
   if(!m||seen.has(m.id)){node.remove();continue}
   seen.add(m.id);node.replaceWith(mediaCard(m));
 }
 // Older entries kept photos and files separately, after all the text.
 if(legacy)for(const m of page.media)if(m.type!=='audio'&&!seen.has(m.id))$('#writing').append(mediaCard(m));
 const last=$('#writing').lastChild;
 if(last?.classList?.contains('media-card'))last.after(document.createElement('br'));
}
function fitTitle(){
 const field=$('#pageTitle');if(!field)return;
 const scroll=$('main').scrollTop;
 field.style.height='auto';field.style.height=field.scrollHeight+'px';
 $('main').scrollTop=scroll;
}
window.addEventListener('resize',fitTitle);
function plainText(html){
 // Read the sanitized content without the attachment buttons, handles and labels.
 const temp=document.createElement('div');
 temp.style.cssText='position:fixed;left:-200vw;white-space:pre-wrap;visibility:visible';
 temp.innerHTML=html;
 for(const el of $$('[data-attachment],hr',temp))el.replaceWith(document.createElement('br'));
 for(const el of $$('[data-voice]',temp))el.replaceWith(' ');
 document.body.append(temp);const value=temp.innerText.trim();temp.remove();return value;
}
function disposeEditor(){
 api('editing',{on:false});
 closeMenu();editorId++;savedRange=null;stopMeter();endCapture();stopProgress();clearHistory();endDrag();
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
 <textarea rows="1" id="pageTitle" placeholder="${page.milestone?'Milestone title':'Title'}" maxlength="240" aria-label="Page title" autocomplete="off" enterkeyhint="next">${esc(page.title)}</textarea>
 ${page.milestone?'':'<div class="journal-rule"></div>'}
 <div id="writing" data-prompt="${page.milestone?'What made this moment special?':'A thought, a feeling, a little detail…'}" role="textbox" aria-label="Note" aria-multiline="true" contenteditable="true" spellcheck="true"></div>
 </div>${floatingTools()}`;
 const body=$('#writing');
 body.innerHTML=clean(page.html);
 mountVoices();paintMedia(true);fitTitle();document.fonts.ready.then(fitTitle);paperColor(page.paper);clearHistory();
 body.onpaste=e=>{if(e.target!==body)return;e.preventDefault();document.execCommand('insertText',false,e.clipboardData.getData('text/plain'))};
 body.ondrop=e=>e.preventDefault();
 $('#pageTitle').onkeydown=e=>{if(e.key==='Enter'&&!e.isComposing){e.preventDefault();body.focus()}};
 $('main').oninput=e=>{
   if(!page||e.target.closest('#formatPanel'))return;
   if(e.target.id==='pageTitle')fitTitle();
   if(e.target===body){
     if(!e.isComposing)detectSlash(e);
     if(page.media.length){
       const ids=new Set($$('#writing [data-attachment]').map(el=>el.dataset.attachment));
       if(!ids.has(page.favorite))page.favorite='';
       if(!ids.has(page.cover))page.cover='';
     }
   }
   if(e.target.id==='writing'&&(tape||pausedVoice)&&!voiceElement(tape||pausedVoice)){api('stop');tapeDone()}
   if(e.target.hasAttribute('data-caption')){
     const m=page.media.find(x=>x.id===e.target.dataset.caption);
     if(m)m[m.type==='image'?'caption':'title']=e.target.value;
   }
   dirty=true;
   if(!e.isComposing)logChange('type');
 };
 body.oncompositionend=e=>{
   if(e.data==='/'&&e.target===body)detectSlash({inputType:'insertCompositionText',data:e.data});
   logChange('type');
 };
 $('main').scrollTop=0;window.scrollTo(0,0);
 logChange('open');(page.milestone&&!page.title?$('#pageTitle'):body).focus({preventScroll:true});
}
function collect(){
 page.title=$('#pageTitle').value.trim();
 if(page.milestone)page.chapter=page.title;
 page.html=clean($('#writing').innerHTML);
 page.plain=plainText(page.html);
 if(!page.id||dirty){page.skin=pref.skin;page.sound=playing?pref.sound:'silent'}
 return page.rate||page.title||page.plain||page.chapter||page.tags.length||$('#writing [data-attachment],#writing [data-voice],#writing hr');
}
function askSave(){
 if(saving)return;
 if(recording)return say('Finish your voice note first.');
 closeMenu();closeFormat();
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
   const inline=new Set($$('#writing [data-voice],#writing [data-attachment]').map(v=>v.dataset.voice||v.dataset.attachment));
   const data={...page,media:page.media.filter(m=>inline.has(m.id))};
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
   closeMenu();closeFormat();
   modal('Add to your page',btn('pick','Photo','photo','full','image')+btn('pick','Any file','clip','full','file'));
 },
 pick:async purpose=>{
   dismiss();const active=page,m=await api('pick',{purpose});if(!page||page!==active)return;
   flushHistory();page.media.push(m);
   if(m.type==='audio')insertVoice(m);
   else{
     if(page.milestone&&m.type==='image'&&!page.cover)page.cover=m.id;
     insertInline(mediaCard(m));
   }
   logChange('add');
 },
 favorite:id=>{flushHistory();page.favorite=page.favorite===id?'':id;paintMedia();logChange('favorite')},
 cover:id=>{flushHistory();page.cover=id;paintMedia();logChange('cover')},
 removeMedia:async id=>{
   if(id===tape||id===pausedVoice){await api('stop');tapeDone()}
   if(!page)return;
   flushHistory();page.media=page.media.filter(m=>m.id!==id);
   voiceElement(id)?.remove();mediaElement(id)?.remove();
   if(id===page.cover)page.cover=page.media.find(m=>m.type==='image'&&mediaElement(m.id))?.id||'';
   if(id===page.favorite)page.favorite='';
   paintMedia();logChange('remove');
 },
 view:id=>confirmAction('Open in another app?',privateMode?'The viewer receives a readable copy. Save changes first. Leaving KeepSake locks the vault.':'Your chosen viewer receives a readable copy of this file.','Open file',()=>api('view',{id})),
 delete:()=>confirmAction('Delete this memory?',page.milestone&&!privateMode?'Restore this milestone from Recovery under Connect to AI (MCP).':'You can undo this for 8 seconds. After that, the saved page and its attachments are gone.',page.milestone&&!privateMode?'Move to trash':'Delete page',async()=>{
  if(recording)await api('cancelRec');
  const trash=page.milestone&&!privateMode;
  const token=await api(trash?'delete':'removeEntry',{id:page.id,hidden:privateMode});
  if(!trash)showUndo(token);
  await go(privateMode?'vault':origin);
 })
});

let undoTimer;
function hideUndo(){
 clearTimeout(undoTimer);
 $('#undoPage')?.remove();
}
function showUndo(token){
 hideUndo();clearTimeout(timer);$('#note').hidden=true;
 document.body.insertAdjacentHTML('beforeend',`<div id="undoPage" class="row" role="status">Page deleted ${btn('undoDelete','Undo','','',token)}</div>`);
 undoTimer=setTimeout(hideUndo,8000);
}
actions.undoDelete=async token=>{
 hideUndo();
 await api('undoDelete',{token});
 if($('#feed'))await feed();
 else if(route==='stats')await go('stats');
 say('Page restored');
};
