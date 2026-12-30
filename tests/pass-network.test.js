/* Pass networks (audit-fixes-data #11, 4 Dec 2026): edges exist ONLY for an explicitly
   logged passer → receiver pair on a pass/linebreak event. No edge is ever inferred from
   which event came next, and an event without a receiver renders as a node without edges.
   match.js has no DOM at load time (renderMatch is never called here); localStorage is
   a stub, events are set directly. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const store = {};
const localStorageStub = {
  getItem: (k) => (k in store ? store[k] : null),
  setItem: (k, v) => { store[k] = String(v); },
};
const Match = new Function(
  "localStorage",
  fs.readFileSync(path.join(__dirname, "..", "js", "match.js"), "utf8") + "\nreturn Match;"
)(localStorageStub);

function ev(over) {
  return {
    type: "pass", x: 50, y: 32, t: 1000, team: "us", period: 1, minute: 10,
    player: null, receiver: null, ...over,
  };
}

test("edges count explicit passer-receiver pairs, top 3 per player", () => {
  Match.events = [
    ev({ player: "7", receiver: "10", minute: 5, x: 40 }),
    ev({ player: "7", receiver: "10", minute: 12, x: 45 }),
    ev({ player: "7", receiver: "10", minute: 20, x: 42 }),
    ev({ player: "7", receiver: "9", minute: 25, x: 44 }),
    ev({ type: "linebreak", player: "10", receiver: "7", minute: 30, x: 60 }),
    ev({ player: "9", receiver: "10", minute: 33, x: 55 }),
    ev({ player: "7", minute: 40 }),
    ev({ type: "shot", player: "7", receiver: "10", minute: 44 }),
    ev({ player: "7", receiver: "10", minute: 50, team: "them" }),
  ];
  const net = Match.passNetwork("us");
  assert.deepEqual(
    net.edges.map((e) => [e.from, e.to, e.count]),
    [["7", "10", 3], ["10", "7", 1], ["7", "9", 1], ["9", "10", 1]]
  );
  assert.deepEqual(net.top["7"], [{ to: "10", count: 3 }, { to: "9", count: 1 }]);
  assert.deepEqual(net.top["10"], [{ to: "7", count: 1 }]);
  assert.deepEqual(Object.keys(net.top).sort(), ["10", "7", "9"]);
  // The receiver-less pass and the shot add no edge; the opponent's pass is not ours.
  assert.equal(net.edges.length, 4);
  // Node 7 counts every pass/linebreak it is involved in, including the receiver-less one.
  assert.equal(net.nodes.find((n) => n.player === "7").count, 6);
});

test("no edge is inferred from sequence, and an empty receiver is no edge", () => {
  Match.events = [
    ev({ player: "7", minute: 5 }),
    ev({ player: "10", minute: 6 }),
    ev({ player: "7", receiver: "", minute: 7 }),
    ev({ player: "7", receiver: "   ", minute: 8 }),
  ];
  const net = Match.passNetwork("us");
  assert.deepEqual(net.edges, []);
  assert.deepEqual(net.top, {});
  assert.deepEqual(net.nodes.map((n) => n.player).sort(), ["10", "7"]);
});

test("old events without a receiver render as nodes without edges", () => {
  Match.events = [
    ev({ player: "7", minute: 5 }),
    ev({ player: "10", minute: 6 }),
    ev({ type: "linebreak", player: "7", minute: 7 }),
  ];
  const net = Match.passNetwork("us");
  assert.equal(net.nodes.length, 2);
  assert.deepEqual(net.edges, []);
});

test("a receiver who never passes is still a node, placed at the pass origin", () => {
  Match.events = [ev({ player: "7", receiver: "11", minute: 5, x: 70, y: 20 })];
  const net = Match.passNetwork("us");
  assert.deepEqual(net.nodes.map((n) => n.player).sort(), ["11", "7"]);
  const eleven = net.nodes.find((n) => n.player === "11");
  assert.equal(eleven.x, 70);
  assert.equal(eleven.y, 20);
  assert.deepEqual(net.edges, [{ from: "7", to: "11", count: 1 }]);
});

test("top connections are capped at three per player", () => {
  Match.events = [
    ev({ player: "7", receiver: "10", minute: 1 }),
    ev({ player: "7", receiver: "10", minute: 2 }),
    ev({ player: "7", receiver: "9", minute: 3 }),
    ev({ player: "7", receiver: "8", minute: 4 }),
    ev({ player: "7", receiver: "6", minute: 5 }),
    ev({ player: "7", receiver: "5", minute: 6 }),
  ];
  const net = Match.passNetwork("us");
  assert.equal(net.top["7"].length, 3);
  assert.deepEqual(net.top["7"][0], { to: "10", count: 2 });
});

test("node position is the average of the player's own pass locations", () => {
  Match.events = [
    ev({ player: "7", receiver: "10", minute: 1, x: 40, y: 20 }),
    ev({ player: "7", receiver: "10", minute: 2, x: 60, y: 40 }),
  ];
  const net = Match.passNetwork("us");
  const seven = net.nodes.find((n) => n.player === "7");
  assert.equal(seven.x, 50);
  assert.equal(seven.y, 30);
});

test("an empty log has an empty network", () => {
  Match.events = [];
  assert.deepEqual(Match.passNetwork("us"), { nodes: [], edges: [], top: {} });
  assert.deepEqual(Match.passNetwork("them"), { nodes: [], edges: [], top: {} });
});
