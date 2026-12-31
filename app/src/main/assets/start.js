'use strict';
let lockEnabled=false,captureAllowed=true;
async function boot(){
 const data=await api('boot');
 Object.assign(pref,{alwaysMusic:false},data.prefs);restoreMusic();lockEnabled=!!data.locked;captureAllowed=data.captureAllowed!==false;
 syncInfo=data.sync||{};googleEmail=data.googleEmail||'';stamp=data;launcher=data.launcher||0;chosenDay.home=chosenDay.todo=chosenDay.marks='';draftTasks={};draftPriorities={};taskList=[];appearance();await go('home');await refreshAI();if(playing)await syncAudio();
}
boot().catch(e=>say(e.message));
let lastTouch=Date.now(),lastDrivePoll=0,lastAiPoll=0;
function activity(){
 lastTouch=Date.now();
 if(document.body.classList.contains('resting'))document.body.classList.remove('resting');
}
for(const name of ['pointerdown','keydown','scroll'])window.addEventListener(name,activity,{passive:true});
function periodicCheck(){
 if(document.hidden)return;
 const now=Date.now(),idle=now-lastTouch>=120000;
 document.body.classList.toggle('resting',idle);
 if(['home','todo','marks'].includes(route)&&$('#overlay').hidden)wake();
 if(route==='editor'||privateMode)return;
 const drive=syncInfo.enabled&&now-lastDrivePoll>=(idle?600000:180000);
 const ai=aiInfo.enabled&&now-lastAiPoll>=(idle?300000:60000);
 if(!drive&&!ai)return;
 if(drive)lastDrivePoll=now;
 if(aiInfo.enabled)lastAiPoll=now;
 api('autoPoll',{drive:!!drive});
}
setInterval(periodicCheck,60000);
