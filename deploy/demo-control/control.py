"""Stops and starts a few named containers on this host, so a demo can show a service going down.

It answers only on the compose network, to the engine, which asks for a password first. It acts
only on the containers listed in CONTROLLED, found by their compose service name:

    CONTROLLED="services-b:pay,ship,confirm,charge;shop:payment,orders"

    GET  /containers               every listed container, whether it runs, and what it hosts
    POST /containers/<name>/stop   stops it, as a crash would
    POST /containers/<name>/start  starts it again
"""
import http.client
import json
import os
import socket
import urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


def listed(text):
    containers = {}
    for entry in filter(None, (part.strip() for part in text.split(";"))):
        name, _, hosts = entry.partition(":")
        containers[name.strip()] = [h.strip() for h in hosts.split(",") if h.strip()]
    return containers


CONTROLLED = listed(os.environ.get("CONTROLLED", ""))


class DockerSocket(http.client.HTTPConnection):
    def __init__(self):
        super().__init__("docker", timeout=30)

    def connect(self):
        self.sock = socket.socket(socket.AF_UNIX, socket.SOCK_STREAM)
        self.sock.settimeout(30)
        self.sock.connect("/var/run/docker.sock")


def docker(method, path):
    connection = DockerSocket()
    try:
        connection.request(method, path)
        response = connection.getresponse()
        body = response.read()
        return response.status, json.loads(body) if body.strip() else None
    finally:
        connection.close()


def find(name):
    """The container of this compose service, from any compose project on the host."""
    filters = urllib.parse.quote(json.dumps({"label": [f"com.docker.compose.service={name}"]}))
    status, found = docker("GET", f"/containers/json?all=1&filters={filters}")
    return found[0] if status == 200 and found else None


def describe(name):
    container = find(name)
    return {"name": name, "hosts": CONTROLLED[name], "found": container is not None,
            "running": container is not None and container["State"] == "running"}


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path == "/containers":
            return self.answer(200, [describe(name) for name in CONTROLLED])
        self.answer(404, {"error": "not found"})

    def do_POST(self):
        parts = self.path.strip("/").split("/")
        if len(parts) != 3 or parts[0] != "containers" or parts[2] not in ("stop", "start"):
            return self.answer(404, {"error": "not found"})
        name, action = parts[1], parts[2]
        if name not in CONTROLLED:
            return self.answer(404, {"error": f"{name} is not one of the containers a demo may stop"})
        container = find(name)
        if container is None:
            return self.answer(404, {"error": f"no container runs {name} on this host"})
        # A short grace period, as a crash would give: the process gets little time to finish.
        path = f"/containers/{container['Id']}/{action}" + ("?t=2" if action == "stop" else "")
        status, body = docker("POST", path)
        if status not in (204, 304):
            return self.answer(502, {"error": f"docker answered {status}", "detail": body})
        self.answer(200, describe(name))

    def answer(self, status, body):
        data = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, fmt, *args):
        print("demo-control:", fmt % args, flush=True)


if __name__ == "__main__":
    print("demo-control: may stop", ", ".join(CONTROLLED) or "nothing", flush=True)
    ThreadingHTTPServer(("", 8080), Handler).serve_forever()
