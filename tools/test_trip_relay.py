import http.client
import json
import threading
import unittest
from unittest.mock import patch
import trip_relay as relay

DATA = {"days":7, "trips":1, "recentNewestFirst":[{"km":22,"checkEngineSeen":False}],
        "codeTripCounts":{"stored_P0123":1}}


class TestRelay(unittest.TestCase):
    def setUp(self):
        self.s = relay.server("test-only","12345678",0)
        worker = threading.Thread(target=self.s.serve_forever, args=(0.01,), daemon=True)
        worker.start()
        self.addCleanup(self.s.server_close)
        self.addCleanup(self.s.shutdown)

    def send(self, data, code="12345678"):
        conn = http.client.HTTPConnection(*self.s.server_address, timeout=2)
        try:
            conn.request("POST", "/analyse", body=json.dumps(data),
                         headers={"Authorization":"Bearer "+code,"Content-Type":"application/json"})
            resp = conn.getresponse()
            return resp.status, json.load(resp)["report"]
        finally:
            conn.close()

    @patch("trip_relay.urlopen")
    def test_report(self, upstream):
        response = {"status":"completed","output":[{"type":"message","content":[
            {"type":"output_text","text":"Sample report"}]}]}
        upstream.return_value.__enter__.return_value.read.return_value = json.dumps(response)
        self.assertEqual((200,"Sample report"), self.send(DATA))
        req = upstream.call_args.args[0]
        self.assertEqual(req.full_url,"https://api.openai.com/v1/responses")
        body = json.loads(req.data)
        self.assertFalse(body["store"])
        self.assertEqual(DATA, json.loads(body["input"]))

    @patch("trip_relay.urlopen")
    def test_rejects_without_upstream(self, upstream):
        self.assertEqual(401,self.send(DATA,"00000000")[0])
        for d in [dict(DATA,vin="personal"),dict(DATA,recentNewestFirst=[{"samples":[]}]),
                  dict(DATA,codeTripCounts={"invalid":1}),dict(DATA,days=9)]:
            self.assertEqual(400,self.send(d)[0])
        self.s.remaining = 0
        self.assertEqual(429,self.send(DATA)[0])
        upstream.assert_not_called()

    @patch("trip_relay.urlopen")
    def test_incomplete(self, upstream):
        upstream.return_value.__enter__.return_value.read.return_value = '{"status":"incomplete"}'
        self.assertEqual((502,""),self.send(DATA))

    @patch("trip_relay.urlopen")
    def test_api_failure_is_redacted(self, upstream):
        upstream.side_effect = relay.HTTPError("url",401,"private error",{},None)
        self.assertEqual((503,""),self.send(DATA))


if __name__ == "__main__":
    unittest.main()
