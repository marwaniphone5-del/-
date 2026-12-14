"""Exercise firestore.rules on a disposable loopback emulator, using synthetic identities."""
import base64
import http.client
import json
import time
import unittest

PROJECT = "demo-taseerah"
BASE = f"/v1/projects/{PROJECT}/databases/(default)/documents/priceLists"
ITEM = "/owner"
GRANT = ITEM + "/readers/seller"
SALES = {"sales": {"mapValue": {"fields": {}}}, "updated": {"integerValue": "1"}}
ACTIVE = {"active": {"booleanValue": True}}


def encode(value):
    return base64.urlsafe_b64encode(json.dumps(value).encode()).rstrip(b"=").decode()


def emulator_identity(uid):
    # Fake, unsigned ID tokens are understood only by the local Firebase emulator.
    now = int(time.time())
    claims = {"sub": uid, "user_id": uid, "iat": now, "exp": now + 600,
              "aud": PROJECT, "iss": f"https://securetoken.google.com/{PROJECT}",
              "firebase": {"sign_in_provider": "anonymous", "identities": {}}}
    return "Bearer " + encode({"alg": "none", "typ": "JWT"}) + "." + encode(claims) + "."


class SalesAccess(unittest.TestCase):
    def check(self, status, uid, method="GET", path=ITEM, fields=None):
        headers = {"Content-Type": "application/json"}
        if uid:
            headers["Authorization"] = emulator_identity(uid)
        body = None if fields is None else json.dumps({"fields": fields})
        client = http.client.HTTPConnection("127.0.0.1", 8389, timeout=20)
        try:
            client.request(method, BASE + path, body, headers)
            reply = client.getresponse()
            self.assertEqual(status, reply.status, (uid, method, path, reply.read()))
        finally:
            client.close()

    def setUp(self):
        self.check(200, "owner", "PATCH", ITEM, SALES)

    def test_grant_and_revocation(self):
        self.check(403, None)
        self.check(403, "seller")
        self.check(403, "seller", "PATCH", GRANT, ACTIVE)
        self.check(200, "owner", "PATCH", GRANT, ACTIVE)
        self.check(200, "seller")
        self.check(403, "other")
        self.check(403, "seller", "GET", GRANT)
        self.check(403, "seller", "GET", "")
        self.check(403, "seller", "PATCH", ITEM, SALES)
        self.check(403, "seller", "DELETE")
        self.check(200, "owner", "PATCH", GRANT, {"active": {"booleanValue": False}})
        self.check(403, "seller")
        self.check(200, "owner", "DELETE", GRANT)
        self.check(403, "seller")

    def test_document_boundaries(self):
        self.check(200, "owner")
        self.check(403, "owner", "PATCH", ITEM, {**SALES, "cost": {"integerValue": "5"}})
        self.check(403, "owner", "PATCH", GRANT, {"active": {"stringValue": "true"}})
        self.check(403, "owner", "PATCH", GRANT, {**ACTIVE, **SALES})
        self.check(403, "owner", "PATCH", "/other", SALES)


if __name__ == "__main__":
    unittest.main()
