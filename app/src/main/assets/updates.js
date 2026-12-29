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
 modal('Downloading update','<p id="downloadStatus" role="status">Downloading and verifying the APK…</p><progress class="full" max="100"></progress>');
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
 prompt.textContent=n<100?'Downloading… '+n+'%':'Verifying the signature…';
 prompt.nextElementSibling.value=n;
};
actions.installPermission=()=>api('installPermission');
actions.installUpdate=async()=>{
 const result=await api('installUpdate');
 if(!result.allowed)return readyToInstall(false);
 dismiss();
};
