'use strict';
const views={};
const audio=$('#music'),songs=[{title:'Orbit',url:'orbit.mp3',artist:'HaruomiOS'},{title:'Dusk',url:'dusk.mp3',artist:'HaruomiOS'}];
let song=0,trackToken=0;
let notes=[],tasks=[],noteId=null,photoId=null,calendar={},chosenDay='',month,dots=[],ink=1,undo=[];
let timerEnd=0,timerLeft=300,swBase=0,swStart=0,mode='timer',timeChoice=300;
const tr=(a,b)=>`<button data-do="${a}" aria-label="${b}">${ico(a)}</button>`;
const pill=(key,name,c='')=>`<button class="pill ${c}" data-do="${key}">${name}</button>`;
const round=(key,icon,label)=>`<button class="round" data-do="${key}" aria-label="${label}">${ico(icon)}</button>`;
const screen=(html,cls='')=>`<section class="stack ${cls}">${html}</section>`;
const msg=s=>`<p class="muted">${s}</p>`;
const row=(label,value)=>`<div class="row between line"><span>${label}</span><span class="muted">${value}</span></div>`;
function timecode(n){n=Math.floor(n)||0;return pad(Math.floor(n/60))+':'+pad(n%60);}
function initApps(){
 notes=read('notes',[]);tasks=read('tasks',[]);calendar=read('calendar',{});month=new Date();month.setDate(1);chosenDay=ymd(new Date());
 dots=read('dots',Array(256).fill(0));song=clamp(read('track',0),0,1);audio.volume=prefs.volume/100;
 audio.addEventListener('ended',()=>selectSong((song+1)%songs.length,true));
 for(let ev of ['play','pause','loadedmetadata','timeupdate'])audio.addEventListener(ev,()=>syncTrack(true));
 $('#sounds').onchange=e=>{
   const start=songs.length;
   for(let f of Array.from(e.target.files).slice(0,12)){
    if(f.type&&!/^audio\//.test(f.type))continue;
    songs.push({url:URL.createObjectURL(f),title:f.name.replace(/\.[^.]+$/,''),artist:'この端末'});
   }
   e.target.value='';if(songs.length>start)selectSong(start,true);else toast('音声ファイルを選んでください');
 };
 $('#photos').onchange=importPhotos;
 loadMedia();syncTrack(true);
}
async function selectSong(n,play){
 let token=++trackToken;song=n;audio.pause();let s=songs[n];
 if(n<2)write('track',n);
 if(active==='music')render();syncTrack(true);
 try{
  if(!s.url.startsWith('blob:')&&!s.local&&location.protocol!=='file:'){
   let res=await fetch(s.url);if(!res.ok)throw Error('media');
   s.local=URL.createObjectURL(await res.blob());
  }
  if(token!==trackToken)return;
  audio.src=s.local||s.url;
  if(play)await audio.play();
 }catch(e){if(e.name!=='AbortError'&&token===trackToken)toast('この曲を再生できません。別の曲を選んでください');}
}
function togglePlay(){
 if(!audio.paused)audio.pause();
 else if(!audio.getAttribute('src'))selectSong(song,true);
 else audio.play().catch(()=>toast('音声を再生できません'));
}
function syncTrack(force=false){
 if(force){
  document.body.classList.toggle('playing',!audio.paused);
  $$('.track,.songname').forEach(el=>el.textContent=songs[song].title);
  $$('[data-do="play"]').forEach(b=>b.innerHTML=ico(audio.paused?'play':'pause'));
 }
 if(active==='music'&&$('#seek')){
  let d=audio.duration||0,t=audio.currentTime||0;
  $('#elapsed').textContent=timecode(t);$('#duration').textContent=timecode(d);
  if(!$("#seek").matches(":active"))$("#seek").value=d?t/d*1000:0;
 }
}
views.music=()=>screen(`<div class="album">
 <div class="vinyl"></div><div class="stack">
 <div class="center"><h2 class="songname clip">${esc(songs[song].title)}</h2><p class="muted">${songs[song].artist}</p></div>
 <div><input id="seek" aria-label="再生位置" type="range" min="0" max="1000" value="0"><div class="row between tiny"><span id="elapsed"></span><span id="duration"></span></div></div>
 <div class="transport">${tr('prev','前の曲')+tr('play','再生・一時停止')+tr('next','次の曲')}</div></div></div>
 <div class="row between"><h3>PLAYLIST</h3>${pill('importAudio','＋ 音楽を追加')}</div>
 <div class="card">${songs.map((s,i)=>`<button class="line row full" data-do="track/${i}"><span class="mono ${i===song?'redtext':''}">${pad(i+1)}</span><span class="grow clip">${esc(s.title)}</span>${i===song?ico('music'):''}</button>`).join('')}</div>
 ${msg('端末から選んだ曲は、このアプリを終了するまで再生リストに残ります。')}`);
views.drawer=()=>screen(`<div class="field row">${ico('search')}<input id="appfilter" type="search" placeholder="アプリを検索" autocomplete="off"></div>
 <div id="result"></div>`,'wide');
function filterDrawer(){
 const q=$('#appfilter').value.trim().toLowerCase();
 const inner=Object.keys(defs).filter(k=>!['drawer','about','history'].includes(k)&&(native||k!=='camera')&&(defs[k][0]+k).toLowerCase().includes(q));
 const other=apps.filter(a=>(a.name+' '+a.id).toLowerCase().includes(q));
 $('#result').innerHTML=`${inner.length?'<h3>HARUOMI OS</h3><div class="rack">'+inner.map(k=>tile(k)).join('')+'</div>':''}
 ${native?`<h3>ANDROID</h3>${other.length?'<div class="rack">'+other.map(a=>tile('@'+a.id)).join('')+'</div>':appsLoaded?'':msg('読み込み中…')}`:''}
 ${!inner.length&&!other.length&&(appsLoaded||!native)?msg('一致するアプリがありません'):''}`;
}
views.history=()=>screen(`<div class="row between"><h3>HARUOMI OS</h3>${recent.length?pill('clearRecent','履歴を消去'):''}</div>
 ${recent.length?recent.map(k=>`<button class="row card between" data-open="${k}">${icon(k)}<b class="grow">${defs[k][0]}</b>${ico('forward')}</button>`).join(''):msg('ここに最近使った内蔵アプリが表示されます。')}`);
views.web=()=>screen(`<div class="field row">${ico('web')}<input id="query" type="search" placeholder="検索ワードまたはURL" maxlength="1500"></div>
 ${pill('browse','ブラウザで開く '+ico('share'),'white')}${msg('検索は端末のブラウザで開きます。')}`);
function keySwitch(name,opts,selected){
 return `<div class="switcher">${opts.map(([value,label])=>pill(name+'/'+value,label,selected==value?'selected':'')).join('')}</div>`;
}
views.clock=()=>screen(`${keySwitch('clockmode',[['timer','タイマー'],['stop','ストップウォッチ']],mode)}
 <div class="dial"><div class="matrix" id="bigTime"></div><div class="mono" id="seconds"></div></div>
 ${mode==='timer'?`<div class="row mid wrap">${[1,3,5,10,25].map(v=>pill('minutes/'+v,v+'分',timeChoice===v*60?'white':'')).join('')}</div>`:''}
 <div class="row mid">${round('resetClock','reset','リセット')}${pill('runClock','開始','red big')}</div>
 ${msg('タイマーの終了音は、HaruomiOSを開いている間に鳴ります。')}`,'center');
let ac;
function signal(){
 try{
  if(!ac||ac.state!=='running')return;
  for(let i=0;i<3;i++){
   let osc=ac.createOscillator(),v=ac.createGain(),t=ac.currentTime+i*.22;
   osc.frequency.value=[660,830.61,990][i];v.gain.setValueAtTime(.08,t);v.gain.exponentialRampToValueAtTime(.001,t+.32);
   osc.connect(v);v.connect(ac.destination);osc.start(t);osc.stop(t+.35);
  }
 }catch{}
}
function updateClock(d){
 let now=Date.now();
 if(timerEnd){timerLeft=Math.max(0,Math.ceil((timerEnd-now)/1000));if(!timerLeft){timerEnd=0;signal();toast('タイマーが終了しました');}}
 let sw=Math.max(0,Math.floor((swBase+(swStart?now-swStart:0))/1000));
 let live=$('#live');
 live.hidden=!(timerEnd||swStart);
 if(!live.hidden)live.innerHTML=ico('alarm')+timecode(timerEnd?timerLeft:sw);
 if(active!=='clock'||!$('#bigTime'))return;
 let t=mode==='timer',v=t?timerLeft:sw;
 let shown=timecode(v);
 if($('#bigTime').dataset.t!==shown){$('#bigTime').innerHTML=matrix(shown);$('#bigTime').dataset.t=shown;}
 $('#seconds').textContent=t?'TIMER':'STOPWATCH';$('[data-do="runClock"]').textContent=(t?timerEnd:swStart)?'一時停止':'開始';
}
function runClock(){
 let now=Date.now();
 if(mode==='timer'){
  if(timerEnd){timerLeft=Math.max(0,Math.ceil((timerEnd-now)/1000));timerEnd=0;}
  else{if(!timerLeft)timerLeft=timeChoice;timerEnd=now+timerLeft*1000;try{ac=ac||new AudioContext();ac.resume();}catch{}}
 }else if(swStart){swBase+=now-swStart;swStart=0;}else swStart=now;
 updateClock();
}
function ymd(d){return d.getFullYear()+'-'+pad(d.getMonth()+1)+'-'+pad(d.getDate());}
views.cal=()=>{
 const y=month.getFullYear(),m=month.getMonth(),first=month.getDay(),last=new Date(y,m+1,0).getDate(),now=ymd(new Date());
 let list=weekday.map((w,i)=>`<span class="muted ${!i?'redtext':''}">${w}</span>`).join('')+'<i></i>'.repeat(first);
 for(let i=1;i<=last;i++){
  let id=ymd(new Date(y,m,i));
  list+=`<button data-do="day/${id}" class="${id===now?'today':''} ${chosenDay===id?'picked':''} ${calendar[id]?'event':''}">${i}</button>`;
 }
 return screen(`<div class="row between">${round('month/-1','back','前の月')}<h2>${y}年 ${m+1}月</h2>${round('month/1','forward','次の月')}</div>
 <div class="week">${list}</div><div class="row between"><b>${chosenDay.replaceAll('-',' / ')}</b>${pill('today','今日')}</div>
 <textarea id="event" rows="3" placeholder="この日の予定を入力" maxlength="3000">${esc(calendar[chosenDay])}</textarea>`);
};
let pictures=[],storeDB=null;
const wallNames=['Orbit','Silver','Ice','Amber'];
function wallTiles(){
 return wallNames.map((n,i)=>`<button class="wallTile ${prefs.wall===i?'chosen':''}" data-do="wall/${i}"><img src="${wp()}" style="filter:${filters[i]}" alt=""><span>${n}</span></button>`).join('');
}
async function loadMedia(){
 try{
  storeDB=await new Promise((ok,bad)=>{
   let db=indexedDB.open('haruomi.media',1);
   db.onupgradeneeded=()=>db.result.createObjectStore('photos',{keyPath:'id'});
   db.onsuccess=()=>ok(db.result);db.onerror=bad;
  });
  const all=await mediaDB('getAll');
  pictures=all.reverse().map(p=>({id:p.id,url:URL.createObjectURL(p.blob)}));
  const curr=pictures.find(p=>p.id===prefs.photo);
  if(curr){custom=curr.url;appearance();}
  if(active==='gallery')render();
 }catch{storeDB=null;}
}
function mediaDB(op,data){
 return new Promise((ok,bad)=>{
  if(!storeDB)return bad();
  const tx=storeDB.transaction('photos',op==='getAll'?'readonly':'readwrite');
  const obj=tx.objectStore('photos');
  let req=op==='getAll'?obj.getAll():obj[op](data);tx.oncomplete=()=>ok(req.result);tx.onabort=bad;tx.onerror=bad;
 });
}
async function addPhoto(blob){
 const id=Date.now()+Math.random();
 let stored=true;
 try{await mediaDB('put',{id,blob});}catch{stored=false;}
 pictures.unshift({id,url:URL.createObjectURL(blob)});return stored;
}
async function importPhotos(e){
 let list=Array.from(e.target.files).slice(0,12);e.target.value='';
 if(list.length===0)return;
 let added=0,stored=true;
 for(let file of list){
  let url='';
  try{
   if(file.size>45000000||!file.type.startsWith('image/')||file.type.includes('svg'))continue;
   let img=new Image();img.src=url=URL.createObjectURL(file);await img.decode();
   let ratio=Math.min(1,2200/Math.max(img.naturalWidth,img.naturalHeight));
   let c=document.createElement('canvas');c.width=Math.round(img.naturalWidth*ratio);c.height=Math.round(img.naturalHeight*ratio);
   c.getContext('2d').drawImage(img,0,0,c.width,c.height);
   let blob=await new Promise(ok=>c.toBlob(ok,'image/jpeg',.9));
   if(blob){if(!await addPhoto(blob))stored=false;added++;}
  }catch{}finally{if(url)URL.revokeObjectURL(url);}
 }
 if(active==='gallery'){photoId=null;render();}else if(added)show('gallery');
 toast(!added?'写真を読み込めませんでした':!stored?'一時表示のみ。空き容量を確認してください':added+'枚を追加しました');
}
views.gallery=()=>{
 const pic=pictures.find(p=>p.id===photoId);
 if(pic)return screen(`<img class="picture" alt="選択した写真" src="${pic.url}"><div class="row mid">${pill('usePhoto','壁紙にする','white')+round('delPhoto','del','写真を削除')}</div>`);
 return screen(`<div class="row between"><h3>PHOTOS</h3>${pill('importPhoto','＋ 写真を追加','white')}</div>
 ${pictures.length?`<div class="photos">${pictures.map(p=>`<button data-do="photo/${p.id}"><img loading="lazy" alt="写真を開く" src="${p.url}"></button>`).join('')}</div>`:msg('選んだ写真だけをアプリ内にコピーします。写真を開くと、ホームの壁紙に設定できます。')}
 <h3>WALLPAPERS</h3><div class="walls">${wallTiles()}</div>`);
};
async function removePhoto(){
 const p=pictures.find(p=>p.id===photoId);if(!p)return;
 try{if(storeDB)await mediaDB('delete',p.id);}catch{toast('削除できませんでした');return;}
 if(prefs.photo===p.id){custom='';prefs.photo=null;if(prefs.wall===4)prefs.wall=0;save();appearance();}
 URL.revokeObjectURL(p.url);pictures=pictures.filter(v=>v.id!==p.id);photoId=null;closeDialog();if(active==='gallery')render();
}

views.notes=()=>{
 if(noteId!==null)return screen(`<div class="row between"><b id="saveStatus" class="muted">自動保存</b><div class="row">${round('delNote','del','削除')+pill('finishNote','完了','white')}</div></div><textarea id="editor" placeholder="ここにメモを入力" maxlength="60000" spellcheck="true"></textarea>`);
 return screen(`<div class="row between"><h3>${notes.length} NOTES</h3>${pill('newNote',ico('plus')+'新規メモ','white')}</div>
 <div class="notebook">${notes.map(n=>`<button class="note" data-do="editNote/${n.id}"><strong class="clip">${esc(n.text.split('\n')[0])||'新規メモ'}</strong><p class="muted">${esc(n.text.split('\n').slice(1).join(' ').slice(0,160))}</p><div class="tiny">${new Date(n.ts).toLocaleString('ja-JP')}</div></button>`).join('')}</div>${notes.length?'':msg('メモはこのアプリ内に保存されます。')}`);
};
views.todo=()=>screen(`<div class="row field">${ico('todo')}<input id="task" placeholder="タスクを追加" maxlength="250" autocomplete="off">${round('addTask','plus','追加')}</div>
 <h3>${tasks.filter(t=>t.done).length} / ${tasks.length} DONE</h3>
 ${tasks.length?`<div class="card">${tasks.map((t,i)=>`<div class="line row"><button class="row grow taskText ${t.done?'done':''}" data-do="toggleTask/${i}"><span class="checkmark ${t.done?'white':''}">${t.done?ico('check'):''}</span>${esc(t.text)}</button>${round('removeTask/'+i,'cross','削除')}</div>`).join('')}</div>`:msg('タスクを追加して、終わったらチェック。')}`);
let calc={value:'0',operand:null,op:null,next:false,history:''};
views.calc=()=>screen(`<div><div id="calcLine" class="mono">${calc.history}</div><div id="display">${calc.value}</div></div><div class="pad">${['AC','±','%','÷','7','8','9','×','4','5','6','−','1','2','3','+','0','.','⌫','='].map((k,i)=>`<button class="key ${i===19?'eq':i%4===3?'op':i<3?'option':''}" data-do="key/${k}" aria-label="${k}">${k==='⌫'?ico('backspace'):k}</button>`).join('')}</div>`,'cmain');
function calculate(k){
 let c=calc;const fmt=n=>Number.isFinite(n)?String(+n.toPrecision(12)):'エラー';
 const reset=()=>Object.assign(c,{value:'0',operand:null,op:null,next:false,history:''});
 if(k==='AC'||c.value==='エラー')reset();
 if(/^[0-9.]$/.test(k)){
  if(c.next){c.value='0';if(!c.op)c.history='';c.next=false;}
  if(k==='.'){if(!c.value.includes('.'))c.value+='.';}
  else if(c.value.length<14)c.value=c.value==='0'?k:c.value+k;
 }else if(k==='⌫'){if(!c.next)c.value=c.value.length>1&&c.value!=='-0'?c.value.slice(0,-1):'0';if(!isFinite(+c.value))c.value='0';}
 else if(k==='±'||k==='%'){
  let n=+c.value;
  c.value=fmt(k==='±'?-n:((c.op==='+'||c.op==='−')?c.operand:1)*n/100);c.next=false;
 }else if(['+','−','×','÷','='].includes(k)){
  if(c.op&&(!c.next||k==='=')){
   let a=c.operand,b=Number(c.value);c.history=a+' '+c.op+' '+b+' =';
   c.value=fmt(c.op==='+'?a+b:c.op==='−'?a-b:c.op==='×'?a*b:a/b);
  }
  if(k==='='||c.value==='エラー'){c.operand=null;c.op=null;}
  else{c.op=k;c.operand=Number(c.value);c.history=c.value+' '+k;}
  c.next=true;
 }
 $('#display').textContent=c.value;$('#calcLine').textContent=c.history;$('#display').scrollLeft=$('#display').scrollWidth;
}
const colors=['#333335','#fafaf8','#ff382e','#929297'];
views.dot=()=>screen(`<canvas width="800" height="800" id="pixelPad" aria-label="16×16のドット絵"></canvas>
 <div class="row mid">${colors.map((c,i)=>`<button class="color ${i===ink?'chosen':''}" aria-label="${['消しゴム','白','赤','グレー'][i]}" style="background:${c}" data-do="color/${i}">${i===0?ico('cross'):''}</button>`).join('')}${round('undo','reset','元に戻す')}</div>
 <div class="row mid">${pill('clearDots','クリア')+pill('saveDots','写真に保存','white')}</div>`);
function paintDot(){
 const c=$('#pixelPad'),g=c.getContext('2d');
 g.fillStyle='#19191b';g.fillRect(0,0,c.width,c.height);
 dots.forEach((n,i)=>{g.beginPath();g.arc((i%16)*50+25,Math.floor(i/16)*50+25,19,0,Math.PI*2);g.fillStyle=colors[n];g.fill();});
}
function rememberDots(){undo.push(dots.slice());if(undo.length>40)undo.shift();}
function bindDots(){
 paintDot();const el=$('#pixelPad');let pen=false,last=-1;
 const draw=e=>{
  if(!pen)return;
  let r=el.getBoundingClientRect();let x=clamp(Math.floor(16*(e.clientX-r.left)/r.width),0,15),y=clamp(Math.floor(16*(e.clientY-r.top)/r.height),0,15),idx=x+y*16;
  if(last===idx)return;
  if(last>=0){
   let a=last%16,b=Math.floor(last/16),d=Math.max(Math.abs(a-x),Math.abs(b-y));
   for(let j=1;j<d;j++)dots[Math.round(a+(x-a)*j/d)+16*Math.round(b+(y-b)*j/d)]=ink;
  }
  dots[idx]=ink;last=idx;paintDot();
 };
 el.onpointerdown=e=>{rememberDots();el.setPointerCapture(e.pointerId);pen=true;last=-1;draw(e);};
 el.onpointermove=draw;el.onpointerup=el.onpointercancel=()=>{pen=false;write('dots',dots);};
}
const switchRow=(key,label)=>`<button class="settingsRow" data-do="pref/${key}">${label}<span role="switch" aria-checked="${prefs[key]}" class="toggle ${prefs[key]?'on':''}"></span></button>`;
const arrowButton=(cmd,symbol,title)=>`<button class="settingsRow" data-do="${cmd}">${ico(symbol)}<span class="grow">${title}</span>${ico('forward')}</button>`;
views.settings=()=>screen(`<h3>WALLPAPER</h3><div class="walls">${wallTiles()}</div>
 <div class="card">${arrowButton('myPhotos','gallery','自分の写真を使う')}</div>
 <h3>LIQUID GLASS</h3><div class="card stack">
 <div class="row between"><b>ガラスの強さ</b><span class="mono" id="glassNumber">${prefs.glass}%</span></div>
 <input id="glass" aria-label="ガラスの強さ" type="range" value="${prefs.glass}" min="0" max="100">
 <div class="muted">アイコン</div>${keySwitch('icons',[[0,'モノクロ'],[1,'ガラス'],[2,'ホワイト']],prefs.icons)}</div>
 <h3>HOME</h3><div class="card">
 ${switchRow('square','角丸のアイコン')+switchRow('motion','アニメーション')+(native?switchRow('vibrate','タップの振動')+switchRow('immersive','全画面表示'):'')}
 ${arrowButton('resetSlots','reset','アプリの配置を初期化')}</div>
 <div class="card">${arrowButton('about','dot','HaruomiOS について')+(native?arrowButton('system','settings','Android の設定')+arrowButton('exit','exit','Android に戻る'):'')}</div>`);
views.about=()=>screen(`<div><div class="logoBig">${matrix('HARUOMI OS',true)}</div><p class="mono redtext">0.1.0</p></div>
 <p>Androidで開いて使える、HaruomiOSのホーム画面です。端末の標準ホームやロックは変更しません。</p>
 <div class="card">${row('画面を上にスワイプ','アプリ一覧')+row('下にスワイプ','クイック設定')+row('ホームのアイコンを長押し','入れ替え')+row('右上の家マーク','ホームへ')+row('待機画面をタップ','ホームへ')}</div>
 ${state.model?`<div class="card">${row('端末',esc(state.model))+row('Android',esc(state.os))}</div>`:''}
 ${msg('メモ、予定、タスク、写真のコピーはこのアプリ内に保存されます。アンインストールすると削除されます。端末のアプリやカメラ、検索はAndroid側で開きます。')}`);

function appInput(el){
 if(el.id==='editor'){
  const n=notes.find(n=>n.id===noteId);if(!n)return;
  n.text=el.value;n.ts=Date.now();notes=[n,...notes.filter(a=>a!==n)];
  $('#saveStatus').textContent=write('notes',notes)?'保存済み':'保存できませんでした';
 }else if(el.id==='glass'){
  prefs.glass=Number(el.value);$('#glassNumber').textContent=prefs.glass+'%';save();appearance();
 }else if(el.id==='event'){
  if(el.value.trim())calendar[chosenDay]=el.value;else delete calendar[chosenDay];
  write('calendar',calendar);$('.week .picked')?.classList.toggle('event',!!calendar[chosenDay]);
 }else if(el.id==='seek'&&audio.duration)audio.currentTime=audio.duration*Number(el.value)/1000;
}
function appAction(cmd,val,btn){
 const n=Number(val);
 switch(cmd){
 case 'clearRecent':recent=[];write('recent',recent);render();break;
 case 'clockmode':mode=val;render();break;
 case 'resetClock':
  if(mode==='timer'){timerEnd=0;timerLeft=timeChoice;}else swStart=swBase=0;
  updateClock();break;
 case 'runClock':runClock();break;
 case 'minutes':timeChoice=n*60;timerEnd=0;timerLeft=timeChoice;render();break;
 case 'track':selectSong(n,true);break;
 case 'importAudio':$('#sounds').click();break;
 case 'importPhoto':$('#photos').click();break;
 case 'photo':photoId=n;render();break;
 case 'delPhoto':ask('アプリ内のコピーを削除しますか？','removePhoto');break;
 case 'removePhoto':removePhoto();break;
 case 'myPhotos':show('gallery','settings');break;
 case 'usePhoto':prefs.photo=photoId;custom=pictures.find(p=>p.id===photoId).url;prefs.wall=4;save();appearance();goHome();break;
 case 'wall':prefs.wall=n;save();appearance();goHome();break;
 case 'icons':prefs.icons=n;save();appearance();render();break;
 case 'pref':prefs[val]=!prefs[val];save();appearance();render();break;
 case 'resetSlots':
  dialog(`<h2>アプリの配置を元に戻しますか？</h2><div class="row">${pill('cancel','キャンセル','fill')+pill('confirmReset','戻す','fill white')}</div>`);break;
 case 'confirmReset':prefs.slots=defaultIds.slice();save();tiles();goHome();break;
 case 'addTask':{
  let text=$('#task').value.trim();if(!text)return;
  tasks.unshift({text,done:false});write('tasks',tasks);render();break;
 }
 case 'toggleTask':tasks[n].done=!tasks[n].done;write('tasks',tasks);render();break;
 case 'removeTask':ask('このタスクを削除しますか？','deleteTask/'+n);break;
 case 'deleteTask':tasks.splice(n,1);write('tasks',tasks);closeDialog();render();break;
 case 'newNote':noteId=Date.now();notes.unshift({id:noteId,ts:noteId,text:''});write('notes',notes);render();$('#editor').focus();break;
 case 'editNote':noteId=n;render();break;
 case 'delNote':ask('このメモを削除しますか？','removeNote');break;
 case 'removeNote':notes=notes.filter(v=>v.id!==noteId);write('notes',notes);closeDialog();noteId=null;render();break;
 case 'finishNote':noteId=null;render();break;
 case 'month':month.setMonth(month.getMonth()+n);chosenDay=ymd(month);render();break;
 case 'today':month=new Date();chosenDay=ymd(month);month.setDate(1);render();break;
 case 'day':chosenDay=val;render();break;
 case 'key':calculate(val);break;
 case 'color':ink=n;render();break;
 case 'undo':if(undo.length){dots=undo.pop();write('dots',dots);paintDot();}else toast('これ以上戻せません');break;
 case 'clearDots':rememberDots();dots.fill(0);write('dots',dots);paintDot();break;
 case 'saveDots':$('#pixelPad').toBlob(async blob=>{if(!blob)return;toast(await addPhoto(blob)?'「写真」に保存しました':'「写真」に一時保存しました');});break;
 case 'browse':{
  let q=$('#query').value.trim();if(!q)return;
  let url='https://www.google.com/search?q='+encodeURIComponent(q);
  if(/^(https?:\/\/)?[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+(?:[/?#][^\s]*)?$/.test(q))url='https://'+q.replace(/^https?:\/\//,'');
  if(native)native.browse(url);else window.open(url,'_blank','noopener,noreferrer');break;
 }
 }
}

