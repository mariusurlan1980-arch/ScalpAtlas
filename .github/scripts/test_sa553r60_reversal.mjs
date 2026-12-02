import fs from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const src=fs.readFileSync('scalp-atlas-new/shockNativeEngine.ts','utf8');
const script=src.match(/<script>([\s\S]*?)<\/script>/)[1].replace("send({type:'READY'});","window.probe={findCandle:findCandle, reversal:reversalTwoCandle553};");
const window={};
vm.runInNewContext(script,{window,document:{getElementById(){return {getContext(){return {};}}}},Math,Number});
const {findCandle,reversal}=window.probe;
const w=520,h=420;
const rgb={BUY:[39,209,120],SELL:[224,55,64]};
function frame(dirs,liveHeight=13,skip=false){
  const pixels=new Uint8ClampedArray(w*h*4);
  dirs.forEach((dir,i)=>{
    if(!dir)return;
    const left=335+i*18+(skip&&i===2?18:0),top=150+i*8;
    const height=i===2?liveHeight:32;
    for(let y=top;y<top+height;y++)for(let x=left;x<left+9;x++){
      const j=(y*w+x)*4;pixels.set([...rgb[dir],255],j);
    }
  });
  return findCandle(pixels,w,h);
}
function check(dirs,expected,body=13,tf='M5',skip=false){
  const c=frame(dirs,body,skip);
  assert.ok(c,'synthetic chart not recognized');
  assert.equal(reversal(c,tf),expected,JSON.stringify(dirs));
}
check(['SELL','BUY','BUY'],'BUY');
check(['BUY','SELL','SELL'],'SELL');
check(['BUY','BUY','BUY'],'NONE');
check(['SELL','SELL','SELL'],'NONE');
check(['SELL','BUY','SELL'],'NONE');
check(['SELL','BUY','BUY'],'NONE',36);
check(['SELL','BUY','BUY'],'NONE',13,'M1');
check(['SELL','BUY','BUY'],'NONE',13,'M5',true);
check([null,'BUY','BUY'],'NONE');
console.log('PASS: 9 synthetic reversal and rejection cases, actual pixel finder');
