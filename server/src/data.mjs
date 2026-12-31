// No generic "store JSON" API. Both transports pass through the same schema.
export class Problem extends Error {
  constructor(status, code) { super(code); this.status = status }
}
export function requireThat(ok, status=400, code='invalid_request') {
  if (!ok) throw new Problem(status, code)
}
const uuid = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/
const integer = {type:'integer',minimum:0,maximum:Number.MAX_SAFE_INTEGER}
const boolean = {type:'boolean'}
const skin = {...integer,maximum:13,description:'0 Strawberry, 1 Ribbon, 2 Matcha, 3 AMOLED, 4 Midnight, 5 Parchment, 6 Cloud, 7 Lavender, 8 Terracotta, 9 Rain, 10 Retro Pixel, 11 Minimal White, 12 Sugar Rainbow, 13 Cyberpunk'}
const priority={type:'string',enum:['URGENT','HIGH','MEDIUM','LOW',''],description:'Use an empty string to clear priority. Omit it to keep the current priority.'}
const id = {type:'string',pattern:uuid.source}
const day = {type:'string',pattern:'^[0-9]{4}-[0-9]{2}-[0-9]{2}$',format:'date'}
const label = {type:'string',minLength:1,maxLength:500}
const title = {...label,maxLength:240}
function schema(properties, required=Object.keys(properties)) {
  return {type:'object',properties,required,additionalProperties:false}
}
function check(s,a) {
  requireThat(a && typeof a==='object' && !Array.isArray(a))
  for(const key of s.required) requireThat(Object.hasOwn(a,key))
  for(const [key,v] of Object.entries(a)) {
    requireThat(Object.hasOwn(s.properties,key))
    const p=s.properties[key]
    if(p.type==='integer') requireThat(Number.isSafeInteger(v)&&v>=p.minimum&&v<=p.maximum)
    else requireThat(typeof v===p.type)
    if(p.enum)requireThat(p.enum.includes(v))
    if(p.pattern) requireThat(new RegExp(p.pattern).test(v))
    if(p.maxLength) requireThat(v.trim().length && v.length<=p.maxLength && !v.includes('\0'))
    if(p.format==='date') requireThat(Number.isFinite(Date.parse(v)) && new Date(v).toISOString().slice(0,10)===v)
  }
}
const fields={
  todo:{id,day,label,done:boolean,deleted:boolean,priority},
  milestone:{id,day,title,deleted:boolean}
}
export function clean(row) {
  const kind=row?.kind
  const setting=kind==='setting'
  requireThat(setting || kind==='todo' || kind==='milestone')
  if(setting) requireThat(row.id==='lite'||row.id==='skin')
  const props=setting?{id:{type:'string'},value:row.id==='lite'?boolean:skin}:fields[kind]
  if(kind==='todo'&&!Object.hasOwn(row,'priority'))row={...row,priority:''}
  check(schema({kind:{type:'string'},...props,rev:integer}),row)
  const out={kind}
  for(const k of Object.keys(props)) out[k]=row[k]
  return {...out,rev:row.rev}
}
const cursor={...integer,description:'Pass next from the previous page. Start at 0.'}
const tools=[]
function tool(name,description,props,required,readOnly=false,destructive=false) {
  tools.push({name,description,inputSchema:schema(props,required),
    annotations:{readOnlyHint:readOnly,destructiveHint:destructive,openWorldHint:false,idempotentHint:readOnly}})
}
for(const kind of ['todo','milestone']) {
  tool('list_'+kind+'s','List '+kind+'s by revision. Optionally filter by day or request the trash with deleted=true.',{day,deleted:boolean,cursor},[],true)
}
tool('add_todo','Add a dated task with optional priority.',{day,label,priority},['day','label'])
tool('edit_todo','Change task text, date or priority using its current revision.',{id,rev:integer,label,day,priority},['id','rev'])
tool('complete_todo','Mark a task complete, or reopen it with done=false.',{id,rev:integer,done:boolean},['id','rev'])
tool('delete_todo','Move this task to recoverable trash.',{id,rev:integer},undefined,false,true)
tool('restore_todo','Restore a task from the trash.',{id,rev:integer})
tool('add_milestone','Add a dated public milestone title. Do not include journal text.',{day,title})
tool('get_settings','Read Lite mode and skin index with revisions.',{},[],true)
tool('change_settings','Change exactly one display setting using its revision (0 if absent).',{rev:integer,lite:boolean,skin},['rev'])
export {tools}

