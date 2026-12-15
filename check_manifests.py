import os, glob
import xml.etree.ElementTree as ET
root = "/workspace"
bad = 0
for path in sorted(glob.glob(os.path.join(root, "**", "AndroidManifest.xml"), recursive=True)):
    try:
        ET.parse(path)
        print("OK: " + path)
    except Exception as e:
        print("FAIL: " + path + " -> " + str(e))
        bad += 1
print("TOTAL BAD:", bad)
