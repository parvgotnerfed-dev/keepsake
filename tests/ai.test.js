'use strict';
const test=require('node:test'),assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs');
function bridge(){
 const calls=[],ui={actions:{},route:'settings',section:'ai',esc:s=>String(s).replaceAll('<','&lt;'),
  icon:()=>'',btn:(key,label,i,c,v,attrs)=>'<button '+(attrs||'')+'>'+label+'</button>',say(){},$:()=>null,
  modal:(title,text)=>ui.modalText=text,dismiss(){},confirmAction:(title,text,label,fn)=>ui.accept=fn,
  api:async(op,a)=>{calls.push([op,a]);if(op==='aiState')return ui.state;
    if(op==='aiRecovery')return {trash:[{label:'<script>',day:'2026-01-01',k:'todo:sample'}],conflicts:[]}},
  state:{enabled:false,configured:false,status:'off'},calls};
 vm.runInNewContext(fs.readFileSync('app/src/main/assets/ai.js','utf8'),ui);
 return ui;
}
test('off and unconfigured render safely, no side effects from visiting',async()=>{
 const ui=bridge();await ui.refreshAI();
 assert.match(ui.aiPanel(),/disabled/);
 assert.ok(!ui.aiPanel().includes('Delete server data'));
 assert.deepEqual(ui.calls.map(x=>x[0]),['aiState','aiRecovery']);
 ui.actions.aiReview();assert.ok(!ui.modalText.includes('<script>'));
});
test('login, disconnect and server deletion require distinct confirmation',async()=>{
 const ui=bridge();
 ui.state={enabled:true,configured:true,linked:true,email:'<script>',status:'ok'};
 await ui.refreshAI();
 assert.match(ui.aiPanel(),/Manage connection/);ui.actions.aiManage();assert.match(ui.modalText,/Delete server data/);assert.ok(!ui.aiPanel().includes('<script>'));
 for(const [action,op] of [['aiSign','aiLogin'],['aiDisconnect','aiDisconnect'],['aiErase','aiErase']]){
   ui.actions[action]();
   assert.ok(!ui.calls.some(x=>x[0]===op));
   await ui.accept();
   const calls=ui.calls.filter(x=>x[0]===op);
   assert.equal(calls.length,1);
   if(op==='aiErase')assert.equal(calls[0][1].confirmed,true);
 }
});
