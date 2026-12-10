#!/usr/bin/env python3
"""Extract the actual pure Kotlin classifier and exercise it offline."""
from pathlib import Path
import tempfile
import subprocess

source = Path(".github/native-overlay/ScalpOverlayService.kt").read_text()
start = source.index("  private fun classifyChartBalance599(")
end = source.index("  private fun observeDemoChartBalance599(", start)
classifier = source[start:end]
observer_end = source.index("  // Experimental chart-only bridge.", end)
observer = source[end:observer_end]
assert 'chartResultFirst599 != sample' in observer
assert 'val sample = label + ":" + current' in observer
assert '.putBoolean("attempted", false)' not in observer
assert '.putInt("savedDemoStep598"' not in observer
assert 'NU ESTE DOVADĂ ÎNCHIDERE' in observer
assert 'historyPageVisible433 || fxRotationNavigating || realAccountSafetyStop517' in observer
main = '''
fun main() {
    val amounts = listOf(109L,228L,475L,992L,2070L,4320L,9016L,18816L,39268L,81950L)
    val start = 200000L
    var checks = 0
    fun verify(expected: String, initial: Long, stake: Long, current: Long,
               age: Long = 305000L, debit: Boolean = true) {
        check(classifyChartBalance599(initial, stake, current, age, debit) == expected)
        checks++
    }
    for (stake in amounts) {
        verify("INDICIU WIN", start, stake, start + stake*92/100)
        verify("INDICIU WIN", start, stake, start + (stake*92+99)/100)
        verify("INDICIU LOSS", start, stake, start - stake)
        verify("INDICIU EGALITATE", start, stake, start)
        verify("SOLD MODIFICAT / NECLAR", start, stake, start + 50000)
        verify("NECONFIRMAT", start, stake, start - stake, 299999)
        verify("NECONFIRMAT", start, stake, start - stake, debit=false)
        verify("NECONFIRMAT", start, stake, start - stake, 360001)
        verify("NECONFIRMAT", stake-1, stake, 0)
    }
    verify("NECONFIRMAT",start,0,start)
    verify("NECONFIRMAT",start,81951,start)
    println("PASS: " + checks + " synthetic balance cases; no settlement or order execution")
}
'''
with tempfile.TemporaryDirectory() as d:
    p = Path(d)
    (p / "Check.kt").write_text(classifier + main)
    subprocess.run(["kotlinc",str(p/"Check.kt"),"-include-runtime","-d",str(p/"Check.jar")],check=True)
    subprocess.run(["java","-jar",str(p/"Check.jar")],check=True)
