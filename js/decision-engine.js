/* Decision Trainer engine (Nov 25 2026, Instinct). Pure logic, no DOM.
   Each scenario separates (a) SOURCES: claim ids from content/quality-review.json that are
   source-verified and back a concept used in the scenario, from (b) JUDGMENT: what the build adds
   as coaching judgment that no verified claim backs. The verdict on an option is judgment, not validated
   expert grading. Source claims support concepts (e.g. pressing triggers), not the verdicts themselves.
   Instinct checked claim summaries/locators in quality-review.json, not the book PDFs (not in the snapshot). */

const DECISION_KEY = "pitchcraft.decision.v1";
const DECISION_VERDICTS = { strong: "Strong fit", defensible: "Defensible", risky: "Risky here" };
/* Leitner-style gaps in days */
const DECISION_BOXES = [0, 1, 3, 7, 21];
const SAME_SITTING_MS = 30 * 60 * 1000;

const DECISION_SCENARIOS = [
  {
    id: "press-trigger", theme: "Pressing",
    family: "pressing-trigger", rung: 2, rungLabel: "Guided", hypothetical: true,
    validated: false, principle: "pressing-trigger",
    nextPractice: { "type": "drill", "id": "press", "label": "Pressing drill — back line with the ball against a small pressing group" },
    reasoningKeywords: { cue: ["side-on", "15m", "touchline", "screen the inside", "nearest support"], cost: ["bypass", "escape", "stretched", "one pass", "cut off"], change: ["if", "instead", "when", "unless", "switch"], opponent: ["keeper", "full-back", "midfielder", "play out", "switch play"] },
    depthPrompts: { counterfactual: "Same shape, but their nearest midfielder is 5m from the full-back instead of 15m — what single change flips your decision?", secondOrder: "Your curved press is beaten with one pass to the keeper — what does the opponent have in the next two minutes?" },
    depthKeywords: { counterfactual: ["would hold", "would wait", "drop off", "stay compact", "support arrives"], secondOrder: ["plays out", "switch play", "space behind", "free man", "settle"] },
    title: "Goal kick, back pass to the full-back",
    setup: "You press 4-4-2 vs their 4-3-3. Their keeper passes to the right full-back, who receives side-on with his back to the touchline. Their nearest midfielder is 15m away. Your striker is 6m from the full-back. Minute 20, 0-0.",
    question: "Does your striker press, and what does the team do?",
    sources: [
      { id: "l1-2-pressing-triggers", ref: "Seeger, Spielnahes Training, Sec. 1.5.5 (PDF p. 71)", backs: "A pass to a full-back or a bad touch can start the press, with a shared cue." },
      { id: "l1-2-pressing-definition", ref: "Seeger, Sec. 1.5.3-1.5.5 (PDF pp. 68-71)", backs: "Pressing is active defending to win the ball, done as a coordinated unit." },
      { id: "l3-9-lane-checklist", ref: "Seeger, Sec. 1.5.2 (PDF p. 68)", backs: "Tactical goals include closing lanes and reducing distances." },
    ],
    judgment: "That a curved run and cover shadow is the best version, and that a lone press is risky, is the build's coaching judgment. The sources back the trigger, the unit and lane closing.",
    review: { status: "authored-not-validated", reviewer: null, reviewedOn: null },
    players: [
      { t: "us", x: 80, y: 30, l: "9", ball: false, you: true }, { t: "us", x: 72, y: 20, l: "7" }, { t: "us", x: 72, y: 44, l: "11" }, { t: "us", x: 64, y: 32, l: "8" },
      { t: "them", x: 90, y: 32, l: "GK" }, { t: "them", x: 86, y: 52, l: "2", ball: true }, { t: "them", x: 86, y: 38, l: "5" }, { t: "them", x: 72, y: 56, l: "8" },
    ],
    arrows: [{ x1: 90, y1: 32, x2: 86, y2: 52, c: "#ffb03d" }],
    cues: [
      { id: "back", t: "Receiver is side-on, back to the touchline (limited view)", key: true, why: "A back-to-touchline receiver has fewer passing angles. This is a classic press trigger." },
      { id: "dist", t: "Nearest support is 15m away", key: true, why: "Isolation means a pressed full-back has few safe short options." },
      { id: "cover", t: "Your wide players can screen the inside pass", key: true, why: "Pressing only works if the pass back inside and the keeper return are blocked." },
      { id: "minute", t: "It is minute 20", key: false, why: "Not decisive. It matters for fatigue planning, not for this trigger." },
      { id: "kit", t: "Their full-back is wearing number 2", key: false, why: "Irrelevant to the decision." },
    ],
    options: [
      { id: "press-curve", t: "Striker presses on a curved run to cut the keeper pass, winger jumps to the full-back's inside, midfield squeezes", v: "strong", why: "Uses the trigger and the cover shadow: the full-back is pushed to the line, the return and inside passes are blocked.", cost: "Costs energy and needs the midfield to move together; a bad curve opens the keeper." },
      { id: "press-alone", t: "Striker presses the keeper alone while the rest of the team holds its mid-block shape", v: "risky", why: "A lone press gets bypassed with one pass, and the team behind is stretched.", cost: "Cheap in energy, but gives them an easy escape." },
      { id: "hold", t: "Hold the mid-block, keep the lines compact and let him play the pass without pressure", v: "defensible", why: "Safe if your team is tired or the plan is to bait and counter, but wastes a clear trigger.", cost: "They keep the ball and settle. You do not win it high." },
      { id: "man", t: "Everyone picks up an opponent and goes man-to-man up the pitch", v: "risky", why: "Full man orientation leaves space behind if one duel is lost.", cost: "High reward, high exposure of the back line." },
    ],
  },
  {
    id: "two-v-one", theme: "Final third",
    family: "overload-2v1", rung: 2, rungLabel: "Guided", hypothetical: true,
    validated: false, principle: "overload-2v1",
    nextPractice: { "type": "drill", "id": "overlap", "label": "Overlap on the wing — a 2v1 with the overlapping runner" },
    reasoningKeywords: { cue: ["retreating", "8m", "level", "recovering", "second defender"], cost: ["lose it", "intercept", "keeper", "recover", "waste"], change: ["if", "instead", "when", "commits", "engages"], opponent: ["defender", "keeper", "second defender", "recover"] },
    depthPrompts: { counterfactual: "Same break, but the second defender is 10m behind the play instead of 25m — what single change flips your decision?", secondOrder: "You pass across and your team-mate's first touch is heavy — what does the retreating defender give the opponent in the next two minutes?" },
    depthKeywords: { counterfactual: ["would shoot", "pass early", "hold it", "draw the keeper", "take him on"], secondOrder: ["gets back", "restores numbers", "counter-attack", "win it back", "delay"] },
    title: "2v1 break, defender retreating",
    setup: "You carry the ball down the right channel, 28m from goal. A team-mate is 8m to your left. One defender is 12m ahead, retreating. The keeper is set. Their second defender is 25m behind the play.",
    question: "What do you do with the ball?",
    sources: [
      { id: "l3-1-pass-minimum", ref: "Seeger, Sec. 1.1.1 (PDF p. 15)", backs: "Overload forms with numerical advantage exist as a training family; this one only backs the overload setting." },
    ],
    judgment: "Fixing the defender before passing, and the relative merits of each option, are the build's coaching judgment. No verified claim in the snapshot covers 2v1 finishing decisions.",
    review: { status: "authored-not-validated", reviewer: null, reviewedOn: null },
    players: [
      { t: "us", x: 62, y: 38, l: "10", ball: true, you: true }, { t: "us", x: 62, y: 28, l: "9" },
      { t: "them", x: 76, y: 33, l: "4" }, { t: "them", x: 97, y: 32, l: "GK" }, { t: "them", x: 48, y: 30, l: "6" },
    ],
    arrows: [],
    cues: [
      { id: "def", t: "The defender is retreating, not engaging yet", key: true, why: "A retreating defender can be committed by carrying at him before the pass." },
      { id: "dist", t: "Team-mate is 8m away and level", key: true, why: "A level runner makes the pass easier to play at the right moment and harder to block." },
      { id: "chaser", t: "Their second defender is recovering from behind", key: true, why: "Time pressure: delay gives the chaser time to get back." },
      { id: "kit", t: "Colour of the boots", key: false, why: "Irrelevant." },
    ],
    options: [
      { id: "carry-pass", t: "Carry at the defender to fix him, then pass across when he commits", v: "strong", why: "Fixing the defender makes the 2v1 a 2v0. The late pass should go to the team-mate's path, not feet.", cost: "Needs speed and a well-weighted pass. Too late and the chaser arrives." },
      { id: "early-pass", t: "Pass across straight away, before the defender has to commit to the ball carrier", v: "risky", why: "The defender is not committed, so he can cover the pass and the opportunity is lost.", cost: "Easy to read." },
      { id: "shoot", t: "Shoot from about 28m now, taking the space the defender gives", v: "defensible", why: "Acceptable if the defender takes away the pass and you have space, but low chance quality when a better option exists.", cost: "Likely to lose a good chance." },
      { id: "wait", t: "Slow down, shield the ball and wait for a teammate to arrive in support", v: "risky", why: "Delay lets the recovering defender and the second defender restore numbers.", cost: "Throws away the numerical edge." },
    ],
  },
  {
    id: "build-vs-press", theme: "Build-up",
    family: "build-up-vs-press", rung: 2, rungLabel: "Guided", hypothetical: true,
    validated: false, principle: "build-up-vs-press",
    nextPractice: { "type": "drill", "id": "buildup", "label": "Build-up against a pressing group — keeper, centre-backs and pivot" },
    reasoningKeywords: { cue: ["pressed", "aerial", "1-0", "minute 62", "space behind"], cost: ["lose", "turnover", "trapped", "isolated", "pressed"], change: ["if", "instead", "when", "lead", "score"], opponent: ["striker", "winger", "press", "second ball"] },
    depthPrompts: { counterfactual: "Same press, but you are 1-0 down instead of 1-0 up — what single change flips your decision?", secondOrder: "You play long and lose the second ball — what does the opponent have in the next two minutes?" },
    depthKeywords: { counterfactual: ["would play short", "would build", "take the risk", "chase the game", "need a goal"], secondOrder: ["second ball", "press again", "trapped", "turnover high", "shot at our goal"] },
    title: "Keeper has the ball against a high press",
    setup: "Your keeper has the ball. They press 4-4-2 with both strikers on your centre-backs and a winger on your full-back. Your pivot is marked by a midfielder. You are 1-0 up on minute 62. Your striker is good in the air.",
    question: "What does the keeper do?",
    sources: [
      { id: "l3-4-five-pass-press", ref: "Seeger, Sec. 1.5.4 (PDF pp. 69-70)", backs: "Seeger trains building from the own half against a press, requiring at least five passes before the midline." },
      { id: "l1-3-opening-passes", ref: "Seeger, Sec. 1.5.10 (PDF p. 76)", backs: "Build-up can be pre-set with a prescribed opening pass sequence." },
    ],
    judgment: "The sources favour training composed short build-up. Rating the long ball as the strongest option here comes from the 1-0 lead, a pressed back line and a target player, which is the build's judgment. A coach with a comfortable ball-playing back line may reasonably choose differently.",
    review: { status: "authored-not-validated", reviewer: null, reviewedOn: null },
    players: [
      { t: "us", x: 6, y: 32, l: "GK", ball: true, you: true }, { t: "us", x: 16, y: 22, l: "4" }, { t: "us", x: 16, y: 42, l: "5" }, { t: "us", x: 20, y: 8, l: "3" }, { t: "us", x: 20, y: 56, l: "2" }, { t: "us", x: 36, y: 32, l: "6" }, { t: "us", x: 62, y: 32, l: "9" },
      { t: "them", x: 24, y: 24, l: "9" }, { t: "them", x: 24, y: 40, l: "10" }, { t: "them", x: 28, y: 10, l: "7" }, { t: "them", x: 40, y: 32, l: "8" },
    ],
    arrows: [],
    cues: [
      { id: "press", t: "Both centre-backs and the full-back are pressed", key: true, why: "Short options are covered, so a short pass has a high turnover risk." },
      { id: "target", t: "Striker wins aerial duels", key: true, why: "A target to play long to, with players ready for second balls." },
      { id: "lead", t: "You lead 1-0 at minute 62", key: true, why: "Game state favours safety over risk close to your own goal." },
      { id: "space", t: "Space behind their pressing line", key: true, why: "Bypassing the press is possible with a pass over it." },
      { id: "kit", t: "Their strikers are wearing bright boots", key: false, why: "Irrelevant." },
    ],
    options: [
      { id: "long-target", t: "Play long to the striker, with 6 and wide players positioned for the second ball", v: "strong", why: "Bypasses the press, uses the target, and the game state rewards low-risk territory.", cost: "You give up the ball if the second ball is lost; needs organised support." },
      { id: "short-cb", t: "Play a short pass to the centre-back, who is already being pressed by a forward", v: "risky", why: "Both centre-backs are pressed. Losing it here gives a shot at your goal.", cost: "Looks brave but breaks the principle of not taking risk in your own box when leading." },
      { id: "chip-6", t: "Chip the ball over the first line into the 6 between the lines, with a defender close to him", v: "defensible", why: "Can break the press if the pivot gets free, but he is marked.", cost: "High turnover risk in a dangerous area." },
      { id: "drag", t: "Dribble out with the ball to pull the press forward, then pass into the space it leaves", v: "defensible", why: "Can create a free man if timed well. It requires a keeper comfortable with this, and a loss is very costly.", cost: "Very high consequence if it fails." },
    ],
  },
  {
    id: "counterpress", theme: "Transition",
    family: "counterpress-rest-defence", rung: 2, rungLabel: "Guided", hypothetical: true,
    validated: false, principle: "counterpress-rest-defence",
    nextPractice: { "type": "gamelab", "id": "ct-loss", "label": "Game Model stress test — you lose the ball in their half" },
    reasoningKeywords: { cue: ["two defenders", "three runners", "full-backs high", "close", "not facing"], cost: ["outnumbered", "3v2", "break", "exposed", "through ball"], change: ["if", "instead", "when", "recover", "drop"], opponent: ["runners", "ball carrier", "counter", "break"] },
    depthPrompts: { counterfactual: "Same turnover, but you have three defenders behind the ball instead of two — what single change flips your decision?", secondOrder: "Your counterpress is beaten with one pass — what does the 3v2 give the opponent in the next two minutes?" },
    depthKeywords: { counterfactual: ["would press all", "everyone sprints", "win it back", "hunt in numbers", "go man-to-man"], secondOrder: ["3v2", "through ball", "outnumbered", "shot", "break"] },
    title: "You lose the ball in midfield, rest defence is thin",
    setup: "Your 8 loses the ball in the centre circle in their half. Your full-backs are high. You have two defenders behind the ball. They have three players ready to run forward. Minute 55, 1-1.",
    question: "What does the nearest group do in the first 3 seconds?",
    sources: [
      { id: "l6-1-gegenpressing", ref: "Fußball-Taktik, Gegenpressing discussion (PDF p. 25)", backs: "Gegenpressing means pressing immediately after losing the ball to win it back before the opponent organises." },
      { id: "l1-four-phases", ref: "Tactical Periodization, Ch. 5 (PDF p. 122 ff.)", backs: "Transitions are a phase of the game that needs its own organisation." },
    ],
    judgment: "The 2-versus-3 rest-defence trade-off and which option is strongest are the build's judgment. No verified claim in the snapshot covers rest-defence numbers.",
    review: { status: "authored-not-validated", reviewer: null, reviewedOn: null },
    players: [
      { t: "us", x: 52, y: 32, l: "8", you: true }, { t: "us", x: 56, y: 24, l: "10" }, { t: "us", x: 42, y: 20, l: "4" }, { t: "us", x: 42, y: 44, l: "5" }, { t: "us", x: 58, y: 8, l: "3" }, { t: "us", x: 58, y: 56, l: "2" },
      { t: "them", x: 50, y: 32, l: "6", ball: true }, { t: "them", x: 46, y: 22, l: "7" }, { t: "them", x: 46, y: 42, l: "11" }, { t: "them", x: 40, y: 32, l: "9" },
    ],
    arrows: [],
    cues: [
      { id: "ball", t: "The ball carrier is close to your 8 and not yet facing forward", key: true, why: "Counterpress works best in the first seconds, while the receiver has no clear forward pass." },
      { id: "rest", t: "Only two defenders stay behind, against three runners", key: true, why: "Rest defence is outnumbered. If the press fails you face a 3v2." },
      { id: "fb", t: "Full-backs are high and far from the ball", key: true, why: "They cannot support the press or cover quickly." },
      { id: "kit", t: "The referee's position", key: false, why: "Irrelevant." },
    ],
    options: [
      { id: "cp-delay", t: "Nearest players press to force it back or wide, the two defenders drop to protect the middle, full-backs recover", v: "strong", why: "Counterpress limits the forward pass; the shape behind stays compact against a 3v2.", cost: "Needs fast decisions from the full-backs." },
      { id: "all-press", t: "Everyone sprints to press the ball, including the players furthest from it", v: "risky", why: "If beaten by one pass, the two defenders face a 3v2.", cost: "Highest reward, highest exposure." },
      { id: "drop", t: "Everyone drops straight back into the box at once and gives up the middle", v: "defensible", why: "Safe, but you concede the middle and the opponent can counter at speed.", cost: "Gives up the chance to win the ball back quickly." },
      { id: "foul", t: "Foul the ball carrier at once to stop the counter before it starts", v: "defensible", why: "Stops the counter, but costs a yellow card and gives a free kick in a good spot.", cost: "Card and field position." },
    ],
  },
  {
    id: "protect-lead", theme: "Game management",
    family: "protect-lead", rung: 2, rungLabel: "Guided", hypothetical: true,
    validated: false, principle: "protect-lead",
    nextPractice: { "type": "gamelab", "id": "lead-80", "label": "Game Model stress test — leading 1-0 in the 80th minute" },
    reasoningKeywords: { cue: ["tired", "ten minutes", "wing-backs", "aerial forward", "1-0"], cost: ["equaliser", "concede", "overrun", "tired", "exposed"], change: ["if", "instead", "when", "score", "equalise"], opponent: ["wing-backs", "tall forward", "push", "cross"] },
    depthPrompts: { counterfactual: "Same ten minutes, but the score is 1-1 instead of 1-0 up — what single change flips your decision?", secondOrder: "You drop into a back five and invite pressure — what does the opponent have in the next two minutes?" },
    depthKeywords: { counterfactual: ["would attack", "chase a winner", "fresh winger", "press high", "go for it"], secondOrder: ["crosses", "second balls", "territory", "sustained pressure", "box"] },
    title: "Minute 82, 1-0 up, they push their full-backs on",
    setup: "You lead 1-0. They move to a back three and push both wing-backs high, with a striker substituted for a tall forward. Your midfield is tired. You have a fresh winger and a fresh defender on the bench.",
    question: "What is your main change?",
    sources: [
      { id: "l6-14-preplanned-shifts", ref: "Fußball-Taktik, PDF pp. 80-81, 84", backs: "Teams scripted shape shifts during a match (for example 4-5-1, then 5-4-1 on the hour)." },
    ],
    judgment: "That a deeper back line plus a counter outlet is best here is the build's judgment. The source only backs that shape changes during the game are a legitimate, planned tool.",
    review: { status: "authored-not-validated", reviewer: null, reviewedOn: null },
    players: [
      { t: "us", x: 30, y: 12, l: "7" }, { t: "us", x: 30, y: 52, l: "11" }, { t: "us", x: 36, y: 32, l: "6", you: true }, { t: "us", x: 18, y: 22, l: "4" }, { t: "us", x: 18, y: 42, l: "5" },
      { t: "them", x: 48, y: 6, l: "WB" }, { t: "them", x: 48, y: 58, l: "WB" }, { t: "them", x: 38, y: 32, l: "9", ball: true },
    ],
    arrows: [],
    cues: [
      { id: "state", t: "You lead by one goal with ten minutes left", key: true, why: "Game state: protecting the lead and the box takes priority." },
      { id: "tired", t: "Your midfield is tired", key: true, why: "Fatigue reduces pressing quality and recovery runs." },
      { id: "space", t: "Their wing-backs have left space behind them", key: true, why: "Counter-attack space, if you win the ball with a runner." },
      { id: "aerial", t: "They added an aerial forward", key: true, why: "Crosses and long balls are likely, so box defending matters." },
      { id: "kit", t: "Their coach's jacket", key: false, why: "Irrelevant." },
    ],
    options: [
      { id: "def-wing", t: "Bring on the fresh defender for a wide player, drop into a 5-back or compact block, and keep the winger for the counter", v: "strong", why: "Matches their aerial threat and your tired midfield, while keeping an outlet for the space behind the wing-backs.", cost: "You invite pressure and risk conceding territory." },
      { id: "attack", t: "Bring on attackers in place of midfielders and keep pressing high", v: "risky", why: "Your midfield is tired and a high press with tired legs is easy to bypass.", cost: "A tired press creates gaps." },
      { id: "nothing", t: "Make no substitution and no change to shape, and play the same way", v: "risky", why: "Ignores the new threat and the fatigue.", cost: "Passive by default, not by decision." },
      { id: "bank", t: "Bring on the fresh winger as the only change, and keep the same shape and plan", v: "defensible", why: "Adds a counter threat and fresh legs but does not address the aerial threat.", cost: "Box is exposed to crosses." },
    ],
  },
  {
    id: "corner-def", theme: "Set-pieces",
    family: "set-piece-defence", rung: 2, rungLabel: "Guided", hypothetical: true,
    validated: false, principle: "set-piece-defence",
    nextPractice: { "type": "drill", "id": "boxshape", "label": "Box shape — defend compactly with ball-side shifts" },
    reasoningKeywords: { cue: ["1.74", "1.90", "aerial", "second balls", "man-to-man"], cost: ["header", "flick", "second ball", "outnumbered", "lose"], change: ["if", "instead", "when", "short", "delivery"], opponent: ["headers", "taker", "delivery", "flick-on"] },
    depthPrompts: { counterfactual: "Same corner, but their three headers are 1.74m like your tallest defender — what single change flips your decision?", secondOrder: "Your zonal block clears the first ball to the edge of the box — what does the opponent have in the next two minutes?" },
    depthKeywords: { counterfactual: ["would stay man-to-man", "man-to-man", "match up", "no mismatch", "track runners"], secondOrder: ["second ball", "edge of the box", "recycle", "another delivery", "shot from distance"] },
    title: "Defending a corner against a strong aerial team",
    setup: "Corner for them, from the right. They have three strong headers. You currently defend man-to-man. Your tallest defender is 1.74m, their three headers are 1.90m and above.",
    question: "What is the main adjustment?",
    sources: [
      { id: "l4-6-man-marking", ref: "101 Youth Football Coaching Sessions, session 92 (PDF p. 115)", backs: "Man marking is trained with dedicated opponents, coached both ways." },
      { id: "l2-3-zonal-history", ref: "Wilson, Inverting the Pyramid, p. 153", backs: "Zonal marking has a long history as an alternative to man marking." },
    ],
    judgment: "The claim that zonal beats man marking against taller attackers is the build's judgment, not a source finding. Many coaches use mixed systems.",
    review: { status: "authored-not-validated", reviewer: null, reviewedOn: null },
    players: [
      { t: "us", x: 92, y: 26, l: "4" }, { t: "us", x: 92, y: 38, l: "5" }, { t: "us", x: 85, y: 32, l: "6" }, { t: "us", x: 99, y: 29, l: "GK", you: true },
      { t: "them", x: 87, y: 24, l: "9" }, { t: "them", x: 88, y: 34, l: "5" }, { t: "them", x: 84, y: 40, l: "6" }, { t: "them", x: 99, y: 2, l: "7", ball: true },
    ],
    arrows: [],
    cues: [
      { id: "height", t: "They have an aerial advantage", key: true, why: "Man marking taller players leaves you losing duels, while zones keep you facing the ball." },
      { id: "second", t: "Second balls will fall outside the box", key: true, why: "You need players positioned for the clearance, not only inside the box." },
      { id: "gk", t: "Your keeper is known to dominate crosses", key: false, why: "Not stated in the setup. Do not assume facts that are not given." },
      { id: "marks", t: "Their headers cannot be matched one-to-one", key: true, why: "A mismatch should change how you mark, not simply who marks." },
    ],
    options: [
      { id: "zonal-core", t: "Zonal block on the six-yard line against the three headers, one man on each post, two stay outside the box for second balls", v: "strong", why: "Lets you attack the ball instead of being outmuscled, covers second balls.", cost: "A zone can be beaten by runners with momentum; needs organised starting positions." },
      { id: "all-man", t: "Everyone marks one opponent man-to-man, with no zonal cover anywhere", v: "risky", why: "Assigns your smaller defenders to the tallest attackers.", cost: "Likely to lose duels." },
      { id: "short", t: "Send a player to close down the corner taker and spoil the quality of the delivery", v: "defensible", why: "Disrupts the delivery, but leaves fewer in the box and can be played around.", cost: "Fewer players to defend the box." },
      { id: "line", t: "Everyone stands on the goal line and waits for the delivery", v: "risky", why: "Passive: you cannot attack the ball and headers get free runs.", cost: "Gives away free headers." },
    ],
  },
  {
    id: "fra-cro-2018-fk18", theme: "Set-pieces",
    family: "set-piece-defence", rung: 3, rungLabel: "Cold", hypothetical: false,
    validated: false, principle: "set-piece-defence",
    nextPractice: { "type": "drill", "id": "boxshape", "label": "Box shape — defend compactly with ball-side shifts" }, title: "Free kick against you, 18th minute — World Cup final",
    setup: "World Cup final, France v Croatia, 18th minute, 0-0. Croatia have conceded a free kick about 25m out, left of centre. Griezmann stands over it with his left foot. France send Giroud, Varane and Umtiti to attack the ball; Mandžukić marks the near post. You are Croatia, defending.",
    question: "How do you defend this free kick?",
    // Correction 5 Dec 2026: the source string recorded here earlier (CC-BY 4.0) was wrong.
    // StatsBomb Open Data has no CC licence; it is governed by the StatsBomb Public Data
    // User Agreement (github.com/hudl/open-data, verified 5 Dec 2026 from LICENSE.pdf).
    match: { competition: "FIFA World Cup 2018 · Final", home: "France", away: "Croatia", date: "2018-07-15", minute: 17, score: "0-0", statsbombMatchId: 8658, source: "StatsBomb Open Data (StatsBomb Public Data User Agreement — no CC licence), data/events/8658.json", clip: "fra-cro-2018-final" },
    actualOutcome: { text: "Griezmann's free kick to the near post; Mandžukić, attacking the first ball, headed past Subašić — France 1-0, 18'.", nextEvent: "Croatia kick-off, 19:15, Mandžukić to Brozović.", scoreAfter: "1-0" },
    sources: [
      { id: "l2-3-zonal-history", ref: "Wilson, Inverting the Pyramid, p. 153", backs: "Zonal marking has a long history as an alternative to man marking — the concept behind the zonal option here." },
      { id: "l4-6-man-marking", ref: "101 Youth Football Coaching Sessions, session 92 (PDF p. 115)", backs: "Man marking is trained with dedicated opponents — the concept behind the man-marking option here." },
    ],
    judgment: "Which defensive call is strongest here is the build's coaching judgment, not validated expert grading. The outcome — an own goal at the near post — is what happened, not proof that the near-post call was wrong: a keeper claiming the ball and a near-post attack can both be right designs, and the ball beat the defence.",
    review: { status: "authored-not-validated", reviewer: null, reviewedOn: null },
    players: [
      { t: "them", x: 78, y: 45, l: "7", ball: true }, { t: "them", x: 88, y: 30, l: "9" }, { t: "them", x: 85, y: 25, l: "4" }, { t: "them", x: 85, y: 40, l: "5" },
      { t: "us", x: 93, y: 31, l: "17", you: true }, { t: "us", x: 99, y: 32, l: "GK" }, { t: "us", x: 90, y: 28, l: "6" }, { t: "us", x: 90, y: 38, l: "21" },
    ],
    arrows: [{ x1: 78, y1: 45, x2: 94, y2: 32, c: "#ffb03d" }],
    cues: [
      { id: "first-ball", t: "Mandžukić attacks the first ball at the near post", key: true, why: "The first ball decides a free kick like this — whoever attacks it first owns the moment. StatsBomb event 676-677: the block and the own goal at the near post." },
      { id: "keeper", t: "Subašić can come for a ball at the near post", key: true, why: "A keeper who claims the first ball ends the danger; one who stays invites the flick or the deflection." },
      { id: "range", t: "The free kick is about 25m out, left of centre", key: true, why: "In range to shoot and to cross — the defence has to cover both the shot and the delivery." },
      { id: "minute", t: "It is minute 17", key: false, why: "Not decisive. It matters for game state, not for how you defend this ball." },
      { id: "referee", t: "The referee is Néstor Pitana", key: false, why: "Irrelevant to the defensive call." },
    ],
    options: [
      { id: "keeper-claims", t: "Subašić comes for the first ball at the near post, defenders hold the line and attack the second ball", v: "strong", why: "The ball is coming into the six-yard box; a keeper who claims it ends the danger before a flick or a deflection can happen.", cost: "If he misses it, the goal is open — the call needs a keeper who owns his box." },
      { id: "near-post", t: "Mandžukić stays goalside at the near post and attacks the first ball, keeper holds his line", v: "defensible", why: "The first ball is the danger; meeting it early stops the flick-on.", cost: "A flick past the first man leaves the keeper exposed." },
      { id: "man-mark", t: "Every defender picks up a French attacker man-to-man, no zonal cover", v: "risky", why: "Everyone has a man, but runners with momentum beat static markers, and nobody attacks the ball itself.", cost: "Loses the first ball to the runner." },
      { id: "zonal-box", t: "Defend the six-yard box in zones, keeper on his line, first man attacks the ball", v: "defensible", why: "Zones keep defenders facing the ball and let the first man attack it.", cost: "A well-placed delivery into a gap between zones is hard to reach." },
    ],
    // Depth prompts for this scenario, written from its own setup and outcome (Trequo synthesis,
    // not a source claim): the counterfactual turns on the keeper's near-post claim, the
    // second-order question on the flick the actual outcome records.
    reasoningKeywords: { cue: ["25m", "near post", "Mandžukić", "Griezmann", "left foot"], cost: ["flick", "first ball", "past the keeper", "six-yard box", "deflection"], change: ["if", "instead", "when", "unless", "cover"], opponent: ["Griezmann", "Giroud", "Varane", "delivery", "keeper"] },
    depthPrompts: { counterfactual: "Same free kick, but Subašić is confident coming for the ball at the near post — what single change flips your decision?", secondOrder: "Mandžukić attacks the first ball and the keeper stays on his line — what does the flick give France in the next two minutes?" },
    depthKeywords: { counterfactual: ["would let the keeper claim", "keeper claims", "would stay goalside", "hold the line", "would attack the first ball"], secondOrder: ["own goal", "deflection", "near post", "second ball", "rebound"] },
  },
];

