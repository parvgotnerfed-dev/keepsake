'use strict';
// Name, page, card, ink, accent, tint, border, secondary, heading, body, wallpaper
const skins=[
 ['Strawberry Kawaii','#fff4ef','#fffcf7','#522933','#b53854','#ffdce0','#efbaae','#865563','Fraunces','Round',1],
 ['Pastel Ribbon','#fff0f7','#fffaff','#612c58','#a5387e','#fbd4ed','#edafcd','#895480','Hand','Round',2],
 ['Cozy Matcha Café','#f3efdc','#fffcee','#323e27','#4f693b','#dce7b9','#bbc396','#65714b','Fraunces','DM',3],
 ['Quiet AMOLED Black','#000000','#000000','#ffffff','#eeeeee','#222222','#444444','#bdbdbd','DM','DM',0],
 ['Starry Midnight','#11152e','#1d2344','#f6f1ff','#e5cd89','#353662','#555480','#c1c5e3','Play','DM',4],
 ['Vintage Parchment','#e9d4ad','#fff0d2','#50361f','#894021','#f4d6ad','#b59168','#755433','Play','Lora',5],
 ['Cloud Nine','#e3f6ff','#fbfeff','#183f61','#265f98','#cce9fe','#a4cdea','#436b87','Round','Round',6],
 ['Lavender Mist','#f3ecff','#fcf9ff','#452e62','#7545ad','#e5d5ff','#c6a7ed','#765c8d','Lora','Round',7],
 ['Warm Terracotta','#f9e3d0','#fff4e7','#5b2e24','#9c3f29','#f5c4a5','#d59a7c','#875344','Fraunces','Space',8],
 ['Rainy Window','#dce7e8','#f2f7f7','#213942','#315e6e','#c1d8dc','#97b3bc','#526e79','Lora','DM',9],
 ['Retro Pixel','#fff1bd','#fffbe3','#202f31','#11615b','#aee4ca','#28413e','#4c6159','Mono','Mono',10],
 ['Minimal White','#ffffff','#ffffff','#151515','#181818','#f2f2f2','#dedede','#616161','DM','DM',0],
 ['Sugar Rainbow','#fff5f7','#fffdfc','#59354c','#a43b63','#ffdfeb','#f2bdce','#80586b','Fraunces','Round',14],
 ['Cyberpunk','#070914','#10152a','#f1f5ff','#49f6ed','#182e45','#375676','#a6bdd8','Space','DM',15]
];
const grounds=['Still','Berry gingham','Ribbon dots','Tea garden','Fireflies','Ruled paper','Drifting clouds','Lilac glow','Sun dunes','Window rain','Pixel grid','Falling leaves','Dawn wash','Custom photo','Rainbow sprinkles','Neon skyline','Midnight ink'];
const paths={
 robot:'M12 3v4M11 3h2M5 7h14q2 0 2 2v9q0 2-2 2H5q-2 0-2-2V9q0-2 2-2ZM1 12v3m22-3v3M8 11v2m8-2v2M10 16h4',
 redo:'M16 4l5 5-5 5m4-5H10a6 6 0 0 0 0 12',
 dots:'M5 12h.01M12 12h.01M19 12h.01',
 stop:'M6 6h12v12H6z',
 tag:'M3 4h8l10 10-7 7L3 10ZM7 7h.1',
 flag:'M5 21V4q4-3 8-1 4 2 7 0v11q-3 2-7 0-4-2-8 1',
 unlock:'M8 10V7a5 5 0 0 1 10 0M4 10h16v11H4ZM12 14v3',
 todo:"M3 6l2 2 4-5M12 6h9M3 15l2 2 4-5M12 15h9",plus:"M12 5v14M5 12h14",
 book:'M12 6Q7 2 2 5v15q5-3 10 0 5-3 10 0V5q-5-3-10 1v14M5 9q2-1 4 0M5 13q2-1 4 0',
 stats:'M4 20v-6q0-2 2-2t2 2v6zm6 0V6q0-2 2-2t2 2v14zm6 0V10q0-2 2-2t2 2v10z',
 core:'M12 2l2.9 6.4 7.1 1-5.1 5 .9 7.1L12 18l-6.2 3.5 1.3-7.1L2 9.4l7.1-1Z',
 studio:'M13 2a10 10 0 1 0 0 20c4-1-2-5 2-6l4-.2C24 15 23 3 13 2ZM7 14h.2M7 9h.2M12 6.5h.2M17 9h.2',
 close:'M5 5l14 14M5 19 19 5',back:'M20 12H4m7-7-7 7 7 7',next:'M9 5l7 7-7 7',prev:'M15 5l-7 7 7 7',
 pen:'M4 16 16 4q3-3 5 0 1.4 2-1 4L8 20l-6 2zM14 6l4 4M4 16l4 4',
 settings:'M3 7h10m4 0h4M3 17h4m4 0h10M13 7a2.5 2.5 0 1 0 5 0 2.5 2.5 0 1 0-5 0M6 17a2.5 2.5 0 1 0 5 0 2.5 2.5 0 1 0-5 0',
 lock:'M7 10V7a5 5 0 1 1 10 0v3M6 10h12q2 0 2 2v7q0 2-2 2H6q-2 0-2-2v-7q0-2 2-2M12 14v3',
 find:'M17 17l5 5M18 10.5a7.5 7.5 0 1 1-15 0 7.5 7.5 0 1 1 15 0',
 music:'M9 17V5l11-2v12M9 9l11-2M9 17a3 3 0 1 1-6 0 3 3 0 1 1 6 0M20 15a3 3 0 1 1-6 0 3 3 0 1 1 6 0',
 heart:'M12 21C-8 9 7-2 12 7 17-2 32 9 12 21Z',check:'M4 12l5 5L20 6',
 calendar:'M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2ZM3 10h18M8 3v4m8-4v4m-9 7h1m4 0h1m4 0h.3M7 17h1m4 0h1',
 moon:'M20.5 15.5A9.5 9.5 0 0 1 9 3a9.5 9.5 0 1 0 11.5 12.5ZM17 3v6m-3-3h6',
 flame:'M10 22C0 20 5 8 6 9l3 3q-1-5 4-10c0 7 8 8 7 14a8 8 0 0 1-10 6ZM12 14q-6 7 0 8 5-1 0-8',
 play:'M6 4l14 8-14 8Z',pause:'M8 5v14m8-14v14',trash:'M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7',
 photo:'M5 4h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V6q0-2 2-2ZM3 17l6-6 5 5 3-3 4 4M14 9a1.5 1.5 0 1 0 3 0 1.5 1.5 0 1 0-3 0',
 clip:'M19 12 11 20A6 6 0 1 1 3 11l9-9c5-4 10 2 7 5L9 17c-2 2-5-1-3-3l9-9',
 mic:'M8 6a4 4 0 1 1 8 0v6a4 4 0 0 1-8 0ZM5 11q0 7 7 7t7-7M12 18v4m-4 0h8',
 spark:'M10 4q0 9 8 9-8 0-8 9 0-9-8-9 8 0 8-9ZM19 2v6m-3-3h6',
 file:'M2 6q0-2 2-2h6l3 3h7q2 0 2 2v9q0 2-2 2H4q-2 0-2-2ZM2 10h20',
 download:'M12 3v12m-5-5 5 5 5-5M4 15v6h16v-6',undo:'M8 4 3 9l5 5M4 9h10a6 6 0 0 1 0 12'
};
const navArt=[
 ['M4 5Q4 3 6 3h13v18H6q-2 0-2-2ZM8 3v18M11 9q2-3 3 0 2-3 3 0l-3 4Z','M3 12h18M12 3v18M5 5l14 14M5 19 19 5'],
 ['M4 4h16v16H4ZM12 4v16M4 9h16M12 8C-2-1 13 0 12 8c12-9 7-11 0 0','M12 11Q1 0 2 9t10 3q12 6 10-3T12 11ZM10 13l-4 8m8-8 4 8'],
 ['M3 6h15v8q0 5-7 5t-8-5ZM18 9q7-2 3 5l-4 1M2 22h18M6 2l1 1m4-2 1 1','M12 21Q1 13 5 4q13 0 7 17 0-16 9-13 2 10-9 13'],
 ['M4 3h7v18H4ZM14 3h6v18h-6Z','M12 3 21 12 12 21 3 12Z'],
 [paths.book+'M17 1v6m-3-3h6',paths.moon],
 ['M5 3h15v15H4q-4 3 1 3h15M6 3v15M10 7h7m-7 4h5','M6 14l-2 8 4-2 3 2 1-6 2 6 3-2 3 2-3-9M19 9a7 7 0 1 1-14 0 7 7 0 1 1 14 0'],
 ['M4 6q4-4 8 1 5-5 9-1v14q-5-4-9 0-5-4-8 0ZM12 7v13','M6 18q-8-2-3-7l3-1Q10-1 17 9q9 3 3 9Z'],
 [paths.book,'M12 8C2-2 3 15 8 12c-9 10 5 11 4 4 7 13 13-5 4-4 12-5-2-12-4-4Z'],
 ['M4 21V9a8 8 0 1 1 16 0v12ZM8 21V9a4 4 0 1 1 8 0v12','M2 18h20M6 16a6 6 0 0 1 12 0M12 3v3M3 6l3 3m12 0 3-3'],
 ['M3 4h18v16H3ZM12 4v16M3 11h18','M12 2Q-3 20 12 22 27 20 12 2M8 14q0 3 3 4'],
 ['M2 4h8v2h4V4h8v15h-8v2h-4v-2H2ZM12 6v14','M2 6h3V3h5v3h4V3h5v3h3v8h-4v3h-3v3H9v-3H6v-3H2Z'],
 [paths.book,paths.heart],
 ['M4 5q4-2 8 1 4-3 8-1v14q-4-2-8 1-4-3-8-1ZM12 6v14','M2 16a10 10 0 0 1 20 0m-17 0a7 7 0 0 1 14 0M8 16a4 4 0 0 1 8 0'],
 ['M3 5h7l2 2 2-2h7v14h-7l-2 2-2-2H3ZM12 7v14M6 9h3m6 0h3','M13 2 3 14h8l-1 8 11-13h-9Z']
];
function icon(key,size=21,i=pref.skin){
 const pair=navArt[i],d=key==='book'?pair[0]:key==='core'?pair[1]:paths[key];
 const sharp=[3,5,10,11,13].includes(i);
 const jewel=['stats','studio'].includes(key)&&![3,10,11].includes(i)?`<path stroke="var(--accent)" fill="var(--tint)" d="${pair[1]}" transform="translate(13 0) scale(.45)"/>`:'';
 return `<svg class="icon" aria-hidden="true" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${[1.85,1.7,2,1.4,1.6,1.45,2.15,1.65,2,1.65,2,1.4,1.9,1.8][i]}" stroke-linejoin="${sharp?'miter':'round'}" stroke-linecap="${sharp?'square':'round'}"><path d="${d}"/>${jewel}</svg>`;
}
const motifs=[
 'M25 13C-8 6 9 42 23 46Q26 48 29 45C42 39 58 7 25 13Z',
 'M22 16C0 1-1 44 20 34L11 44 20 46 25 36 31 46 40 43 30 33C51 45 50 1 28 16Z',
 'M8 14H39Q42 43 25 43Q7 43 8 14Z',
 'M45 26A20 20 0 1 1 5 26 20 20 0 1 1 45 26',
 'M34 6C-4 2-3 49 27 46Q43 45 46 32Q25 28 34 6Z',
 'M25 5 32 8 40 9 42 16 46 25 42 33 40 41 31 42 25 46 18 43 10 41 8 34 4 25 8 18 10 10 18 9Z',
 'M11 41Q-2 40 4 26L10 22Q9 11 20 12 32 1 39 20 50 21 47 34 45 41 36 41Z',
 'M18 14C15-2 36 1 33 14 50 8 52 29 39 30 48 45 28 51 25 39 17 54 3 40 11 31-6 27 3 7 18 14Z',
 'M41 26A16 16 0 1 1 9 26 16 16 0 1 1 41 26',
 'M24 4Q26 2 28 7C33 15 44 22 42 33A18 16 0 0 1 7 32Q5 22 24 4Z',
 'M5 13H10V8H20V13H30V8H40V13H45V30H40V35H35V40H30V45H20V40H15V35H10V30H5Z',
 'M45 26A20 20 0 1 1 5 26 20 20 0 1 1 45 26',
 'M7 20Q4 35 14 42Q25 48 36 42Q46 35 43 20Z',
 'M4 15 12 7h26l8 8v21l-8 8H12l-8-8Z'
];
function token(r=5,i=pref.skin,size=48){
 const paint=(i===13?['#929fff','#70bcff','#81dcee','#63ffb7','#49f6ed']:i===11?['#eee','#ddd','#bbb','#888','#252525']:i===3?['#444','#666','#999','#bbb','#fff']:['#9bb6e3','#c0a6da','#f5cf76','#ff9c78','#f46a7c'])[r-1];
 const ink=i===13?'#08132b':i===11?(r>=4?'white':'#181818'):i===3&&r<3?'#fff':'#56333c';
 const smile=['M20 35q4-6 9 0','M21 34q4-3 8 0','M22 33h6','M21 32q4 5 8 0','M20 31q5 9 10 0'][r-1];
 const eyes=r===5?'M14 28q3-6 6 0M30 28q3-6 6 0':r===1?'M14 27l5 1m12 0 5-1':'M17 27v1M33 27v1';
 const extra=[
 '<path fill="#89af79" d="M24 13Q11 3 11 9l6 6-5 4 10-2 3 5 3-5 11 2-6-5 5-6q-4-2-11 4l1-9-5 1Z"/><path stroke="#fff4c5" d="M12 21v1m25-1v1M15 34v1m20-1v1m-10 5v1"/>',
 '<path fill="#ffe4eb" d="M21 17q4-4 8 0v5h-8z"/>',
 '<ellipse cx="23" cy="15" rx="15" ry="4" fill="#aac976"/><path d="M39 19q16-3 2 12h-3M17 9q-4-5 1-7m10 6q-4-3 1-6" fill="none"/>',
 '', '<path d="m41 3 2 6 5 2-5 2-2 6-2-6-5-2 5-2Z" fill="#ffdf83"/>',
 '<circle cx="25" cy="25" r="16" fill="none" opacity=".5"/>','',
 '<circle cx="24" cy="19" r="4" fill="#fff2bd"/>',
 '<path d="M25 2v4M9 9l3 3m29-3-3 3M3 26h3m38 0h3M8 42l4-4m27 0 3 4M25 45v3"/>','','',
 '',
 '<path fill="#fff5dc" d="M4 19Q4 13 11 13Q11 8 18 9Q25 2 31 9Q39 8 39 14Q48 15 45 21Q41 27 35 21Q30 25 25 21Q20 26 14 21Q8 26 4 19Z"/><circle cx="25" cy="7" r="4.8" fill="#fd6687"/><path d="M26 3q1-3 5-2M13 16l2-1m14 0 3 2" fill="none"/>',
 '<path fill="#ff50a9" d="M14 7V2h4v5m14 0V2h4v5M1 21h5v10H1zm43 0h5v10h-5z"/><path d="M12 14h26" fill="none"/>'
 ][i];
 return `<svg class="token" width="${size}" height="${size}" viewBox="0 0 50 50" aria-hidden="true" stroke="${ink}" stroke-width="1.65" stroke-linejoin="round" stroke-linecap="round"><path d="${motifs[i]}" fill="${paint}"/>${extra}<path d="M12 22l2-3" opacity=".68" stroke="#fff" stroke-width="3"/><g fill="none" transform="${i===4?'translate(4 8) scale(.73)':i===2?'translate(2 4) scale(.86)':''}"><path d="${eyes}" stroke-width="2.7"/><path d="${smile}" stroke-width="2"/><path d="M13 31h3m18 0h3" stroke="#c63e59" stroke-width="2.6" opacity=".48"/></g></svg>`;
}
function art(i=pref.skin){
 if(i===13)return `<svg class="art" viewBox="0 0 190 174" aria-hidden="true">
 <g fill="#fb4aa9"><path d="M59 42a55 55 0 0 1 100 0Z"/><path d="M56 47h106l3 12H53Zm-3 17h112v9H53Zm2 15h108l-4 7H59Zm9 14h90l-6 5H69Z"/></g>
 <g stroke="#49f6ed" fill="#0c1328" stroke-linejoin="round" stroke-width="2.4">
 <path d="M14 128V85h16V59h13v70M144 126V75l10-14v68m0-35h20v34" opacity=".7"/>
 <g transform="rotate(-12 96 91)"><path d="M49 46h76l13 13v89H49l-7-8V55Z" fill="#111c3d"/>
 <path d="M44 136h84V55l-7-8M58 48v88M49 142h74M68 60h18m14 66h18"/>
 <path d="m104 63-32 35h19l-7 25 33-39H99Z" fill="#49f6ed"/>
 <path d="M40 67h12m-12 16h12m-12 16h12m-12 16h12" stroke="#ff63c0" stroke-width="4"/></g>
 <path d="M25 27v17m-8-9h16m139 4v12m-6-6h12M156 145h23m-16 7h10"/></g></svg>`;
 return `<svg class="art" viewBox="0 0 190 174" aria-hidden="true">
 ${i===12?`<g stroke-width="7" fill="none" stroke-linecap="round"><path stroke="#ffb5c8" d="M12 85a78 78 0 0 1 156 0"/><path stroke="#ffda93" d="M19 85a71 71 0 0 1 142 0"/><path stroke="#99e0cf" d="M26 85a64 64 0 0 1 128 0"/><path stroke="#cebaf3" d="M33 85a57 57 0 0 1 114 0"/></g>`:''}
 <ellipse cx="99" cy="148" rx="69" ry="11" fill="#6b3325" opacity=".12"/>
 <g stroke="#673847" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
 <g transform="rotate(13 99 87)">
 <path d="M61 23h72q10 0 10 10v109q0 9-10 9H56q-12 0-12-12V35q0-12 17-12Z" fill="var(--accent)"/>
 <path d="M57 128h83v18H56Q40 136 57 128Z" fill="#fff5d6"/>
 <path d="M58 137h80M59 142h57" stroke="#d9aa88" stroke-width="1"/>
 <path d="M96 135h14v26l-7-6-7 6Z" fill="#87a888"/>
 <path d="M56 17h79q9 0 9 9v97q0 7-8 7H55q-9 0-11 9V30Q44 17 56 17Z" fill="var(--accent)"/>
 <path d="M58 18h78q7 0 7 8v97q0 6-7 6H58Z" fill="var(--tint)"/>
 <path d="M65 24h66q6 0 6 6v86q0 6-6 6H65Z" fill="none" stroke="var(--accent)" stroke-width="1.3" stroke-dasharray="3 4"/>
 <path d="M48 34h13m-13 20h13M48 76h13M48 98h13m-13 21h13" stroke="#ffdf92" stroke-width="3"/>
 <path d="M77 106h45m-39 6h33" stroke="var(--accent)" stroke-width="1.4"/>
 <circle cx="100" cy="67" r="30" fill="#fff9e9" stroke="#d89a83" stroke-width="1.3"/>
 <g transform="translate(74 40)">${token(5,i,52)}</g>
 <path d="M92 14q6 0 6 6v10q-3 7-7 0V13q6-12 12-1v14" fill="none" stroke="#c18846" stroke-width="3"/>
 </g>
 <g transform="translate(157 46) rotate(19 6 52)">
 <path d="M0 8q6-10 12 0v76l-6 17-6-17Z" fill="#ffcf75"/>
 <path d="M0 6q6-10 12 0v11H0Z" fill="#fb8e99"/><path d="M0 14h12v7H0Z" fill="#92bfb1"/>
 <path d="M1 83h10l-5 17Z" fill="#ffe4ca"/><path d="M4 94h4l-2 6Z" fill="#593442"/><path d="M4 25v53" stroke="#fff2bf"/>
 </g>
 <g transform="translate(7 93) rotate(-22 22 26)">${token(4,i,48)}</g>
 <path d="M20 29q0 10 9 10-9 0-9 10 0-10-9-10 9 0 9-10ZM161 17q0 8 7 8-7 0-7 8 0-8-7-8 7 0 7-8Z" fill="#ffdc75"/>
 <path d="M35 61q-10-14-14-4-1 6 14 12 12-14 6-15-5-2-6 7Z" fill="#fc8992"/>
 </g></svg>`;
}
