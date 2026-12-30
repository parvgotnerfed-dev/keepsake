'use strict';
let aiInfo={},aiReview={trash:[],conflicts:[]};
const aiStatus={
 off:'Off',pending:'Changes on this phone are safe. Waiting to sync.',running:'Syncing…',
 ok:'Synced',expired:'Sign in again to resume.',rejected:'Sync stopped. Check server setup.',
 erased:'Server copy deleted. Sync is off.',local:'Off here. Reconnect and disconnect online to revoke server access.'
};
function aiGuide(step=0){
 const {email,serverUrl}=aiInfo;
 if(!aiInfo.enabled||!serverUrl)return;
 const pages=[
  ['Add KeepSake',`<p><b>ChatGPT</b> · On the web, open Settings → Apps → Create app. If needed, turn on Developer mode in Advanced settings.</p>
   <p><b>Claude</b> · Open Settings → Connectors → Add custom connector.</p>
   <small>Use KeepSake as the name. These options depend on your plan and workspace.</small>`],
  ['Paste the server URL',`<p>Copy this link into the MCP server URL field. Choose OAuth if asked.</p>
   <div class="card col"><span style="overflow-wrap:anywhere;user-select:text">${esc(serverUrl)}</span>
   ${btn('aiCopy','Copy link','','full')}</div>`],
  ['Choose your Google account',`<p>When KeepSake asks you to sign in, choose the same Google account you synced on this phone.</p>
   ${email?`<b style="overflow-wrap:anywhere">${esc(email)}</b>`:''}
   <small>Your ChatGPT or Claude login can be different.</small>`],
  ['Review access',`<p>Check which app is requesting access. If you trust it, tap <b>Allow access</b>.</p>
   <p>Try asking “What’s on my KeepSake to-do list?”</p>
   <small>Your journal and vault stay private. You can disconnect in KeepSake at any time.</small>`]
 ];
 const [title,body]=pages[step];
 modal('Connect to AI',`<small>Step ${step+1} of ${pages.length}</small><h3>${title}</h3>${body}
  <div class="row">${step?btn('aiStep','Back','','grow',step-1):btn('dismiss','Later','','grow')}
  ${step===pages.length-1?btn('dismiss','Done','check','primary grow'):btn('aiStep','Next','','primary grow',step+1)}</div>`);
}
Object.assign(actions,{
 aiGuide:()=>aiGuide(),
 aiStep:v=>aiGuide(Number(v)),
 aiCopy:async(_,button)=>{await api('aiCopyUrl');button.textContent='Link copied'}
});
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
 ${s.enabled&&s.serverUrl&&(s.last||s.status==='ok')?btn('aiGuide','Set up ChatGPT or Claude','','full'):''}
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
   const panel=$('#aiPanel');
   if(!panel||aiInfo!==info)return;
   panel.outerHTML=aiPanel();
   if(info.enabled&&info.status==='ok'&&info.serverUrl&&!info.guideShown&&$('#overlay').hidden){
     aiGuide();
     await api('aiGuideShown');
   }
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
