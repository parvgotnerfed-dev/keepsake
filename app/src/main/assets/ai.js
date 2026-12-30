'use strict';
let aiInfo={},aiReview={trash:[],conflicts:[]};
const aiStatus={
 off:'Off',pending:'Changes on this phone are safe. Waiting to sync.',running:'Syncing…',
 ok:'Synced',expired:'Sign in again to resume.',rejected:'Sync stopped. Check server setup.',
 erased:'Server copy deleted. Sync is off.',local:'Off here. Reconnect and disconnect online to revoke server access.'
};
function aiPanel(){
 const s=aiInfo,issues=aiReview.conflicts.length;
 const status=issues?issues+' changes need review':aiStatus[s.status]||'Off';
 return `<div id="aiPanel" class="col">
 <section class="card col">
 <div class="spread"><b>${s.enabled?'Connected':'Off'}</b>${icon('lock',20)}</div>
 ${s.email?`<span style="overflow-wrap:anywhere">${esc(s.email)}</span>`:''}
 ${s.status&&s.status!=='off'||issues?`<p role="status">${esc(status)}</p>`:''}
 ${s.last?`<small>Last sync ${esc(new Date(s.last).toLocaleString())}</small>`:''}
 <p>Share to-dos, public milestone titles and dates, Lite mode and your skin with the configured KeepSake server and authorized AI apps.</p>
 <small>Journal entries, milestone notes, attachments, moods and the vault stay on this phone. Use the same Google account in both places.</small>
 ${s.enabled?btn('aiNow','Sync now','check','primary full')+btn('aiDisconnect','Disconnect','','full'):
 btn('aiSign','Sign in with Google','','primary full','',s.configured?'':'disabled')}
 ${s.configured===false?'<small>This preview has no server configured. See SETUP.md to enable sign-in.</small>':''}
 </section>
 <section class="card col">
 ${btn('aiReview','Recovery ('+(aiReview.trash.length+issues+(aiReview.history||[]).length)+')','undo','quiet full left')}
 <small>Restore deleted tasks and milestones or review conflicting edits. Available offline.</small>
 ${s.linked&&s.status!=='erased'?btn('aiErase','Delete server data','trash','quiet full left'):''}
 </section></div>`;
}
async function refreshAI(){
 const info=await api('aiState');
 if(!info||typeof info!=='object')return;
 aiInfo=info;
 if(route==='settings'&&section==='ai'){
   aiReview=await api('aiRecovery');
   if($('#aiPanel'))$('#aiPanel').outerHTML=aiPanel();
 }
}
async function aiAction(op,args={}){
 try{await api(op,args)}
 finally{await refreshAI()}
}
function aiDescribe(item){
 if(!item)return 'Removed on this phone';
 if(item.kind==='setting')return (item.id==='lite'?'Lite mode ':'Skin ')+String(item.value);
 return (item.deleted?'Deleted · ':'')+item.day+' · '+(item.title||item.label)+(item.kind==='todo'?(item.done?' (done)':' (open)'):'');
}
function showReview(){
 const {trash,conflicts}=aiReview;
 const content=conflicts.map((x,i)=>`<section class="col" style="overflow-wrap:anywhere">
 <b>On this phone</b><span>${esc(aiDescribe(x.local))}</span>
 <b>On the server</b><span>${esc(aiDescribe(x.remote))}</span>
 <div class="row">${btn('aiChoice','Keep phone','','grow','local:'+i)+btn('aiChoice','Use server','','grow','remote:'+i)}</div></section>`).join('')+
 trash.map(x=>`<div class="line"><div class="grow" style="overflow-wrap:anywhere"><b>${esc(x.label)}</b>
 <p>${x.k.startsWith('todo:')?'To-do':'Milestone'} · ${esc(x.day)}</p></div>${btn('aiRestore','Restore','undo','quiet',x.k)}</div>`).join('');
 const history=(aiReview.history||[]).map(x=>`<div class="line"><div class="grow" style="overflow-wrap:anywhere"><b>Previous version</b><p>${esc(aiDescribe(x.row))}</p></div>${btn('aiPrevious','Use','undo','quiet',x.n)}</div>`).join('');
 modal('Recovery',(content+history)||'<p>No deleted items or conflicts.</p>');
}
async function aiResolve(args){
 dismiss();await api('aiResolve',args);await syncUpdate(true);say('Saved on this phone');
}
Object.assign(actions,{
 aiSign:()=>confirmAction('Connect to AI?','This will sync existing and future tasks, public milestone titles and dates, Lite mode and skin. The server operator and authorized AI apps can read shared data. Only connect your own account.','Continue with Google',()=>aiAction('aiLogin')),
 aiNow:()=>aiAction('syncPoll'),
 aiDisconnect:()=>confirmAction('Disconnect?','Stop syncing here and revoke access for all connected apps and phones when online. Existing server data stays in place.','Disconnect',()=>aiAction('aiDisconnect')),
 aiErase:()=>confirmAction('Delete server data permanently?','This removes tasks, milestones, settings and trash from your AI server and disconnects all clients. Everything on this phone stays. Select the linked Google account to confirm.','Delete server data',()=>aiAction('aiErase',{confirmed:true})),
 aiReview:showReview,
 aiPrevious:n=>confirmAction('Use previous version?','The current version will stay in Recovery. This change will sync when connected.','Use this version',()=>aiResolve({k:'history',choice:'history',n:+n})),
 aiRestore:k=>aiResolve({k,choice:'restore'}),
 aiChoice:v=>{
   const [choice,i]=v.split(':'),x=aiReview.conflicts[i];
   confirmAction('Resolve this conflict?','The selected version will sync. The other version stays in Recovery.','Use selected version',()=>aiResolve({k:x.k,choice,rev:x.remote.rev}));
 }
});
