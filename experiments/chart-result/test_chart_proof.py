#!/usr/bin/env python3
from pathlib import Path
import tempfile, subprocess
source = Path(".github/native-overlay/ScalpOverlayService.kt").read_text()
a=source.index("  private fun classifyChartBalance599(")
b=source.index("  private fun observeDemoChartBalance599(",a)
c=source.index("  private fun chartResultProof600(")
d=source.index("  private fun recordChartResult600(",c)
main = '''
fun main() {
  val zero = listOf("0 open positions")
  val win = listOf("WIN +1.00")
  val loss = listOf("LOSS -1.09")
  check(chartResultProof600(zero,win,200000,109,200100,305000,true)=="WIN")
  check(chartResultProof600(zero,loss,200000,109,199891,305000,true)=="LOSS")
  check(chartResultProof600(emptyList(),loss,200000,109,199891,305000,true)==null)
  check(chartResultProof600(zero,loss,200000,109,199891,299999,true)==null)
  check(chartResultProof600(zero,loss,200000,109,199891,305000,false)==null)
  check(chartResultProof600(zero,loss,200000,109,200100,305000,true)==null)
  check(chartResultProof600(zero,listOf("LOSS +1.00"),200000,109,200100,305000,true)==null)
  check(chartResultProof600(zero,win+loss,200000,109,200100,305000,true)==null)
  check(chartResultProof600(listOf("1 open positions"),win,200000,109,200100,305000,true)==null)
  check(chartResultProof600(zero,listOf("WIN +1.01"),200000,109,200100,305000,true)==null)
  println("PASS: 10 synthetic chart proof cases; actual broker text format not verified")
}
'''
with tempfile.TemporaryDirectory() as tmp:
    p=Path(tmp)
    (p/"Check.kt").write_text(source[a:b]+source[c:d]+main)
    subprocess.run(["kotlinc",str(p/"Check.kt"),"-include-runtime","-d",str(p/"Check.jar")],check=True)
    subprocess.run(["java","-jar",str(p/"Check.jar")],check=True)
