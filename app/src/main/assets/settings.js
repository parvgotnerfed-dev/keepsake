'use strict';
const sounds={rain:'Window rain',fire:'Fireplace',forest:'Forest wind',lofi:'Soft lo-fi',box:'Music box',piano:'Evening piano'};
function bindVolume(el){
 if(!el)return;
 el.oninput=()=>{pref.vol=+el.value/100;syncAudio()};
 el.onchange=()=>savePrefs();
}
function soundButton(){
 return btn('sound','','music','txt circle','','aria-label="Soundscapes" aria-pressed="'+playing+'"');
}
function syncAudio(){
 const button=$('header [data-act="sound"]');
 if(button)button.setAttribute('aria-pressed',String(playing));
 return api('audio',{sound:pref.sound,vol:pref.vol,playing:playing&&!voiceCapture,repeat:!!pref.alwaysMusic});
}
function sound(){
 modal('Soundscapes',`<div class="grid">${Object.entries(sounds).map(([id,n])=>btn('track',n,id===pref.sound?'check':'music',id===pref.sound?'chosen':'',id)).join('')}</div>
 <div class="row">${ib('toggle',playing?'pause':'play',playing?'Pause':'Play','','primary circle')}<input id="volume" type="range" min="0" max="100" value="${Math.round(pref.vol*100)}" aria-label="Volume"></div><small>${pref.alwaysMusic?'Your choice repeats while KeepSake is open. Pausing turns off Always keep music on.':'Music changes after each piece. Nature sounds repeat.'}</small>`);
 bindVolume($('#volume'));
}
const cutoff=()=>String(Math.floor(pref.cut/60)).padStart(2,'0')+':'+String(pref.cut%60).padStart(2,'0');
let googleEmail='',syncInfo={};
const syncCopy='Sign in to sync saved pages, tasks, attachments and preferences automatically through KeepSake’s private Google Drive folder. Vault pages keep their PIN. Other synced content relies on Google account security, without a backup passphrase.';
function syncLabel(){
 const when=syncInfo.last?new Date(syncInfo.last).toLocaleString():'';
 return {pending:'Waiting to sync…',running:'Syncing…',ok:'Synced · '+when,
   busy:'Sync will resume when you close the editor or vault.',
   permission:'Reconnect Google to resume sync.',
   vault:'Different vaults detected. Sync paused to protect your private pages. Keep both copies.',
   access:'Drive access failed. Check storage, permissions and the Drive API.',
   offline:'Sync pending. Check your connection and storage. KeepSake will retry.'}[syncInfo.status]||'Waiting to sync…';
}
function refreshGoogle(){
 if(route==='settings'&&$('#googlePanel'))$('#googlePanel').outerHTML=googlePanel();
}
window.syncUpdate=async changed=>{
 await refreshAI();
 const state=await api('syncState');
 if(!state||typeof state!=='object')return;
 syncInfo=state;googleEmail=state.email;refreshGoogle();
 if(!changed)return;
 const data=await api('boot');
 const previous=pref.alwaysMusic,track=pref.sound;
 Object.assign(pref,{alwaysMusic:false},data.prefs);stamp=data;appearance();
 if(previous!==pref.alwaysMusic||track!==pref.sound&&pref.alwaysMusic)restoreMusic();
 await syncAudio();
 if(route==='editor'||privateMode||!$('#overlay').hidden)return;
 const y=scrollY;
 if(route==='home'){header();if(route==='home')await feed()}
 else if(route==='todo')await loadTasks();
 else if(route==='search'||route==='marks'||route==='anniversary')await feed();
 else if(route==='settings')$('main').innerHTML=settings();
 else if(['core','stats'].includes(route))await go(route);
 if(route!=='editor')scrollTo(0,y);
};
async function syncEnable(){
 try{
   syncInfo=await api('syncEnable',{account:googleEmail});
   refreshGoogle();
   say('Automatic sync is on');
 }catch(e){
   modal('Sync is off',`<p>${esc(e.message==='Cancelled'?'Google Drive permission is needed to sync.':e.message)}</p><p>Your journal is still on this device.</p>${btn('dismiss','Close','','full')}`);
 }
}
async function googleAccount(op,manual=false){

 let result;
 try{result=await api(op)}
 catch(err){
   if(op==='googleOut')throw err;
   actions.retryPicker=async()=>{dismiss();await googleAccount('googlePicker',manual)};
   modal('Google sign-in stopped',`<p style="white-space:pre-line;overflow-wrap:anywhere">${esc(err.message)}</p>
   ${op==='googleIn'?btn('retryPicker','Try Android account picker','','primary full'):''}
   ${btn('dismiss','Close','','quiet full')}`);
   return;
 }
 googleEmail=result.email;syncInfo={};refreshGoogle();
 if(googleEmail&&!manual){await syncEnable();return}
 if(route==='settings'){
   const y=scrollY;
   $('main').innerHTML=settings();
   window.scrollTo(0,y);
 }
 say(googleEmail?'Google account selected':'Signed out on this device');
}
function googlePanel(){
 const signIn=btn('google','<img alt="" width="20" height="20" src="data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAADAAAAAwCAYAAABXAvmHAAAEf0lEQVR4Ae1XA3gjaxS9a9u2nX9mvZsM1kymz7Zt27b9XjJrK22fbdvMpA7q9n/3z/etp4M0WpzvO3Wbc+49994p7A84iLypU9vkidyioMTdERS5rQGB/IgsQVYHBL4mKPHhoMD/EhRJjiby92oiySqePr0DpBP0OmgYEy3ya1FcOYqkdhiQSFVQIFs0mfPQQw5pBKkEVvqwgMh/x4Qkgqxj2LnDky9cnjQEK/dG3GJNiEV5PSBxAyEZwOwej1GJJkCoWbRCbEYSl3WABmzwEizUnCJ/ckLEY1ufSbV4Nl+ak+9e/9gI3D37rHjcNCfGK0IT+IqAxH+PH7+Dc/OWJpFvghIpS5n4PIEbZndg2fBhbh8JypyTHjKy6V5xdDobo6kpmsTfh++LkiY+lnuJe9PGDq/WJO7uIue49mARhTJpxxYDu9IJFb/9SNnI67/aLDIN4gQWSsYD9h4Tn7DHg+jjnb7R5o+vMTUgkF//FSb0g0xCVXbTJVU5TWjF2ha08LiRBnnnizTnhMGQaajMbryeGYhxW1Nacll/XQOYeQUyDbWboW2Fv0klE78row92oXlzya7V3wSZiKqcpkuZYD1WqG1o/iFjYwbyZJ7LTAPZTe5iYuti5eZmtPiiAd9CpgLj42dCDU3kNL4SbEK8JUITy9BH+h3wN/rZ1EBu45npNuC6JVJQVwfCZgZqt0HXdBtgnPtAbTM9A7VmBtihywQDzutCnfdpA/Id0Z77dIRYB+IbYn9jZyYYOOQ62nTvDmQ32WZhjV6VdgM3RQpBDyjwTiPxRdktaq5Zw38ANiHcEr7eKsVbws/Efwdymy6uS/z32zrRpSvmUk5VqMOrTIIkwXVz6EwzA2j0OdBD7dvQpiKnSfme4jdsGkCnq0tj4mP0KVshSRBuibxlauDm6KlQFzDja7cLL81pRm9dS5jovenzHAYJBkZjhpUZmHVT2QCDB7pGC5n4v/1t6HGrRH3xjF53MXnFMxwSBOd1tDkO51cW8v+Z6b+U/o19f5aXL9wu1sjEHw7f0kFQT1x3HW2I0VGZQAv5vwDMQNSsQ5hAi9SIT3HFX3mtteuW8GqL6zMk317YDqyAU92vWTfhriGq52HyyhGdwQawg4v55y/80XXHHxZvQPhGsIpJr3iGoLCIdRNIrxLF9087fMrssS8e3UonKw15rzLKoXouwiXw5fbf4185js68931j8TeH/pp1V20rsAN8kWPMhevT4XVXI3/Fm/EhGnsPP/4eWVrXz/NqFp326CusyvrZvzUyH+IB7vw7TMQmlFOevYkKtwf32PvhOyBuUGiAnXg8lSYmvnwGdd397XYDK9mWAkT9TKie21NpwuE9tHr6g9nLyBO0CSQKmNOjTAY7YSSqcicbekg02OFiKzZpwr3uv3Elz4dkAyOlOFT31wmLjOouwarfMHL5Ia0hZcDZ4L3uubj3V+qsSKu34xNcEueR5Ye0g3SCHS5cufOIT7kV329Ccd+xBz68A1XsUuP7ELsLLH6xq61mHTvxJXdv2A9wEP8Dfp0Z4ksPIgkAAAAASUVORK5CYII=">Sign in with Google','','full google','googleIn');
 return `<section id="googlePanel" class="card col">
 ${googleEmail?`<b style="overflow-wrap:anywhere">${esc(googleEmail)}</b>
 ${syncInfo.enabled?`<p role="status">${esc(syncLabel())}</p>
 ${['permission','access'].includes(syncInfo.status)?btn('syncEnable','Reconnect Google','','primary full'):''}
 <small>Changes and deletions sync automatically. Signing out stops sync and keeps the local copy.</small>`:
 `<p>${esc(syncCopy)}</p>${btn('syncEnable','Turn on sync','','primary full')}`}
 <div class="row">${btn('google','Switch account','','grow','googleIn')+btn('google','Sign out','','quiet','googleOut')}</div>`:
 `<p>${esc(syncCopy)}</p>${signIn}`}
 </section>`;
}
let section='';
const sections={
 appearances:['Appearances','studio'], preferences:['Preferences','settings'],
 sync:['Sync and Backup','download'], about:['About KeepSake','book'],
 skins:['UI skins','studio','appearances'], grounds:['Backgrounds','photo','appearances'],
 icons:['App icons','core','appearances'],
 ai:['Connect to AI (MCP)','robot'], google:['Google sign-in','book','sync'],
 encrypted:['Encrypted backups','lock','sync']
};
function settingRows(keys){
 return keys.map(key=>{
   const [name,symbol]=sections[key];
   return btn('section',`<span class="setting-icon">${icon(symbol,22)}</span><span class="grow">${name}</span>${icon('next',18)}`,'','quiet full left',key);
 }).join('');
}
function settings(){
 if(!section)return title('Settings')+`<section class="card settings-list">${settingRows(['appearances','preferences','ai','sync','about'])}</section><section class="card settings-list actions-card">${btn('widgets','Add homescreen widgets','plus','quiet full left')+btn('updates','Check for updates','download','quiet full left')+btn('donate','Donate to KeepSake','heart','quiet full left')}</section>`;
 const [name,,parent='']=sections[section];
 const top=`<div class="row studio-title">${ib('section','back','Back to '+(parent?sections[parent][0]:'Settings'),parent)}<h1>${name}</h1></div>`;
 if(['skins','icons','grounds'].includes(section))return top+gallery(section);
 if(section==='ai')return top+aiPanel();
 if(section==='google')return top+googlePanel();
 if(section==='encrypted')return top+`<div class="col">${schedulePanel()}<section class="card col"><p>Save a snapshot with a separate passphrase. You’ll also need your vault PIN to read private pages.</p>
 <span class="cap">On this device</span><div class="row">${btn('backup','Export','download','grow','export')+btn('backup','Restore','undo','grow','restore')}</div>
 <span class="cap">Older Google Drive snapshots</span><p>Recover a previously saved encrypted backup. New backups use local storage.</p>
 ${btn('backup','Restore from Drive','undo','','drive-restore')}
 <small>Restoring pauses Drive and AI sync. Reconnect only after checking your local records.</small></section></div>`;
 let list;
 if(section==='appearances')list=settingRows(['skins','grounds','icons'])+`
 <label class="line"><div class="grow"><b>Lite / Reduce Motion</b><p>Still backgrounds and simpler transitions.</p></div><input type="checkbox" id="lite" ${pref.lite?'checked':''}></label>`;
 if(section==='preferences')list=btn('clock',`<span class="grow">My day ends at</span><span id="cut">${cutoff()}</span>${icon('next',18)}`,'','quiet full left')+`
 ${reminderPanel()}
 <label class="line"><div class="grow"><b>Always keep music on</b><p id="musicChoice">${pref.alwaysMusic?esc(sounds[pref.sound]):'Play when KeepSake opens.'}</p></div><input type="checkbox" id="alwaysMusic" ${pref.alwaysMusic?'checked':''}></label>
 <label class="line"><div class="grow"><b>Lock KeepSake</b><p>Use biometrics or your screen lock on return. Hide tasks on widgets.</p></div><input type="checkbox" id="appLock" ${lockEnabled?'checked':''}></label>
 <label class="line"><div class="grow"><b>Allow screenshots and screen recording</b><p>Turn off to protect KeepSake screens on this device.</p></div><input type="checkbox" id="screenCapture" ${captureAllowed?'checked':''}></label>
 ${stamp.pin?btn('removePin','Remove vault PIN','unlock','quiet full left'):''}`;
 if(section==='sync')list=settingRows(['google','encrypted']);
 if(section==='about')list=`<small>KeepSake v4.3.7</small>
 ${btn('legal','Privacy policy','book','quiet full left','privacy')+btn('legal','Terms of service','book','quiet full left','terms')}
 ${btn('legal','Font licenses','book','quiet full left','licenses')}`;
 return top+`<section class="card settings-list">${list}</section>`;
}
actions.section=key=>{
 section=key;
 if(key==='ai')refreshAI();
 if(key==='preferences')refreshReminder();
 if(key==='encrypted')refreshSchedule();
 $('main').innerHTML=settings();
 window.scrollTo(0,0);
};
function refreshMusic(){
 if($('#alwaysMusic'))$('#alwaysMusic').checked=!!pref.alwaysMusic;
 if($('#musicChoice'))$('#musicChoice').textContent=pref.alwaysMusic?sounds[pref.sound]:'Play when KeepSake opens.';
}
function restoreMusic(){
 playing=!!pref.alwaysMusic&&Object.keys(sounds).includes(pref.sound);
 if(!Object.keys(sounds).includes(pref.sound))pref.sound='piano';
 pref.alwaysMusic=playing;
 musicQueue=[];
}
async function chooseMusic(id,always){
 if(recording)return say('Finish recording first.');
 musicQueue=[];
 pref.sound=id;playing=true;pref.alwaysMusic=always;
 if(always&&!pref.vol)pref.vol=.38;
 refreshMusic();await syncAudio();await savePrefs();
 if($('#volume'))sound();
}
actions.preferred=async id=>{
 dismiss();await chooseMusic(id,true);
};
document.addEventListener('change',async e=>{
 if(e.target.id!=='alwaysMusic')return;
 if(e.target.checked){
   e.target.checked=false;
   modal('Choose your music',`<p>Play this sound each time you open KeepSake. It pauses when you leave.</p>
   <div class="grid">${Object.entries(sounds).map(([id,label])=>btn('preferred',label,'music','',id)).join('')}</div>`);
 }else{
   pref.alwaysMusic=false;playing=false;refreshMusic();await syncAudio();await savePrefs();
 }
});
actions.widgets=()=>modal('Add homescreen widgets',
 btn('pin','Write my day','book','full left','journal')+
 btn('pin','Add a milestone','flag','full left','milestone')+
 btn('pin','To-do','todo','full left','todo')+
 '<small>Tap a widget to write without opening the full journal. To-do shows tasks unless Lock KeepSake is on.</small>');