// The caller runs each operation inside one Durable Object transaction.
export class Records {
  constructor(sql) { this.sql=sql }
  install() {
    this.sql.exec('CREATE TABLE IF NOT EXISTS items(rev INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT,id TEXT,day TEXT,deleted INTEGER,body TEXT, UNIQUE(kind,id))')
  }
  read(kind,id) {
    const hit=[...this.sql.exec('SELECT rev,body FROM items WHERE kind=? AND id=?',kind,id)][0]
    return hit && {...JSON.parse(hit.body),rev:hit.rev}
  }
  write(input) {
    const row=clean(input), old=this.read(row.kind,row.id)
    const {rev,...value}=row
    if(old && JSON.stringify({...old,rev})===JSON.stringify(row))return old
    requireThat(rev===(old?.rev??0),409,'revision_conflict')
    requireThat(!row.deleted || old,409,'unknown_record')
    const result=[...this.sql.exec('INSERT OR REPLACE INTO items(kind,id,day,deleted,body) VALUES(?,?,?,?,?) RETURNING rev',
      row.kind,row.id,row.day??'',Number(!!row.deleted),JSON.stringify(value))][0]
    return {...value,rev:result.rev}
  }
  list(after,kind,date,trash) {
    const rows=kind?this.sql.exec('SELECT body,rev FROM items WHERE rev>? AND kind=? AND deleted=? AND (?=\'\' OR day=?) ORDER BY rev LIMIT 51',after,kind,Number(trash),date,date):
      this.sql.exec('SELECT body,rev FROM items WHERE rev>? ORDER BY rev LIMIT 51',after)
    const all=[...rows],items=all.slice(0,50).map(r=>({...JSON.parse(r.body),rev:r.rev}))
    return {items,next:all.length>50?items.at(-1).rev:null}
  }
  sync(a) {
    requireThat(a && Object.keys(a).sort().join(',')==='after,changes' && Number.isSafeInteger(a.after) && a.after>=0 && Array.isArray(a.changes) && a.changes.length<=50)
    const replies=a.changes.map(input=>{
      const row=clean(input)
      // Old phones omit priority. A label or completion change must not clear it.
      if(row.kind==='todo'&&!Object.hasOwn(input,'priority'))row.priority=this.read('todo',row.id)?.priority??''
      try {return this.write(row)}
      catch(e) {
        if(e.message!=='revision_conflict')throw e
        const current=this.read(row.kind,row.id)
        requireThat(current,409,'reset_required')
        return current
      }
    })
    return {...this.list(a.after),replies}
  }
  call(name,args) {
    const tool=tools.find(t=>t.name===name)
    requireThat(tool,400,'unknown_tool')
    check(tool.inputSchema,args)
    if(name.startsWith('list_'))return this.list(args.cursor??0,name==='list_todos'?'todo':'milestone',args.day??'',args.deleted??false)
    if(name.startsWith('add_')) {
      const record=name==='add_todo'?{kind:'todo',done:false}:{kind:'milestone'}
      return this.write({...record,...args,id:crypto.randomUUID(),rev:0,deleted:false})
    }
    if(name==='get_settings')return {items:['lite','skin'].map(id=>this.read('setting',id)??{kind:'setting',id,value:id==='lite'?false:0,rev:0})}
    if(name==='change_settings') {
      requireThat(('lite' in args)!==('skin' in args))
      const id='lite' in args?'lite':'skin'
      return this.write({kind:'setting',id,value:args[id],rev:args.rev})
    }
    const old=this.read('todo',args.id)
    requireThat(old,404,'not_found')
    requireThat(args.rev===old.rev,409,'revision_conflict')
    requireThat(old.deleted===(name==='restore_todo'),409,'wrong_trash_state')
    if(name==='edit_todo') {
      requireThat('day' in args||'label' in args||'priority' in args)
      return this.write({...old,...args})
    }
    return this.write({...old,...(name==='complete_todo'?{done:args.done??true}:{deleted:name==='delete_todo'})})
  }
}
