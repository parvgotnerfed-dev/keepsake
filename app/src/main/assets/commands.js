'use strict';
// The menu stores ranges only while the editor is open. A dismissed slash remains literal.
let slashRange=null,recentCommands=[],menuIndex=-1;
const commands={
 title:['Title','#80653d','H₁','formatBlock','h1'],
 subtitle:['Subtitle','#80653d','H₂','formatBlock','h2'],
 bullet:['Bulleted list','#476c89','M4 6h.2M4 12h.2M4 18h.2M9 6h11M9 12h11M9 18h11','insertUnorderedList'],
 number:['Numbered list','#476c89','M3 5l2-1v5m-2 5q3-3 3 0l-3 5h3M10 7h10M10 16h10','insertOrderedList'],
 quote:['Block quote','#8a516a','“ ”'],
 file:['Add files','#396e72','clip'],
 divider:['Divider','#46674a','M3 12h18'],
 left:['Align text left','#845c3c','M4 5h16M4 12h8M4 19h14','justifyLeft'],
 center:['Align text center','#845c3c','M4 5h16M8 12h8M5 19h14','justifyCenter'],
 right:['Align text right','#845c3c','M4 5h16M12 12h8M6 19h14','justifyRight'],
 indent:['Increase indent','#58577e','M4 5h16M4 9l4 3-4 3ZM12 10h8M12 14h8M4 19h16','indent'],
 outdent:['Decrease indent','#58577e','M4 5h16M8 9l-4 3 4 3ZM12 10h8M12 14h8M4 19h16','outdent']
};
function commandRow(key){
 const [name,color,glyph]=commands[key];
 const art=glyph==='clip'?icon(glyph,21):glyph.startsWith('M')?
 `<svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.8"><path d="${glyph}"/></svg>`:glyph;
 return btn('command',`<span class="mini" style="background:${color}" aria-hidden="true">${art}</span>${name}`,'','quiet left full',key,'role="menuitem"');
}
function closeMenu(){
 $('#commandMenu')?.remove();slashRange=null;menuIndex=-1;
}
function placeMenu(){
 const menu=$('#commandMenu');if(!menu)return;
 const anchor=slashRange||$('#'+menu.dataset.anchor);
 if(!anchor)return closeMenu();
 const rect=anchor.getBoundingClientRect();
 const top=Math.max(5,$('header').getBoundingClientRect().bottom+2);
 const bottom=(slashRange?$('.float-zone').getBoundingClientRect().top:innerHeight)-6;
 const above=rect.top-top-6,below=bottom-rect.bottom-6;
 const up=below<250&&above>below;
 const available=Math.max(0,up?above:below);
 menu.style.maxHeight=Math.min(325,Math.max(108,available))+'px';
 menu.style.top=Math.max(4,Math.min(bottom-menu.offsetHeight,up?rect.top-menu.offsetHeight-6:rect.bottom+6))+'px';
 menu.style.left=Math.max(8,Math.min(innerWidth-menu.offsetWidth-8,rect.left-8))+'px';
}
function showMenu(content,label,anchor=''){
 const menu=document.createElement('div');
 menu.id='commandMenu';menu.dataset.anchor=anchor;
 menu.setAttribute('role','menu');menu.setAttribute('aria-label',label);
 menu.innerHTML=content;document.body.append(menu);
 placeMenu();requestAnimationFrame(placeMenu);
}
function detectSlash(event){
 closeMenu();
 const sel=getSelection();
 if(!sel.rangeCount||!sel.isCollapsed||!['insertText','insertCompositionText'].includes(event.inputType)||event.data!=='/')return;
 const range=sel.getRangeAt(0).cloneRange(),text=range.startContainer,offset=range.startOffset;
 if(text.nodeType!==3||text.data[offset-1]!=='/'||!$('#writing').contains(text))return;
 if(offset>1&&!/\s/.test(text.data[offset-2]))return;
 closeFormat();
 range.setStart(text,offset-1);slashRange=range;
 const top=recentCommands.length?recentCommands:['left','outdent','divider'];
 showMenu(`<b>${recentCommands.length?'Recently used':'Suggested'}</b>`+top.map(commandRow).join('')+
 '<hr>'+Object.keys(commands).filter(k=>!top.includes(k)).map(commandRow).join(''),'Writing commands');
}
actions.command=key=>{
 const range=slashRange;
 closeMenu();
 if(!range||range.toString()!=='/'||!$('#writing').contains(range.startContainer))return;
 range.deleteContents();range.collapse(true);
 // Chromium needs a line box to apply a paragraph style to a blank first line.
 const parent=range.startContainer.parentElement;
 if((commands[key][3]||key==='quote')&&!parent.firstElementChild&&!parent.textContent)parent.append(document.createElement('br'));
 selectRange(range);
 recentCommands=[key,...recentCommands.filter(k=>k!==key)].slice(0,3);
 const [,,,cmd,value]=commands[key];
 if(cmd)return format(cmd,value);
 flushHistory();
 if(key==='file')return actions.attach();
 if(key==='quote'){
   document.execCommand('formatBlock',false,'blockquote');
   const sel=getSelection(),el=sel.anchorNode;
   const block=(el.nodeType===1?el:el.parentElement).closest('blockquote');
   if(block)block.dataset.quote='true';
   remember();logChange('format');requestAnimationFrame(revealCursor);return;
 }else{
   const line=document.createElement('hr');range.insertNode(line);
   if(!line.nextSibling?.textContent&&!line.nextElementSibling)line.after(document.createElement('br'));
   range.setStartAfter(line);
 }
 range.collapse(true);selectRange(range);logChange('format');requestAnimationFrame(revealCursor);
};
actions.typePicker=key=>{
 const open=$('#commandMenu')?.dataset.anchor;closeMenu();
 if(open===key)return;
 const font=key==='face';
 const choices=font?Object.entries(faces):['Tiny','Small','Normal','Medium','Large','Huge','Poster'].map((v,i)=>[String(i+1),v]);
 showMenu(choices.map(([value,label],i)=>btn('chooseType',label,'','quiet full left',value,
 `role="menuitem" style="${font?'font-family:'+value:'font-size:'+(12+i*2)+'px'}"`)).join(''),font?'Font':'Size',key);
};
actions.chooseType=value=>{
 const font=$('#commandMenu').dataset.anchor==='face';
 closeMenu();format(font?'fontName':'fontSize',value);
};
document.addEventListener('pointerdown',e=>{
 if(!e.target.closest('#commandMenu,[data-act=typePicker]'))closeMenu();
});
document.addEventListener('mousedown',e=>{if(e.target.closest('#commandMenu'))e.preventDefault()});
document.addEventListener('keydown',e=>{
 const menu=$('#commandMenu');if(!menu)return;
 const buttons=$$('button',menu);
 if(e.key==='ArrowDown'||e.key==='ArrowUp'){
   e.preventDefault();
   if(menuIndex>=0)buttons[menuIndex].classList.remove('current');
   menuIndex=(menuIndex+(e.key==='ArrowDown'?1:menuIndex<0?0:-1)+buttons.length)%buttons.length;
   buttons[menuIndex].classList.add('current');
   buttons[menuIndex].scrollIntoView({block:'nearest'});
 }else if(e.key==='Enter'&&menuIndex>=0){
   e.preventDefault();buttons[menuIndex].click();
 }else if(e.key==='Escape'){e.preventDefault();closeMenu()}
 else if(['ArrowLeft','ArrowRight','Home','End'].includes(e.key))closeMenu();
});
window.addEventListener('resize',placeMenu);
$('main').addEventListener('scroll',placeMenu);

// Enter continues in a normal paragraph. Shift+Enter keeps a multiline quote.
$('#shell').addEventListener('beforeinput',e=>{
 if(e.target.id!=='writing'||e.inputType!=='insertParagraph')return;
 const sel=getSelection();if(!sel.rangeCount||!sel.isCollapsed)return;
 const range=sel.getRangeAt(0),node=range.startContainer;
 const quote=(node.nodeType===1?node:node.parentElement).closest('blockquote[data-quote]');
 if(!quote)return;
 e.preventDefault();flushHistory();
 const tail=range.cloneRange();tail.setEnd(quote,quote.childNodes.length);
 const next=document.createElement('div');next.append(tail.extractContents());
 if(!next.textContent&&!next.querySelector('br,[data-attachment],[data-voice]'))next.append(document.createElement('br'));
 quote.after(next);if(!quote.textContent&&!quote.querySelector('[data-attachment],[data-voice]'))quote.remove();
 range.setStart(next,0);range.collapse(true);selectRange(range);logChange('type');
});
