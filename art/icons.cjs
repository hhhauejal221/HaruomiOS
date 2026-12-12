const fs=require('fs'), path=require('path'),vm=require('vm'),sharp=require('sharp');
process.chdir(path.resolve(__dirname,'..'));
const {ico,glyphs}=vm.runInNewContext(fs.readFileSync('web/graphics.js','utf8')+';({ico,glyphs})');
fs.writeFileSync("native/assets/glyphs.json",JSON.stringify(glyphs));
(async()=>{
for(let k of ['clock','gallery','calc','notes','music','settings','dot','web','camera','drawer','todo','history','play','prev','next','pause','down','back','home','radio','bt','sleep','close','check','alarm','search','exit','plus','brightness','del','bright','sound','reset','forward','cross']){
 for(let mode of ['b','w']){
 const str=ico(k).replace('viewBox=', 'xmlns="http://www.w3.org/2000/svg" width="180" height="180" viewBox=').replaceAll('currentColor',mode==='b'?'#131313':'#fafaf9').replaceAll('var(--red)','#ff4037');
 if(!str.includes('<path')&&!str.includes('<circle'))continue;
 await sharp(Buffer.from(str)).png().toFile('native/assets/icons/'+k+'_'+mode+'.png');
 }
}
})();
