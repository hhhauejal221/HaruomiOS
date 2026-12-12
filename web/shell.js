'use strict';
const native=window.Haru||null;
function read(key,def){try{return JSON.parse(localStorage.getItem('ho.'+key))??def;}catch{return def;}}
function write(key,x){try{localStorage.setItem('ho.'+key,JSON.stringify(x));return true;}catch{toast('保存できません。空き容量を確認してください');return false;}}
let toastJob;
function toast(s){const el=$('#toast');el.textContent=s;el.classList.add('show');clearTimeout(toastJob);toastJob=setTimeout(()=>el.classList.remove('show'),2400);}
const defaultIds=['clock','cal','gallery','calc','notes','music','dot','settings'];
const defs={
 clock:['時計','clock',0],cal:['カレンダー','cal',1],gallery:['写真','gallery',0],calc:['電卓','calc',1],notes:['メモ','notes',0],music:['ミュージック','music',1],dot:['ドット絵','dot',0],settings:['設定','settings',1],
 web:['ウェブ検索','web',1],camera:['カメラ','camera',0],drawer:['アプリ一覧','drawer',2],todo:['ToDo','todo',0],history:['最近使ったアプリ','history',1],about:['HaruomiOSについて','settings',1]
};
const prefs=Object.assign({wall:0,glass:70,icons:0,square:false,brightness:-1,motion:true,vibrate:true,immersive:true,volume:68,seconds:false,slots:defaultIds.slice()},read('prefs',{}));
const save=()=>write('prefs',prefs);
let apps=read('apps',[]),active='',lastMinute='',state={},recent=read('recent',[]),origin='',pickerSlot=-1,custom='',lastWidth=0;
const main=$('main'),host=$('#window');
function describe(key){
 if(defs[key])return defs[key];
 const a=apps.find(v=>key==='@'+v.id);return [a?.name||'Android','external',3];
}
function icon(key){
 let [label,name,mode]=describe(key),d=new Date();
 let face=name==='cal'?`<span class="cd"><small>${days[d.getDay()]}</small>${d.getDate()}</span>`:
   name==='external'?`<img loading="lazy" alt="" src="/icons/${encodeURIComponent(key.slice(1))}">`:ico(name);
 return `<span class="icon ${['','dark','accent','external'][mode]}">${face}</span>`;
}
function tile(id,slot=-1,dock=false){
 let title=esc(describe(id)[0]);
 return `<button class="short" aria-label="${title}" data-open="${esc(id)}" data-slot="${slot}">${icon(id)}${dock?'':'<span>'+title+'</span>'}</button>`;
}
function tiles(){
 $('#shortcuts').innerHTML=prefs.slots.map((k,i)=>tile(k,i)).join('');
 $('#dock').innerHTML=['web','camera','drawer','todo','history'].map(k=>tile(k,-1,true)).join('');
 glassUpdate();
}
function receiveApps(list){
 apps=list.filter(a=>/^[a-zA-Z0-9_][a-zA-Z0-9_.]*$/.test(a.id)).sort((a,b)=>a.name.localeCompare(b.name,'ja'));
 appsLoaded=true;
 if(prefs.slots.some(k=>k.startsWith('@')))tiles();
 if(active==='drawer')filterDrawer();
}
let appsLoaded=false;
function refreshStatus(){
 try{state=native?JSON.parse(native.status()):{online:navigator.onLine};}catch{state={};}
 $('#system').innerHTML=(state.wifi?ico('radio'):'')+(state.battery!=null?`<span>${state.battery}%</span><span class="cell"><span style="width:${state.battery}%"></span></span>`:'')+ico('down');
}
function tick(){
 let d=new Date(),t=pad(d.getHours())+':'+pad(d.getMinutes());
 if(lastMinute!==t){
  lastMinute=t;
  $('#time').innerHTML=$('#sleepTime').innerHTML=matrix(t);
  $('#date').innerHTML=$('#sleepDate').innerHTML=`<strong>${days[d.getDay()]}</strong><b>${d.getMonth()+1}月${d.getDate()}日</b>`;
  if(active) $('#brand').textContent=t;
  refreshStatus();tiles();
 }
 updateClock(d);syncTrack();
}
function wp(){let a=innerWidth/innerHeight;return (a>1.22?'wide':a<.72?'tall':'square')+'.webp';}
const filters=['none','grayscale(1)','hue-rotate(202deg) saturate(.88)','hue-rotate(37deg) saturate(.85)','none'];
function appearance(){
 let body=document.body;
 body.style.setProperty('--fx',filters[prefs.wall]||'none');
 body.style.setProperty('--tint',String(.53-.0042*prefs.glass));
 body.style.setProperty('--blur',(prefs.glass*.2)+'px');
 body.classList.toggle('reduced',!prefs.motion);
 body.classList.toggle('glassy',prefs.icons===1);
 body.classList.toggle('lighticons',prefs.icons===2);
 body.classList.toggle('squared',prefs.square);
 let src=prefs.wall===4&&custom?custom:wp();
 if($('#bg').getAttribute('src')!==src)$('#bg').src=src;
 if(native)native.immersive(prefs.immersive);
 else body.style.filter=prefs.brightness<0?'':`brightness(${Math.max(.25,prefs.brightness/100)})`;
 glassUpdate();
}
function updateWallpaper(){
 if(innerWidth!==lastWidth){lastWidth=innerWidth;appearance();}
 else glassUpdate();
}
function closeShade(){$('#scrim').hidden=true;}
function closeDialog(){$('#dialog').hidden=true;$('#dialog').replaceChildren();}
function goHome(){
 closeShade();closeDialog();$('#standby').hidden=true;
 active='';origin='';pickerSlot=-1;host.hidden=true;main.replaceChildren();
 $('#home').classList.remove('behind');$('#brand').innerHTML=matrix('HARUOMI OS',true);glassUpdate();
}
function goBack(){
 if(!$('#dialog').hidden)closeDialog();
 else if(!$('#standby').hidden)goHome();
 else if(!$('#scrim').hidden)closeShade();
 else if(active==='notes'&&noteId!==null){noteId=null;render();}
 else if(active==='gallery'&&photoId!==null){photoId=null;render();}
 else if(active&&origin){const dest=origin;origin='';show(dest);}
 else if(active)goHome();
 else return false;
 return true;
}
function show(key,from=''){
 closeShade();closeDialog();
 if(key.startsWith('@')){if(native)native.app(key.slice(1));return;}
 if(key==='camera'){if(native)native.action('camera');else $('#photos').click();return;}
 if(!defs[key])return;
 if(key!=='drawer')pickerSlot=-1;
 if(key==='drawer'&&native)native.list();
 if(key==='notes')noteId=null;
 if(key==='gallery')photoId=null;
 if(!['drawer','history','about'].includes(key)){
  recent=[key,...recent.filter(k=>k!==key)].slice(0,9);write('recent',recent);
 }
 const d=new Date();
 $('#brand').textContent=pad(d.getHours())+':'+pad(d.getMinutes());
 active=key;origin=from;host.hidden=false;
 $('#home').classList.add('behind');render();
}
function render(){
 let top=main.scrollTop;
 $('h1').textContent=pickerSlot>=0&&active==='drawer'?'ホームに置くアプリ':describe(active)[0];
 if(!views[active])return;
 main.innerHTML=views[active]();
 if(active==='drawer')filterDrawer();
 if(active==='music') syncTrack(true);
 if(active==='clock')updateClock(new Date());
 if(active==='dot')bindDots();

 if(active==='notes'&&noteId!==null)$('#editor').value=notes.find(x=>x.id===noteId)?.text||'';
 main.scrollTop=top;
}
function dialog(html){
 $('#dialog').innerHTML=`<div class="stack">${html}</div>`;$('#dialog').hidden=false;
}
function ask(title,cmd){dialog(`<h2>${title}</h2><div class="row"><button class="pill fill" data-do="cancel">キャンセル</button><button class="pill red fill" data-do="${cmd}">削除</button></div>`);}
function shade(){
 if(!$('#scrim').hidden){closeShade();return;}
 refreshStatus();
 let d=new Date();
 $('#shade').innerHTML=`<div class="row between" id="grip"><h2>${pad(d.getHours())}:${pad(d.getMinutes())}</h2><div class="grow muted">${d.getMonth()+1}月${d.getDate()}日（${weekday[d.getDay()]}）</div><button class="round" data-open="settings" aria-label="設定">${ico('settings')}</button></div>
 <div class="qs">${[
  ['wifi','radio','インターネット',state.wifi?'Wi-Fi 接続中':'Android 設定',state.wifi],
  ['bt','bt','Bluetooth','Android 設定',false],
  ['glassIcons','dot','ガラスアイコン',prefs.icons===1?'オン':'オフ',prefs.icons===1],
  ['sleep','sleep','待機画面','時計を表示',false]
 ].map(([k,i,a,b,on])=>`<button class="q ${on?'on':''}" data-do="${k}">${ico(i)}<span>${a}<small>${b}</small></span></button>`).join('')}</div>
 <div class="sliders">
  <div class="row">${ico('bright')}<input aria-label="アプリの明るさ" type="range" id="bright" min="8" max="100" value="${prefs.brightness===-1?70:prefs.brightness}"><button class="pill small" data-do="auto">${prefs.brightness===-1?'自動':'戻す'}</button></div>
  <div class="row">${ico('music')}<input aria-label="プレイヤーの音量" type="range" id="vol" min="0" max="100" value="${prefs.volume}"><button class="round" data-do="sound" aria-label="Android音量">${ico('sound')}</button></div>
 </div>
 <div class="row"><button class="round" data-do="play" aria-label="再生">${ico(audio.paused?'play':'pause')}</button><button data-open="music" class="songname grow clip">${esc(songs[song].title)}</button><button class="round" data-do="next" aria-label="次の曲">${ico('next')}</button><button class="round" data-do="exit" aria-label="Androidへ戻る">${ico('exit')}</button></div>
 <button class="fold" data-do="fold" aria-label="閉じる">${ico('up')}</button>`;
 $('#scrim').hidden=false;
 setTimeout(glassUpdate,255);
}
function action(cmd,btn){
 let [a,b]=cmd.split('/');
 switch(a){
  case 'back':goBack();break;case 'wake':case 'home':goHome();break;case 'cancel':closeDialog();break;
  case 'shade':shade();break;case 'fold':closeShade();break;case 'about':show('about',active==='settings'?'settings':'');break;
  case 'wifi':case 'bt':case 'system':case 'sound':if(native)native.action(a);else toast('Android版で使えます');break;
  case 'sleep':goHome();$('#standby').hidden=false;break;
  case 'exit':closeShade();if(native)native.leave();else goHome();break;
  case 'auto':prefs.brightness=-1;if(native)native.brightness(-1);appearance();$('#bright').value=70;btn.textContent='自動';break;
  case 'glassIcons':prefs.icons=prefs.icons===1?0:1;save();appearance();closeShade();shade();break;
  case 'next':case 'prev':selectSong((song+songs.length+(a==='next'?1:-1))%songs.length,true);break;
  case 'play':togglePlay();break;
  default:appAction(a,b,btn);
 }
}
function openTile(key){
 if(active==='drawer'&&pickerSlot>=0){
  let i=prefs.slots.indexOf(key);
  if(i>=0)prefs.slots[i]=prefs.slots[pickerSlot];
  prefs.slots[pickerSlot]=key;save();tiles();goHome();toast('ホームを変更しました');return;
 }
 show(key,['drawer','history'].includes(active)?active:active==='settings'&&key==='about'?'settings':'');
}
let start=null,suppress=0,longJob=0;
addEventListener('pointerdown',e=>{
 clearTimeout(longJob);
 let t=e.target.closest('button'), area=e.target.closest('#scrim,#dialog,#standby,#home,#status,header,#window')?.id||'';
 start={x:e.clientX,y:e.clientY,area,time:Date.now(),t,head:!!e.target.closest('header'),grip:!!e.target.closest('#grip')};
 if(area==='home'&&t&&Number(t.dataset.slot)>=0){
  longJob=setTimeout(()=>{suppress=Date.now()+700;start=null;pickerSlot=Number(t.dataset.slot);if(native&&prefs.vibrate)native.feedback();show('drawer');},530);
 }
},{passive:true});
addEventListener('pointermove',e=>{
 if(start&&Math.hypot(e.clientX-start.x,e.clientY-start.y)>10)clearTimeout(longJob);
},{passive:true});
addEventListener('pointercancel',()=>{clearTimeout(longJob);start=null;});
addEventListener('pointerup',e=>{
 clearTimeout(longJob);
 if(!start)return;
 let {area,x,y,time,head,grip}=start;start=null;
 let dy=e.clientY-y,dx=e.clientX-x;
 if(Date.now()-time>1400||Math.abs(dy)<43||Math.abs(dy)<Math.abs(dx)*.8)return;
 let done=true;
 if(area==='standby')goHome();
 else if(area==='scrim'&&dy<0&&(grip||$('#shade').scrollTop===0))closeShade();
 else if((area==='home'||area==='status'||head)&&dy>0)shade();
 else if(area==='home'&&dy<0)show('drawer');
 else if(head&&dy<0)goHome();
 else done=false;
 if(done)suppress=Date.now()+280;
});
addEventListener('contextmenu',e=>{if(!e.target.closest('textarea,input'))e.preventDefault();});
document.addEventListener('click',e=>{
 if(Date.now()<suppress)return;
 if(e.target.id==='scrim'){closeShade();return;}
 if(e.target.id==='dialog'){closeDialog();return;}
 if(e.target.closest('#standby')){goHome();return;}
 let btn=e.target.closest('button');
 if(!btn||btn.disabled)return;
 if(native&&prefs.vibrate)native.feedback();
 if(btn.dataset.open)openTile(btn.dataset.open);
 else if(btn.dataset.do)action(btn.dataset.do,btn);
});
addEventListener('keydown',e=>{if(e.key==='Escape')goBack();if(e.key==='Enter'&&e.target.id==='task')action('addTask');if(e.key==='Enter'&&e.target.id==='query')action('browse');});
addEventListener('input',e=>{
 const el=e.target;
 if(el.id==='bright'){prefs.brightness=Number(el.value);if(native)native.brightness(prefs.brightness);else appearance();$('[data-do="auto"]').textContent='戻す';}
 else if(el.id==='vol'){prefs.volume=Number(el.value);audio.volume=prefs.volume*.01;save();}
 else if(el.id==='appfilter')filterDrawer();
 else appInput(el);
});
function resumeHaru(){refreshStatus();tick();if(native&&(active==='drawer'||prefs.slots.some(k=>k.startsWith('@'))))native.list();}
function pauseHaru(){audio.pause();}
addEventListener('resize',updateWallpaper);
document.addEventListener('visibilitychange',()=>{if(document.hidden)pauseHaru();else resumeHaru();});
$('#bg').onload=glassUpdate;
$('header [data-do=back]').innerHTML=ico('back');$('header [data-do=home]').innerHTML=ico('home');
$$('.transport [data-do]').forEach(b=>b.innerHTML=ico(b.dataset.do));
prefs.brightness=-1;
initApps();appearance();goHome();tick();setInterval(tick,1000);
if(native&&prefs.slots.some(k=>k.startsWith('@')))native.list();

if(native&&native.ready)native.ready();
