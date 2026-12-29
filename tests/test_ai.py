#!/usr/bin/env python3
"""Tests for Dusk AI's engine. No network, no desktop: python3 tests/test_ai.py
The connection test talks to a small local stand-in for the API and is skipped without the anthropic package."""
import http.server, importlib.util, json, os, stat, sys, tempfile, threading, time, unittest
from unittest import mock

T = tempfile.TemporaryDirectory(); os.environ.update(XDG_DATA_HOME=T.name, HOME=T.name, DUSK_SETTINGS=T.name + "/none.json")
for k in list(os.environ):
    if k.startswith("ANTHROPIC_"): del os.environ[k]
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "../config/hypr/scripts"))
import ai_core as core

def text(t): return [{"type": "text", "text": t}]
def call(name, i="t1", **v): return {"type": "tool_use", "id": i, "name": name, "input": v}

class Script:
    """A backend that plays back prepared answers."""
    def __init__(self, *turns): self.turns = list(turns)
    def stream(self, chat, model, effort, emit):
        content, why = self.turns.pop(0)
        if isinstance(content, Exception): raise content
        for b in content:
            emit("block", b["type"])
            if b["type"] == "text": emit("text", b["text"])
        return content, why
    def explain(self, e): return f"explained {e}"

class Base(unittest.TestCase):
    def run_turn(self, *turns, desktop=True, on=None):
        chat = core.Chat(); chat.ask("hi"); seen = []; end = threading.Event()
        def emit(t, kind, v):
            seen.append((kind, v)); on and on(t, kind, v)
            if kind in ("done", "error", "stopped"): end.set()
        t = core.Turn(chat, "m", "low", desktop, emit, Script(*turns)).start(); self.assertTrue(end.wait(5)); return chat, seen, t
    def valid(self, chat):
        """Every tool call is answered, in the very next message."""
        for i, m in enumerate(chat.messages):
            ids = [b["id"] for b in m["content"] if b["type"] == "tool_use"]
            if ids: self.assertEqual(ids, [b["tool_use_id"] for b in chat.messages[i + 1]["content"]])

class Turns(Base):
    def test_plain_answer_is_saved_privately(self):
        chat, seen, _ = self.run_turn((text("hello"), "end_turn")); self.assertEqual(seen[-1][0], "done")
        self.assertEqual(core.Chat.load_all()[0].messages[-1]["content"], text("hello")); self.assertEqual(stat.S_IMODE(os.stat(chat.path).st_mode), 0o600)
    def test_tool_round(self):
        with mock.patch.object(core, "hypr", return_value=[]): chat, seen, _ = self.run_turn(([call("list_windows")], "tool_use"), (text("none open"), "end_turn"))
        self.valid(chat); self.assertEqual(chat.messages[2]["content"][0]["content"], "[]"); self.assertEqual(len(chat.messages), 4)
    def test_bad_input_and_unknown_tool_reach_the_model_as_errors(self):
        chat, _, _ = self.run_turn(([call("set_volume", "a", percent="loud"), call("rm", "b"), call("set_volume", "c", percent=900)], "tool_use"), (text("ok"), "end_turn"))
        self.valid(chat); self.assertTrue(all(b["is_error"] for b in chat.messages[2]["content"]))
    def test_desktop_access_off(self):
        chat, _, _ = self.run_turn(([call("desktop_status")], "tool_use"), (text("ok"), "end_turn"), desktop=False); self.assertIn("turned desktop access off", chat.messages[2]["content"][0]["content"])
    def test_links_open_only_after_a_yes(self):
        for yes in (True, False):
            with mock.patch.object(core, "_run", return_value="") as run:
                chat, _, _ = self.run_turn(([call("open_url", url="https://example.org")], "tool_use"), (text("ok"), "end_turn"), on=lambda t, k, v: k == "approve" and threading.Timer(.05, t.decide, (yes,)).start())
                self.assertEqual(run.called, yes); self.assertEqual(bool(chat.messages[2]["content"][0].get("is_error")), not yes)
    def test_only_web_links(self):
        for u in ("file:///etc/passwd", "javascript:alert(1)", "https://"):
            with self.assertRaises(core.ToolError): core.run_tool("open_url", {"url": u})
    def test_stop_while_waiting_for_a_yes(self):
        chat, seen, _ = self.run_turn(([call("open_url", url="https://example.org")], "tool_use"), on=lambda t, k, v: k == "approve" and threading.Timer(.05, t.stop).start())
        time.sleep(.1); self.assertEqual(seen[-1][0], "stopped"); self.valid(chat); self.assertEqual(len(chat.messages), 3)
    def test_stop_keeps_partial_text(self):
        chat = core.Chat(); chat.ask("hi"); t = core.Turn(chat, "m", "low", True, lambda *_: None); t.emit("text", "half an "); t.stop(); t.stop()
        self.assertEqual(chat.messages[-1]["content"], text("half an")); self.assertEqual(len(chat.messages), 2)
        with self.assertRaises(core.Stopped): t.emit("text", "late")
    def test_refusal_and_failure_leave_the_question_open(self):
        for turn in ((text("par"), "refusal"), (RuntimeError("x"), None)):
            chat, seen, _ = self.run_turn(turn); self.assertEqual(seen[-1][0], "error"); self.assertEqual(len(chat.messages), 1)
    def test_cut_off_call_is_never_run(self):
        with mock.patch.object(core, "run_tool") as run: chat, seen, _ = self.run_turn((text("so") + [call("set_volume")], "max_tokens"))
        self.assertFalse(run.called); self.assertEqual(chat.messages[-1]["content"], text("so")); self.assertEqual(seen[-1][0], "error")
    def test_fallback_blocks(self):
        a, b = {"type": "thinking", "thinking": "", "signature": "1"}, {"type": "fallback"}
        self.assertEqual(core.echo([a, *text("x"), call("media"), b, a, *text("y")]), [*text("x"), b, a, *text("y")])

