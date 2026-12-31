'use strict';
let backupSchedule={on:false,days:7};
function schedulePanel(){
 const s=backupSchedule;
 const info=s.on?'<small>'+esc(s.days===1?'Daily':'Weekly')+' · '+esc(s.folder||'Selected folder')+'</small>':'';
 const last=s.last?'<small>Last verified '+esc(new Date(s.last).toLocaleString())+'</small>':'';
 return `<section class="card col" id="backupSchedule">
  <div class="spread"><div class="grow"><b>Automatic local backups</b>${info}</div>
   ${btn('configureBackup',s.on?'Edit':'Set up','','quiet')}</div>
  ${s.on?`${last}${s.error?'<p role="alert">Backup failed. Check your folder and free space, then try again.</p>':''}
   <div class="row">${btn('backupNow','Back up now','','grow')}${btn('stopBackups','Turn off','','quiet')}</div>`:''}
 </section>`;
}
async function refreshSchedule(){
 backupSchedule=await api('autoState');
 const card=$('#backupSchedule');
 if(card)card.outerHTML=schedulePanel();
}
actions.configureBackup=()=>{
 const days=backupSchedule.days;
 modal('Automatic local backups',`
  <p>Choose a folder on this device. KeepSake saves a copy now, then keeps the latest three verified copies from this schedule.</p>
  <label class="spread">Frequency<select id="backupDays"><option value="1" ${days===1?'selected':''}>Daily</option><option value="7" ${days!==1?'selected':''}>Weekly</option></select></label>
  <input id="backupSecret" type="password" autocomplete="new-password" placeholder="Passphrase · 12+ characters" aria-label="Backup passphrase">
  <input id="backupRepeat" type="password" autocomplete="new-password" placeholder="Repeat passphrase" aria-label="Repeat passphrase">
  <small role="alert" id="backupIssue" hidden></small>
  <small>Android Keystore protects a saved copy of your passphrase on this device. Keep it somewhere safe for Restore. Private entries still need your vault PIN.</small>
  ${btn('chooseBackupFolder','Choose folder','download','primary')}`);
};
async function runBackup(op,params){
 const sheet=$('#overlay');
 sheet.dataset.busy='yes';
 const button=op==='autoFolder'?$('[data-act=chooseBackupFolder]'):$('[data-act=backupNow]');
 if(button){button.disabled=true;button.textContent='Backing up…'}
 try{
   await api(op,params);
   delete sheet.dataset.busy;
   if(op==='autoFolder')dismiss();
   say('Encrypted backup verified');
 }catch(e){
   if(button){button.disabled=false;button.textContent=op==='autoFolder'?'Choose folder':'Back up now'}
   if(e.message!=='Cancelled'){delete sheet.dataset.busy;if(op==='autoFolder')dismiss();say(e.message)}
 }finally{
   delete sheet.dataset.busy;
   await refreshSchedule();
 }
}
actions.chooseBackupFolder=async()=>{
 const pass=$('#backupSecret').value;
 const issue=$('#backupIssue');
 issue.textContent=pass.length<12?'Use at least 12 characters.':pass!==$('#backupRepeat').value?'Passphrases don’t match.':'';
 issue.hidden=!issue.textContent;
 if(!issue.hidden)return;
 $('#backupSecret').value=$('#backupRepeat').value='';
 await runBackup('autoFolder',{days:Number($('#backupDays').value),pass});
};
actions.backupNow=()=>runBackup('autoNow',{});
actions.stopBackups=()=>confirmAction('Turn off automatic backups?','Existing files stay in your folder. KeepSake will forget the saved passphrase.','Turn off',async()=>{
 await api('autoOff');await refreshSchedule();say('Automatic backups off');
});