/* Scenario families (12 Dec 2026): per theme, rung 1 worked example (reasoning shown,
   never recorded as an attempt), rung 2 cue-guided (the original authored scenarios above,
   plus read-guided), rung 3 cold (options closer together, cues unnamed). New situations are
   hypothetical and validated:false; sources are reused from the theme's original scenario and
   back concepts only, never these verdicts. */
const DECISION_FAMILY_SCENARIOS = [
 {
  "id": "press-worked",
  "theme": "Pressing",
  "family": "pressing-trigger",
  "rung": 1,
  "rungLabel": "Worked example",
  "hypothetical": true,
  "validated": false,
  "principle": "pressing-trigger",
  "nextPractice": {
   "type": "drill",
   "id": "press",
   "label": "Pressing drill — back line with the ball against a small pressing group"
  },
  "reasoningKeywords": {
   "cue": [
    "heavy touch",
    "head down",
    "touchline",
    "screen",
    "pivot"
   ],
   "cost": [
    "played around",
    "inside",
    "switch",
    "opened"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "pivot",
    "full-back",
    "switch",
    "play out"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same loose touch, but their pivot is free and facing play 6m away — what single change flips your decision?",
   "secondOrder": "Your curved press forces the ball back to their keeper — what does the opponent have in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "would hold",
    "screen first",
    "drop off",
    "wait"
   ],
   "secondOrder": [
    "keeper",
    "switch",
    "settle",
    "free man"
   ]
  },
  "title": "Worked example: the loose touch at halfway",
  "setup": "Hypothetical. Their centre-back takes a heavy first touch toward the touchline at halfway, head down. Their full-back is 12m behind him, their pivot is screened by your 10. Your striker is 7m away. Minute 31, 0-0.",
  "question": "Worked example — read the reasoning, then try the guided situation.",
  "sources": [
   {
    "id": "l1-2-pressing-triggers",
    "ref": "Seeger, Spielnahes Training, Sec. 1.5.5 (PDF p. 71)",
    "backs": "A pass to a full-back or a bad touch can start the press, with a shared cue."
   },
   {
    "id": "l1-2-pressing-definition",
    "ref": "Seeger, Sec. 1.5.3-1.5.5 (PDF pp. 68-71)",
    "backs": "Pressing is active defending to win the ball, done as a coordinated unit."
   },
   {
    "id": "l3-9-lane-checklist",
    "ref": "Seeger, Sec. 1.5.2 (PDF p. 68)",
    "backs": "Tactical goals include closing lanes and reducing distances."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 58,
    "y": 38,
    "l": "9",
    "you": true
   },
   {
    "t": "us",
    "x": 52,
    "y": 24,
    "l": "7"
   },
   {
    "t": "us",
    "x": 52,
    "y": 50,
    "l": "11"
   },
   {
    "t": "us",
    "x": 46,
    "y": 37,
    "l": "10"
   },
   {
    "t": "them",
    "x": 62,
    "y": 44,
    "l": "5",
    "ball": true
   },
   {
    "t": "them",
    "x": 50,
    "y": 56,
    "l": "2"
   },
   {
    "t": "them",
    "x": 56,
    "y": 30,
    "l": "6"
   },
   {
    "t": "them",
    "x": 74,
    "y": 36,
    "l": "4"
   }
  ],
  "arrows": [
   {
    "x1": 74,
    "y1": 36,
    "x2": 62,
    "y2": 44,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "touch",
    "t": "Heavy first touch, head down, ball running to the touchline",
    "key": true,
    "why": "A loose touch with the head down is a trigger: the receiver cannot see the press coming or play first time."
   },
   {
    "id": "screen",
    "t": "Your 10 screens their pivot",
    "key": true,
    "why": "The inside escape is already blocked, so the press has a cover shadow to work with."
   },
   {
    "id": "support",
    "t": "Nearest support is 12m behind the ball",
    "key": true,
    "why": "Isolation: even a good pass backwards goes to a player facing his own goal."
   },
   {
    "id": "minute",
    "t": "It is minute 31",
    "key": false,
    "why": "Fatigue context, not the trigger."
   },
   {
    "id": "score",
    "t": "The score is 0-0",
    "key": false,
    "why": "Game state does not change whether this touch can be pressed."
   }
  ],
  "options": [
   {
    "id": "jump-curve",
    "t": "Striker jumps on a curved run, 10 locks the pivot, far winger tucks in",
    "v": "strong",
    "why": "Trigger plus screen plus isolation: the curved run shows him to the line and the return pass is the only out.",
    "cost": "If the curve is late he plays inside and your midfield is opened."
   },
   {
    "id": "jump-straight",
    "t": "Striker sprints straight at the ball, team holds shape",
    "v": "risky",
    "why": "Straight pressure is played around with one touch; nobody locks the pivot.",
    "cost": "Cheap, but the trigger is wasted and they play through."
   },
   {
    "id": "hold-block",
    "t": "Hold the mid-block and let him recover the touch",
    "v": "defensible",
    "why": "Safe if the team is tired, but a head-down loose touch is exactly what the press waits for.",
    "cost": "They settle and build with numbers."
   },
   {
    "id": "all-jump",
    "t": "Whole front five jump man-to-man",
    "v": "risky",
    "why": "Over-committing against a team that still has a free far centre-back invites the switch.",
    "cost": "One pass beats five players."
   }
  ],
  "level": "S4",
  "proLensPrompt": "Same situation: name the mechanism (why the trigger works), the trade-off it gives up, the opponent's likely adjustment if the press is beaten, your counter to that adjustment, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "winger",
    "pins",
    "full-back",
    "inside",
    "line",
    "screen"
   ],
   "tradeOff": [
    "space",
    "behind",
    "stretched",
    "long ball",
    "gives up"
   ],
   "opponentAdjustment": [
    "switch",
    "far side",
    "bypass",
    "play out",
    "adjust"
   ],
   "counter": [
    "shift",
    "delay",
    "compact",
    "hold",
    "block"
   ],
   "fallback": [
    "low block",
    "not change",
    "keep",
    "stand by",
    "process"
   ]
  },
  "workedExample": {
   "optionId": "jump-curve",
   "reasoning": "The cue is the heavy touch with his head down toward the touchline, and the cost I accept is that a late curve lets him play inside. If their pivot were free instead of screened by our 10, I would hold. Their likely response is the pass back to the full-back or keeper, so the far winger tucks in for the switch.",
   "cueWalk": [
    "1. Name the trigger: heavy touch, head down, ball to the line — he cannot play first time.",
    "2. Check the screen: our 10 already blocks the pivot, so pressing does not open the middle.",
    "3. Check isolation: support is 12m behind, so even his safe pass goes backwards. Then jump, curved."
   ],
   "fadeNote": "Reasoning is shown in full here. On the guided rung you tick the cues yourself; on the cold rung the options are closer and no cue is named for you."
  }
 },
 {
  "id": "press-cold",
  "theme": "Pressing",
  "family": "pressing-trigger",
  "rung": 3,
  "rungLabel": "Cold",
  "hypothetical": true,
  "validated": false,
  "principle": "pressing-trigger",
  "nextPractice": {
   "type": "drill",
   "id": "press",
   "label": "Pressing drill — back line with the ball against a small pressing group"
  },
  "reasoningKeywords": {
   "cue": [
    "facing play",
    "clean touch",
    "8m",
    "open",
    "touchline"
   ],
   "cost": [
    "inside pass",
    "free man",
    "beaten",
    "turn"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "next touch"
   ],
   "opponent": [
    "8",
    "centre-back",
    "down the line",
    "switch"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same picture, but their 8 is marked tight by your 8 — what single change flips your decision?",
   "secondOrder": "You shape the press and he plays down the line early — what does the opponent have in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "jump now",
    "would press",
    "trigger is on"
   ],
   "secondOrder": [
    "down the line",
    "cross",
    "overlap",
    "settle"
   ]
  },
  "title": "Full-back facing play, support close",
  "setup": "Hypothetical. Their right full-back receives on the touchline facing play, first touch clean. Their 8 is 8m inside him, open. Your winger is 9m away, your striker can screen the centre-back. Minute 58, 1-1.",
  "question": "Does your winger jump now, or shape the press first?",
  "sources": [
   {
    "id": "l1-2-pressing-triggers",
    "ref": "Seeger, Spielnahes Training, Sec. 1.5.5 (PDF p. 71)",
    "backs": "A pass to a full-back or a bad touch can start the press, with a shared cue."
   },
   {
    "id": "l1-2-pressing-definition",
    "ref": "Seeger, Sec. 1.5.3-1.5.5 (PDF pp. 68-71)",
    "backs": "Pressing is active defending to win the ball, done as a coordinated unit."
   },
   {
    "id": "l3-9-lane-checklist",
    "ref": "Seeger, Sec. 1.5.2 (PDF p. 68)",
    "backs": "Tactical goals include closing lanes and reducing distances."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 74,
    "y": 50,
    "l": "11",
    "you": true
   },
   {
    "t": "us",
    "x": 78,
    "y": 34,
    "l": "9"
   },
   {
    "t": "us",
    "x": 66,
    "y": 40,
    "l": "8"
   },
   {
    "t": "us",
    "x": 64,
    "y": 22,
    "l": "7"
   },
   {
    "t": "them",
    "x": 82,
    "y": 54,
    "l": "2",
    "ball": true
   },
   {
    "t": "them",
    "x": 76,
    "y": 44,
    "l": "8"
   },
   {
    "t": "them",
    "x": 84,
    "y": 36,
    "l": "5"
   },
   {
    "t": "them",
    "x": 92,
    "y": 32,
    "l": "GK"
   }
  ],
  "arrows": [
   {
    "x1": 84,
    "y1": 36,
    "x2": 82,
    "y2": 54,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "facing",
    "t": "Receiver faces play with a clean first touch",
    "key": true,
    "why": "No loose touch and full vision: the classic trigger is absent, so a straight jump is easy to play around."
   },
   {
    "id": "support8",
    "t": "Their 8 is open, 8m inside",
    "key": true,
    "why": "The inside escape is free — jumping before it is screened opens the middle."
   },
   {
    "id": "screen-cb",
    "t": "Your striker can screen the centre-back return",
    "key": true,
    "why": "One escape can be closed now; the press can be shaped, not launched."
   },
   {
    "id": "line",
    "t": "He is near the touchline",
    "key": true,
    "why": "The line still limits him to one side if the winger shows him down it."
   },
   {
    "id": "minute",
    "t": "It is minute 58",
    "key": false,
    "why": "Relevant to legs, not to whether the trigger exists."
   }
  ],
  "options": [
   {
    "id": "shape-then-jump",
    "t": "Winger shows him down the line, striker screens the centre-back, 8 jumps to their 8 — press on his next touch",
    "v": "strong",
    "why": "Shapes first, jumps second: both escapes close before the ball is attacked, and the line does the trapping.",
    "cost": "Gives him one free touch; if he plays early down the line the trap is beaten."
   },
   {
    "id": "jump-now-screen",
    "t": "Winger jumps now while the striker screens the centre-back; your 8 reacts to their 8",
    "v": "defensible",
    "why": "Close to the strong answer, but their 8 is free for the first pass — the reaction has to be perfect.",
    "cost": "One inside pass and your midfield turns toward its own goal."
   },
   {
    "id": "jump-now-line",
    "t": "Winger jumps now showing him inside, trusting the midfield squeeze",
    "v": "defensible",
    "why": "Showing inside can work with a compact squeeze, but their 8 is exactly where you show him.",
    "cost": "Plays into their free man by design."
   },
   {
    "id": "drop-block",
    "t": "Drop into the mid-block and concede the full-back the ball",
    "v": "risky",
    "why": "Safe shape, but with the line and the screen available you give up a press you can shape for free.",
    "cost": "They build down your left with numbers."
   }
  ],
  "level": "S4",
  "proLensPrompt": "Same situation: name the mechanism (why the trigger works), the trade-off it gives up, the opponent's likely adjustment if the press is beaten, your counter to that adjustment, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "winger",
    "pins",
    "full-back",
    "inside",
    "line",
    "screen"
   ],
   "tradeOff": [
    "space",
    "behind",
    "stretched",
    "long ball",
    "gives up"
   ],
   "opponentAdjustment": [
    "switch",
    "far side",
    "bypass",
    "play out",
    "adjust"
   ],
   "counter": [
    "shift",
    "delay",
    "compact",
    "hold",
    "block"
   ],
   "fallback": [
    "low block",
    "not change",
    "keep",
    "stand by",
    "process"
   ]
  }
 },
 {
  "id": "press-cold-2",
  "theme": "Pressing",
  "family": "pressing-trigger",
  "rung": 3,
  "rungLabel": "Cold",
  "hypothetical": true,
  "validated": false,
  "principle": "pressing-trigger",
  "nextPractice": {
   "type": "drill",
   "id": "press",
   "label": "Pressing drill — back line with the ball against a small pressing group"
  },
  "reasoningKeywords": {
   "cue": [
    "3v2",
    "pivot",
    "full-backs wide",
    "10 free",
    "split"
   ],
   "cost": [
    "played around",
    "middle open",
    "carry out",
    "switch"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "pivot",
    "full-back",
    "switch",
    "carry"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same 3v2, but their full-backs stay deep and narrow — what single change flips your decision?",
   "secondOrder": "Your 10 jumps and the pivot bounces the ball wide first time — what does the opponent have in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "squeeze narrow",
    "would lock",
    "show inside"
   ],
   "secondOrder": [
    "wide",
    "overlap",
    "switch",
    "free full-back"
   ]
  },
  "title": "Their pivot drops between the centre-backs",
  "setup": "Hypothetical. Building out, their pivot drops between split centre-backs, making 3v2 against your front two. Their full-backs are high and wide. Your 10 is free behind your strikers. Minute 12, 0-0.",
  "question": "How do your front two and the 10 press a 3v2?",
  "sources": [
   {
    "id": "l1-2-pressing-triggers",
    "ref": "Seeger, Spielnahes Training, Sec. 1.5.5 (PDF p. 71)",
    "backs": "A pass to a full-back or a bad touch can start the press, with a shared cue."
   },
   {
    "id": "l1-2-pressing-definition",
    "ref": "Seeger, Sec. 1.5.3-1.5.5 (PDF pp. 68-71)",
    "backs": "Pressing is active defending to win the ball, done as a coordinated unit."
   },
   {
    "id": "l3-9-lane-checklist",
    "ref": "Seeger, Sec. 1.5.2 (PDF p. 68)",
    "backs": "Tactical goals include closing lanes and reducing distances."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 76,
    "y": 26,
    "l": "9",
    "you": true
   },
   {
    "t": "us",
    "x": 76,
    "y": 42,
    "l": "11"
   },
   {
    "t": "us",
    "x": 68,
    "y": 34,
    "l": "10"
   },
   {
    "t": "us",
    "x": 62,
    "y": 20,
    "l": "7"
   },
   {
    "t": "us",
    "x": 62,
    "y": 48,
    "l": "8"
   },
   {
    "t": "them",
    "x": 86,
    "y": 32,
    "l": "6",
    "ball": true
   },
   {
    "t": "them",
    "x": 84,
    "y": 18,
    "l": "5"
   },
   {
    "t": "them",
    "x": 84,
    "y": 48,
    "l": "4"
   },
   {
    "t": "them",
    "x": 74,
    "y": 8,
    "l": "3"
   },
   {
    "t": "them",
    "x": 74,
    "y": 58,
    "l": "2"
   }
  ],
  "arrows": [
   {
    "x1": 84,
    "y1": 18,
    "x2": 86,
    "y2": 32,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "3v2",
    "t": "Pivot dropping makes 3v2 against your front two",
    "key": true,
    "why": "Two cannot press three: someone must join or someone must be screened, not chased."
   },
   {
    "id": "full-backs",
    "t": "Their full-backs are high and wide, free",
    "key": true,
    "why": "The free men are wide — any press that squeezes narrow gives the switch away."
   },
   {
    "id": "ten-free",
    "t": "Your 10 is free behind the strikers",
    "key": true,
    "why": "The spare man is yours to spend: on the pivot, or screening the lane to him."
   },
   {
    "id": "split",
    "t": "Centre-backs are split wide apart",
    "key": true,
    "why": "Split centre-backs leave the middle lane open if the pivot is screened."
   },
   {
    "id": "minute",
    "t": "It is minute 12",
    "key": false,
    "why": "Early, but the numbers problem exists in any minute."
   }
  ],
  "options": [
   {
    "id": "ten-on-pivot",
    "t": "10 jumps to the pivot, strikers curve to show centre-backs wide, wingers lock the full-backs",
    "v": "strong",
    "why": "Spends your spare man on their spare man and shows the ball to the line where your wingers wait.",
    "cost": "If the 10 is played around, the middle is open behind him."
   },
   {
    "id": "strikers-split",
    "t": "Strikers press the centre-backs, 10 screens the pivot from behind",
    "v": "defensible",
    "why": "Nearly the same picture; screening rather than jumping lets the pivot receive facing play if the lane opens.",
    "cost": "A pivot receiving on the half-turn breaks the press."
   },
   {
    "id": "one-striker-pivot",
    "t": "One striker presses the pivot, the other splits the centre-backs",
    "v": "defensible",
    "why": "Solves the 3v2 centrally but leaves a centre-back free to carry out.",
    "cost": "The free centre-back walks into midfield."
   },
   {
    "id": "drop-off",
    "t": "Front two drop off and defend the middle in a block",
    "v": "risky",
    "why": "Concedes the build-up entirely against a team set up to be pressed wide.",
    "cost": "They progress to halfway unopposed."
   }
  ],
  "level": "S4",
  "proLensPrompt": "Same situation: name the mechanism (why the trigger works), the trade-off it gives up, the opponent's likely adjustment if the press is beaten, your counter to that adjustment, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "winger",
    "pins",
    "full-back",
    "inside",
    "line",
    "screen"
   ],
   "tradeOff": [
    "space",
    "behind",
    "stretched",
    "long ball",
    "gives up"
   ],
   "opponentAdjustment": [
    "switch",
    "far side",
    "bypass",
    "play out",
    "adjust"
   ],
   "counter": [
    "shift",
    "delay",
    "compact",
    "hold",
    "block"
   ],
   "fallback": [
    "low block",
    "not change",
    "keep",
    "stand by",
    "process"
   ]
  }
 },
 {
  "id": "final-worked",
  "theme": "Final third",
  "family": "overload-2v1",
  "rung": 1,
  "rungLabel": "Worked example",
  "hypothetical": true,
  "validated": false,
  "principle": "overload-2v1",
  "nextPractice": {
   "type": "drill",
   "id": "overlap",
   "label": "Overlap on the wing — a 2v1 with the overlapping runner"
  },
  "reasoningKeywords": {
   "cue": [
    "stepping",
    "commits",
    "both sides",
    "20m behind",
    "level"
   ],
   "cost": [
    "recover",
    "heavy pass",
    "waste",
    "shift across"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "commits"
   ],
   "opponent": [
    "defender",
    "keeper",
    "recover",
    "shift"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same 3v2, but neither defender steps and both hold the box edge — what single change flips your decision?",
   "secondOrder": "You fix and pass, the runner's touch is heavy — what does the opponent have in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "carry longer",
    "shoot",
    "pass earlier"
   ],
   "secondOrder": [
    "recover",
    "counter",
    "reset",
    "numbers back"
   ]
  },
  "title": "Worked example: 3v2, the far man free",
  "setup": "Hypothetical. You carry through the middle, 30m out. Team-mates run either side of you. Two defenders backpedal, the right one stepping toward you. The keeper is on his line. Their midfield is 20m behind the play.",
  "question": "Worked example — read the reasoning, then try the guided situation.",
  "sources": [
   {
    "id": "l3-1-pass-minimum",
    "ref": "Seeger, Sec. 1.1.1 (PDF p. 15)",
    "backs": "Overload forms with numerical advantage exist as a training family; this one only backs the overload setting."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 70,
    "y": 32,
    "l": "10",
    "ball": true,
    "you": true
   },
   {
    "t": "us",
    "x": 72,
    "y": 16,
    "l": "7"
   },
   {
    "t": "us",
    "x": 72,
    "y": 48,
    "l": "11"
   },
   {
    "t": "them",
    "x": 82,
    "y": 26,
    "l": "5"
   },
   {
    "t": "them",
    "x": 82,
    "y": 40,
    "l": "4"
   },
   {
    "t": "them",
    "x": 96,
    "y": 32,
    "l": "GK"
   },
   {
    "t": "them",
    "x": 52,
    "y": 32,
    "l": "8"
   }
  ],
  "arrows": [
   {
    "x1": 58,
    "y1": 32,
    "x2": 70,
    "y2": 32,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "stepping",
    "t": "Right defender is stepping toward you",
    "key": true,
    "why": "A defender who commits creates the free man: the pass goes where he came from."
   },
   {
    "id": "both-sides",
    "t": "Runners on both sides, level with you",
    "key": true,
    "why": "Two passing lanes the remaining defender cannot cover alone."
   },
   {
    "id": "chaser",
    "t": "Their midfield is 20m behind",
    "key": true,
    "why": "Time exists, but it shrinks: the decision is now, not after another touch."
   },
   {
    "id": "keeper",
    "t": "Keeper is on his line",
    "key": true,
    "why": "No early shot pressure; the pass can be played to feet in stride."
   },
   {
    "id": "minute",
    "t": "The crowd is loud",
    "key": false,
    "why": "Noise is not a cue."
   }
  ],
  "options": [
   {
    "id": "fix-pass",
    "t": "Carry at the stepping defender, pass to the runner he left as he commits",
    "v": "strong",
    "why": "Fix and release: his step makes it 2v1 against the last defender.",
    "cost": "A heavy pass lets the last defender recover across."
   },
   {
    "id": "pass-early",
    "t": "Pass wide immediately before either defender commits",
    "v": "defensible",
    "why": "Keeps the break alive but lets both defenders shift across with the ball.",
    "cost": "The far runner receives with a defender already set."
   },
   {
    "id": "shoot",
    "t": "Shoot from 30m before the defenders set",
    "v": "risky",
    "why": "A low-quality shot wastes a 3v2.",
    "cost": "Possession gone, break over."
   },
   {
    "id": "slow",
    "t": "Slow down and wait for support to make it 4v2",
    "v": "risky",
    "why": "Waiting lets their midfield recover and the 3v2 becomes 4v5.",
    "cost": "The overload evaporates."
   }
  ],
  "level": "S6",
  "proLensPrompt": "Same 2v1: name the second-order effect (who covers the space the passer vacates), the trigger to commit the defender, the fallback if the pass is cut off, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "fix",
    "commit",
    "defender",
    "pass",
    "second man",
    "run"
   ],
   "tradeOff": [
    "lose it",
    "intercept",
    "waste",
    "exposed",
    "gives up"
   ],
   "opponentAdjustment": [
    "recover",
    "second defender",
    "keeper",
    "cut off",
    "adjust"
   ],
   "counter": [
    "hold",
    "square",
    "finish",
    "keep",
    "square pass"
   ],
   "fallback": [
    "not change",
    "keep",
    "hold",
    "stand by",
    "fallback"
   ]
  },
  "workedExample": {
   "optionId": "fix-pass",
   "reasoning": "The cue is the right defender stepping toward me, which frees the runner he left. The cost is a heavy pass letting the last defender recover, so I carry until he truly commits. If neither defender stepped, I would carry longer and shoot or slip the far man. Their response is to shift across, which is why the pass goes early once he commits.",
   "cueWalk": [
    "1. Count: 3v2, runners both sides — the advantage is real but temporary.",
    "2. Watch who commits: the stepping defender chooses which runner is free.",
    "3. Fix him with the carry, then pass where he came from — not before he steps."
   ],
   "fadeNote": "Reasoning is shown in full here. On the guided rung you tick the cues yourself; on the cold rung the options are closer and no cue is named for you."
  }
 },
 {
  "id": "final-cold",
  "theme": "Final third",
  "family": "overload-2v1",
  "rung": 3,
  "rungLabel": "Cold",
  "hypothetical": true,
  "validated": false,
  "principle": "overload-2v1",
  "nextPractice": {
   "type": "drill",
   "id": "overlap",
   "label": "Overlap on the wing — a 2v1 with the overlapping runner"
  },
  "reasoningKeywords": {
   "cue": [
    "shows inside",
    "weaker foot",
    "outside lane",
    "far post",
    "chaser"
   ],
   "cost": [
    "pinned",
    "intercept",
    "keeper set",
    "recover"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "defender",
    "keeper",
    "marker",
    "chaser"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same 2v1, but your right foot is your strong foot — what single change flips your decision?",
   "secondOrder": "You go outside and the cutback is blocked — what does the opponent have in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "cut inside",
    "would shoot",
    "take the invitation"
   ],
   "secondOrder": [
    "counter",
    "clearance",
    "numbers back",
    "reset"
   ]
  },
  "title": "2v1, defender shows you inside",
  "setup": "Hypothetical. You carry down the left, 24m out. One defender 10m ahead shows you inside onto your weaker right foot, protecting the outside lane. Your striker is level at the far post side, marked loosely. Keeper guards the near post. A chaser is 15m behind you.",
  "question": "Inside, outside, or across to the striker?",
  "sources": [
   {
    "id": "l3-1-pass-minimum",
    "ref": "Seeger, Sec. 1.1.1 (PDF p. 15)",
    "backs": "Overload forms with numerical advantage exist as a training family; this one only backs the overload setting."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 76,
    "y": 14,
    "l": "11",
    "ball": true,
    "you": true
   },
   {
    "t": "us",
    "x": 80,
    "y": 36,
    "l": "9"
   },
   {
    "t": "them",
    "x": 86,
    "y": 18,
    "l": "2"
   },
   {
    "t": "them",
    "x": 82,
    "y": 32,
    "l": "5"
   },
   {
    "t": "them",
    "x": 96,
    "y": 24,
    "l": "GK"
   },
   {
    "t": "them",
    "x": 62,
    "y": 12,
    "l": "7"
   }
  ],
  "arrows": [
   {
    "x1": 66,
    "y1": 12,
    "x2": 76,
    "y2": 14,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "shows-inside",
    "t": "Defender shows you inside, onto your weaker foot",
    "key": true,
    "why": "He is choosing your shot for you: inside is the trap he has set with the keeper."
   },
   {
    "id": "outside",
    "t": "Outside lane is protected but not closed",
    "key": true,
    "why": "Beating him outside opens the cutback, the highest-value pass from there."
   },
   {
    "id": "striker",
    "t": "Striker level, loosely marked at the far side",
    "key": true,
    "why": "The across pass exists, but his marker is goalside."
   },
   {
    "id": "chaser",
    "t": "Chaser 15m behind",
    "key": true,
    "why": "One extra touch is affordable; two are not."
   },
   {
    "id": "foot",
    "t": "Your left foot is your stronger foot",
    "key": false,
    "why": "Cutting inside puts the shot on the weak foot the defender wants."
   }
  ],
  "options": [
   {
    "id": "outside-cutback",
    "t": "Knock it outside past him, cut back low to the striker's run",
    "v": "strong",
    "why": "Refuses the trap: outside beats his body shape and the cutback finds the striker facing goal.",
    "cost": "If he recovers, you are pinned to the line with the chaser arriving."
   },
   {
    "id": "inside-pass",
    "t": "Accept inside, but pass across to the striker before shooting",
    "v": "defensible",
    "why": "Uses his invitation against him — the pass, not the weak-foot shot.",
    "cost": "His partner is goalside of the striker and can intercept."
   },
   {
    "id": "inside-shot",
    "t": "Cut inside and shoot with your right foot",
    "v": "defensible",
    "why": "A shot is a shot, but it is the exact finish he and the keeper have rehearsed for.",
    "cost": "Weak-foot shot into the keeper's set position."
   },
   {
    "id": "stop-wait",
    "t": "Stop, shield it, wait for the overlap",
    "v": "risky",
    "why": "The chaser arrives and the 2v1 becomes 2v2 with you facing the line.",
    "cost": "Break dies against the touchline."
   }
  ],
  "level": "S6",
  "proLensPrompt": "Same 2v1: name the second-order effect (who covers the space the passer vacates), the trigger to commit the defender, the fallback if the pass is cut off, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "fix",
    "commit",
    "defender",
    "pass",
    "second man",
    "run"
   ],
   "tradeOff": [
    "lose it",
    "intercept",
    "waste",
    "exposed",
    "gives up"
   ],
   "opponentAdjustment": [
    "recover",
    "second defender",
    "keeper",
    "cut off",
    "adjust"
   ],
   "counter": [
    "hold",
    "square",
    "finish",
    "keep",
    "square pass"
   ],
   "fallback": [
    "not change",
    "keep",
    "hold",
    "stand by",
    "fallback"
   ]
  }
 },
 {
  "id": "build-worked",
  "theme": "Build-up",
  "family": "build-up-vs-press",
  "rung": 1,
  "rungLabel": "Worked example",
  "hypothetical": true,
  "validated": false,
  "principle": "build-up-vs-press",
  "nextPractice": {
   "type": "drill",
   "id": "buildup",
   "label": "Build-up against a pressing group — keeper, centre-backs and pivot"
  },
  "reasoningKeywords": {
   "cue": [
    "cover shadow",
    "full-back free",
    "pivot",
    "wide"
   ],
   "cost": [
    "intercept",
    "trap",
    "loose",
    "second ball"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "striker",
    "press",
    "winger",
    "shadow"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same picture, but their winger is already locked onto your full-back — what single change flips your decision?",
   "secondOrder": "The bounce pass works and the pivot turns — what does the opponent have to change in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "switch instead",
    "long",
    "keeper"
   ],
   "secondOrder": [
    "press higher",
    "lock pivot",
    "drop off",
    "adjust"
   ]
  },
  "title": "Worked example: the bounce pass frees the pivot",
  "setup": "Hypothetical. Your centre-back has the ball, pressed by their striker curving to block the pivot. Your pivot is behind the striker's cover shadow. Your full-back is free wide, your other centre-back is free across. Minute 18, 0-0.",
  "question": "Worked example — read the reasoning, then try the guided situation.",
  "sources": [
   {
    "id": "l3-4-five-pass-press",
    "ref": "Seeger, Sec. 1.5.4 (PDF pp. 69-70)",
    "backs": "Seeger trains building from the own half against a press, requiring at least five passes before the midline."
   },
   {
    "id": "l1-3-opening-passes",
    "ref": "Seeger, Sec. 1.5.10 (PDF p. 76)",
    "backs": "Build-up can be pre-set with a prescribed opening pass sequence."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 18,
    "y": 24,
    "l": "5",
    "ball": true,
    "you": true
   },
   {
    "t": "us",
    "x": 16,
    "y": 44,
    "l": "4"
   },
   {
    "t": "us",
    "x": 26,
    "y": 10,
    "l": "3"
   },
   {
    "t": "us",
    "x": 28,
    "y": 34,
    "l": "6"
   },
   {
    "t": "us",
    "x": 10,
    "y": 32,
    "l": "GK"
   },
   {
    "t": "them",
    "x": 24,
    "y": 28,
    "l": "9"
   },
   {
    "t": "them",
    "x": 34,
    "y": 20,
    "l": "10"
   },
   {
    "t": "them",
    "x": 36,
    "y": 44,
    "l": "7"
   }
  ],
  "arrows": [
   {
    "x1": 10,
    "y1": 32,
    "x2": 18,
    "y2": 24,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "shadow",
    "t": "Striker's cover shadow blocks the direct pivot pass",
    "key": true,
    "why": "The obvious pass is the trap: it is screened, not open."
   },
   {
    "id": "full-back",
    "t": "Full-back free wide, facing play",
    "key": true,
    "why": "The bounce out wide moves the press and reopens the pivot lane."
   },
   {
    "id": "across",
    "t": "Far centre-back free across the pitch",
    "key": true,
    "why": "The switch exists, but it is the longest pass under pressure."
   },
   {
    "id": "pivot",
    "t": "Pivot is behind the shadow, not moving",
    "key": true,
    "why": "A static pivot in a shadow needs the ball to move the shadow first."
   },
   {
    "id": "minute",
    "t": "It is minute 18",
    "key": false,
    "why": "Not the deciding cue."
   }
  ],
  "options": [
   {
    "id": "bounce-wide",
    "t": "Play to the free full-back; pivot spins out of the shadow for the return inside",
    "v": "strong",
    "why": "Moves the cover shadow instead of passing through it: the third man is free.",
    "cost": "If the full-back's touch is loose, the press traps him on the line."
   },
   {
    "id": "force-pivot",
    "t": "Force the pass into the pivot through the shadow",
    "v": "risky",
    "why": "The screened pass is what the striker's curve is baiting.",
    "cost": "Interception in front of your box."
   },
   {
    "id": "switch-long",
    "t": "Switch long to the far centre-back first time",
    "v": "defensible",
    "why": "Beats the press sideways, but the long diagonal under pressure can be read.",
    "cost": "A loose switch invites their winger onto it."
   },
   {
    "id": "long-ball",
    "t": "Launch it long to the striker and contest the second ball",
    "v": "defensible",
    "why": "Safe territory, but surrenders a build-up that has a free man.",
    "cost": "Second ball fight instead of controlled possession."
   }
  ],
  "level": "S4",
  "proLensPrompt": "Same build-up: name the mechanism that lets the pivot escape the press, the trade-off of playing short, the opponent's adjustment if they press higher, your counter, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "pivot",
    "drop",
    "between",
    "centre-backs",
    "short",
    "escape"
   ],
   "tradeOff": [
    "turnover",
    "trapped",
    "isolated",
    "pressed",
    "lose"
   ],
   "opponentAdjustment": [
    "press higher",
    "second ball",
    "striker",
    "winger",
    "adjust"
   ],
   "counter": [
    "goalkeeper",
    "long",
    "direct",
    "pivot",
    "hold"
   ],
   "fallback": [
    "not change",
    "keep",
    "hold",
    "direct",
    "fallback"
   ]
  },
  "workedExample": {
   "optionId": "bounce-wide",
   "reasoning": "The cue is the striker's cover shadow on our pivot, so the direct pass is bait. The cost of going wide is a touchline trap if the full-back's touch is loose. If their winger were locked on the full-back instead, I would switch or go long. Their response will be to jump the full-back, which is what frees the pivot spinning out.",
   "cueWalk": [
    "1. See the shadow: the pivot looks open but the lane is screened.",
    "2. Find the free man: the full-back wide, facing play.",
    "3. Bounce it wide to move the shadow, then the pivot is the third man free."
   ],
   "fadeNote": "Reasoning is shown in full here. On the guided rung you tick the cues yourself; on the cold rung the options are closer and no cue is named for you."
  }
 },
 {
  "id": "build-cold",
  "theme": "Build-up",
  "family": "build-up-vs-press",
  "rung": 3,
  "rungLabel": "Cold",
  "hypothetical": true,
  "validated": false,
  "principle": "build-up-vs-press",
  "nextPractice": {
   "type": "drill",
   "id": "buildup",
   "label": "Build-up against a pressing group — keeper, centre-backs and pivot"
  },
  "reasoningKeywords": {
   "cue": [
    "man-locked",
    "right full-back free",
    "keeper free",
    "45m"
   ],
   "cost": [
    "intercept",
    "jump",
    "turnover",
    "poor touch"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "winger",
    "striker",
    "press",
    "lock"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same lock, but your keeper is weak with his feet and their striker knows it — what single change flips your decision?",
   "secondOrder": "The keeper hinge works twice in five minutes — what does the opponent change in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "direct switch",
    "carry",
    "long"
   ],
   "secondOrder": [
    "press keeper",
    "lock far side",
    "drop",
    "adjust"
   ]
  },
  "title": "Press locks your left, far side free",
  "setup": "Hypothetical. They press man-oriented on your left: striker on your left centre-back, winger on your left full-back, 10 on your pivot. Your right full-back is completely free, 45m away across the pitch. Your keeper is free behind you. You are the left centre-back with the ball. Minute 40, 0-0.",
  "question": "Switch, bounce to the keeper, or play through the lock?",
  "sources": [
   {
    "id": "l3-4-five-pass-press",
    "ref": "Seeger, Sec. 1.5.4 (PDF pp. 69-70)",
    "backs": "Seeger trains building from the own half against a press, requiring at least five passes before the midline."
   },
   {
    "id": "l1-3-opening-passes",
    "ref": "Seeger, Sec. 1.5.10 (PDF p. 76)",
    "backs": "Build-up can be pre-set with a prescribed opening pass sequence."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 20,
    "y": 20,
    "l": "5",
    "ball": true,
    "you": true
   },
   {
    "t": "us",
    "x": 14,
    "y": 12,
    "l": "3"
   },
   {
    "t": "us",
    "x": 18,
    "y": 44,
    "l": "4"
   },
   {
    "t": "us",
    "x": 26,
    "y": 56,
    "l": "2"
   },
   {
    "t": "us",
    "x": 28,
    "y": 30,
    "l": "6"
   },
   {
    "t": "us",
    "x": 8,
    "y": 32,
    "l": "GK"
   },
   {
    "t": "them",
    "x": 26,
    "y": 24,
    "l": "9"
   },
   {
    "t": "them",
    "x": 20,
    "y": 10,
    "l": "7"
   },
   {
    "t": "them",
    "x": 32,
    "y": 30,
    "l": "10"
   },
   {
    "t": "them",
    "x": 40,
    "y": 48,
    "l": "11"
   }
  ],
  "arrows": [
   {
    "x1": 8,
    "y1": 32,
    "x2": 20,
    "y2": 20,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "lock",
    "t": "Left side is man-locked: full-back, pivot both marked",
    "key": true,
    "why": "Playing short on the locked side plays into their numbers."
   },
   {
    "id": "far-free",
    "t": "Right full-back completely free across the pitch",
    "key": true,
    "why": "The free man exists; the question is the safest route to him."
   },
   {
    "id": "keeper",
    "t": "Keeper free behind you",
    "key": true,
    "why": "The keeper is the hinge: one pass back, then the switch with the press shifted."
   },
   {
    "id": "distance",
    "t": "Direct switch is 45m under pressure",
    "key": true,
    "why": "The longest pass is the one their far winger can read and jump."
   },
   {
    "id": "minute",
    "t": "It is minute 40",
    "key": false,
    "why": "Half-time is near, but the lock is the cue."
   }
  ],
  "options": [
   {
    "id": "keeper-hinge",
    "t": "Bounce to the keeper, who switches to the free right-back as the press shifts",
    "v": "strong",
    "why": "Two safe passes beat one heroic one: the keeper's switch is unpressured and the press is drawn to your side.",
    "cost": "Costs a few seconds; a poor keeper touch invites the striker."
   },
   {
    "id": "direct-switch",
    "t": "Switch directly to the right full-back first time",
    "v": "defensible",
    "why": "Same destination, faster — but 45m under pressure is the pass their winger is waiting to jump.",
    "cost": "Interception leaves your whole left side behind the ball."
   },
   {
    "id": "dribble-out",
    "t": "Carry inside past the striker toward the pivot lane",
    "v": "defensible",
    "why": "Beating the first man breaks a man-oriented press, if the carry is clean.",
    "cost": "Losing it here is a shot against you within seconds."
   },
   {
    "id": "full-back-short",
    "t": "Play short to the locked left full-back to combine out",
    "v": "risky",
    "why": "He is marked tight on the line: the trap is already set.",
    "cost": "Turnover in the corner of your own third."
   }
  ],
  "level": "S4",
  "proLensPrompt": "Same build-up: name the mechanism that lets the pivot escape the press, the trade-off of playing short, the opponent's adjustment if they press higher, your counter, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "pivot",
    "drop",
    "between",
    "centre-backs",
    "short",
    "escape"
   ],
   "tradeOff": [
    "turnover",
    "trapped",
    "isolated",
    "pressed",
    "lose"
   ],
   "opponentAdjustment": [
    "press higher",
    "second ball",
    "striker",
    "winger",
    "adjust"
   ],
   "counter": [
    "goalkeeper",
    "long",
    "direct",
    "pivot",
    "hold"
   ],
   "fallback": [
    "not change",
    "keep",
    "hold",
    "direct",
    "fallback"
   ]
  }
 },
 {
  "id": "build-cold-2",
  "theme": "Build-up",
  "family": "build-up-vs-press",
  "rung": 3,
  "rungLabel": "Cold",
  "hypothetical": true,
  "validated": false,
  "principle": "build-up-vs-press",
  "nextPractice": {
   "type": "drill",
   "id": "buildup",
   "label": "Build-up against a pressing group — keeper, centre-backs and pivot"
  },
  "reasoningKeywords": {
   "cue": [
    "curve",
    "shows left",
    "pins",
    "winger free",
    "marked"
   ],
   "cost": [
    "drift",
    "second ball",
    "heavy touch",
    "trap"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "striker",
    "winger",
    "centre-back",
    "press"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same picture at 0-0 in minute 20 — what single change flips your decision?",
   "secondOrder": "You clip it wide twice and the winger keeps it — what does the opponent change in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "short",
    "pivot",
    "keep it"
   ],
   "secondOrder": [
    "lock winger",
    "press keeper",
    "drop",
    "adjust"
   ]
  },
  "title": "Keeper pressed, striker pins their centre-back",
  "setup": "Hypothetical. You are the keeper, ball at your feet, their striker closing from 10m curving to show you left. Your striker pins their right centre-back at halfway, your winger is free on the right touchline, your pivot drops short but is marked. Minute 66, 1-0 up.",
  "question": "Long to the pin, wide to the winger, or short to the marked pivot?",
  "sources": [
   {
    "id": "l3-4-five-pass-press",
    "ref": "Seeger, Sec. 1.5.4 (PDF pp. 69-70)",
    "backs": "Seeger trains building from the own half against a press, requiring at least five passes before the midline."
   },
   {
    "id": "l1-3-opening-passes",
    "ref": "Seeger, Sec. 1.5.10 (PDF p. 76)",
    "backs": "Build-up can be pre-set with a prescribed opening pass sequence."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 8,
    "y": 32,
    "l": "GK",
    "ball": true,
    "you": true
   },
   {
    "t": "us",
    "x": 18,
    "y": 18,
    "l": "5"
   },
   {
    "t": "us",
    "x": 18,
    "y": 46,
    "l": "4"
   },
   {
    "t": "us",
    "x": 30,
    "y": 34,
    "l": "6"
   },
   {
    "t": "us",
    "x": 50,
    "y": 56,
    "l": "7"
   },
   {
    "t": "us",
    "x": 52,
    "y": 36,
    "l": "9"
   },
   {
    "t": "them",
    "x": 16,
    "y": 28,
    "l": "9"
   },
   {
    "t": "them",
    "x": 36,
    "y": 34,
    "l": "10"
   },
   {
    "t": "them",
    "x": 52,
    "y": 40,
    "l": "5"
   },
   {
    "t": "them",
    "x": 44,
    "y": 54,
    "l": "3"
   }
  ],
  "arrows": [
   {
    "x1": 16,
    "y1": 28,
    "x2": 10,
    "y2": 32,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "curve",
    "t": "Striker curves to show you left, closing from 10m",
    "key": true,
    "why": "Your left side is the trap he is setting; the right is where he is not."
   },
   {
    "id": "pin",
    "t": "Your striker pins their centre-back at halfway",
    "key": true,
    "why": "A pinned defender cannot attack the long ball: the flick-on lane is real."
   },
   {
    "id": "winger",
    "t": "Winger free on the right touchline",
    "key": true,
    "why": "The free man is on the side the curve opens."
   },
   {
    "id": "pivot-marked",
    "t": "Pivot drops short but is marked tight",
    "key": true,
    "why": "The short pass is into pressure, not out of it."
   },
   {
    "id": "score",
    "t": "You lead 1-0",
    "key": false,
    "why": "Game state colours risk, but the curve and the free winger decide this pass."
   }
  ],
  "options": [
   {
    "id": "wide-winger",
    "t": "Clip it wide right to the free winger, team shifts up behind it",
    "v": "strong",
    "why": "Plays where the curve is not, to the free man, and gains territory while leading.",
    "cost": "A clipped ball can drift out or be headed back."
   },
   {
    "id": "long-pin",
    "t": "Drive it long into the pinned striker for the flick-on",
    "v": "defensible",
    "why": "Nearly as good: the pin makes it a contest you can win, and it rests the team.",
    "cost": "Second ball is a coin flip at halfway."
   },
   {
    "id": "short-pivot",
    "t": "Roll it short to the pivot despite the marker",
    "v": "defensible",
    "why": "Keeps possession if he rolls his man, but he receives facing his own goal under contact.",
    "cost": "A heavy touch is a chance against you."
   },
   {
    "id": "left-cb",
    "t": "Play left to the centre-back the striker is showing you toward",
    "v": "risky",
    "why": "That is the pass his curve exists to force, with their winger waiting.",
    "cost": "Trap sprung in your own box."
   }
  ],
  "level": "S4",
  "proLensPrompt": "Same build-up: name the mechanism that lets the pivot escape the press, the trade-off of playing short, the opponent's adjustment if they press higher, your counter, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "pivot",
    "drop",
    "between",
    "centre-backs",
    "short",
    "escape"
   ],
   "tradeOff": [
    "turnover",
    "trapped",
    "isolated",
    "pressed",
    "lose"
   ],
   "opponentAdjustment": [
    "press higher",
    "second ball",
    "striker",
    "winger",
    "adjust"
   ],
   "counter": [
    "goalkeeper",
    "long",
    "direct",
    "pivot",
    "hold"
   ],
   "fallback": [
    "not change",
    "keep",
    "hold",
    "direct",
    "fallback"
   ]
  }
 },
 {
  "id": "trans-worked",
  "theme": "Transition",
  "family": "counterpress-rest-defence",
  "rung": 1,
  "rungLabel": "Worked example",
  "hypothetical": true,
  "validated": false,
  "principle": "counterpress-rest-defence",
  "nextPractice": {
   "type": "gamelab",
   "id": "ct-loss",
   "label": "Game Model stress test — you lose the ball in their half"
  },
  "reasoningKeywords": {
   "cue": [
    "rest defence",
    "4v2",
    "back to play",
    "touchline",
    "screen"
   ],
   "cost": [
    "beaten",
    "turn",
    "yellow",
    "2v0"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "midfielder",
    "outlets",
    "counter",
    "turn"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same loss, but your rest defence is 2v3 instead of 4v2 — what single change flips your decision?",
   "secondOrder": "The counterpress wins it back twice in ten minutes — what does the opponent change in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "drop",
    "delay",
    "would not press"
   ],
   "secondOrder": [
    "play long",
    "bypass",
    "drop deeper",
    "adjust"
   ]
  },
  "title": "Worked example: lose it wide, rest defence set",
  "setup": "Hypothetical. Your winger loses the ball on the right touchline in their half. Behind the ball you have three defenders and your pivot screening the middle — 4v2 against their two outlets. Their nearest midfielder is 6m from the ball, back to play. Minute 24, 0-0.",
  "question": "Worked example — read the reasoning, then try the guided situation.",
  "sources": [
   {
    "id": "l6-1-gegenpressing",
    "ref": "Fußball-Taktik, Gegenpressing discussion (PDF p. 25)",
    "backs": "Gegenpressing means pressing immediately after losing the ball to win it back before the opponent organises."
   },
   {
    "id": "l1-four-phases",
    "ref": "Tactical Periodization, Ch. 5 (PDF p. 122 ff.)",
    "backs": "Transitions are a phase of the game that needs its own organisation."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 68,
    "y": 56,
    "l": "7",
    "you": true
   },
   {
    "t": "us",
    "x": 62,
    "y": 44,
    "l": "8"
   },
   {
    "t": "us",
    "x": 58,
    "y": 32,
    "l": "6"
   },
   {
    "t": "us",
    "x": 48,
    "y": 20,
    "l": "5"
   },
   {
    "t": "us",
    "x": 48,
    "y": 44,
    "l": "4"
   },
   {
    "t": "them",
    "x": 70,
    "y": 54,
    "l": "3",
    "ball": true
   },
   {
    "t": "them",
    "x": 64,
    "y": 48,
    "l": "8"
   },
   {
    "t": "them",
    "x": 56,
    "y": 26,
    "l": "9"
   },
   {
    "t": "them",
    "x": 58,
    "y": 40,
    "l": "10"
   }
  ],
  "arrows": [
   {
    "x1": 68,
    "y1": 56,
    "x2": 70,
    "y2": 54,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "rest",
    "t": "Rest defence is 4v2 behind the ball",
    "key": true,
    "why": "Counterpressing is insured: even if beaten, numbers behind delay the counter."
   },
   {
    "id": "back-to-play",
    "t": "Their midfielder receives back to play, 6m away",
    "key": true,
    "why": "A receiver who cannot see forward is the counterpress trigger."
   },
   {
    "id": "line",
    "t": "Ball is on the touchline",
    "key": true,
    "why": "The line is an extra defender: they can only escape one way."
   },
   {
    "id": "outlets",
    "t": "Their two outlets are screened by your pivot",
    "key": true,
    "why": "The forward pass is blocked while you jump."
   },
   {
    "id": "minute",
    "t": "It is minute 24",
    "key": false,
    "why": "Context, not the trigger."
   }
  ],
  "options": [
   {
    "id": "counterpress",
    "t": "Nearest two counterpress, pivot screens the middle, rest defence holds",
    "v": "strong",
    "why": "Trigger, line and insurance all present: win it back or force it backwards.",
    "cost": "If the first jump is beaten, their midfielder turns into space."
   },
   {
    "id": "drop",
    "t": "Drop into a mid-block and let them build",
    "v": "defensible",
    "why": "Safe, but wastes a back-to-play receiver on the line with insurance behind.",
    "cost": "They settle and attack your block with numbers."
   },
   {
    "id": "foul",
    "t": "Tactical foul on the receiver immediately",
    "v": "defensible",
    "why": "Stops the counter but spends a yellow for a situation you can win cleanly.",
    "cost": "Card and a free kick in your half."
   },
   {
    "id": "all-chase",
    "t": "Everyone chases the ball including the rest defence",
    "v": "risky",
    "why": "Removes the insurance that made pressing safe.",
    "cost": "One pass and they are 2v0."
   }
  ],
  "level": "S6",
  "proLensPrompt": "Same lost-ball moment: name the trigger to counterpress, the second-order effect (who covers the space the pressing players vacate), the fallback if the press is beaten, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "trigger",
    "two defenders",
    "close",
    "not facing",
    "press",
    "counter"
   ],
   "tradeOff": [
    "outnumbered",
    "3v2",
    "break",
    "exposed",
    "through ball"
   ],
   "opponentAdjustment": [
    "runners",
    "ball carrier",
    "switch",
    "break",
    "adjust"
   ],
   "counter": [
    "drop",
    "recover",
    "compact",
    "hold",
    "delay"
   ],
   "fallback": [
    "not change",
    "keep",
    "hold",
    "fallback",
    "stand by"
   ]
  },
  "workedExample": {
   "optionId": "counterpress",
   "reasoning": "The cue is their midfielder receiving back to play on the touchline, with our rest defence 4v2 behind the ball as insurance. The cost is that a beaten first jump lets him turn, which is why the pivot screens the middle instead of joining. If the rest defence were 2v3 instead, I would drop and delay. Their response is to play back or long, both of which suit us.",
   "cueWalk": [
    "1. Check the insurance first: rest defence 4v2 — pressing cannot concede a clean counter.",
    "2. See the trigger: receiver back to play, ball on the line, one escape route.",
    "3. Nearest two jump, pivot screens — press with a screen, not with everyone."
   ],
   "fadeNote": "Reasoning is shown in full here. On the guided rung you tick the cues yourself; on the cold rung the options are closer and no cue is named for you."
  }
 },
 {
  "id": "trans-cold",
  "theme": "Transition",
  "family": "counterpress-rest-defence",
  "rung": 3,
  "rungLabel": "Cold",
  "hypothetical": true,
  "validated": false,
  "principle": "counterpress-rest-defence",
  "nextPractice": {
   "type": "gamelab",
   "id": "ct-loss",
   "label": "Game Model stress test — you lose the ball in their half"
  },
  "reasoningKeywords": {
   "cue": [
    "2v3",
    "central",
    "goal-side",
    "full-backs high",
    "running forward"
   ],
   "cost": [
    "3v2",
    "yellow",
    "advance",
    "shots"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "front three",
    "counter",
    "wide",
    "run"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same loss, but your rest defence is 3v2 with a full-back tucked in — what single change flips your decision?",
   "secondOrder": "You delay and they recycle possession instead of countering — what does the opponent have in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "counterpress",
    "would jump",
    "press"
   ],
   "secondOrder": [
    "settle",
    "build",
    "pin you",
    "pressure"
   ]
  },
  "title": "Lose it central, rest defence outnumbered",
  "setup": "Hypothetical. Your 10 loses the ball centrally, 35m from their goal. Your full-backs are high; behind the ball it is 2v3 against their front three, who are already running forward. Your pivot is 8m from the ball, goal-side. Minute 71, 1-1.",
  "question": "Counterpress, delay, or foul?",
  "sources": [
   {
    "id": "l6-1-gegenpressing",
    "ref": "Fußball-Taktik, Gegenpressing discussion (PDF p. 25)",
    "backs": "Gegenpressing means pressing immediately after losing the ball to win it back before the opponent organises."
   },
   {
    "id": "l1-four-phases",
    "ref": "Tactical Periodization, Ch. 5 (PDF p. 122 ff.)",
    "backs": "Transitions are a phase of the game that needs its own organisation."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 65,
    "y": 32,
    "l": "10",
    "you": true
   },
   {
    "t": "us",
    "x": 58,
    "y": 36,
    "l": "6"
   },
   {
    "t": "us",
    "x": 44,
    "y": 24,
    "l": "5"
   },
   {
    "t": "us",
    "x": 44,
    "y": 42,
    "l": "4"
   },
   {
    "t": "us",
    "x": 70,
    "y": 8,
    "l": "3"
   },
   {
    "t": "us",
    "x": 70,
    "y": 56,
    "l": "2"
   },
   {
    "t": "them",
    "x": 67,
    "y": 30,
    "l": "8",
    "ball": true
   },
   {
    "t": "them",
    "x": 56,
    "y": 18,
    "l": "11"
   },
   {
    "t": "them",
    "x": 56,
    "y": 32,
    "l": "9"
   },
   {
    "t": "them",
    "x": 56,
    "y": 46,
    "l": "7"
   }
  ],
  "arrows": [
   {
    "x1": 65,
    "y1": 32,
    "x2": 67,
    "y2": 30,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "2v3",
    "t": "Rest defence is 2v3, their three already running forward",
    "key": true,
    "why": "No insurance: a beaten counterpress is a 3v2 at your box."
   },
   {
    "id": "central",
    "t": "Loss is central, both sides open",
    "key": true,
    "why": "No touchline to help: they can escape left or right."
   },
   {
    "id": "pivot-goalside",
    "t": "Your pivot is goal-side, 8m from the ball",
    "key": true,
    "why": "One player can delay and show them one way while full-backs recover."
   },
   {
    "id": "full-backs",
    "t": "Your full-backs are high and wide",
    "key": true,
    "why": "Recovery runs exist but need seconds the delay must buy."
   },
   {
    "id": "minute",
    "t": "It is minute 71 at 1-1",
    "key": false,
    "why": "Raises the stakes, but the 2v3 rest defence is what forbids the jump."
   }
  ],
  "options": [
   {
    "id": "delay-show",
    "t": "Pivot delays goal-side showing them wide, 10 recovers inside, full-backs sprint back — no jump",
    "v": "strong",
    "why": "Buys the seconds the recovery needs without betting the game on one duel.",
    "cost": "They advance 20m for free before the shape resets."
   },
   {
    "id": "counterpress-pair",
    "t": "10 and pivot counterpress together, rest defence holds its line",
    "v": "defensible",
    "why": "Two-man jump can win it, but beaten means 3v2 running at your centre-backs.",
    "cost": "The exact counter the 2v3 warns against."
   },
   {
    "id": "foul-now",
    "t": "10 fouls the ball carrier immediately to stop the break",
    "v": "defensible",
    "why": "Stops the counter at source; costs a yellow and a free kick 35m out.",
    "cost": "Card, and they load the box from the free kick."
   },
   {
    "id": "drop-box",
    "t": "Everyone drops straight to the box edge",
    "v": "risky",
    "why": "Concedes the whole middle and invites shots and crosses against a set attack.",
    "cost": "You defend your box for the rest of the match."
   }
  ],
  "level": "S6",
  "proLensPrompt": "Same lost-ball moment: name the trigger to counterpress, the second-order effect (who covers the space the pressing players vacate), the fallback if the press is beaten, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "trigger",
    "two defenders",
    "close",
    "not facing",
    "press",
    "counter"
   ],
   "tradeOff": [
    "outnumbered",
    "3v2",
    "break",
    "exposed",
    "through ball"
   ],
   "opponentAdjustment": [
    "runners",
    "ball carrier",
    "switch",
    "break",
    "adjust"
   ],
   "counter": [
    "drop",
    "recover",
    "compact",
    "hold",
    "delay"
   ],
   "fallback": [
    "not change",
    "keep",
    "hold",
    "fallback",
    "stand by"
   ]
  }
 },
 {
  "id": "trans-cold-2",
  "theme": "Transition",
  "family": "counterpress-rest-defence",
  "rung": 3,
  "rungLabel": "Cold",
  "hypothetical": true,
  "validated": false,
  "principle": "counterpress-rest-defence",
  "nextPractice": {
   "type": "gamelab",
   "id": "ct-loss",
   "label": "Game Model stress test — you lose the ball in their half"
  },
  "reasoningKeywords": {
   "cue": [
    "3v3",
    "level",
    "pins",
    "facing forward",
    "stretched"
   ],
   "cost": [
    "2v2",
    "loose pass",
    "recover",
    "reset"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "full-back",
    "centre-back",
    "recover",
    "reset"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same win, but you are facing your own goal with a man on your back — what single change flips your decision?",
   "secondOrder": "The counter produces a corner instead of a shot — what does the opponent have in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "secure",
    "play back",
    "keep it"
   ],
   "secondOrder": [
    "clearance",
    "counter",
    "reset",
    "breathe"
   ]
  },
  "title": "Win it back: counter 3v3 or secure it?",
  "setup": "Hypothetical. Your pivot wins the ball at halfway, facing forward. Ahead it is 3v3: your striker pins one centre-back, wingers level with their full-backs. Behind you, your team is stretched — if you lose it again, it is 2v2 at your box. Minute 55, 0-0.",
  "question": "Drive the counter or secure possession?",
  "sources": [
   {
    "id": "l6-1-gegenpressing",
    "ref": "Fußball-Taktik, Gegenpressing discussion (PDF p. 25)",
    "backs": "Gegenpressing means pressing immediately after losing the ball to win it back before the opponent organises."
   },
   {
    "id": "l1-four-phases",
    "ref": "Tactical Periodization, Ch. 5 (PDF p. 122 ff.)",
    "backs": "Transitions are a phase of the game that needs its own organisation."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 50,
    "y": 32,
    "l": "6",
    "ball": true,
    "you": true
   },
   {
    "t": "us",
    "x": 62,
    "y": 36,
    "l": "9"
   },
   {
    "t": "us",
    "x": 58,
    "y": 12,
    "l": "7"
   },
   {
    "t": "us",
    "x": 58,
    "y": 52,
    "l": "11"
   },
   {
    "t": "us",
    "x": 36,
    "y": 24,
    "l": "5"
   },
   {
    "t": "us",
    "x": 36,
    "y": 42,
    "l": "4"
   },
   {
    "t": "them",
    "x": 64,
    "y": 40,
    "l": "5"
   },
   {
    "t": "them",
    "x": 60,
    "y": 16,
    "l": "3"
   },
   {
    "t": "them",
    "x": 60,
    "y": 50,
    "l": "2"
   },
   {
    "t": "them",
    "x": 44,
    "y": 32,
    "l": "8"
   }
  ],
  "arrows": [
   {
    "x1": 44,
    "y1": 32,
    "x2": 50,
    "y2": 32,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "3v3",
    "t": "Ahead is 3v3 with wingers level with full-backs",
    "key": true,
    "why": "Even numbers but level runners: one pass puts a winger behind."
   },
   {
    "id": "pin",
    "t": "Striker pins a centre-back",
    "key": true,
    "why": "One of their three cannot step out: effectively 3v2 in the lanes."
   },
   {
    "id": "facing",
    "t": "You win it facing forward at halfway",
    "key": true,
    "why": "The counter window is the first two seconds before they reset."
   },
   {
    "id": "stretched",
    "t": "Your team is stretched behind you",
    "key": true,
    "why": "Losing it again is 2v2 at your box: the counter must be clean or not at all."
   },
   {
    "id": "minute",
    "t": "It is minute 55, 0-0",
    "key": false,
    "why": "Context for risk, not the trigger."
   }
  ],
  "options": [
   {
    "id": "drive-pass",
    "t": "Drive forward, slip the winger behind his full-back before they reset",
    "v": "strong",
    "why": "Uses the pin and the level runner inside the two-second window.",
    "cost": "A loose pass is a 2v2 against you."
   },
   {
    "id": "drive-carry",
    "t": "Drive forward carrying, delay the pass until a defender commits",
    "v": "defensible",
    "why": "Same attack, more control — but every touch lets their midfield recover.",
    "cost": "The 3v3 becomes 3v5."
   },
   {
    "id": "secure-side",
    "t": "Play sideways to the full-back and build properly",
    "v": "defensible",
    "why": "Safe possession, but hands back a counter most teams would take.",
    "cost": "They reset into their block."
   },
   {
    "id": "long-striker",
    "t": "Launch it long to the pinned striker immediately",
    "v": "risky",
    "why": "The pin helps, but a hopeful ball wastes level wingers.",
    "cost": "Second ball fight, counter gone."
   }
  ],
  "level": "S6",
  "proLensPrompt": "Same lost-ball moment: name the trigger to counterpress, the second-order effect (who covers the space the pressing players vacate), the fallback if the press is beaten, and what you would not change.",
  "proLensKeywords": {
   "mechanism": [
    "trigger",
    "two defenders",
    "close",
    "not facing",
    "press",
    "counter"
   ],
   "tradeOff": [
    "outnumbered",
    "3v2",
    "break",
    "exposed",
    "through ball"
   ],
   "opponentAdjustment": [
    "runners",
    "ball carrier",
    "switch",
    "break",
    "adjust"
   ],
   "counter": [
    "drop",
    "recover",
    "compact",
    "hold",
    "delay"
   ],
   "fallback": [
    "not change",
    "keep",
    "hold",
    "fallback",
    "stand by"
   ]
  }
 },
 {
  "id": "game-worked",
  "theme": "Game management",
  "family": "protect-lead",
  "rung": 1,
  "rungLabel": "Worked example",
  "hypothetical": true,
  "validated": false,
  "principle": "protect-lead",
  "nextPractice": {
   "type": "gamelab",
   "id": "lead-80",
   "label": "Game Model stress test — leading 1-0 in the 80th minute"
  },
  "reasoningKeywords": {
   "cue": [
    "full-backs high",
    "isolated",
    "25m",
    "fresh winger",
    "second striker"
   ],
   "cost": [
    "pressure",
    "clearances return",
    "gaps",
    "siege"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "full-backs",
    "second striker",
    "crosses",
    "pressure"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same lead, but your striker is holding every clearance and winning fouls — what single change flips your decision?",
   "secondOrder": "You drop five metres and they start shooting from the box edge — what does the opponent have in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "stay higher",
    "keep block",
    "press"
   ],
   "secondOrder": [
    "shots",
    "rebounds",
    "second balls",
    "pressure"
   ]
  },
  "title": "Worked example: 1-0 up, drop five metres not fifteen",
  "setup": "Hypothetical. Minute 76, you lead 1-0. They push both full-backs high and add a second striker. Your block is at halfway, your striker is isolated 25m from your midfield, and you have a fresh winger on the bench. Your midfield has run 10km each.",
  "question": "Worked example — read the reasoning, then try the guided situation.",
  "sources": [
   {
    "id": "l6-14-preplanned-shifts",
    "ref": "Fußball-Taktik, PDF pp. 80-81, 84",
    "backs": "Teams scripted shape shifts during a match (for example 4-5-1, then 5-4-1 on the hour)."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 40,
    "y": 32,
    "l": "8",
    "you": true
   },
   {
    "t": "us",
    "x": 30,
    "y": 18,
    "l": "5"
   },
   {
    "t": "us",
    "x": 30,
    "y": 46,
    "l": "4"
   },
   {
    "t": "us",
    "x": 38,
    "y": 10,
    "l": "3"
   },
   {
    "t": "us",
    "x": 38,
    "y": 54,
    "l": "2"
   },
   {
    "t": "us",
    "x": 65,
    "y": 32,
    "l": "9"
   },
   {
    "t": "them",
    "x": 48,
    "y": 32,
    "l": "10",
    "ball": true
   },
   {
    "t": "them",
    "x": 52,
    "y": 14,
    "l": "3"
   },
   {
    "t": "them",
    "x": 52,
    "y": 50,
    "l": "2"
   },
   {
    "t": "them",
    "x": 34,
    "y": 28,
    "l": "9"
   },
   {
    "t": "them",
    "x": 34,
    "y": 38,
    "l": "11"
   }
  ],
  "arrows": [
   {
    "x1": 56,
    "y1": 32,
    "x2": 48,
    "y2": 32,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "full-backs",
    "t": "Their full-backs are high, second striker added",
    "key": true,
    "why": "They have committed numbers forward: space exists behind them if you keep an outlet."
   },
   {
    "id": "isolated",
    "t": "Your striker is 25m from your midfield",
    "key": true,
    "why": "Clearances come straight back: the outlet is too far to hold the ball."
   },
   {
    "id": "legs",
    "t": "Midfield legs are heavy at 10km",
    "key": true,
    "why": "A high block they cannot sustain becomes gaps, not pressure."
   },
   {
    "id": "bench",
    "t": "Fresh winger available",
    "key": true,
    "why": "Fresh legs wide give both defensive cover and a counter outlet."
   },
   {
    "id": "score",
    "t": "You lead 1-0",
    "key": false,
    "why": "The lead is why you manage the game; the isolated outlet is what you fix."
   }
  ],
  "options": [
   {
    "id": "drop-five",
    "t": "Drop the block five metres, striker to 15m, fresh winger on the flank",
    "v": "strong",
    "why": "Compact without surrendering the pitch: clearances stick, counters threaten their high full-backs.",
    "cost": "Still invites pressure; one lapse at the box edge is a chance."
   },
   {
    "id": "drop-box",
    "t": "Drop everyone to the box edge and defend crosses",
    "v": "risky",
    "why": "Fifteen metres deeper invites wave after wave with no outlet.",
    "cost": "Clearances return within seconds."
   },
   {
    "id": "keep-high",
    "t": "Keep the block at halfway and press as before",
    "v": "defensible",
    "why": "Brave, but tired legs against fresh full-backs open the half-spaces.",
    "cost": "One pass through a tired press is a 2v2."
   },
   {
    "id": "extra-cb",
    "t": "Add a third centre-back, remove the striker",
    "v": "defensible",
    "why": "More bodies in the box, but no outlet at all: the siege becomes permanent.",
    "cost": "Every clearance is their ball again."
   }
  ],
  "level": "S7",
  "proLensPrompt": "Same 1–0 lead: price the trade-off of pressing high, write the in-game signal that tells the team the plan is failing, and state the fallback when the opponent plays through the press.",
  "proLensKeywords": {
   "mechanism": [
    "wing-backs",
    "push",
    "1-0",
    "ten minutes",
    "aerial forward"
   ],
   "tradeOff": [
    "equaliser",
    "concede",
    "overrun",
    "tired",
    "exposed"
   ],
   "opponentAdjustment": [
    "switch",
    "cross",
    "tall forward",
    "delivery",
    "adjust"
   ],
   "counter": [
    "low block",
    "protect centre",
    "delay",
    "compact",
    "hold"
   ],
   "fallback": [
    "not change",
    "keep",
    "front two",
    "stand by",
    "fallback"
   ]
  },
  "workedExample": {
   "optionId": "drop-five",
   "reasoning": "The cue is their high full-backs plus our isolated striker: clearances return because the outlet is 25m away. The cost of dropping five metres is inviting pressure at the box edge. If our striker were holding clearances instead, I would keep the block higher. Their response is crosses to two strikers, which the fresh winger helps defend and then counter from.",
   "cueWalk": [
    "1. Read their commitment: full-backs high, second striker — space behind them is the prize.",
    "2. Check your outlet: 25m isolation means defending forever. Shorten it.",
    "3. Drop five, not fifteen: compact, connected, still able to counter."
   ],
   "fadeNote": "Reasoning is shown in full here. On the guided rung you tick the cues yourself; on the cold rung the options are closer and no cue is named for you."
  }
 },
 {
  "id": "game-cold",
  "theme": "Game management",
  "family": "protect-lead",
  "rung": 3,
  "rungLabel": "Cold",
  "hypothetical": true,
  "validated": false,
  "principle": "protect-lead",
  "nextPractice": {
   "type": "gamelab",
   "id": "lead-80",
   "label": "Game Model stress test — leading 1-0 in the 80th minute"
  },
  "reasoningKeywords": {
   "cue": [
    "ten men",
    "channel",
    "minute 88",
    "corner",
    "keeper on line"
   ],
   "cost": [
    "tackled",
    "loose pass",
    "counter",
    "long ball"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "centre-backs",
    "long ball",
    "keeper",
    "press"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same minute and score, but they have eleven men and a fresh striker pressing — what single change flips your decision?",
   "secondOrder": "You keep it in the corner and win a throw — what does the opponent have left in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "keep moving",
    "clear lines",
    "long"
   ],
   "secondOrder": [
    "one long ball",
    "desperate",
    "nothing",
    "seconds"
   ]
  },
  "title": "2-1 up, 88th minute, they have ten men",
  "setup": "Hypothetical. Minute 88, you lead 2-1. They are down to ten men after a red card and push their centre-backs up for long balls. You have the ball at your right full-back near halfway, your striker is free in the channel, and the corner flag is 20m ahead. Their keeper stays on his line.",
  "question": "Channel ball, corner flag, or keep it moving?",
  "sources": [
   {
    "id": "l6-14-preplanned-shifts",
    "ref": "Fußball-Taktik, PDF pp. 80-81, 84",
    "backs": "Teams scripted shape shifts during a match (for example 4-5-1, then 5-4-1 on the hour)."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 52,
    "y": 54,
    "l": "2",
    "ball": true,
    "you": true
   },
   {
    "t": "us",
    "x": 62,
    "y": 44,
    "l": "9"
   },
   {
    "t": "us",
    "x": 44,
    "y": 32,
    "l": "8"
   },
   {
    "t": "us",
    "x": 34,
    "y": 24,
    "l": "5"
   },
   {
    "t": "us",
    "x": 34,
    "y": 42,
    "l": "4"
   },
   {
    "t": "them",
    "x": 58,
    "y": 50,
    "l": "3"
   },
   {
    "t": "them",
    "x": 48,
    "y": 36,
    "l": "10"
   },
   {
    "t": "them",
    "x": 40,
    "y": 28,
    "l": "9"
   },
   {
    "t": "them",
    "x": 40,
    "y": 40,
    "l": "11"
   },
   {
    "t": "them",
    "x": 94,
    "y": 32,
    "l": "GK"
   }
  ],
  "arrows": [
   {
    "x1": 44,
    "y1": 50,
    "x2": 52,
    "y2": 54,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "ten-men",
    "t": "They have ten men and centre-backs pushed up",
    "key": true,
    "why": "Space in the channel is real, but so is the risk of giving it back cheaply."
   },
   {
    "id": "channel",
    "t": "Striker free in the channel",
    "key": true,
    "why": "One pass can end the game or win a corner deep in their half."
   },
   {
    "id": "clock",
    "t": "Minute 88, one-goal lead",
    "key": true,
    "why": "Every second with the ball is worth more than territory without it."
   },
   {
    "id": "corner",
    "t": "Corner flag is 20m ahead on your side",
    "key": true,
    "why": "The corner is reachable and defendable with a team-mate."
   },
   {
    "id": "keeper",
    "t": "Their keeper stays on his line",
    "key": false,
    "why": "Helpful, but the clock and the channel already decide it."
   }
  ],
  "options": [
   {
    "id": "channel-corner",
    "t": "Play the striker into the channel to run it to the corner, support arrives to keep it there",
    "v": "strong",
    "why": "Territory plus clock: the ball ends far from your goal with seconds draining.",
    "cost": "If he is tackled cleanly, they launch one last long ball."
   },
   {
    "id": "keep-moving",
    "t": "Keep possession moving across your back line, no forward risk",
    "v": "defensible",
    "why": "Clock drains too, but one loose pass in your half is their best chance.",
    "cost": "A mistake here is a shot, not a throw-in."
   },
   {
    "id": "corner-direct",
    "t": "Carry it to the corner yourself and shield it",
    "v": "defensible",
    "why": "Same destination, but you carry into their recovering winger alone.",
    "cost": "Losing it at halfway with full-backs up is a counter."
   },
   {
    "id": "cross-box",
    "t": "Cross early toward the striker for the third goal",
    "v": "risky",
    "why": "Chasing the kill when the clock is already your best player.",
    "cost": "Clearance and a long ball back with your team committed."
   }
  ],
  "level": "S7",
  "proLensPrompt": "Same 1–0 lead: price the trade-off of pressing high, write the in-game signal that tells the team the plan is failing, and state the fallback when the opponent plays through the press.",
  "proLensKeywords": {
   "mechanism": [
    "wing-backs",
    "push",
    "1-0",
    "ten minutes",
    "aerial forward"
   ],
   "tradeOff": [
    "equaliser",
    "concede",
    "overrun",
    "tired",
    "exposed"
   ],
   "opponentAdjustment": [
    "switch",
    "cross",
    "tall forward",
    "delivery",
    "adjust"
   ],
   "counter": [
    "low block",
    "protect centre",
    "delay",
    "compact",
    "hold"
   ],
   "fallback": [
    "not change",
    "keep",
    "front two",
    "stand by",
    "fallback"
   ]
  }
 },
 {
  "id": "set-worked",
  "theme": "Set-pieces",
  "family": "set-piece-defence",
  "rung": 1,
  "rungLabel": "Worked example",
  "hypothetical": true,
  "validated": false,
  "principle": "set-piece-defence",
  "nextPractice": {
   "type": "drill",
   "id": "boxshape",
   "label": "Box shape — defend compactly with ball-side shifts"
  },
  "reasoningKeywords": {
   "cue": [
    "wide angle",
    "far post",
    "near-post flick",
    "keeper claims",
    "headers"
   ],
   "cost": [
    "between zones",
    "blocked",
    "overload",
    "outnumbered"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "unless"
   ],
   "opponent": [
    "headers",
    "flick",
    "delivery",
    "runner"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same free kick, but central and 22m out — what single change flips your decision?",
   "secondOrder": "Your hybrid scheme wins the first ball but drops second balls at the edge — what does the opponent have in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "wall",
    "shooting angle",
    "man-mark"
   ],
   "secondOrder": [
    "second ball",
    "shots",
    "rebounds",
    "pressure"
   ]
  },
  "title": "Worked example: wide free kick, hybrid marking",
  "setup": "Hypothetical. Free kick against you, wide right, 30m out — a crossing angle, not a shooting one. They have two strong headers attacking the far post and one runner for the near-post flick. Your keeper commands his six-yard box. Your tallest defender is their equal in the air.",
  "question": "Worked example — read the reasoning, then try the guided situation.",
  "sources": [
   {
    "id": "l4-6-man-marking",
    "ref": "101 Youth Football Coaching Sessions, session 92 (PDF p. 115)",
    "backs": "Man marking is trained with dedicated opponents, coached both ways."
   },
   {
    "id": "l2-3-zonal-history",
    "ref": "Wilson, Inverting the Pyramid, p. 153",
    "backs": "Zonal marking has a long history as an alternative to man marking."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 12,
    "y": 32,
    "l": "GK"
   },
   {
    "t": "us",
    "x": 16,
    "y": 24,
    "l": "5",
    "you": true
   },
   {
    "t": "us",
    "x": 16,
    "y": 38,
    "l": "4"
   },
   {
    "t": "us",
    "x": 14,
    "y": 16,
    "l": "3"
   },
   {
    "t": "us",
    "x": 20,
    "y": 46,
    "l": "2"
   },
   {
    "t": "us",
    "x": 22,
    "y": 30,
    "l": "8"
   },
   {
    "t": "them",
    "x": 30,
    "y": 56,
    "l": "7",
    "ball": true
   },
   {
    "t": "them",
    "x": 16,
    "y": 20,
    "l": "9"
   },
   {
    "t": "them",
    "x": 15,
    "y": 42,
    "l": "11"
   },
   {
    "t": "them",
    "x": 18,
    "y": 30,
    "l": "10"
   }
  ],
  "arrows": [
   {
    "x1": 30,
    "y1": 56,
    "x2": 16,
    "y2": 32,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "angle",
    "t": "Wide angle, 30m out: cross, not shot",
    "key": true,
    "why": "Defend the delivery, not the shot: numbers belong in the box, not in a wall."
   },
   {
    "id": "far-post",
    "t": "Two strong headers attack the far post",
    "key": true,
    "why": "Your best aerial defenders belong where their best headers go."
   },
   {
    "id": "flick",
    "t": "One runner attacks the near-post flick",
    "key": true,
    "why": "The flick changes the ball's path: someone must own the near-post lane."
   },
   {
    "id": "keeper",
    "t": "Keeper commands his six-yard box",
    "key": true,
    "why": "A claiming keeper lets defenders hold zones instead of dropping onto him."
   },
   {
    "id": "wall",
    "t": "A two-man wall looks organised",
    "key": false,
    "why": "Against a cross, wall players are defenders removed from the box."
   }
  ],
  "options": [
   {
    "id": "hybrid",
    "t": "Zonal line on the six-yard box, best headers man-mark, keeper claims",
    "v": "strong",
    "why": "Zones attack the ball, markers cancel their headers, the flick lane is owned.",
    "cost": "A perfect delivery between zones still needs the keeper's claim."
   },
   {
    "id": "pure-man",
    "t": "Pure man-to-man on every attacker, nobody holds a lane",
    "v": "defensible",
    "why": "Accountability is clear, but runners with momentum beat static markers.",
    "cost": "One blocked marker frees a header."
   },
   {
    "id": "pure-zonal",
    "t": "Pure zonal line, nobody follows a runner into the box",
    "v": "defensible",
    "why": "Defenders face the ball, but their two headers can overload one zone.",
    "cost": "2v1 at the far post against a smaller defender."
   },
   {
    "id": "wall-three",
    "t": "Three-man wall on the post, the rest man-mark",
    "v": "risky",
    "why": "Defends a shot that is not coming and thins the box.",
    "cost": "Outnumbered where the cross lands."
   }
  ],
  "level": "S9",
  "proLensPrompt": "Same corner: state what conversion data says about this routine type, name the second ball, and decide keep / change / drop with the reason.",
  "proLensKeywords": {
   "mechanism": [
    "near-post",
    "blocker",
    "zone",
    "man",
    "second ball"
   ],
   "tradeOff": [
    "header",
    "flick",
    "second ball",
    "outnumbered",
    "lose"
   ],
   "opponentAdjustment": [
    "taker",
    "delivery",
    "flick-on",
    "headers",
    "short"
   ],
   "counter": [
    "box shape",
    "ball-side",
    "shift",
    "compact",
    "clear"
   ],
   "fallback": [
    "keep",
    "change",
    "drop",
    "conversion",
    "sample"
   ]
  },
  "workedExample": {
   "optionId": "hybrid",
   "reasoning": "The cue is the wide angle: this is a cross, so numbers belong in the box, not a wall. The cost of zones is a delivery between them, which our claiming keeper covers. If it were central instead, I would build the wall and mark differently. Their response is the near-post flick, so one man owns that lane while our best headers take theirs.",
   "cueWalk": [
    "1. Read the angle: wide means cross — defend the box, not the shot.",
    "2. Match strengths: best headers on theirs, far post protected.",
    "3. Own the flick lane and let the keeper claim what drops between zones."
   ],
   "fadeNote": "Reasoning is shown in full here. On the guided rung you tick the cues yourself; on the cold rung the options are closer and no cue is named for you."
  }
 },
 {
  "id": "read-worked",
  "theme": "Reading the game",
  "family": "data-use-xg",
  "rung": 1,
  "rungLabel": "Worked example",
  "hypothetical": true,
  "validated": false,
  "principle": "data-use-xg",
  "nextPractice": {
   "type": "lesson",
   "id": "l4-170",
   "label": "Check an xG figure against the clip"
  },
  "reasoningKeywords": {
   "cue": [
    "outside the box",
    "xG",
    "inside",
    "shot locations",
    "long shots"
   ],
   "cost": [
    "fewer shots",
    "wrong lever",
    "low quality",
    "uncoached"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "sample"
   ],
   "opponent": [
    "inside the box",
    "better chances",
    "xG"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same maps, but this is the fifth match in a row with the same pattern — what single change flips your decision?",
   "secondOrder": "You coach creation and shot count drops next match — what does the opponent have in the next two minutes of the review meeting?"
  },
  "depthKeywords": {
   "counterfactual": [
    "act now",
    "bigger change",
    "selection"
   ],
   "secondOrder": [
    "questions",
    "pressure",
    "patience",
    "evidence"
   ]
  },
  "title": "Worked example: reading a shot map honestly",
  "setup": "Hypothetical. Your team's last match shot map: 14 shots, 1 goal. Ten shots came from outside the box (combined xG 0.6), four inside it (combined xG 1.4). Their map: 8 shots, 2 goals, six inside the box (combined xG 1.9). Your striker took 6 of the long shots.",
  "question": "Worked example — read the reasoning, then try the guided situation.",
  "sources": [
   {
    "id": "sb-fra-cro-2018-penalty",
    "ref": "StatsBomb Open Data, France v Croatia, World Cup final 2018 — event 864ce121-d6ff-4c6e-b1f9-73f51c8c48bc",
    "backs": "Griezmann penalty, 37', xG 0.78, scored."
   },
   {
    "id": "sb-fra-cro-2018-mandzukic",
    "ref": "StatsBomb Open Data, same match — event 7906899a-fd84-4697-af0d-dc9903b4f5e0",
    "backs": "Mandžukić, 68', xG 0.56, scored from open play."
   },
   {
    "id": "sb-fra-cro-2018-perisic",
    "ref": "StatsBomb Open Data, same match — event d3dd1458-33f9-4810-aaf5-3bca48c7897d",
    "backs": "Perišić, 27', xG 0.08, scored from open play."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 78,
    "y": 32,
    "l": "9",
    "ball": true,
    "you": true
   },
   {
    "t": "us",
    "x": 66,
    "y": 20,
    "l": "7"
   },
   {
    "t": "us",
    "x": 66,
    "y": 46,
    "l": "11"
   },
   {
    "t": "them",
    "x": 84,
    "y": 28,
    "l": "5"
   },
   {
    "t": "them",
    "x": 84,
    "y": 38,
    "l": "4"
   },
   {
    "t": "them",
    "x": 96,
    "y": 32,
    "l": "GK"
   }
  ],
  "arrows": [
   {
    "x1": 66,
    "y1": 20,
    "x2": 78,
    "y2": 32,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "locations",
    "t": "Ten of your 14 shots were from outside the box",
    "key": true,
    "why": "Shot location, not shot count, explains the 1 goal: combined xG 0.6 from ten efforts."
   },
   {
    "id": "inside",
    "t": "Four inside-box shots carried xG 1.4",
    "key": true,
    "why": "Your best chances were few: the problem is creating inside-box shots, not finishing."
   },
   {
    "id": "theirs",
    "t": "Their 8 shots carried more xG than your 14",
    "key": true,
    "why": "They created better chances with fewer shots — the map, not the count, tells the story."
   },
   {
    "id": "striker",
    "t": "Your striker took 6 long shots",
    "key": true,
    "why": "A pattern to coach: his shot selection, not his finishing, is the lever."
   },
   {
    "id": "goals",
    "t": "You scored 1, they scored 2",
    "key": false,
    "why": "The scoreline alone cannot tell you whether to change creation or finishing."
   }
  ],
  "options": [
   {
    "id": "creation",
    "t": "Work the ball inside the box, striker stops taking long shots",
    "v": "strong",
    "why": "The map says creation quality is the problem: xG per shot, not volume.",
    "cost": "Fewer shots overall may follow before better ones arrive."
   },
   {
    "id": "finishing",
    "t": "Extra finishing practice for the striker",
    "v": "defensible",
    "why": "Finishing matters, but 0.6 xG from ten shots is not a finishing problem.",
    "cost": "Trains the wrong lever; long shots keep coming."
   },
   {
    "id": "more-shots",
    "t": "Encourage even more shots to raise the count",
    "v": "risky",
    "why": "More low-quality shots raise the count and lower the average.",
    "cost": "Possession spent on 0.06 xG efforts."
   },
   {
    "id": "ignore",
    "t": "Ignore one match of data entirely",
    "v": "defensible",
    "why": "One match is a small sample — but the pattern is strong enough to check against the next matches.",
    "cost": "A real pattern goes uncoached for weeks."
   }
  ],
  "level": "S16",
  "proLensPrompt": "Same match: challenge the France xG figure with shot location and game state, state the sample size, name what the figure cannot tell from one match, and say what data would overturn a selection based on it.",
  "proLensKeywords": {
   "mechanism": [
    "penalty",
    "0.78",
    "open-play",
    "location",
    "game state"
   ],
   "tradeOff": [
    "miss",
    "probability",
    "outcome",
    "finish",
    "chance"
   ],
   "opponentAdjustment": [
    "Subašić",
    "Croatia",
    "keeper",
    "defence",
    "chasing"
   ],
   "counter": [
    "remove",
    "penalty",
    "two matches",
    "0.5",
    "overturn"
   ],
   "fallback": [
    "not change",
    "sample",
    "one match",
    "stand by",
    "fallback"
   ]
  },
  "workedExample": {
   "optionId": "creation",
   "reasoning": "The cue is shot location: ten efforts from outside the box worth 0.6 xG combined, while four inside were worth 1.4. The cost of coaching creation is a lower shot count at first. If this were one match instead of a pattern to check, I would watch before changing. Their map shows the opponent created better chances with fewer shots, which is the standard to copy.",
   "cueWalk": [
    "1. Read locations before counts: where shots came from explains the goals.",
    "2. Compare xG, not shots: their 8 beat your 14.",
    "3. Name the lever: creation quality and the striker's shot selection, not finishing."
   ],
   "fadeNote": "Reasoning is shown in full here. On the guided rung you tick the cues yourself; on the cold rung the options are closer and no cue is named for you."
  }
 },
 {
  "id": "read-guided",
  "theme": "Reading the game",
  "family": "data-use-xg",
  "rung": 2,
  "rungLabel": "Guided",
  "hypothetical": true,
  "validated": false,
  "principle": "data-use-xg",
  "nextPractice": {
   "type": "lesson",
   "id": "l4-170",
   "label": "Check an xG figure against the clip"
  },
  "reasoningKeywords": {
   "cue": [
    "cutbacks",
    "0.30",
    "xG per shot",
    "headed",
    "long shots"
   ],
   "cost": [
    "volume drops",
    "halves",
    "contested",
    "wasted"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "sample"
   ],
   "opponent": [
    "byline",
    "sit off",
    "headers"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same numbers, but from one match instead of three — what single change flips your decision?",
   "secondOrder": "Cutbacks become your identity and opponents defend the byline — what does the opponent give you in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "split",
    "wait",
    "more data"
   ],
   "secondOrder": [
    "space wide",
    "crosses",
    "switch",
    "room"
   ]
  },
  "title": "Which pattern do you build the week around?",
  "setup": "Hypothetical. Reviewing three matches: your cutbacks produced 9 shots inside the box (xG 2.7, 2 goals). Your crosses produced 17 headed shots (xG 1.5, 1 goal). Your long shots: 21 efforts (xG 1.1, 1 goal). Training time this week: two sessions.",
  "question": "Guided: tick the cues, then choose where the sessions go.",
  "sources": [
   {
    "id": "sb-fra-cro-2018-penalty",
    "ref": "StatsBomb Open Data, France v Croatia, World Cup final 2018 — event 864ce121-d6ff-4c6e-b1f9-73f51c8c48bc",
    "backs": "Griezmann penalty, 37', xG 0.78, scored."
   },
   {
    "id": "sb-fra-cro-2018-mandzukic",
    "ref": "StatsBomb Open Data, same match — event 7906899a-fd84-4697-af0d-dc9903b4f5e0",
    "backs": "Mandžukić, 68', xG 0.56, scored from open play."
   },
   {
    "id": "sb-fra-cro-2018-perisic",
    "ref": "StatsBomb Open Data, same match — event d3dd1458-33f9-4810-aaf5-3bca48c7897d",
    "backs": "Perišić, 27', xG 0.08, scored from open play."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 84,
    "y": 52,
    "l": "7",
    "ball": true,
    "you": true
   },
   {
    "t": "us",
    "x": 86,
    "y": 32,
    "l": "9"
   },
   {
    "t": "us",
    "x": 78,
    "y": 24,
    "l": "11"
   },
   {
    "t": "them",
    "x": 88,
    "y": 28,
    "l": "5"
   },
   {
    "t": "them",
    "x": 88,
    "y": 38,
    "l": "4"
   },
   {
    "t": "them",
    "x": 96,
    "y": 32,
    "l": "GK"
   }
  ],
  "arrows": [
   {
    "x1": 84,
    "y1": 52,
    "x2": 86,
    "y2": 34,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "cutback-xg",
    "t": "Cutbacks: 9 shots, xG 2.7 — 0.30 per shot",
    "key": true,
    "why": "Highest value per attempt by a distance: the pattern to build around."
   },
   {
    "id": "cross-volume",
    "t": "Crosses: 17 headed shots, xG 1.5",
    "key": true,
    "why": "Volume without value: headed shots under pressure are low xG."
   },
   {
    "id": "long",
    "t": "Long shots: 21 efforts, xG 1.1",
    "key": true,
    "why": "A third of your attacks end in the lowest-value shot."
   },
   {
    "id": "goals",
    "t": "Each pattern scored about a goal",
    "key": false,
    "why": "Goals alone hide the difference the xG per shot reveals."
   },
   {
    "id": "sessions",
    "t": "Two sessions available",
    "key": true,
    "why": "Scarcity forces a choice: both sessions on one pattern beats one each on two."
   }
  ],
  "options": [
   {
    "id": "cutback-week",
    "t": "Both sessions: cutback patterns and the runs that create them",
    "v": "strong",
    "why": "Invests scarce time in the 0.30 xG-per-shot pattern and the movements behind it.",
    "cost": "Crossing volume drops; opponents may sit off the byline."
   },
   {
    "id": "split",
    "t": "One session cutbacks, one session crossing and heading",
    "v": "defensible",
    "why": "Hedges, but halves the repetitions on the pattern that pays.",
    "cost": "Neither pattern is grooved by matchday."
   },
   {
    "id": "cross-week",
    "t": "Both sessions: crossing quality and attacking headers",
    "v": "defensible",
    "why": "Improves a real pattern, but from a 0.09 xG-per-shot base.",
    "cost": "Better crosses still end in contested headers."
   },
   {
    "id": "shooting-week",
    "t": "Both sessions: long-range shooting technique",
    "v": "risky",
    "why": "Trains the lowest-value shot to be slightly less low-value.",
    "cost": "21 efforts stay 21 wasted attacks."
   }
  ],
  "level": "S16",
  "proLensPrompt": "Same match: challenge the France xG figure with shot location and game state, state the sample size, name what the figure cannot tell from one match, and say what data would overturn a selection based on it.",
  "proLensKeywords": {
   "mechanism": [
    "penalty",
    "0.78",
    "open-play",
    "location",
    "game state"
   ],
   "tradeOff": [
    "miss",
    "probability",
    "outcome",
    "finish",
    "chance"
   ],
   "opponentAdjustment": [
    "Subašić",
    "Croatia",
    "keeper",
    "defence",
    "chasing"
   ],
   "counter": [
    "remove",
    "penalty",
    "two matches",
    "0.5",
    "overturn"
   ],
   "fallback": [
    "not change",
    "sample",
    "one match",
    "stand by",
    "fallback"
   ]
  }
 },
 {
  "id": "read-cold",
  "theme": "Reading the game",
  "family": "data-use-xg",
  "rung": 3,
  "rungLabel": "Cold",
  "hypothetical": true,
  "validated": false,
  "principle": "data-use-xg",
  "nextPractice": {
   "type": "lesson",
   "id": "l4-170",
   "label": "Check an xG figure against the clip"
  },
  "reasoningKeywords": {
   "cue": [
    "0.31",
    "0.28",
    "keeper set",
    "recovering",
    "weaker foot",
    "strong foot"
   ],
   "cost": [
    "byline",
    "conversion",
    "splits",
    "worse positions"
   ],
   "change": [
    "if",
    "instead",
    "when",
    "context"
   ],
   "opponent": [
    "keeper",
    "defender",
    "byline"
   ]
  },
  "depthPrompts": {
   "counterfactual": "Same chances, but A is on his strong foot with the keeper unsighted — what single change flips your decision?",
   "secondOrder": "You build around cutbacks and opponents drop to the byline — what does the opponent give you in the next two minutes?"
  },
  "depthKeywords": {
   "counterfactual": [
    "recreate a",
    "central",
    "higher xg"
   ],
   "secondOrder": [
    "space at edge",
    "crosses",
    "switch",
    "room"
   ]
  },
  "title": "Two chances, close xG, different context",
  "setup": "Hypothetical. Chance A: your striker, central, 12m, xG 0.31 — but the keeper is set, a defender is on his shooting side, and he must take it first time on his weaker foot. Chance B: your winger, 14m, xG 0.28 — keeper recovering across goal after a cutback, ball rolling into his strong foot, no defender within 3m. Which chance do you coach the team to recreate?",
  "question": "Cold: the numbers are close. What decides it?",
  "sources": [
   {
    "id": "sb-fra-cro-2018-penalty",
    "ref": "StatsBomb Open Data, France v Croatia, World Cup final 2018 — event 864ce121-d6ff-4c6e-b1f9-73f51c8c48bc",
    "backs": "Griezmann penalty, 37', xG 0.78, scored."
   },
   {
    "id": "sb-fra-cro-2018-mandzukic",
    "ref": "StatsBomb Open Data, same match — event 7906899a-fd84-4697-af0d-dc9903b4f5e0",
    "backs": "Mandžukić, 68', xG 0.56, scored from open play."
   },
   {
    "id": "sb-fra-cro-2018-perisic",
    "ref": "StatsBomb Open Data, same match — event d3dd1458-33f9-4810-aaf5-3bca48c7897d",
    "backs": "Perišić, 27', xG 0.08, scored from open play."
   }
  ],
  "judgment": "Hypothetical situation. Which option fits best here is the build's coaching judgment, not validated expert grading; the sources back the concepts, not this verdict.",
  "review": {
   "status": "authored-not-validated",
   "reviewer": null,
   "reviewedOn": null
  },
  "players": [
   {
    "t": "us",
    "x": 84,
    "y": 32,
    "l": "9",
    "you": true
   },
   {
    "t": "us",
    "x": 82,
    "y": 18,
    "l": "11",
    "ball": true
   },
   {
    "t": "them",
    "x": 86,
    "y": 36,
    "l": "5"
   },
   {
    "t": "them",
    "x": 94,
    "y": 26,
    "l": "GK"
   },
   {
    "t": "them",
    "x": 88,
    "y": 24,
    "l": "4"
   }
  ],
  "arrows": [
   {
    "x1": 90,
    "y1": 52,
    "x2": 82,
    "y2": 18,
    "c": "#ffb03d"
   }
  ],
  "cues": [
   {
    "id": "close-xg",
    "t": "xG 0.31 against 0.28 — nearly level",
    "key": true,
    "why": "The model gap is inside the noise: context must decide."
   },
   {
    "id": "keeper-set",
    "t": "Chance A: keeper set, defender on the shooting side",
    "key": true,
    "why": "Context the headline xG may underweight: set keeper plus pressure."
   },
   {
    "id": "keeper-moving",
    "t": "Chance B: keeper recovering across goal",
    "key": true,
    "why": "A moving keeper is beaten by placement the set keeper saves."
   },
   {
    "id": "feet",
    "t": "A is weaker-foot first time; B rolls onto the strong foot",
    "key": true,
    "why": "Execution difficulty differs in ways location alone misses."
   },
   {
    "id": "scorer",
    "t": "Neither chance was scored",
    "key": false,
    "why": "Outcome does not grade the chance — that is the point of xG."
   }
  ],
  "options": [
   {
    "id": "recreate-b",
    "t": "Recreate B: cutback to a strong-foot finish against a moving keeper",
    "v": "strong",
    "why": "Context flips the headline numbers: B is the more repeatable, executable chance.",
    "cost": "Cutbacks need byline access opponents will defend."
   },
   {
    "id": "recreate-a",
    "t": "Recreate A: central striker chances, trust the higher xG",
    "v": "defensible",
    "why": "Central 12m chances are gold in general — but this one's context is the hard version.",
    "cost": "First-time weaker-foot finishes under pressure stay low conversion."
   },
   {
    "id": "both-equal",
    "t": "Treat them as equal and coach both patterns equally",
    "v": "defensible",
    "why": "Honest about the noise, but training time is scarce and contexts differ.",
    "cost": "Splits repetitions between a hard and an easy execution."
   },
   {
    "id": "neither",
    "t": "Neither: coach long shots, both chances were missed",
    "v": "risky",
    "why": "Judging chances by outcomes — the error xG exists to prevent.",
    "cost": "The team learns to shoot from worse positions."
   }
  ],
  "level": "S16",
  "proLensPrompt": "Same match: challenge the France xG figure with shot location and game state, state the sample size, name what the figure cannot tell from one match, and say what data would overturn a selection based on it.",
  "proLensKeywords": {
   "mechanism": [
    "penalty",
    "0.78",
    "open-play",
    "location",
    "game state"
   ],
   "tradeOff": [
    "miss",
    "probability",
    "outcome",
    "finish",
    "chance"
   ],
   "opponentAdjustment": [
    "Subašić",
    "Croatia",
    "keeper",
    "defence",
    "chasing"
   ],
   "counter": [
    "remove",
    "penalty",
    "two matches",
    "0.5",
    "overturn"
   ],
   "fallback": [
    "not change",
    "sample",
    "one match",
    "stand by",
    "fallback"
   ]
  }
 }
];

