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
  assert.match((await response.json()).error, /OPENAI_API_KEY/);
});
