"""Packs screenshots, animation frames and results into one HTML page."""
import base64, html, pathlib, re

root = pathlib.Path("report")
root.mkdir(exist_ok=True)


def img(path, width):
    data = base64.b64encode(path.read_bytes()).decode()
    return f'<figure><img width="{width}" src="data:image/png;base64,{data}"><figcaption>{path.stem}</figcaption></figure>'


def text(name):
    path = root / name
    return path.read_text(errors="replace") if path.exists() else "(missing)"


log = text("logcat.txt")
crashes = "\n".join(line for line in log.splitlines() if re.search(r"AndroidRuntime|GlanceAppWidget|FATAL", line))[-12000:]
page = f"""<!doctype html><meta charset="utf-8"><title>Device report</title>
<style>body{{font:14px sans-serif;margin:16px}}figure{{display:inline-block;margin:6px;vertical-align:top}}pre{{white-space:pre-wrap}}</style>
<h1>Results</h1><pre>{html.escape(text("tests.txt")[-15000:])}</pre><h1>Log</h1><pre>{html.escape(crashes)}</pre>
<h1>Screens</h1>{''.join(img(p, 320) for p in sorted((root / 'shots').glob('*.png')))}
<h1>Finishing a task</h1>{''.join(img(p, 235) for p in sorted((root / 'frames').glob('*.png')))}"""
(root / "device-report.html").write_text(page)
