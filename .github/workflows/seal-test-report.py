"""Print a surefire summary (totals per module, failures, every skipped test with its reason)."""
import glob
import os
import re
import xml.etree.ElementTree as ET
from collections import defaultdict

IGNORE_RE = re.compile(r'@(?:org\.junit\.)?Ignore\s*(?:\(\s*(?:value\s*=\s*)?"([^"]*)"\s*\))?')


def source_reason(module, classname, method):
    """Find the @Ignore annotation (and its text) on the test method or class in source."""
    rel = classname.split("$")[0].replace(".", "/") + ".java"
    path = os.path.join(module, "src", "test", "java", rel)
    if not os.path.exists(path):
        return None
    with open(path, encoding="utf-8", errors="replace") as fh:
        text = fh.read()
    base = re.sub(r"\[.*\]$", "", method or "")
    # scan every same-named overload: the annotation may sit on any of them
    for m in re.finditer(r"\bvoid\s+" + re.escape(base) + r"\s*\(", text):
        window = text[max(0, m.start() - 400):m.start()].split("}")[-1]
        hit = IGNORE_RE.search(window)
        if hit:
            return "@Ignore" + (f': "{hit.group(1)}"' if hit.group(1) else " on the test method (no text)")
        if "assume" in text[m.end():m.end() + 2000].lower():
            return "JUnit Assume precondition in the test body not met in this environment"
    cls = re.search(r"((?:@[^\n]*\n)*)\s*public\s+(?:abstract\s+)?class\s", text)
    if cls and IGNORE_RE.search(cls.group(1)):
        hit = IGNORE_RE.search(cls.group(1))
        return "@Ignore on the class" + (f': "{hit.group(1)}"' if hit.group(1) else "")
    return None


totals = defaultdict(lambda: [0, 0, 0, 0])  # module -> tests, failures, errors, skipped
skipped = []
failed = []
for path in sorted(glob.glob("**/target/surefire-reports/TEST-*.xml", recursive=True)):
    module = path.split("/target/")[0]
    try:
        root = ET.parse(path).getroot()
    except ET.ParseError as exc:
        print(f"unparsable report {path}: {exc}")
        continue
    for case in root.iter("testcase"):
        name = f"{case.get('classname')}.{case.get('name')}"
        t = totals[module]
        t[0] += 1
        if case.find("skipped") is not None:
            t[3] += 1
            msg = case.find("skipped").get("message") or ""
            if not msg:
                msg = source_reason(module, case.get("classname") or "", case.get("name")) or \
                    "@Ignore / assumption without message in upstream source"
            elif msg.startswith("got:"):
                msg = "JUnit Assume precondition false for this parameterization (" + msg + ")"
            skipped.append((name, msg))
        elif case.find("failure") is not None:
            t[1] += 1
            failed.append(name)
        elif case.find("error") is not None:
            t[2] += 1
            failed.append(name)

print("=" * 72)
print("SEAL TEST REPORT")
grand = [0, 0, 0, 0]
for module, (n, f, e, s) in sorted(totals.items()):
    print(f"{module}: tests={n} passed={n - f - e - s} failures={f} errors={e} skipped={s}")
    grand = [a + b for a, b in zip(grand, (n, f, e, s))]
n, f, e, s = grand
print(f"TOTAL: tests={n} passed={n - f - e - s} failures={f} errors={e} skipped={s}")
for name in failed:
    print(f"FAILED: {name}")
for name, msg in skipped:
    print(f"SKIPPED: {name} -- reason: {msg.strip().splitlines()[0][:160]}")
print("=" * 72)
