'use strict';
// Return -1 when an update exists. Only stable numeric versions are comparable.
function compareVersions(installed,latest){
 const parse=v=>{
   if(typeof v!=='string'||!/^v?\d{1,8}(?:\.\d{1,8}){0,3}$/.test(v))throw Error('Invalid release');
   return v.replace(/^v/,'').split('.').map(Number);
 };
 const a=parse(installed),b=parse(latest);
 for(let i=0;i<Math.max(a.length,b.length);i++){
   const diff=(a[i]||0)-(b[i]||0);
   if(diff)return Math.sign(diff);
 }
 return 0;
}
if(typeof module!=='undefined')module.exports=compareVersions;
