import {test} from 'node:test'
import assert from 'node:assert/strict'
import {Records} from '../src/data.mjs'
import {storage} from './local.mjs'
function fixture(){const s=storage(),r=new Records(s.sql);r.install();return r}
const day='2026-12-30'
test('conditional edits, completion, trash, restore and replay',()=>{
  const r=fixture(),a=r.call('add_todo',{label:'Read',day})
  const b=r.call('edit_todo',{id:a.id,rev:a.rev,label:'Read history'})
  assert.throws(()=>r.call('delete_todo',{id:a.id,rev:a.rev}),/revision_conflict/)
  const c=r.call('complete_todo',{id:b.id,rev:b.rev})
  assert.equal(c.done,true)
  assert.deepEqual(r.sync({after:b.rev,changes:[{...b,label:'Offline copy'}]}).replies,[c])
  const d=r.call('delete_todo',{id:c.id,rev:c.rev})
  assert.deepEqual(r.call('list_todos',{}).items,[])
  assert.deepEqual(r.call('list_todos',{deleted:true}).items,[d])
  assert.equal(r.call('restore_todo',{id:d.id,rev:d.rev}).label,b.label)
  const m=r.call('add_milestone',{title:'Started',day})
  assert.equal(r.write({...m,rev:0}).rev,m.rev)
  assert.equal(r.call('list_milestones',{day}).items.length,1)
})
test('no arbitrary JSON, journal, vault, attachments, credentials or uncontrolled settings',()=>{
  const r=fixture(),m=r.call('add_milestone',{title:'Exam',day})
  for(const k of ['body','html','plain','excerpt','media','pages','mood','vault','prefs','hidden','__proto__','sub','email','token']){
    assert.throws(()=>r.sync({after:0,changes:[{...m,[k]:'PRIVATE'}]}))
    assert.throws(()=>r.call('add_todo',{label:'a',day,[k]:'PRIVATE'}))
  }
  for(const row of [{kind:'page',id:m.id,rev:0},{kind:'setting',id:'pin',value:1,rev:0},{...m,title:{html:'PRIVATE'}},{...m,day:'2026-02-31'}])
    assert.throws(()=>r.write(row))
  assert.throws(()=>r.call('read_journal',{}))
  assert.throws(()=>r.call('change_settings',{rev:0,appLock:false}))
  assert.throws(()=>r.call('change_settings',{rev:0,skin:14}))
  assert.equal(r.call('change_settings',{rev:0,lite:true}).value,true)
  assert.equal(r.call('get_settings',{}).items[0].value,true)
  assert.ok(!JSON.stringify(r.list(0)).includes('PRIVATE'))
})
test('cursor pagination with edits',()=>{
  const r=fixture()
  for(let i=0;i<57;i++)r.call('add_todo',{label:String(i),day})
  const page=r.list(0)
  assert.equal(page.items.length,50)
  r.write({...page.items[0],done:true})
  assert.equal(r.list(page.next).items.length,8)
})
test('MCP priorities survive older phone edits, trash and restore, and can be cleared',()=>{
  const r=fixture(),first=r.call('add_todo',{day,label:'Study',priority:'HIGH'})
  const id=first.id
  const second=r.call('edit_todo',{id,rev:first.rev,priority:'URGENT'})
  assert.equal(second.priority,'URGENT')
  const {priority,...legacy}=second
  const edit=r.sync({after:0,changes:[{...legacy,label:'Revise'}]}).replies[0]
  assert.equal(edit.priority,'URGENT')
  const trash=r.call('delete_todo',{id,rev:edit.rev})
  const next=r.call('restore_todo',{id,rev:trash.rev})
  assert.equal(next.priority,'URGENT')
  assert.throws(()=>r.call('edit_todo',{id,rev:next.rev,priority:'random'}))
  assert.equal(r.call('edit_todo',{id,rev:next.rev,priority:''}).priority,'')
  const setting=r.call('change_settings',{rev:0,skin:12})
  assert.equal(setting.value,12)
  assert.equal(r.call('change_settings',{rev:setting.rev,skin:13}).value,13)
})
