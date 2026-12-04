import {readFileSync,writeFileSync} from 'node:fs';
import {replayChannel} from './replay.mjs';
if(process.argv.length!==4) throw Error('Usage: node run.mjs input.json report.json');
const result=replayChannel(JSON.parse(readFileSync(process.argv[2],'utf8')));
writeFileSync(process.argv[3],JSON.stringify(result,null,2)+'\n');
console.table(result.stats);
