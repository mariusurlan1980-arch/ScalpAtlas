// Optional research asset assembly for the DEMO observation test workflow.
// The added field is diagnostic-only; the existing analyzer output is preserved.
import {readFileSync,writeFileSync} from "node:fs";
import {fileURLToPath} from "node:url";
export function integrateFibObservation(html, fibSource) {
 const once=(s,a,b)=>{if(s.split(a).length!==2)throw Error("unexpected anchor: "+a.slice(0,100));return s.replace(a,()=>b);};
 if(html.includes("FIB_OPTICAL_EXPERIMENT"))throw Error("Already integrated");
 if(!html.includes("ATLAS70_OPTICAL_EXPERIMENT"))throw Error("ATLAS70 asset required");
 const classic=fibSource.split("export function testFibOptical")[0].replace(/^export function /gm,"function ");
 if(/^\s*(?:import|export)\s/m.test(classic)||/<\/script/i.test(classic))throw Error("Unexpected module syntax");
 let out=once(html,"function readOpticalChannelPass568(p,w,h,anchorX,thinHistory,smallBounds583=null){","// FIB_OPTICAL_EXPERIMENT\n"+classic+"\nfunction readOpticalChannelPass568(p,w,h,anchorX,thinHistory,smallBounds583=null){");
 const anchor="if(!thinHistory){\n    try { stairField574.atlas70Optical=observeOpticalShapes(bars); }";
 out=once(out,anchor,`if(!thinHistory){
    try { stairField574.fibOptical=observeFibOptical(bars,stair574); }
    catch(_) { stairField574.fibOptical={mode:"FIB_OPTICAL_OBSERVATION_ONLY",quoteVerified:false,reason:"OPTICAL_ERROR",match:false}; }
    try { stairField574.atlas70Optical=observeOpticalShapes(bars); }`);
 const rescue="return thin.status===\"WATCH\"?{...thin,...(strict.atlas70Optical?";
 out=once(out,rescue,"return thin.status===\"WATCH\"?{...thin,...(strict.fibOptical?{fibOptical:strict.fibOptical}:{}),...(strict.atlas70Optical?");
 const scripts=[...out.matchAll(/<script>([\s\S]*?)<\/script>/g)];
 if(scripts.length!==1)throw Error("Expected one classic analyzer script");
 new Function(scripts[0][1]);
 return out;
}
export function assembleFibResearchAsset(html){
 return integrateFibObservation(html,readFileSync(new URL("./fib-optical.mjs",import.meta.url),"utf8"));
}

if(process.argv[1]===fileURLToPath(import.meta.url)){
 const [input,output]=process.argv.slice(2);
 if(!input||!output||input===output)throw Error("Distinct input and output required");
 writeFileSync(output,assembleFibResearchAsset(readFileSync(input,"utf8")));
}
