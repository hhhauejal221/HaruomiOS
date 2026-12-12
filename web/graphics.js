const $=s=>document.querySelector(s), $$=s=>Array.from(document.querySelectorAll(s));
const pad=n=>String(n).padStart(2,'0'), esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
const weekday=['日','月','火','水','木','金','土'], days=['SUN','MON','TUE','WED','THU','FRI','SAT'];
function symbol(body,box='0 0 24 24',style=''){
 return `<svg viewBox="${box}" fill="none" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" style="${style}">${body}</svg>`;
}
const paths={
 back:'M15 5l-7 7 7 7',forward:'M9 5l7 7-7 7',down:'M5 9l7 7 7-7',up:'M5 15l7-7 7 7',
 cross:'M5 5l14 14M5 19L19 5',plus:'M12 4v16M4 12h16',minus:'M4 12h16',
 check:'m4 12 5 5L20 6', home:'M3 10L12 3l9 7v10H3z M10 20v-7h4v7',
 search:'M16 16l5 5 M17.5 10a7.5 7.5 0 1 0-15 0 7.5 7.5 0 0 0 15 0',
 share:'M7 17L20 4M9 4h11v11 M4 7v13h13',
 camera:'M2 8q0-2 2-2h3l2-3h6l2 3h3q2 0 2 2v11q0 2-2 2H4q-2 0-2-2z M16.5 13a4.5 4.5 0 1 0-9 0 4.5 4.5 0 1 0 9 0',
 radio:'M2 8q10-9 20 0M5 12q7-6 14 0M8.5 15.8q3.5-3 7 0M12 19.5h.1',
 bt:'M6 6l12 12-6 4V2l6 4L6 18',mute:'M3 9h4l5-4v14l-5-4H3ZM16 9l6 6m0-6-6 6',
 sound:'M2 9h4l5-4v14l-5-4H2ZM15 8q4 4 0 8M18 5q7 7 0 14',
 bright:'M16.5 12a4.5 4.5 0 1 1-9 0 4.5 4.5 0 1 1 9 0 M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1 1m12 12l1 1M5 19l1-1M18 6l1-1',
 sleep:'M21 15a9 9 0 1 1-12-12 9 9 0 0 0 12 12Z',
 exit:'M9 3H3v18h6M7 12h14m-6-6 6 6-6 6',
 reset:'M3 11a9 9 0 1 1 2 7M3 4v7h7',del:'M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7',
 edit:'M4 15v5h5L21 8l-5-5zM13 6l5 5',
 backspace:'M9 5h13v14H9l-7-7zM12 9l6 6m0-6-6 6',
 music:'M9 17V5L20 3v12M9 9l11-2',
 calc:'M3 6h7M6.5 2.5v7M15 6h6M4 15l6 6M4 21l6-6M15 16h6m-6 4h6',
 todo:'M21 11v8q0 2-2 2H5q-2 0-2-2V5q0-2 2-2h10 M8 11l4 4L22 4',
 notes:'M4 3h16v12l-6 6H4zM14 21v-6h6M8 8h8m-8 4h4',
 gallery:'M2 5q0-2 2-2h16q2 0 2 2v14q0 2-2 2H4q-2 0-2-2zM2 17l6-6 4 4 3-3 7 7',
 web:'M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M2 12h20M12 2C6 8 6 16 12 22C18 16 18 8 12 2',
 pin:'M9 3h6l1 7 3 3H5l3-3zM12 13v9',
 history:'M3 10a9 9 0 1 1 1 7M3 4v6h6M12 7v6l3 2',
 alarm:'M12 5v2M9 2h6M18 7l2-2M20 14a8 8 0 1 1-16 0 8 8 0 1 1 16 0M12 10v4l3 1',
};
function ico(name){
 let m=paths[name]?`<path d="${paths[name]}"/>`:'';
 const circle=(x,y,r,color='currentColor')=>`<circle cx="${x}" cy="${y}" r="${r}" fill="${color}" stroke="none"/>`;
 if(name==='music')m+=circle(5.8,17.9,3.9)+circle(16.8,15.9,3.9);
 if(name==='gallery')m+=circle(16.4,7.6,2.25,'var(--red)');
 if(name==='camera')m+=circle(18.8,9,1.05,'var(--red)');
 if(name==='web')m+=circle(15.95,12,2,'var(--red)');
 if(name==='settings'){
  for(let a=0;a<360;a+=45)m+=`<path d="M12 1.8v2.5" transform="rotate(${a} 12 12)" stroke-width="3.5"/>`;
  m+='<circle cx="12" cy="12" r="7.9"/><circle cx="12" cy="12" r="3.25"/>';
 }
 if(name==='clock'){
  let t=new Date();
  m=`<circle cx="12" cy="12" r="10"/><path d="M12 12v-5" transform="rotate(${(t.getHours()*30+t.getMinutes()*.5)} 12 12)"/><path d="M12 12V4" transform="rotate(${t.getMinutes()*6} 12 12)"/>`+circle(12,12,1.5,'var(--red)');
 }
 if(name==='drawer'||name==='dot'){
  let n=name==='dot'?5:3;
  for(let i=0;i<n*n;i++)m+=circle(4+(i%n)*16/(n-1),4+Math.floor(i/n)*16/(n-1),n===3?2.32:1.52,n===5&&[1,3,7,11,12,13,17].includes(i)?'var(--red)':'currentColor');
 }
 if(name==='play')m='<path d="M6 3.7q0-1.2 1-.6l13 8.2q1 .7 0 1.4L7 20.9q-1 .6-1-.6z" fill="currentColor" stroke="none"/>';
 if(name==='pause')m='<path stroke-width="4.3" d="M8 5v14m8-14v14"/>';
 if(name==='prev'||name==='next')m=`<g transform="${name==='prev'?'translate(24,0) scale(-1,1)':''}"><path d="M3 5L15 12 3 19Z" fill="currentColor" /><path d="M19 5V19" stroke-width="3"/></g>`;
 return symbol(m);
}
const glyphs={
 '0':[60,102,195,195,195,195,195,195,195,195,195,102,60],
 '1':[12,28,60,108,12,12,12,12,12,12,12,12,12],
 '2':[60,102,195,195,3,6,12,24,48,96,192,192,255],
 '3':[126,3,3,3,6,12,30,3,3,3,195,102,60],
 '4':[6,14,30,30,54,54,102,102,198,255,6,6,6],
 '5':[255,192,192,192,192,252,198,3,3,3,195,102,60],
 '6':[30,48,96,192,192,220,230,195,195,195,195,102,60],
 '7':[255,3,3,6,6,12,12,24,24,48,48,96,96],
 '8':[60,102,195,195,195,102,60,102,195,195,195,102,60],
 '9':[60,102,195,195,195,195,103,59,3,3,6,12,120],
 ':':[0,0,0,3,3,0,0,0,3,3,0,0,0],
 H:[17,17,17,31,17,17,17],A:[14,17,17,31,17,17,17],R:[30,17,17,30,20,18,17],
 U:[17,17,17,17,17,17,14],O:[14,17,17,17,17,17,14],M:[17,27,21,21,17,17,17],
 I:[31,4,4,4,4,4,31],S:[15,16,16,14,1,1,30],' ':[0,0,0,0,0,0,0]
};
function matrix(str,small=false){
 let dots='',dx=0;
 for(let c of str){
  let cols=c===':'?2:small?5:8;
  (glyphs[c]||[]).forEach((row,y)=>{
   for(let x=0;x<cols;x++)if(row&(1<<(cols-x-1)))dots+=`<circle cx="${dx+x+.5}" cy="${y+.5}" r="${small?.409:.401}"/>`;
  });
  dx+=cols+(small?1.65:1.7);
 }
 return `<svg viewBox="0 0 ${dx-1.7} ${small?7:13}" fill="currentColor" role="img" aria-label="${esc(str)}">${dots}</svg>`;
}
// An optical edge bends the current wallpaper towards the rounded surface normal.
// Only sample when the static background or layout changes. No per-frame GPU loop.
let lensJob=0;
function glassUpdate(){
 clearTimeout(lensJob);lensJob=setTimeout(paintGlass,75);
}
function paintGlass(){
 const img=$('#bg'),W=innerWidth,H=innerHeight;
 if(!img.naturalWidth||!W||!H)return;
 let scale=Math.min(1.25,1380/Math.max(W,H));
 const source=document.createElement('canvas');source.width=Math.round(W*scale);source.height=Math.round(H*scale);
 let g=source.getContext('2d',{willReadFrequently:true}),sw=source.width,sh=source.height;
 let ratio=Math.max(sw/img.naturalWidth,sh/img.naturalHeight),w=img.naturalWidth*ratio,h=img.naturalHeight*ratio;
 g.filter=`blur(${(1+prefs.glass*.068)*scale}px) saturate(1.12)`;
 g.drawImage(img,(sw-w)/2,(sh-h)/2,w,h);
 let rgb;
 try{rgb=g.getImageData(0,0,sw,sh).data;}catch{return;}
 $$('.liquid').forEach(el=>{
  const r=el.getBoundingClientRect();
  if(r.width===0||r.height===0||el.id==='shade'&&active)return;
  let lens=el.querySelector('.lens');
  if(!lens){lens=document.createElement('canvas');lens.className='lens';el.prepend(lens);}
  let W=lens.width=Math.round(r.width*scale),H=lens.height=Math.round(r.height*scale);
  let ctx=lens.getContext('2d'),frame=ctx.createImageData(W,H),pix=frame.data;
  const radius=Math.min(W/2,H/2,parseFloat(getComputedStyle(el).borderRadius)*scale),edge=Math.min(radius,20*scale);
  for(let y=0,p=0;y<H;y++)for(let x=0;x<W;x++,p+=4){
   let vx=x-W*.5,vy=y-H*.5,ax=Math.max(0,Math.abs(vx)-W*.5+radius),ay=Math.max(0,Math.abs(vy)-H*.5+radius);
   let d=Math.sqrt(ax*ax+ay*ay),t=clamp((radius-d)/edge,0,1);
   let k=Math.sin(Math.sqrt(t)*Math.PI)*edge*.92*(prefs.glass/70)/Math.max(1,d);
   let sx=clamp(Math.round(x+r.left*scale-ax*Math.sign(vx)*k),0,sw-1),sy=clamp(Math.round(y+r.top*scale-ay*Math.sign(vy)*k),0,sh-1);
   let a=(sy*sw+sx)*4,shine=Math.pow(1-t,4)*(17+34*Math.abs((ax-ay)/Math.max(1,d)))+6;
   for(let q=0;q<3;q++)pix[p+q]=rgb[a+q]*.93+shine;
   pix[p+3]=255;
  }
  ctx.putImageData(frame,0,0);
 });
}
