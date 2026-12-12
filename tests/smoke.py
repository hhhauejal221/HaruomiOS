"""Run with Playwright + Chromium. Exercises the HTML/JS bundled in the APK."""
import os, pathlib, functools, http.server, threading
from playwright.sync_api import sync_playwright
root=pathlib.Path(__file__).resolve().parent.parent/'web'
class Quiet(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*args):pass
http=http.server.ThreadingHTTPServer(('127.0.0.1',0),functools.partial(Quiet,directory=str(root)))
threading.Thread(target=http.serve_forever,daemon=True).start()
with sync_playwright() as p:
    b=p.chromium.launch(executable_path=os.getenv('CHROME_PATH'),args=['--disable-gpu','--autoplay-policy=no-user-gesture-required'])
    page=b.new_page(viewport={'width':1100,'height':690},is_mobile=True,has_touch=True,locale='ja-JP',timezone_id='Asia/Tokyo')
    errors=[]
    page.on('pageerror',lambda e:errors.append(e.stack))
    page.on('console',lambda m:errors.append(m.text) if m.type=='error' else None)
    page.set_default_timeout(3300)
    page.goto(f'http://127.0.0.1:{http.server_port}/index.html')
    page.wait_for_selector('#time svg')
    ev=page.evaluate
    tap=lambda s:page.locator(s).first.tap()
    do=lambda s:tap('#window [data-do="'+s+'"]')
    home=lambda:(do("home"),wait_for("!active"))
    launch=lambda k:tap('#home [data-open="'+k+'"]')
    val=lambda q:page.locator(q).first.inner_text()
    def wait_for(expr):
        for i in range(60):
            if ev(expr):return
            page.wait_for_timeout(100)
        raise AssertionError((expr,errors,ev("document.querySelector('#toast').textContent")))
    def report(name):
        if errors:raise AssertionError(errors)
        print('OK',name,flush=True)
    for w,h in [(1280,800),(800,1280),(412,915),(320,575),(812,375),(600,600),(1024,640)]:
        page.set_viewport_size({'width':w,'height':h});page.wait_for_timeout(190)
        assert ev('document.body.scrollWidth===innerWidth')
        for sel in ['#widgets','#shortcuts','#dock']:
            bb=page.locator(sel).bounding_box()
            assert bb['x']>=0 and bb['y']>=0 and bb['x']+bb['width']<=w+1 and bb['y']+bb['height']<=h+1,(w,h,sel,bb)
        assert ev('document.querySelector("#dock canvas").width>100')
    report('responsive home, refraction')
    launch('calc')
    for seq,result in [('19+3=','22'),('AC,7,÷,0,=','エラー'),('0.1+0.2=','0.3'),('AC,2,×,8,=','16')]:
        for ch in seq.split(',') if ',' in seq else seq:do('key/'+ch)
        assert val('#display')==result,val('#display')
    home();report('calculator')
    launch('notes');do('newNote');txt='テストノート\n<svg onload="alert(0)">'
    page.fill('#editor',txt);do('finishNote');home();page.reload();page.wait_for_selector('#time svg')
    launch('notes');tap('.note');assert page.input_value('#editor')==txt
    do('delNote');tap('[data-do="cancel"]');do('delNote');tap('[data-do="removeNote"]');assert page.locator('.note').count()==0;home()
    launch('cal');page.fill('#event','練習');do('month/1');do('today');assert page.input_value('#event')=='練習';home()
    launch('todo');page.fill('#task','読む');do('addTask');do('toggleTask/0');assert page.locator('.taskText.done').count()==1;home();report('memo, escaping, persistence, calendar, task')
    launch('clock');do('minutes/1');do('runClock');home();page.wait_for_timeout(1100);assert page.is_visible('#live')
    tap('#live');do('resetClock');do('clockmode/stop');do('runClock');page.wait_for_timeout(1150);do('runClock');assert ev('swBase>=1000');home()
    report('timer and stopwatch')
    launch('dot');tap('#pixelPad');assert ev('dots.some(Boolean)');do('saveDots');wait_for('pictures.length===1');home()
    launch('gallery');tap('.photos button');do('usePhoto');assert ev('prefs.wall===4');page.reload();wait_for('custom.length>4')
    launch('gallery');tap('.photos button');do('delPhoto');tap('[data-do="removePhoto"]');wait_for('!pictures.length')
    page.set_input_files('#photos',str(root/'wide.webp'));wait_for('pictures.length===1');home()
    report('dot editor, gallery, wallpaper and upload')
    launch('settings');do('icons/1');do('pref/square');do('wall/2');assert ev('prefs.wall===2 && prefs.square && prefs.icons===1')
    launch('drawer');page.fill('#appfilter','メモ');assert page.locator('#result .short').count()==1;tap('#result .short');do('back');assert ev("active==='drawer'");home()
    tap('#system');tap('#shade [data-do="glassIcons"]');tap('#shade [data-do="sleep"]');tap('#standby');assert ev('!active')
    report('customization, search, panel and standby')
    tap('#player [data-do="play"]');wait_for('!audio.paused && audio.currentTime>0')
    tap('#player [data-do="next"]');wait_for('song===1 && !audio.paused');launch('music');do('play');assert ev('audio.paused')
    page.set_input_files('#sounds',str(root/'orbit.mp3'));wait_for('song===2&&!audio.paused');do('play');home()
    report('both included audio loops and local music')
    client = page.context.new_cdp_session(page)
    def finger(kind,x=0,y=0):
        client.send('Input.dispatchTouchEvent',{'type':kind,'touchPoints':([{'x':x,'y':y}] if kind!='touchEnd' else [])})
    def swipe(y,dy):
        finger('touchStart',450,y);finger('touchMove',450,y+dy*.4);page.wait_for_timeout(70)
        finger('touchMove',450,y+dy);page.wait_for_timeout(90);finger('touchEnd');page.wait_for_timeout(460)
    def tap(s):
        r=page.locator(s).first.bounding_box()
        finger('touchStart',r['x']+r['width']/2,r['y']+r['height']/2);page.wait_for_timeout(70);finger('touchEnd');page.wait_for_timeout(200)
    swipe(330,-115);assert ev("active==='drawer'");home()
    swipe(230,120);assert page.is_visible('#scrim');tap('#shade [data-do="fold"]');wait_for('document.getElementById("scrim").hidden')
    r=page.locator('#shortcuts .short').first.bounding_box()
    finger('touchStart',r['x']+r['width']/2,r['y']+10);page.wait_for_timeout(580);finger('touchEnd');page.wait_for_timeout(740)
    assert ev('pickerSlot===0');tap('#result [data-open="notes"]')
    assert ev("prefs.slots[0]==='notes' && prefs.slots[4]==='clock'");report('real touch gestures, pin and swap')
    page.set_viewport_size({'width':375,'height':720})
    for key in ['music','cal','clock','settings','gallery','drawer','notes','calc','dot','web','todo','history','about']:
        ev("show('"+key+"')");page.wait_for_timeout(75)
        assert ev("!!document.querySelector('main section') && document.querySelector('main').scrollWidth<=innerWidth+1"),key
    report('phone layout for every built-in page')
    b.close()
http.shutdown()
