import test from "node:test";
import assert from "node:assert/strict";
import { sidebarSwipeTarget } from "./ui.js";

test("sidebar collapses on a horizontal left swipe and opens on a right swipe", () => {
  assert.equal(sidebarSwipeTarget(false, -80, 10), true);
  assert.equal(sidebarSwipeTarget(true, 80, 10), false);
});

test("sidebar ignores short, vertical, and redundant swipes", () => {
  assert.equal(sidebarSwipeTarget(false, -40, 0), null);
  assert.equal(sidebarSwipeTarget(false, -80, 60), null);
  assert.equal(sidebarSwipeTarget(false, 80, 0), null);
  assert.equal(sidebarSwipeTarget(true, -80, 0), null);
});
