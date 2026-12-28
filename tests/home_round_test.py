"""Fastest, two homes. A JVM, no Android or network."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as out:
    subprocess.run(["javac", "-encoding", "UTF-8", "-sourcepath", "android/app/src/main/java",
                    "-d", out, "tests/HomeRoundTest.java"], cwd=root, check=True)
    subprocess.run(["java", "-cp", out, "sa.urtv.screensaver.HomeRoundTest"], cwd=root, check=True)
