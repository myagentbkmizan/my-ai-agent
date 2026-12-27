import test from "node:test";
import assert from "node:assert/strict";
import { readJsonBody } from "../src/request.js";

test("reads a bounded UTF-8 JSON request", async () => {
  const request = new Request("https://worker.test/chat", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ message: "আসসালামু আলাইকুম" })
  });
  const result = await readJsonBody(request, 1024);
  assert.equal(result.ok, true);
  assert.equal(result.value.message, "আসসালামু আলাইকুম");
});

test("rejects request bodies larger than the byte limit", async () => {
  const request = new Request("https://worker.test/chat", {
    method: "POST",
    body: JSON.stringify({ message: "x".repeat(1000) })
  });
  const result = await readJsonBody(request, 100);
  assert.equal(result.ok, false);
  assert.equal(result.status, 413);
});

test("rejects a declared oversized content length before reading", async () => {
  const request = new Request("https://worker.test/chat", {
    method: "POST",
    headers: { "Content-Length": "5000" },
    body: "{}"
  });
  const result = await readJsonBody(request, 100);
  assert.equal(result.status, 413);
});

test("rejects malformed JSON and invalid size policies", async () => {
  const malformed = new Request("https://worker.test/chat", { method: "POST", body: "{" });
  assert.equal((await readJsonBody(malformed, 100)).status, 400);
  const valid = new Request("https://worker.test/chat", { method: "POST", body: "{}" });
  assert.equal((await readJsonBody(valid, 0)).status, 500);
});
