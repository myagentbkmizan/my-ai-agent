import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

test("health reports missing provider capabilities explicitly", async () => {
  const response = await worker.fetch(new Request("https://worker.test/health"), {});
  const body = await response.json();
  assert.equal(response.status, 200);
  assert.equal(body.geminiConfigured, false);
  assert.equal(body.imageConfigured, false);
  assert.equal(body.searchConfigured, false);
});

test("chat does not pretend deterministic fallback is real AI", async () => {
  const request = new Request("https://worker.test/chat", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ message: "একটি সাধারণ প্রশ্ন" })
  });
  const response = await worker.fetch(request, {});
  const body = await response.json();
  assert.equal(response.status, 503);
  assert.equal(body.aiConfigured, false);
  assert.match(body.error, /GEMINI_API_KEY/);
});

test("web search explains missing Brave configuration", async () => {
  const request = new Request("https://worker.test/search", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ query: "বাংলাদেশ" })
  });
  const response = await worker.fetch(request, {});
  assert.equal(response.status, 503);
  assert.match((await response.json()).error, /BRAVE_SEARCH_API_KEY/);
});

test("image generation explains missing image provider configuration", async () => {
  const request = new Request("https://worker.test/image", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ prompt: "একটি প্রাকৃতিক দৃশ্য" })
  });
  const response = await worker.fetch(request, {});
  assert.equal(response.status, 503);
  assert.match((await response.json()).error, /GEMINI_API_KEY/);
});


test("Gemini image route returns generated image bytes", async (t) => {
  const originalFetch = globalThis.fetch;
  t.after(() => { globalThis.fetch = originalFetch; });
  globalThis.fetch = async (url, options) => {
    assert.match(String(url), /gemini-3\.1-flash-image:generateContent/);
    const request = JSON.parse(options.body);
    assert.deepEqual(request.generationConfig.responseModalities, ["IMAGE"]);
    return new Response(JSON.stringify({
      candidates: [{ content: { parts: [{ inlineData: { mimeType: "image/png", data: "aGVsbG8=" } }] } }]
    }), { status: 200, headers: { "Content-Type": "application/json" } });
  };
  const request = new Request("https://worker.test/image", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ prompt: "একটি পাহাড়ি দৃশ্য", aspectRatio: "16:9" })
  });
  const response = await worker.fetch(request, { GEMINI_API_KEY: "test-key" });
  const body = await response.json();
  assert.equal(response.status, 200);
  assert.equal(body.provider, "gemini");
  assert.equal(body.mimeType, "image/png");
  assert.equal(body.image, "aGVsbG8=");
});


test("search endpoint rejects oversized JSON before provider access", async () => {
  const request = new Request("https://worker.test/search", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ query: "x".repeat(40_000) })
  });
  const response = await worker.fetch(request, { BRAVE_SEARCH_API_KEY: "test-key" });
  assert.equal(response.status, 413);
});

test("image endpoint rejects oversized JSON before provider access", async () => {
  const request = new Request("https://worker.test/image", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ prompt: "x".repeat(20_000) })
  });
  const response = await worker.fetch(request, { GEMINI_API_KEY: "test-key" });
  assert.equal(response.status, 413);
});


test("capabilities do not overstate Worker-only Android or local-memory powers", async () => {
  const response = await worker.fetch(new Request("https://worker.test/capabilities"), {});
  const body = await response.json();
  assert.equal(response.status, 200);
  assert.equal(body.capabilities.chat, false);
  assert.equal(body.capabilities.repositoryEditing, false);
  assert.equal(body.capabilities.androidAppLaunch, false);
  assert.equal(body.capabilities.universalAndroidControl, false);
  assert.equal(body.capabilities.localPersonalMemory, false);
  assert.equal(body.capabilities.explicitPreferenceCapture, false);
});

test("capabilities reflect configured provider features without claiming device control", async () => {
  const response = await worker.fetch(new Request("https://worker.test/capabilities"), {
    GEMINI_API_KEY: "gemini-test",
    OPENAI_API_KEY: "openai-test",
    BRAVE_SEARCH_API_KEY: "brave-test"
  });
  const body = await response.json();
  assert.equal(body.capabilities.chat, true);
  assert.equal(body.capabilities.multiProvider, true);
  assert.equal(body.capabilities.fileTextAnalysis, true);
  assert.equal(body.capabilities.webSearch, true);
  assert.equal(body.capabilities.repositoryEditing, false);
  assert.equal(body.capabilities.androidAppLaunch, false);
  assert.equal(body.capabilities.localPersonalMemory, false);
});
