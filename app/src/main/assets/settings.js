'use strict';
const sounds={silent:'Silent',rain:'Window rain',fire:'Fireplace',forest:'Forest wind',lofi:'Soft lo-fi',box:'Music box',piano:'Evening piano'};
function bindVolume(el){
 if(!el)return;
 el.oninput=()=>{pref.vol=+el.value/100;api('audio',{sound:pref.sound,vol:pref.vol,playing});for(let s of $$('input[type=range]'))s.value=el.value};
 el.onchange=()=>savePrefs();
}
function soundButton(){
 return btn('sound','','music','txt circle','','aria-label="Soundscapes" aria-pressed="'+playing+'"');
}
function syncAudio(){
 const button=$('header [data-act="sound"]');
 if(button)button.setAttribute('aria-pressed',String(playing));
 return api('audio',{sound:pref.sound,vol:pref.vol,playing});
}
function sound(){
 modal('Soundscapes',`<div class="grid">${Object.entries(sounds).map(([id,n])=>btn('track',n,id===pref.sound?'check':'music',id===pref.sound?'chosen':'',id)).join('')}</div>
 <div class="row">${ib('toggle',playing?'pause':'play',playing?'Pause':'Play','','primary circle')}<input id="volume" type="range" min="0" max="100" value="${Math.round(pref.vol*100)}" aria-label="Volume"></div><small>Music moves to a different piece when each one ends. Nature sounds stay on your chosen scene.</small>`);
 bindVolume($('#volume'));
}
const cutoff=()=>String(Math.floor(pref.cut/60)).padStart(2,'0')+':'+String(pref.cut%60).padStart(2,'0');
function settings(){
 return title('Settings')+`<div class="col">
 ${btn('go',icon('studio',29)+'<div class="grow"><h3>Studio</h3><small>Skins, app icons and backgrounds</small></div>'+icon('next'),'','card left full','studio')}
 <section class="card"><h3>My journal</h3>
 <label class="line"><div class="grow"><b>My day ends at</b><p>Before this time, writing counts for the previous date. Saved days stay put.</p></div>
 <input style="width:128px" id="cut" type="time" value="${cutoff()}"></label>
 <label class="line"><div class="grow"><b>Lite / Reduce Motion</b><p>Still backgrounds and simpler transitions.</p></div><input type="checkbox" id="lite" ${pref.lite?'checked':''}></label>
 ${btn('unlock','Private vault','lock','quiet full left')+(stamp.pin?btn('removePin','Remove vault PIN','unlock','quiet full left'):'')+btn('wrapped','Preview Quarterly Wrapped','spark','quiet full left',0)}
 </section>
 <section class="card col"><h3>Encrypted backups</h3><p>Save a snapshot with a separate passphrase. You’ll also need your vault PIN to read private pages.</p>
 <span class="cap">On this device</span><div class="row">${btn('backup','Export','download','grow','export')+btn('backup','Restore','undo','grow','restore')}</div>
 <span class="cap">Google Drive · Optional</span><p>Sign in with Google to keep one encrypted snapshot in your private app folder.</p>
 ${btn('backup','Back up to Google Drive','lock','primary','drive')+btn('backup','Restore from Drive','undo','','drive-restore')}
 <small>Manual backup only. No background uploads.</small></section>
 <section class="card"><h3>About KeepSake</h3><p>1.2.0 · com.keepsake.journal.offline</p>
 ${btn('legal','Privacy policy','book','quiet full left','privacy')+btn('legal','Terms of service','book','quiet full left','terms')+btn('legal','Font licenses','book','quiet full left','licenses')}</section></div>`;
}
document.addEventListener('change',async e=>{
 if(e.target.id==='cut'&&e.target.value){
    const [h,m]=e.target.value.split(':').map(Number);
    pref.cut=h*60+m;await savePrefs();chosenDay.home=chosenDay.todo='';say('Day boundary saved.');
 }
 if(e.target.id==='lite'){pref.lite=e.target.checked;appearance();await savePrefs()}
});
function pinPrompt(move=false){
 const create=!stamp.pin;
 modal(move?(create?'Set your private PIN':'Save privately'):(create?'Create your vault':'Unlock your vault'),`<div class="row">${icon('lock',38)}<p>${create?'Choose 6–16 digits. This PIN cannot be reset. Keep it somewhere safe.':(move?'Enter your vault PIN. This memory will only appear inside your vault.':'Only private pages appear here.')}</p></div>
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
    }finally{delete $('#overlay').dataset.busy;b.textContent=move?'Save privately':create?'Create vault':'Unlock'}
 };
}
function backup(which){
 const restore=which.includes('restore'),drive=which.includes('drive');
 modal(restore?'Restore a snapshot':'Create a backup',`<p>${drive?'Google will ask for access to KeepSake’s private Drive folder. ':'Choose a file with the Android picker. '}
 ${restore?'Restoring replaces all current entries, tasks, attachments, settings and vault data. Export a copy first.':'All pages, including your locked vault, tasks, attachments and settings are included. '+(drive?'This replaces the previous Drive snapshot.':'')}</p>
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
     await api('backup',{pass,restore,drive});
     delete $('#overlay').dataset.busy;dismiss();
     if(restore){playing=false;await boot();await syncAudio()}
     say(restore?'Journal restored':'Encrypted backup saved');
   }finally{delete $('#overlay').dataset.busy;el.textContent='Continue'}
 };
}
async function restyle(){
 const y=window.scrollY;appearance();await savePrefs();header();nav();$('main').innerHTML=studio();window.scrollTo(0,y);
}
Object.assign(actions,{
 unlock:()=>pinPrompt(),backup,sound,
 skin:async i=>{pref.skin=+i;pref.bg=-1;await restyle();say(skins[i][0])},
 ground:async i=>{pref.bg=+i;await restyle();say(grounds[i])},
 wall:async()=>{const r=await api('pick',{purpose:'wall'});pref.wall=r.wall;pref.bg=13;await restyle()},
 toggle:async()=>{if(pref.sound==='silent')pref.sound='piano';playing=!playing;await syncAudio();await savePrefs();if($('#volume'))sound()},
 track:async id=>{musicQueue=[];pref.sound=id;playing=id!=='silent';await syncAudio();await savePrefs();if($('#volume'))sound()},
 legal:id=>modal({privacy:'Privacy policy',terms:'Terms of service',licenses:'Open font licenses'}[id],legalText[id])
});

let musicQueue=[];
window.songEnded=async name=>{
 if(!playing||pref.sound!==name)return;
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
