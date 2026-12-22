const fs=require('fs'),assert=require('assert/strict')
for(let id of ['a','h','o','save','clearAll','demo'])global[id]={click(){this.onclick()}}
let blob
global.document={createElement:()=>({click(){}})}
URL.createObjectURL=b=>{blob=b;return 'blob:mock'}
eval(fs.readFileSync('Count.html','utf8').split('<script>')[1].split('</script>')[0])
async function test(){
console.log(process.version,h.textContent)
assert.equal(h.textContent,'账面 110 件　实盘 108 件　需复盘 2 款')
save.click()
let s=await blob.text()
console.log(s)
assert.equal(s,'原行,商品,账面,实盘,差异\r\n1,矿泉水,36,32,-4\r\n2,冷萃茶,21,23,2')
clearAll.click()
assert(save.disabled)
function fill(v){a.value=v;a.oninput()}
for(let v of ['茶,1,','茶,1,2\n茶,2,2','水,-1,0','=A,1,2','水,1.1,1','水,1,10000000']){
 fill(v);assert(h.textContent.includes('有误')&&save.disabled)}
fill('茶\t0\t0');assert.equal(o.textContent,'全部一致')
s=Array.from({length:3000},(_,i)=>'水'+i+',0,1').join('\n')
fill(s);assert(h.textContent.includes('复盘 3000 款'))
fill(s+'\n茶,2,1');assert(save.disabled)
demo.click();assert(!save.disabled)
console.log('PASS simulated DOM, CSV blob, clear, invalid x6, tabs, zero, 3000/3001, demo')
}
test()