actions.pin=async(type,button)=>{
 const started=await api('pinWidget',{type});
 if(!button.isConnected)return;
 if(started)return dismiss();
 modal('Add from your home screen','<p>Touch and hold an empty space, tap Widgets, then choose KeepSake and drag the widget into place.</p>'+
   btn('widgetHome','Go to home screen','next','primary'));
};
actions.widgetHome=()=>{dismiss();return api('widgetHome')};

actions.clock=()=>{
 const parts=cutoff().split(':');
 const unit=(label,n)=>`<input inputmode="numeric" maxlength="2" id="time${n}" aria-label="${label}" value="${parts[n]}">`;
 modal('My day ends at',`<div class="clock-row">${unit('Hours',0)}<b>:</b>${unit('Minutes',1)}</div>
 <div class="dial"><div class="hand"></div><div class="numbers"></div></div>
 <p>Use 24-hour time. Writing before this time counts toward the previous day. Saved dates stay the same.</p>${btn('setTime','Save time','check','primary')}`);
 const dial=$('.dial'),fields=$$('.clock-row input');
 let mode=0;
 function paint(){
   const n=Number(fields[mode].value)||0;
   const angle=n*(mode?6:30);
   const radius=mode||n>=1&&n<=12?41:26;
   $('.hand').style.cssText=`height:${radius}%;transform:rotate(${angle}deg)`;
   for(const item of $$('.numbers button'))item.setAttribute('aria-pressed',String(+item.value===n));
 }
 function face(unit){
   mode=unit;
   fields.forEach((el,i)=>el.classList.toggle('active',i===mode));
   $('.numbers').innerHTML=Array.from({length:mode?12:24},(_,i)=>{
     const rad=i*Math.PI/6,r=i<12?41:26;
     const n=mode?i*5:i===0?12:i===12?0:i;
     return `<button type="button" value="${n}" style="left:${50+r*Math.sin(rad)}%;top:${50-r*Math.cos(rad)}%">${String(n).padStart(2,'0')}</button>`;
   }).join('');
   paint();
 }
 function set(n){
   fields[mode].value=String(n).padStart(2,'0');
   paint();
 }
 fields.forEach((el,i)=>{
   el.onfocus=()=>{face(i);el.select()};
   el.oninput=paint;
 });
 $('.numbers').onclick=e=>{
   if(e.target.tagName!=='BUTTON')return;
   set(e.target.value);if(!mode)face(1);
 };
 // Drag the hand or tap between the labels for single-minute precision.
 let dragging=false;
 function point(e){
   const rect=dial.getBoundingClientRect(),x=e.clientX-rect.left-rect.width/2,y=e.clientY-rect.top-rect.height/2;
   const distance=Math.hypot(x,y)/rect.width;
   if(distance<.1)return;
   const turn=(Math.atan2(x,-y)/(2*Math.PI)+1)%1;
   const hour=Math.round(turn*12)%12;
   set(mode?Math.round(turn*60)%60:distance<.335?(hour?hour+12:0):hour||12);
 }
 dial.onpointerdown=e=>{
   if(!e.isPrimary)return;
   e.preventDefault();document.activeElement.blur();
   dragging=true;dial.setPointerCapture(e.pointerId);point(e);
 };
 dial.onpointermove=e=>{if(dragging&&e.isPrimary)point(e)};
 dial.onpointercancel=()=>{dragging=false};
 dial.onpointerup=e=>{
   if(!dragging||!e.isPrimary)return;
   dragging=false;point(e);if(!mode)face(1);
 };
 face(0);
};
actions.setTime=async()=>{
 const values=$$('.clock-row input').map(field=>field.value);
 if(values.some((v,i)=>!/^\d{1,2}$/.test(v)||+v>=(i?60:24)))return say('Choose a time between 00:00 and 23:59.');
 pref.cut=+values[0]*60+Number(values[1]);
 await savePrefs();chosenDay.home=chosenDay.todo='';
 dismiss();if($('#cut'))$('#cut').textContent=cutoff();
};
document.addEventListener('change',async e=>{
 if(e.target.id==='screenCapture'){
    const field=e.target;field.disabled=true;
    try{captureAllowed=await api('capture',{allow:field.checked})}
    catch(err){say(err.message)}
    finally{field.checked=captureAllowed;field.disabled=false;if($('#screenCapture'))$('#screenCapture').checked=captureAllowed}
 }
 if(e.target.id==='appLock'){
    const field=e.target;field.disabled=true;
    try{lockEnabled=await api('setLock',{enabled:field.checked});say(lockEnabled?'App lock is on':'App lock is off')}
    catch(err){say(err.message)}
    finally{field.checked=lockEnabled;field.disabled=false;if($('#appLock'))$('#appLock').checked=lockEnabled}
 }

 if(e.target.id==='lite'){pref.lite=e.target.checked;appearance();await savePrefs()}
});
function pinPrompt(move=false){
 const create=!stamp.pin;
 modal(move?(create?'Set your private PIN':'Save privately'):(create?'Create your vault':'Unlock your vault'),`<div class="row">${icon('lock',38)}<p>${create?'Choose 6–16 digits. Losing this PIN means losing your private pages. It can’t be reset.':(move?'Enter your vault PIN. This memory will only appear inside your vault.':'Only private pages appear here.')}</p></div>
 <input id="pin" type="password" inputmode="numeric" autocomplete="off" maxlength="16" placeholder="Private PIN">
 ${create?'<input id="again" type="password" inputmode="numeric" autocomplete="off" maxlength="16" placeholder="Repeat PIN">':''}
 ${btn('verify',move?'Save privately':create?'Create vault':'Unlock','lock','primary')}`);
 actions.verify=async(_,b)=>{
    const pin=$('#pin').value;
    if(!/^\d{6,16}$/.test(pin))return say('Use 6 to 16 digits.');
    if(create&&pin!==$('#again').value)return say('PINs don’t match.');
    b.textContent='Opening…';
    try{
      $('#overlay').dataset.busy='yes';
      await api('unlock',{pin});stamp.pin=true;
      delete $('#overlay').dataset.busy;dismiss();
      if(move){try{await save(true)}finally{if(route==='editor')await api('lock')}}
      else{privateMode=true;await go('vault')}
    }catch(err){if($('#pin')){$('#pin').value='';$('#pin').focus()}throw err}
    finally{delete $('#overlay').dataset.busy;b.textContent=move?'Save privately':create?'Create vault':'Unlock'}
 };
}
async function backup(which){
 const restore=which.includes('restore'),drive=which.includes('drive');
 if(drive&&!googleEmail){
   await googleAccount('googleIn',true);
   if(route!=='settings'||!googleEmail)return;
 }
 const account=drive?googleEmail:'';
 modal(restore?'Restore a snapshot':'Create a backup',`<p>${drive?'Drive account <b style="overflow-wrap:anywhere">'+esc(account)+'</b><br>':'Choose a file with the Android picker. '}
 ${restore?'Restoring replaces all current entries, tasks, attachments, settings and vault data. Export a copy first. This stops AI sync.':'All pages, including your locked vault, tasks, attachments and settings are included. '}</p>
 <p>Use a separate passphrase of at least 12 characters. There is no password recovery.</p>
 <input id="pass" type="password" autocomplete="off" placeholder="Backup passphrase">
 ${restore?'<label class="line"><input type="checkbox" id="sure">Replace my local journal</label>':'<input id="again" type="password" autocomplete="off" placeholder="Repeat passphrase">'}
 ${btn('transfer',drive?'Continue with Google':restore?'Choose archive':'Save archive','lock','primary')}`);
 actions.transfer=async(_,el)=>{
   const pass=$('#pass').value;
   if(pass.length<12)return say('Use at least 12 characters.');
   if(!restore&&pass!==$('#again').value)return say('Passphrases don’t match.');
   if(restore&&!$('#sure').checked)return say('Please confirm replacement.');
   $('#overlay').dataset.busy='yes';el.textContent='Working…';
   try{
     try{await api('backup',{pass,restore,drive,account})}
     finally{if(restore)await syncUpdate(false)}
     delete $('#overlay').dataset.busy;dismiss();
     if(restore){playing=false;await boot();await syncAudio()}
     say(restore?'Journal restored':'Encrypted backup saved');
   }finally{delete $('#overlay').dataset.busy;el.textContent='Continue'}
 };
}
async function restyle(){
 const y=window.scrollY;appearance();await savePrefs();if(route!=='settings')return;header();nav();$('main').innerHTML=settings();window.scrollTo(0,y);
}
Object.assign(actions,{
 donate:()=>api('donate'),google:op=>googleAccount(op),syncEnable,unlock:()=>pinPrompt(),backup,sound,
 skin:async i=>{pref.skin=+i;pref.bg=-1;await restyle();say(skins[i][0])},
 ground:async i=>{pref.bg=+i;await restyle();say(grounds[i])},
 wall:async()=>{const r=await api('pick',{purpose:'wall'});pref.wall=r.wall;pref.bg=13;await restyle()},
 toggle:async()=>{if(pref.sound==='silent')pref.sound='piano';playing=!playing;if(!playing)pref.alwaysMusic=false;refreshMusic();await syncAudio();await savePrefs();if($('#volume'))sound()},
 track:id=>chooseMusic(id,!!pref.alwaysMusic),
 legal:id=>modal({privacy:'Privacy policy',terms:'Terms of service',licenses:'Open font licenses'}[id],legalText[id])
});

