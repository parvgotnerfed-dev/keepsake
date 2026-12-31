"""Exercise actual projection SQL on hostile sibling rows, and check native egress paths."""
from pathlib import Path
import re, sqlite3
root=Path(__file__).resolve().parents[1]/'app/src/main/java/com/keepsake/journal/offline'
policy=(root/'AiPolicy.java').read_text()
sql=lambda key:re.search(r'String '+key+r'="([^"]+)"',policy).group(1)
db=sqlite3.connect(':memory:')
db.execute('create table pages(id, day, hidden, core, summary, body, search)')
for n,(hidden,core) in enumerate([(1,2),(1,0),(0,0),(0,1),(0,-1),(0,-2),(0,2)]):
    db.execute('insert into pages values(?,?,?,?,?,?,?)',(n,'2026-12-29',hidden,core,'ok' if n==6 else 'PRIVATE','PRIVATE','PRIVATE'))
assert list(db.execute(sql('PUBLIC')))==[(6,'2026-12-29','ok')]
db.execute('create table tasks(id,day,label,done,priority,extra)')
db.execute("insert into tasks values('t','day','read',1,'HIGH','PRIVATE')")
assert list(db.execute(sql('TASKS')))==[('t','day','read',1,'HIGH')]
for path in root.glob('Ai*.java'):
    src=path.read_text()
    assert not any(x in src for x in ('Log.', 'printStackTrace','Archive.', 'SyncStore.', 'j.prefs().toString()'))
drive=(root/'Drive.java').read_text()
assert 'drive.appdata' in drive and 'drive.upload' in (root/'SyncManager.java').read_text()
assert 'www.googleapis.com' in drive and 'MCP_ORIGIN' not in drive
for path in root.glob('Ai*.java'):
    assert not any(x in path.read_text() for x in ['Drive.', 'drive.upload', 'drive.download', 'store.pack('])
print('Projection SQL, private row isolation and separate Drive transport passed')
