#!/usr/bin/env python3
"""Compile the actual read-only balance parser from source; no broker interaction."""
from pathlib import Path
import tempfile
import subprocess

source = Path(".github/native-overlay/TouchTestService.kt").read_text()
a = source.index("    private fun parseDemoHeaderBalance553(")
b = source.index("    private fun checkOneDollarDemoTarget(", a)
parser = source[a:b]
main = '''
fun main() {
    val cases = listOf(
        "20" to 2000L, "20 USD" to 2000L, "20,00 USD" to 2000L,
        "0.00 USD" to 0L, "QT Demo USD 20" to 2000L,
        "1,420.40 USD" to 142040L, "1.420,40 USD" to 142040L,
        "1.999,87 USD" to 199987L, "1,999.87 USD" to 199987L,
        "1,09" to 109L, "1.09" to 109L, "20,5" to 2050L,
        "1.420" to null, "1,420" to null, "92%" to null,
        "QT Real USD 20" to null, "1.420,4" to null,
        "20 EUR" to null, "1.420,40 20" to null,
        "-20 USD" to null, "00:05:00" to null, "" to null
    )
    for ((value, expected) in cases) {
        check(parseObservedDemoHeaderBalance(value) == expected) { "Unexpected parse: " + value }
    }
    check(parseDemoHeaderBalance553("1.420,40 USD") == null)
    check(parseDemoHeaderBalance553("20 USD") == 2000L)
    println("PASS: " + (cases.size + 2) + " balance parser checks")
}
'''
with tempfile.TemporaryDirectory() as tmp:
    p = Path(tmp)
    (p / "Check.kt").write_text(parser + main)
    subprocess.run(["kotlinc", str(p / "Check.kt"), "-include-runtime", "-d", str(p / "Check.jar")], check=True)
    subprocess.run(["java", "-jar", str(p / "Check.jar")], check=True)
