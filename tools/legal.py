"""Regenerate Pages files and offline legal copy. Run with Python 3, no dependencies."""
import re, html, json
from pathlib import Path
root=Path(__file__).resolve().parents[1]
docs=root/'docs'
assets=root/'app/src/main/assets'
docs.mkdir(exist_ok=True)
def content(md,local=False):
    def part(p):
        tag='h2' if p.startswith('## ') else 'h1' if p.startswith('# ') else 'p'
        p=html.escape(p.lstrip('# '))
        p=re.sub(r'`([^`]+)`',r'<code>\1</code>',p)
        p=re.sub(r'\[([^\]]+)\]\(([^)]+)\)',r'\1' if local else r'<a href="\2">\1</a>',p)
        if local and tag=='h1':return ''
        return f'<{tag}>{p}</{tag}>'
    return '\n'.join(part(x) for x in md.strip().split('\n\n'))
def render(title,text):
    return f'''<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{title}</title><link rel="stylesheet" href="paper.css"></head>
<body><main><nav><a href="index.html">♥ KeepSake</a><a href="PRIVACY_POLICY.html">Privacy</a><a href="TERMS_OF_SERVICE.html">Terms</a></nav>
{text}
<footer>KeepSake · An offline journal for Android</footer></main></body></html>'''
data={}
for name,short in [('PRIVACY_POLICY','privacy'),('TERMS_OF_SERVICE','terms')]:
    md=(root/(name+'.md')).read_text().replace('PRIVACY_POLICY.md','PRIVACY_POLICY.html')
    data[short]=content(md,True)
    (docs/(name+'.html')).write_text(render(md.splitlines()[0][2:],content(md)))
data['licenses']=''.join('<details><summary>'+p.stem[:-4].title()+'</summary><pre style="white-space:pre-wrap;font-size:12px">'+html.escape(p.read_text())+'</pre></details>' for p in sorted((assets/'fonts').glob('*-OFL.txt')))
(assets/'legal.js').write_text('const legalText='+json.dumps(data,ensure_ascii=False)+';\n')
