"""Klickt die installierte Release-APK im Emulator durch und legt Bilder in bilder/ ab."""
import os, re, subprocess, sys, time
import ha_test
import xml.etree.ElementTree as ET

def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True, check=True).stdout

def nodes():
    for _ in range(8):
        adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
        try:
            return list(ET.fromstring(adb("exec-out", "cat", "/sdcard/u.xml")).iter("node"))
        except (ET.ParseError, subprocess.CalledProcessError):
            time.sleep(1)
    sys.exit("Keine Oberfläche lesbar")

def texts():
    return [n.get("text") or n.get("content-desc") for n in nodes() if n.get("text") or n.get("content-desc")]

def find(t, part=False):
    for n in nodes():
        for v in (n.get("text"), n.get("content-desc")):
            if v and (v == t or part and t in v):
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                return (x1 + x2) // 2, (y1 + y2) // 2

def tap(t, part=False, scroll=True):
    for _ in range(12):
        p = find(t, part)
        if p:
            adb("shell", "input", "tap", str(p[0]), str(p[1])); time.sleep(1.5); return
        if not scroll: break
        adb("shell", "input", "swipe", "500", "1500", "500", "900", "400"); time.sleep(1)
    shot("fehler"); sys.exit(f"Nicht gefunden: {t}\n{texts()}")

def expect(t, scroll=False):
    for _ in range(6 if scroll else 1):
        if find(t, True): return
        if scroll: adb("shell", "input", "swipe", "500", "1500", "500", "1000", "400"); time.sleep(1)
    shot("fehler"); sys.exit(f"Erwartet: {t}\n{texts()}")

def shot(name):
    open(f"bilder/{name}.png", "wb").write(adb("exec-out", "screencap", "-p"))

os.makedirs("bilder", exist_ok=True)
adb("install", "-r", "LumenEat.apk")
adb("logcat", "-c")
adb("shell", "am", "start", "-W", "-n", "ch.lumen.eat/.MainActivity"); time.sleep(4)
expect("Lumen Eat"); expect("Montag"); shot("1-plan")
tap("Neuer Plan"); expect("Rückgängig")
tap(" Min.", True, False); time.sleep(1); expect("So geht es"); shot("2-rezept")
adb("shell", "input", "keyevent", "BACK"); time.sleep(1)
tap("Einkauf", scroll=False); expect("Einkaufsliste"); tap("gebraucht", True); expect("1 von"); shot("3-einkauf")
tap("Einstellen", scroll=False); shot("4-einstellen")
tap("Keto"); expect("Hauptgerichte", True); shot("5-keto")
tap("Schwein"); shot("6-ausschluss")
tap("Menüplan", scroll=False); expect("g KH"); shot("7-ketoplan")
def top():
    for _ in range(9): adb("shell", "input", "swipe", "500", "800", "500", "2000", "120")
    time.sleep(1)

def wait(what, test, secs=30):
    for _ in range(secs):
        if test(): return
        time.sleep(1)
    shot("fehler"); sys.exit(f"Abgleich: {what}\n{ha_test.items()}\n{texts()}")

# --- Home Assistant: verbinden und in beide Richtungen abgleichen
token = open("ha_token").read()
ha_test.service("add_item", item="Milch")
tap("Einstellen", scroll=False); tap("Adresse"); adb("shell", "input", "text", "10.0.2.2:8123")
adb("shell", "input", "keyevent", "BACK"); time.sleep(1)
tap("Token"); adb("shell", "input", "text", "falsch"); adb("shell", "input", "keyevent", "BACK"); time.sleep(1)
tap("Verbinden"); time.sleep(2); expect("lehnt den Token ab"); shot("7a-falscher-token")
tap("•", True); adb("shell", "input", "keyevent", "MOVE_END")
for _ in range(6): adb("shell", "input", "keyevent", "DEL")
adb("shell", "input", "text", token); adb("shell", "input", "keyevent", "BACK"); time.sleep(1)
tap("Verbinden"); wait("Liste gefüllt", lambda: len(ha_test.items()) > 10); time.sleep(4)
expect("Abgeglichen"); shot("7b-verbunden")
top(); tap("Einkauf", scroll=False)
count = lambda: next((int(t.split(" von ")[0]) for t in texts() if " im Wagen" in t), -1)
ticked = count()
first = next(i for i in ha_test.items() if i["summary"] != "Milch" and i["status"] == "needs_action")
ha_test.service("update_item", item=first["uid"], status="completed")
wait("Häkchen aus HA", lambda: count() == ticked + 1); shot("7c-liste")
names = [i["summary"] for i in ha_test.items() if i["status"] == "needs_action" and i["summary"] != "Milch"]
name = next(n for n in names if find(n.split(",")[0]))
tap(name.split(",")[0]); wait("Häkchen aus der App", lambda: any(i["summary"] == name and i["status"] == "completed" for i in ha_test.items()))
expect("Auch auf der Liste", True); tap("Milch"); wait("fremder Eintrag", lambda: any(i["summary"] == "Milch" and i["status"] == "completed" for i in ha_test.items()))
before = ha_test.items()
top(); tap("Menüplan", scroll=False); tap("Neuer Plan")
wait("neuer Plan", lambda: {i["summary"] for i in ha_test.items()} != {i["summary"] for i in before}); time.sleep(5)
after = [i["summary"] for i in ha_test.items()]
if len(after) != len(set(after)) or after.count("Milch") != 1: sys.exit(f"Doppelte oder fehlende Einträge: {after}")

adb("shell", "am", "force-stop", "ch.lumen.eat")
adb("shell", "am", "start", "-W", "-n", "ch.lumen.eat/.MainActivity"); time.sleep(5)
expect("Keto"); expect("Home Assistant")
if sorted(after) != sorted(i["summary"] for i in ha_test.items()): sys.exit("Neustart verändert die Liste")
tap("Einstellen", scroll=False); tap("Hell"); tap("Bernstein"); shot("8a-aussehen"); top(); tap("Menüplan", scroll=False); shot("8-hell")
adb("shell", "input", "keyevent", "HOME"); time.sleep(1)
adb("shell", "input", "swipe", "500", "1900", "500", "500", "200"); time.sleep(2); shot("9-symbol")
if b"FATAL EXCEPTION" in adb("logcat", "-d", "-s", "AndroidRuntime:E"):
    sys.exit(adb("logcat", "-d", "-s", "AndroidRuntime:E").decode())
print("Alles in Ordnung")