/* Data-grounded scenarios: built from a real dataset's events (grounded: true), not from the
   claim registry. They are not part of the authored map scenarios the trainer trains on — they
   carry three options and a two-player pitch, not the authored five-plus cast, and their
   sources are dataset event refs, not verified claims. tools/export-decision-scenarios.js
   ships them to Android straight after the authored set. */
const DATA_GROUNDED_SCENARIOS = [
  {
    id: "sb-best-chance", theme: "Reading the game",
    family: "data-use-xg", rung: 0, rungLabel: "Supplement", hypothetical: false,
    validated: false, grounded: true,
    groundedNote: "Drawn from real StatsBomb Open Data events — France v Croatia, World Cup final 2018 (78-event sample; the sample keeps every shot, so the xG values are the match's own).",
    principle: "data-use-xg",
    nextPractice: { type: "lesson", id: "l4-170", label: "Check an xG figure against the clip" },
    reasoningKeywords: { cue: ["xG", "0.78", "penalty", "best chance"], cost: ["miss", "probability", "outcome", "finish"], change: ["if", "instead", "highest", "rather"], opponent: ["Subašić", "Croatia", "keeper", "defence"] },
    depthPrompts: { counterfactual: "Same three goals, but the penalty was saved — what single change flips your decision about the best chance?", secondOrder: "You coach your team to rate chances by goals instead of by xG — what does that give the opponent over the next two minutes?" },
    depthKeywords: { counterfactual: ["0.56", "if saved", "still the penalty", "conversion"], secondOrder: ["praise low-quality", "miss the chances", "wrong lesson", "shoot from distance", "ignore the penalty"] },
    title: "Three goals, one best chance — France v Croatia 2018",
    setup: "World Cup final 2018, France v Croatia, 4-2. Three of the goals: Perišić scores from open play at 27' (xG 0.08), Griezmann scores a penalty at 37' (xG 0.78), Mandžukić scores from open play at 68' (xG 0.56). The sample holds all 23 shots of the match (78 of 2,978 events).",
    question: "Which was the best chance — and what does that say about judging chances by goals?",
    sources: [
      { id: "sb-fra-cro-2018-penalty", ref: "StatsBomb Open Data, France v Croatia, World Cup final 2018 — event 864ce121-d6ff-4c6e-b1f9-73f51c8c48bc", backs: "Griezmann penalty, 37', xG 0.78, scored." },
      { id: "sb-fra-cro-2018-mandzukic", ref: "StatsBomb Open Data, same match — event 7906899a-fd84-4697-af0d-dc9903b4f5e0", backs: "Mandžukić, 68', xG 0.56, scored from open play." },
      { id: "sb-fra-cro-2018-perisic", ref: "StatsBomb Open Data, same match — event d3dd1458-33f9-4810-aaf5-3bca48c7897d", backs: "Perišić, 27', xG 0.08, scored from open play." },
    ],
    judgment: "That the penalty was the best chance is data, not opinion — xG 0.78 against 0.56 and 0.08 in the same sample. The coaching judgment is only the lesson: rate chances by xG, not by goals.",
    players: [
      { t: "them", x: 88, y: 40, l: "7", ball: true },
      { t: "them", x: 97, y: 40, l: "GK" },
    ],
    arrows: [
      { x1: 88, y1: 40, x2: 97, y2: 38, c: "#ffb03d" },
    ],
    cues: [
      { id: "xg-penalty", t: "Griezmann penalty, 37' — xG 0.78", key: true, why: "The highest xG of the three by a distance — a penalty is the best chance in football." },
      { id: "xg-mandzukic", t: "Mandžukić, 68' — xG 0.56", key: true, why: "Second-best chance; close, but clearly below the penalty." },
      { id: "xg-perisic", t: "Perišić, 27' — xG 0.08, and it went in", key: true, why: "The goal does not make it a good chance — 0.08 says it was a long shot that happened to go in." },
      { id: "minute", t: "The goals came at 27', 37' and 68'", key: false, why: "The minute matters for the scoreline, not for how good a chance was." },
      { id: "scorer", t: "Perišić and Mandžukić both scored from open play", key: false, why: "Who scored says nothing about chance quality — that is the point of the exercise." },
    ],
    options: [
      { id: "penalty-best", t: "Griezmann's penalty, 37' — the best chance of the three", v: "strong", why: "xG 0.78 — a penalty is converted roughly four times in five, and no other chance in the sample comes close. The chance is judged by its xG, not by whether it went in.", cost: "A penalty is still missed about once in five — the xG is a probability, not a guarantee." },
      { id: "mandzukic-second", t: "Mandžukić, 68' — a close second", v: "defensible", why: "xG 0.56 is a very good chance — a clean strike from inside the box — but it is still clearly below the penalty's 0.78.", cost: "Second-best is not best; picking it means the xG gap was not weighed." },
      { id: "perisic-goal", t: "Perišić, 27' — it went in, so it was the best chance", v: "risky", why: "It went in, but xG 0.08 says it was a low-quality chance that happened to finish — a left-foot strike from outside the box. Judging a chance by its outcome is the exact error xG exists to prevent.", cost: "Rate chances by goals and you will keep praising low-quality shooting and missing the chances you should be creating." },
    ],
  },
];

