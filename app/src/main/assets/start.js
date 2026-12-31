'use strict';
let lockEnabled=false;
async function boot(){
 const data=await api('boot');
 Object.assign(pref,{alwaysMusic:false},data.prefs);restoreMusic();lockEnabled=!!data.locked;
 syncInfo=data.sync||{};googleEmail=data.googleEmail||'';stamp=data;launcher=data.launcher||0;chosenDay.home=chosenDay.todo='';draftTasks={};draftPriorities={};taskList=[];appearance();await go('home');await refreshAI();if(playing)await syncAudio();
}
boot().catch(e=>say(e.message));
setInterval(()=>{if(!document.hidden&&['home','todo'].includes(route)&&$('#overlay').hidden)wake()},60000);
setInterval(()=>{if(!document.hidden&&(aiInfo.enabled||syncInfo.enabled)&&route!=='editor'&&!privateMode)api('syncPoll')},45000);