let musicQueue=[],voiceCapture=false;
window.songEnded=async name=>{
 if(!playing||pref.sound!==name||pref.alwaysMusic)return;
 if(!musicQueue.length){
   musicQueue=['lofi','box','piano'].filter(k=>k!==name);
   if(Math.random()<.5)musicQueue.reverse();
   musicQueue.push(name);
 }
 let next=musicQueue.shift();
 if(next===name)next=musicQueue.shift();
 pref.sound=next;
 await syncAudio();
 if($('#volume'))sound();
};


const reminderTopics=[[1,'Journal'],[2,'Milestones'],[4,'To-do']];
let reminder={on:false,minute:1230,topics:7};
function reminderPanel(expanded=false){
 const time=[Math.floor(reminder.minute/60),reminder.minute%60].map(n=>String(n).padStart(2,'0')).join(':');
 const settings=btn('notificationSettings',reminder.blocked?'Allow notifications':reminder.silent?'Sound off · Edit':'Alert settings','','quiet grow');
 return `<div id="dailyCheck">
  <label class="line"><b class="grow">Daily check-in</b>
   <input id="dailyToggle" type="checkbox" ${reminder.on?'checked':''}></label>
  ${reminder.on?`<details id="reminderOptions" ${expanded?'open':''}>
   <summary><span class="grow">${reminder.exact?'Remind me at':'Remind me around'} <b>${time}</b></span>${icon('next',18)}</summary>
   <div class="line topics" role="group" aria-label="Remind me about">
    ${reminderTopics.map(([bit,name])=>`<label><input type="checkbox" data-topic="${bit}" ${(reminder.topics??7)&bit?'checked':''}>${name}</label>`).join('')}
   </div>
   <label class="line"><span class="grow">Time</span><input id="dailyTime" type="time" value="${time}" aria-label="Reminder time"></label>
   ${reminder.exact?'':`<div class="line"><small class="grow">Android may delay reminders.</small>${btn('preciseTime','Precise timing')}</div>`}
   <div class="row line">${btn('testReminder','Send test','','grow')}${settings}</div>
  </details>`:reminder.blocked&&reminder.showSettings?settings:''}
 </div>`;
}
actions.preciseTime=()=>api('reminderSettings',{timing:true});
actions.notificationSettings=()=>api('reminderSettings');
actions.testReminder=async()=>{
 if(await api('testReminder'))say(reminder.banner===false?'Check the notification shade. For pop-ups, open Alert settings.':'Test sent. Check your notifications.');
 else {await refreshReminder();say('Allow notifications in Android settings first.')}
};
async function refreshReminder(change){
 const data=await api(change?'reminder':'reminderState',change||{});
 if(!Number.isInteger(data?.minute))return;
 data.showSettings=data.blocked&&(data.requested||change?.on||reminder.showSettings);
 reminder=data;
 const panel=$('#dailyCheck');
 if(panel)panel.outerHTML=reminderPanel(!!$('#reminderOptions')?.open||!!change?.prompt);
 if(change?.on&&!data.on)say('Reminders are off. Allow notifications in Android settings to use them.');
}
document.addEventListener('change',async e=>{
 const el=e.target;
 if(el.matches('#dailyCheck [data-topic]')){
   const topics=$$('#dailyCheck [data-topic]:checked').reduce((n,box)=>n|Number(box.dataset.topic),0);
   if(!topics){el.checked=true;say('Keep one selected or turn off Daily check-in.');return}
   try{await api('reminderTopics',{topics});reminder.topics=topics}
   catch(err){el.checked=!el.checked;say(err.message)}
   return;
 }
 if(!['dailyToggle','dailyTime'].includes(el.id))return;
 const toggle=el.id==='dailyToggle';
 if(!toggle&&!el.value)return;
 const [hours,mins]=toggle?[0,0]:el.value.split(':').map(Number);
 el.disabled=true;
 try{await refreshReminder({on:toggle?el.checked:true,prompt:toggle&&el.checked,minute:toggle?reminder.minute:hours*60+mins})}
 catch(err){el.disabled=false;if(toggle)el.checked=reminder.on;say(err.message)}
});
