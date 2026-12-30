'use strict';
const updateClose=()=>btn('dismiss','Close','','full');
actions.updates=async()=>{
 modal('Check for updates','<p id="checking" role="status">Checking for updates…</p>');
 const prompt=$('#checking');
 try{
   const result=await api('updates');
   if(!prompt.isConnected)return;
   if(result.offline)return modal('Updates through F-Droid','<p>Open your F-Droid client and refresh its repositories to check for updates.</p>'+updateClose());
   const {installed,latest}=result,status=compareVersions(installed,latest);
   const detail=`<p>Installed ${esc(installed)} · Latest ${esc(latest.replace(/^v/,''))}</p>`;
   if(status>=0)return modal('You’re up to date',detail+updateClose());
   modal('Update available',detail+'<p>Download the signed APK from GitHub here. You choose when to install it.</p>'+
     btn('downloadUpdate','Download update','download','primary',latest)+updateClose());
 }catch{
   if(prompt.isConnected)modal('Couldn’t check for updates','<p>Check your connection and try again later.</p>'+updateClose());
 }
};
function readyToInstall(permission){
 modal(permission?'Ready to install':'Allow updates from KeepSake',
   (permission?'<p>Android will ask you to confirm the installation.</p>':'<p>Enable “Allow from this source” for KeepSake in Android settings. Then return here and tap Install update.</p>'+btn('installPermission','Open Android settings','settings','primary'))+
   btn('installUpdate','Install update','download',permission?'primary':'full')+updateClose());
}
actions.downloadUpdate=async latest=>{
 modal('Downloading update',`<section class="transfer">
   <div class="transferDial" role="progressbar" aria-label="Download" aria-valuemin="0" aria-valuemax="100">
     <svg viewBox="0 0 100 100" aria-hidden="true">
       <circle cx="50" cy="50" r="45" fill="none" stroke="var(--tint)" stroke-width="6"/>
       <circle class="transferArc" cx="50" cy="50" r="45" fill="none" stroke="var(--accent)" stroke-width="6"
         stroke-linecap="round" transform="rotate(-90 50 50)" pathLength="100" stroke-dasharray="100" stroke-dashoffset="100"/>
     </svg>
     <div class="transferMark">${icon('book',32)}</div>
   </div>
   <div class="transferCopy"><small>KeepSake ${esc(latest)}</small>
     <div class="transferValue" aria-hidden="true">…</div>
     <p id="downloadStatus" role="status">Connecting to GitHub…</p>
   </div>
 </section>`);
 const prompt=$('#downloadStatus');
 try{
   const result=await api('downloadUpdate',{latest});
   if(prompt.isConnected)readyToInstall(result.allowed);
 }catch{
   if(prompt.isConnected)modal('Update unavailable','<p>The download or verification failed. Your current version is unchanged. Check again later.</p>'+updateClose());
 }
};
window.updateProgress=n=>{
 const prompt=$('#downloadStatus');if(!prompt)return;
 const panel=prompt.closest('.transfer'),dial=panel.querySelector('.transferDial');
 const percent=Math.max(0,Math.min(100,Math.floor(n)));
 dial.setAttribute('aria-valuenow',percent);
 panel.querySelector('.transferArc').style.strokeDashoffset=100-percent;
 panel.querySelector('.transferValue').textContent=percent+'%';
 const status=percent===100?'Verifying signature…':'Downloading APK…';
 if(prompt.textContent!==status)prompt.textContent=status;
 panel.classList.toggle('verifying',percent===100);
};
actions.installPermission=()=>api('installPermission');
actions.installUpdate=async()=>{
 const result=await api('installUpdate');
 if(!result.allowed)return readyToInstall(false);
 dismiss();
};