class MarkdownTest(unittest.TestCase):
    def test_blocks(self):
        got = core.blocks("# T #\none\ntwo\n\n- a\n  more\n  1. b\n\n> q\n> r\n\n---\n|x|y|\n|-|-|\n|1|2|\n```py\na | b\n# no\n```")
        self.assertEqual(got, [("h", (1, "T")), ("p", "one\ntwo"), ("item", (0, "\u2022", "a more")), ("item", (1, "1.", "b")), ("quote", "q\nr"), ("hr", None), ("table", [["x", "y"], ["1", "2"]]), ("code", ("py", "a | b\n# no"))])
    def test_every_prefix_parses(self):
        s = core.Demo.TEXT
        for i in range(len(s)): core.blocks(s[:i])
    def test_inline(self):
        self.assertEqual(core.inline("a<b> **c** *d* 2*3*4"), "a&lt;b&gt; <b>c</b> <i>d</i> 2*3*4")
        self.assertIn('<a href="https://x.org/?a=1&amp;b=2">l</a>', core.inline("[l](https://x.org/?a=1&b=2)")); self.assertNotIn("<a", core.inline("[l](javascript:x)")); self.assertIn("**x**", core.inline("`**x**`"))

@unittest.skipUnless(importlib.util.find_spec("anthropic"), "needs the anthropic package")
class Connection(Base):
    def test_streaming_with_tools(self):
        got = []
        def sse(blocks, why):
            ev = [{"type": "message_start", "message": {"id": "m", "type": "message", "role": "assistant", "model": "claude-opus-5-6", "content": [], "stop_reason": None, "stop_sequence": None, "usage": {"input_tokens": 1, "output_tokens": 1}}}]
            for i, (start, deltas) in enumerate(blocks): ev += [{"type": "content_block_start", "index": i, "content_block": start}, *({"type": "content_block_delta", "index": i, "delta": d} for d in deltas), {"type": "content_block_stop", "index": i}]
            ev += [{"type": "message_delta", "delta": {"stop_reason": why, "stop_sequence": None}, "usage": {"output_tokens": 5}}, {"type": "message_stop"}]
            return "".join(f"event: {e['type']}\ndata: {json.dumps(e)}\n\n" for e in ev).encode()
        answers = [sse([({"type": "thinking", "thinking": "", "signature": ""}, [{"type": "thinking_delta", "thinking": "hm"}, {"type": "signature_delta", "signature": "sig"}]),
                        ({"type": "tool_use", "id": "tu", "name": "media", "input": {}}, [{"type": "input_json_delta", "partial_json": '{"action": '}, {"type": "input_json_delta", "partial_json": '"next"}'}])], "tool_use"),
                   sse([({"type": "text", "text": ""}, [{"type": "text_delta", "text": "Skip"}, {"type": "text_delta", "text": "ped."}])], "end_turn")]
        class H(http.server.BaseHTTPRequestHandler):
            def do_POST(self):
                got.append((dict(self.headers), json.loads(self.rfile.read(int(self.headers["Content-Length"]))))); self.send_response(200); self.send_header("Content-Type", "text/event-stream"); self.end_headers(); self.wfile.write(answers.pop(0))
            def log_message(self, *a): pass
        srv = http.server.ThreadingHTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
        env = {"ANTHROPIC_API_KEY": "test", "ANTHROPIC_BASE_URL": f"http://127.0.0.1:{srv.server_port}", "NO_PROXY": "127.0.0.1", "no_proxy": "127.0.0.1"}
        chat = core.Chat(); chat.ask("next song"); seen = []; end = threading.Event()
        with mock.patch.dict(os.environ, env), mock.patch.object(core, "_run", return_value="") as run:
            core.Turn(chat, "claude-opus-5-6", "medium", True, lambda t, k, v: (seen.append((k, v)), k in ("done", "error") and end.set())).start(); self.assertTrue(end.wait(10))
        srv.shutdown(); srv.server_close(); self.assertEqual(seen[-1], ("done", None)); run.assert_called_once_with("playerctl", "next"); self.valid(chat)
        self.assertEqual(chat.messages[1]["content"][0], {"type": "thinking", "thinking": "hm", "signature": "sig"}); self.assertEqual(chat.messages[-1]["content"][0]["text"], "Skipped.")
        first, second = got[0][1], got[1][1]; self.assertEqual(second["messages"][:len(first["messages"])], first["messages"]); self.assertEqual((first["system"], first["tools"]), (second["system"], second["tools"]))
        self.assertEqual((first["fallbacks"], first["output_config"], first["stream"]), ("default", {"effort": "medium"}, True)); self.assertIn("server-side-fallback-2026-07-01", got[0][0].get("anthropic-beta", ""))
    def test_no_sign_in_is_explained(self):
        chat = core.Chat(); chat.ask("x"); out = []; end = threading.Event(); core.Turn(chat, "claude-opus-5-6", "low", True, lambda t, k, v: (out.append(v), end.set())).start(); self.assertTrue(end.wait(10)); self.assertIn("ant auth login", out[-1])

if __name__ == "__main__": unittest.main()
