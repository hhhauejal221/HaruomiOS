"""Bundle the UI in a single file to inspect it on a computer without Android."""
from pathlib import Path
from base64 import b64encode
import json,hashlib

repo=Path(__file__).parent
web=repo/'web'
html=(web/'index.html').read_text(encoding='utf-8')
def data(f,m):return 'data:'+m+';base64,'+b64encode(f.read_bytes()).decode()
def files(ext,mime):return {p.name:data(p,mime) for p in sorted(web.glob('*.'+ext))}
img=files('webp','image/webp');audio=files('mp3','audio/mpeg')
html=html.replace('<link rel="stylesheet" href="style.css">','<style>'+(web/'style.css').read_text()+'</style>')
html=html.replace('<title>HaruomiOS</title>','<title>HaruomiOS • Preview</title>')
hashes=[]
for name in ['graphics','apps','shell']:
    src=(web/(name+'.js')).read_text()
    if name=='apps':
        for song,url in audio.items():
            src=src.replace("url:'"+song+"'","url:'"+url+"'")
        src=src.replace("if(!s.url.startsWith('blob:')","if(!s.url.startsWith('data:')&&!s.url.startsWith('blob:')")
        src=src.replace('Androidで開いて使える、HaruomiOSのホーム画面です。端末の標準ホームやロックは変更しません。','HaruomiOS のブラウザ用プレビューです。端末アプリの起動や Android の設定は APK 版で使えます。')
    if name=='shell':
        src='const packedImages='+json.dumps(img)+';\n'+src
        src=src.replace("return (a>1.22?", "return packedImages[(a>1.22?").replace(":'square')+'.webp';",":'square')+'.webp'];")
        src=src.replace("['wifi','radio','インターネット',state.wifi?'Wi-Fi 接続中':'Android 設定',state.wifi]", "['about','dot','HaruomiOS','プレビュー',true]")
        src=src.replace("['bt','bt','Bluetooth','Android 設定',false]", "['screen','bright','全画面','ブラウザ',!!document.fullscreenElement]")
        src=src.replace("case 'back':goBack()", """case 'screen':if(document.fullscreenElement)document.exitFullscreen();else if(document.documentElement.requestFullscreen)document.documentElement.requestFullscreen().catch(()=>toast('全画面にできません'));else toast('このブラウザは全画面表示に未対応です');closeShade();break;
  case 'back':goBack()""")
        src=src.replace("data-do=\"sound\" aria-label=\"Android音量\"", "data-do=\"muteMusic\" aria-label=\"ミュート\"")
        src=src.replace("case 'auto':prefs", """case 'muteMusic':audio.muted=!audio.muted;btn.innerHTML=ico(audio.muted?'mute':'sound');break;
  case 'auto':prefs""")
        src=src.replace("data-do=\"exit\" aria-label=\"Androidへ戻る\">${ico('exit')}", "data-do=\"home\" aria-label=\"ホーム\">${ico('home')}")
    assert '</script>' not in src
    hashes.append("'sha256-"+b64encode(hashlib.sha256(src.encode()).digest()).decode()+"'")
    html=html.replace('<script src="'+name+'.js"></script>','<script>'+src+'</script>')
html=html.replace("script-src 'self'","script-src "+' '.join(hashes)).replace("connect-src 'self'","connect-src 'none'")
(repo/'build').mkdir(exist_ok=True)
(repo/'build'/'HaruomiOS-demo.html').write_text(html,encoding='utf-8')
