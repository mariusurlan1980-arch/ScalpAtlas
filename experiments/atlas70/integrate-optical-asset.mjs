// Experimental asset assembly only. Does not publish or build an APK.
import { readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { Script } from "node:vm";
const atlasPath=fileURLToPath(new URL("./atlas70.mjs",import.meta.url));
export function integrateOpticalAtlas70(html, atlasSource=readFileSync(atlasPath,"utf8")) {
  const once=(source,anchor,replacement)=>{
    if(source.split(anchor).length!==2)throw Error("Unexpected engine anchor: "+anchor.slice(0,100));
    return source.replace(anchor,()=>replacement);
  };
  if(html.includes("ATLAS70_OPTICAL_EXPERIMENT"))throw Error("Already integrated");
  const classic=atlasSource.replace(/^export (?=(?:const|function) )/gm,"");
  if(/^\s*(?:import|export)\s/m.test(classic)||/<\/script/i.test(classic))throw Error("Unsupported atlas source");
  let out=once(html,"function readOpticalChannelPass568(p,w,h,anchorX,thinHistory,smallBounds583=null){",
    "// ATLAS70_OPTICAL_EXPERIMENT\n"+classic+"\nfunction readOpticalChannelPass568(p,w,h,anchorX,thinHistory,smallBounds583=null){");
  const anchor='const stairField574={...(stair574?{staircase:stair574}:{}),...(colors578?{twoCandle578:colors578}:{})};';
  out=once(out,anchor,anchor+`
  // Diagnostic only: strict optical bars; never supplies direction or order permission.
  if(!thinHistory){
    try { stairField574.atlas70Optical=observeOpticalShapes(bars); }
    catch(_) { stairField574.atlas70Optical={mode:"OPTICAL_OBSERVATION_ONLY",quoteVerified:false,reason:"geometry_error",shapes:[]}; }
  }`);
  const rescue='return thin.status==="WATCH"?{...thin,...(strict.staircase?{staircase:strict.staircase,...(strict.twoCandle578?{twoCandle578:strict.twoCandle578}:{})}:{})}:strict;';
  out=once(out,rescue,rescue.replace('{...thin,','{...thin,...(strict.atlas70Optical?{atlas70Optical:strict.atlas70Optical}:{}),'));
  const scripts=[...out.matchAll(/<script>([\s\S]*?)<\/script>/g)];
  if(scripts.length!==1)throw Error("Expected one classic analyzer script");
  new Script(scripts[0][1]); // syntax check; no DOM execution
  return out;
}
if(process.argv[1]===fileURLToPath(import.meta.url)){
  const [input,output]=process.argv.slice(2);
  if(!input||!output||input===output)throw Error("Use distinct input and output HTML files");
  writeFileSync(output,integrateOpticalAtlas70(readFileSync(input,"utf8")));
}