const DecisionEngine = {
  scenarios: DECISION_SCENARIOS.concat(DECISION_FAMILY_SCENARIOS),
  /* Shipped to Android as well, but not trained on here: see DATA_GROUNDED_SCENARIOS. */
  dataGroundedScenarios: DATA_GROUNDED_SCENARIOS,
  boxes: DECISION_BOXES,
  state: { attempts: [], rungs: {} },
  load() {
    try {
      const s = JSON.parse(localStorage.getItem(DECISION_KEY));
      this.state = s && Array.isArray(s.attempts) ? { attempts: s.attempts.filter(a=>a&&typeof a==="object"&&typeof a.scenarioId==="string").slice(-200), rungs: (s.rungs && typeof s.rungs === "object") ? s.rungs : {} } : { attempts: [], rungs: {} };
    } catch { this.state = { attempts: [], rungs: {} }; }
  },
  save() { localStorage.setItem(DECISION_KEY, JSON.stringify(this.state)); },
  get(id) { return this.scenarios.find(s => s.id === id) || null; },
  /* Family rung per theme (12 Dec 2026): 1 worked, 2 guided, 3 cold. Stored in state.rungs;
     derived from attempts for learners who predate families (attempted theme = at least guided,
     a strong non-thin attempt = cold unlocked). Rung 0/absent scenarios are ungated supplements. */
  rungOf(theme) {
    const stored = this.state.rungs && this.state.rungs[theme];
    if (stored >= 1 && stored <= 3) return stored;
    let rung = 1;
    for (const a of this.state.attempts) {
      const sc = a && this.get(a.scenarioId);
      if (!sc || sc.theme !== theme || sc.rung === 1) continue;
      rung = Math.max(rung, 2);
      if (a.verdict === "strong" && a.cueReading !== "thin") rung = 3;
    }
    return rung;
  },
  setRung(theme, rung) {
    if (!this.state.rungs) this.state.rungs = {};
    this.state.rungs[theme] = Math.max(1, Math.min(3, rung));
    this.save();
  },
  /* Reading the worked example advances the theme to guided. It records NO attempt:
     worked reasoning was shown, so it is never first-attempt evidence. */
  markWorkedExampleSeen(scenarioId) {
    const sc = this.get(scenarioId);
    if (!sc || sc.rung !== 1) return this.rungOf(sc ? sc.theme : "");
    if (this.rungOf(sc.theme) < 2) this.setRung(sc.theme, 2);
    return this.rungOf(sc.theme);
  },
  /* Compare the learner's chosen cues with the scenario's key cues. */
  cueCheck(scenario, chosen) {
    const picked = new Set(chosen || []);
    const key = scenario.cues.filter(c => c.key);
    const noticed = key.filter(c => picked.has(c.id));
    const missed = key.filter(c => !picked.has(c.id));
    const distractors = scenario.cues.filter(c => !c.key && picked.has(c.id));
    return { noticed, missed, distractors, total: key.length };
  },
  /* Feedback: situational fit of the option, cue reading, and a reasoning prompt.
     No numeric grade: a single number would imply validated grading. */
  review(scenarioId, optionId, cueIds, reasoning) {
    const s = this.get(scenarioId);
    if (!s) throw new Error("Unknown scenario");
    const opt = s.options.find(o => o.id === optionId);
    if (!opt) throw new Error("Unknown option");
    const text = String(reasoning || "").trim();
    if (text.length < 15) throw new Error("Write your reasoning in at least 15 characters before the feedback.");
    const cues = this.cueCheck(s, cueIds);
    const others = s.options.filter(o => o.id !== optionId);
    const strong = s.options.filter(o => o.v === "strong");
    const mentionsRisk = /risk|if it fails|cost|downside|otherwise|but /i.test(text);
    const prompts = [];
    if (!mentionsRisk) prompts.push("Your reasoning does not mention what could go wrong. What is the cost if this fails?");
    if (cues.missed.length) prompts.push("You did not pick: " + cues.missed.map(c => c.t).join("; ") + ". Does that change your choice?");
    if (cues.distractors.length) prompts.push("You picked cues that do not affect this decision: " + cues.distractors.map(c => c.t).join("; ") + ".");
    if (opt.v !== "strong") prompts.push("A stronger fit was: " + strong.map(o => o.t).join(" / ") + ". Argue why you still prefer yours, or what would have to change for yours to be best.");
    const reading = cues.noticed.length === cues.total ? "complete" : cues.noticed.length >= Math.ceil(cues.total / 2) ? "partial" : "thin";
    return {
      scenarioId, optionId, verdict: opt.v, verdictLabel: DECISION_VERDICTS[opt.v],
      why: opt.why, cost: opt.cost, cueReading: reading, cues,
      sources: s.sources, judgment: s.judgment,
      match: s.match || null, actualOutcome: s.actualOutcome || null,
      reviewStatus: (s.review && s.review.status) || "authored-not-validated",
      alternatives: others.map(o => ({ id: o.id, t: o.t, v: o.v, label: DECISION_VERDICTS[o.v], why: o.why, cost: o.cost })),
      prompts,
      limits: "Verdicts are the build's coaching judgment for the situation as drawn, not validated expert grading, and the sources below back concepts, not the verdicts. Player quality, fitness, game state and opponent habits can change the best answer.",
    };
  },
  /* Persist an attempt and schedule the revisit; weak attempts come back sooner. */
  record(scenarioId, optionId, cueIds, reasoning, now = Date.now()) {
    const sc0 = this.get(scenarioId);
    if (sc0 && sc0.rung === 1) {
      /* Worked example: reasoning was shown, so this can never count as an attempt
         (protects the first-attempt rule). Advance to guided and return feedback only. */
      this.markWorkedExampleSeen(scenarioId);
      return { attempt: null, workedExample: true, feedback: this.review(scenarioId, optionId, cueIds, reasoning) };
    }
    const fb = this.review(scenarioId, optionId, cueIds, reasoning);
    const prev = this.boxOf(scenarioId);
    const good = fb.verdict === "strong" && fb.cueReading !== "thin";
    const lastTry = this.last(scenarioId);
    const sameSitting = !!lastTry && now - lastTry.at < SAME_SITTING_MS;
    /* A retry minutes after seeing the feedback proves little: it may rest on a stronger option just read, so it cannot climb the revisit ladder. */
    const box = !good ? 0 : sameSitting ? Math.max(prev, 1) : Math.min(DECISION_BOXES.length - 1, prev + 1);
    const attempt = { id: `dt-${now}-${Math.random().toString(36).slice(2, 6)}`, scenarioId, optionId, cueIds: cueIds || [], reasoning: String(reasoning).trim().slice(0, 1200),
      verdict: fb.verdict, cueReading: fb.cueReading, at: now, box, due: now + DECISION_BOXES[box] * 86400000 };
    this.state.attempts.push(attempt);
    /* Scaffold fade: a strong guided attempt unlocks cold; a weak cold attempt
       re-scaffolds to guided. Guided failure stays guided (worked stays available). */
    if (sc0 && sc0.rung === 2 && good) this.state.rungs[sc0.theme] = 3;
    else if (sc0 && sc0.rung === 3 && !good) this.state.rungs[sc0.theme] = 2;
    this.save();
    return { attempt, feedback: fb };
  },
  last(scenarioId) {
    for (let i = this.state.attempts.length - 1; i >= 0; i--) if (this.state.attempts[i] && this.state.attempts[i].scenarioId === scenarioId) return this.state.attempts[i];
    return null;
  },
  boxOf(scenarioId) { const a = this.last(scenarioId); return a ? a.box : 0; },
  isDue(scenarioId, now = Date.now()) { const a = this.last(scenarioId); return !a || now >= a.due; },
  /* Order: never attempted, then due struggles, then due others. Within a rank,
     weakest theme first once a theme has >= 2 attempted scenarios (the same evidence
     bar themeVerdicts uses); themes below the bar keep authored order. Family gating:
     a scenario above the theme's current rung waits (worked before guided before cold);
     ungated supplements (rung 0/absent) always queue. A due retry is never gated away. */
  queue(now = Date.now()) {
    const weakRate = {};
    const attempted = {};
    for (const sc of this.scenarios) {
      const a = this.last(sc.id);
      if (!a || sc.rung === 1) continue;
      attempted[sc.theme] = (attempted[sc.theme] || 0) + 1;
      if (a.verdict !== "strong" || a.cueReading === "thin") weakRate[sc.theme] = (weakRate[sc.theme] || 0) + 1;
    }
    const rate = (theme) => attempted[theme] >= 2 ? (weakRate[theme] || 0) / attempted[theme] : -1;
    const rank = (s) => { const a = this.last(s.id); if (!a) return 0; if (now < a.due) return 9; return a.verdict === "strong" ? 2 : 1; };
    const gated = (s) => (s.rung === 1 && this.rungOf(s.theme) >= 2) || (s.rung >= 2 && !this.last(s.id) && s.rung > this.rungOf(s.theme));
    return this.scenarios.map((s, i) => ({ s, i, r: rank(s) })).filter(x => x.r < 9 && !gated(x.s))
      .sort((a, b) => (a.r - b.r) || (rate(b.s.theme) - rate(a.s.theme)) || (a.i - b.i)).map(x => x.s);
  },
  progress() {
    const tried = new Set(this.state.attempts.filter(a=>a&&typeof a.scenarioId==="string").map(a => a.scenarioId));
    const struggle = this.scenarios.filter(s => { const a = this.last(s.id); return a && (a.verdict !== "strong" || a.cueReading === "thin"); });
    return { total: this.scenarios.length, tried: tried.size, struggle: struggle.map(s => s.id), attempts: this.state.attempts.length };
  },
  /* Compact summary for Coach K ("challenger" mode) */
  coachSummary(scenarioId) {
    const s = this.get(scenarioId), a = this.last(scenarioId);
    if (!s || !a) return "";
    const o = s.options.find(x => x.id === a.optionId);
    return `Decision trainer scenario "${s.title}". Situation: ${s.setup} Learner chose: ${o ? o.t : "(option no longer available)"}. Learner reasoning: ${a.reasoning}. Fit verdict (authored heuristic, not validated): ${a.verdict}. Challenge the reasoning and ask what would change the decision.`;
  },
};
