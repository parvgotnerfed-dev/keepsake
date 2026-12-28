'use strict';
async function boot(){
 const data=await api('boot');
 Object.assign(pref,data.prefs);
 googleEmail=data.googleEmail||'';stamp=data;launcher=data.launcher||0;chosenDay.home=chosenDay.todo='';draftTasks={};appearance();await go('home');
}
boot().catch(e=>say(e.message));
setInterval(()=>{if(!document.hidden&&['home','todo'].includes(route)&&$('#overlay').hidden)wake()},60000);
