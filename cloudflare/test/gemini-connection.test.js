import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

test("health reports configured Gemini model identifiers", async () => {
  const response = await worker.fetch(new Request("https://worker.test/health"), {
    GEMINI_API_KEY: "test-key",
    GEMINI_MODEL: "gemini-3.8-flash",
    GEMINI_FALLBACK_MODEL: "gemini-3.8-flash"
  });
  const body = await response.json();
  assert.equal(response.status, 200);
  assert.equal(body.geminiConfigured, true);
  assert.equal(body.model, "gemini-3.8-flash");
  assert.equal(body.fallbackModel, "gemini-3.8-flash");
});

test("chat sends a real Gemini generateContent request and returns its response", async (t) => {
  const originalFetch = globalThis.fetch;
  t.after(() => { globalThis.fetch = originalFetch; });
  let calledUrl = "";
  let calledBody;
  let calledKey = "";
  globalThis.fetch = async (url, options) => {
    calledUrl = String(url);
    calledBody = JSON.parse(options.body);
    calledKey = options.headers["x-goog-api-key"];
    return new Response(JSON.stringify({
      candidates: [{ content: { parts: [{ text: "আসসালামু আলাইকুম। Gemini সংযোগ পরীক্ষা সফল।" }] } }]
    }), { status: 200, headers: { "Content-Type": "application/json" } });
  };
  const request = new Request("https://worker.test/chat", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ message: "বাংলায় সংযোগ পরীক্ষা করো", provider: "gemini" })
  });
  const response = await worker.fetch(request, {
    GEMINI_API_KEY: "unit-test-secret",
    GEMINI_MODEL: "gemini-3.8-flash",
    GEMINI_FALLBACK_MODEL: "gemini-3.8-flash"
  });
  const body = await response.json();
  assert.equal(response.status, 200);
  assert.match(calledUrl, /models\/gemini-3\.8-flash:generateContent$/);
  assert.equal(calledKey, "unit-test-secret");
  assert.equal(calledBody.contents.at(-1).parts[0].text, "বাংলায় সংযোগ পরীক্ষা করো");
  assert.equal(body.provider, undefined);
  assert.equal(body.model, "gemini-3.8-flash");
  assert.match(body.reply, /Gemini সংযোগ পরীক্ষা সফল/);
});

test("chat reports provider authentication failures without exposing the API key", async (t) => {
  const originalFetch = globalThis.fetch;
  t.after(() => { globalThis.fetch = originalFetch; });
  globalThis.fetch = async () => new Response(JSON.stringify({
    error: { message: "API key not valid. Please pass a valid API key." }
  }), { status: 403, headers: { "Content-Type": "application/json" } });
  const request = new Request("https://worker.test/chat", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ message: "পরীক্ষা", provider: "gemini" })
  });
  const response = await worker.fetch(request, {
    GEMINI_API_KEY: "do-not-leak-this",
    GEMINI_MODEL: "gemini-3.8-flash",
    GEMINI_FALLBACK_MODEL: "gemini-3.8-flash"
  });
  const body = await response.json();
  assert.equal(response.status, 502);
  assert.match(body.error, /API key is invalid/);
  assert.doesNotMatch(JSON.stringify(body), /do-not-leak-this/);
});
