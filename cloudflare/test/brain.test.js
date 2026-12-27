import test from "node:test";
import assert from "node:assert/strict";
import { analyzeIntent, buildPlan, localReply } from "../src/brain.js";

test("local brain recognizes Bengali and English greetings without a provider", () => {
  assert.equal(analyzeIntent("হ্যালো").goal, "greeting");
  assert.match(localReply("hello"), /আছি|বলো/);
});

test("planner routes supported Android app launches", () => {
  const plan = buildPlan("ক্রোম খোলো");
  assert.equal(plan.analysis.goal, "open_app");
  assert.equal(plan.steps[0].target, "com.android.chrome");
});

test("planner creates a reminder task without claiming it was scheduled", () => {
  const plan = buildPlan("আগামীকাল রিমাইন্ডার দাও");
  assert.equal(plan.analysis.goal, "automation");
  assert.equal(plan.steps[0].action, "create_reminder");
  assert.match(localReply("রিমাইন্ডার দাও"), /সময়|রিমাইন্ডার/);
});

test("planner recognizes coding requests and describes repository-tool requirement", () => {
  assert.equal(analyzeIntent("আমার কোড ঠিক করো").agent, "developer");
  assert.match(localReply("কোড লিখে দাও"), /Repository|ডেভেলপমেন্ট/);
});

test("image requests are classified before generic file requests", () => {
  assert.equal(analyzeIntent("একটি ছবি তৈরি করো").goal, "image_generation");
  assert.match(localReply("ছবি তৈরি করো"), /ছবি তৈরির/);
});
