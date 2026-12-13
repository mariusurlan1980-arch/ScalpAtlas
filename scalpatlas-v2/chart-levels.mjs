export class ChartLevels {
 constructor(){this.chart=null;this.support=null;this.resistance=null;}
 update(chart,signal){
  if(typeof chart!=='string'||!chart)throw Error('Chart identity required');
  if(chart!==this.chart){this.chart=chart;this.support=null;this.resistance=null;}
  if(Number.isFinite(signal?.support))this.support=signal.support;
  if(Number.isFinite(signal?.resistance))this.resistance=signal.resistance;
  return {chart:this.chart,support:this.support,resistance:this.resistance};
 }
}
