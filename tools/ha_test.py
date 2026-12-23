"""Richtet das Wegwerf-Home-Assistant der CI ein (nur für den Klicktest) und spricht dessen Liste an."""
import json, time, urllib.parse, urllib.request

BASE, LIST = "http://localhost:8123", "todo.shopping_list"

def call(path, data=None, token=None, form=False):
    body = None if data is None else (urllib.parse.urlencode(data) if form else json.dumps(data)).encode()
    h = {"Content-Type": "application/x-www-form-urlencoded" if form else "application/json"}
    if token: h["Authorization"] = f"Bearer {token}"
    with urllib.request.urlopen(urllib.request.Request(BASE + path, body, h), timeout=30) as r:
        return json.loads(r.read() or "null")

def service(name, answer=False, **data):
    q = "?return_response" if answer else ""
    return call(f"/api/services/todo/{name}{q}", {"entity_id": LIST, **data}, open("ha_token").read())

def items():
    r = service("get_items", True, status=["needs_action", "completed"])
    return r["service_response"][LIST]["items"]

if __name__ == "__main__":
    for _ in range(90):
        try: call("/api/onboarding"); break
        except OSError: time.sleep(2)
    client = BASE + "/"
    code = call("/api/onboarding/users", {"client_id": client, "name": "Test", "username": "test", "password": "nur-fuer-die-ci", "language": "de"})["auth_code"]
    token = call("/auth/token", {"grant_type": "authorization_code", "code": code, "client_id": client}, form=True)["access_token"]
    open("ha_token", "w").write(token)
    states = lambda: [s["entity_id"] for s in call("/api/states", token=token) if s["entity_id"].startswith("todo.")]
    if not states():
        flow = call("/api/config/config_entries/flow", {"handler": "shopping_list"}, token)
        if flow.get("type") == "form": print(call(f"/api/config/config_entries/flow/{flow['flow_id']}", {}, token).get("type"))
        time.sleep(3)
    print("Listen:", states(), items())
